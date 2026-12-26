package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.iptv.IptvAuthException
import com.example.data.iptv.M3uParser
import com.example.data.iptv.StalkerClient
import com.example.data.iptv.SubscriptionRepository
import com.example.data.iptv.XtreamClient
import com.example.data.iptv.optCleanString
import com.example.data.local.ChannelEntity
import com.example.data.local.RokhouDatabase
import com.example.data.local.SeriesEntity
import com.example.data.local.SubscriptionEntity
import com.example.data.local.SubscriptionType
import com.example.data.local.VodEntity
import com.example.data.services.QrPhoneSender
import com.example.data.services.QrTransferPayload
import com.example.security.CredentialVault
import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.nio.charset.Charset
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SubscriptionComprehensiveAuditTest {

    private lateinit var context: Context
    private lateinit var db: RokhouDatabase

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, RokhouDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() {
        db.close()
    }

    private fun fakeClient(handler: (Request) -> Response): OkHttpClient =
        OkHttpClient.Builder()
            .addInterceptor { chain -> handler(chain.request()) }
            .build()

    private fun responseOf(
        req: Request,
        code: Int = 200,
        body: String,
        contentType: String = "application/json; charset=utf-8",
        headers: List<Pair<String, String>> = emptyList()
    ): Response {
        val builder = Response.Builder()
            .request(req)
            .protocol(Protocol.HTTP_1_1)
            .code(code)
            .message(if (code in 200..299) "OK" else "ERR")
            .body(body.toResponseBody(contentType.toMediaType()))
        headers.forEach { (k, v) -> builder.addHeader(k, v) }
        return builder.build()
    }

    private fun byteResponseOf(
        req: Request,
        code: Int = 200,
        bytes: ByteArray,
        contentType: String
    ): Response = Response.Builder()
        .request(req)
        .protocol(Protocol.HTTP_1_1)
        .code(code)
        .message("OK")
        .body(bytes.toResponseBody(contentType.toMediaType()))
        .build()

    @Test
    fun optCleanStringRejectsJsonNullAndLiteralNull() {
        val json = JSONObject("""{"a":null,"b":"null","c":"NULL","d":"ok","e":"  "}""")
        assertEquals("fb", json.optCleanString("a", "fb"))
        assertEquals("fb", json.optCleanString("b", "fb"))
        assertEquals("fb", json.optCleanString("c", "fb"))
        assertEquals("ok", json.optCleanString("d", "fb"))
        assertEquals("  ", json.optCleanString("e", "fb"))
        assertEquals("fb", json.optCleanString("missing", "fb"))
    }

    @Test
    fun xtreamMoviesRejectsErrorObjectWithBracketsInsideMessage() = runBlocking {
        val client = fakeClient { req ->
            responseOf(req, 200, """{"error":"Access denied [code=42]"}""")
        }
        val xtream = XtreamClient(client)
        val collected = mutableListOf<VodEntity>()
        var errorMessage = ""
        try {
            xtream.fetchMoviesBatched(
                subId = 1L,
                baseUrl = "http://xtream.test",
                user = "u",
                pass = "p",
                categories = emptyMap()
            ) { collected.addAll(it) }
        } catch (e: IllegalStateException) {
            errorMessage = e.message.orEmpty()
        }
        assertTrue(collected.isEmpty())
        assertTrue("Expected error message containing Access denied, got: $errorMessage", errorMessage.contains("Access denied"))
    }

    @Test
    fun xtreamMoviesSucceedsDespiteTrailingPhpNotice() = runBlocking {
        val client = fakeClient { req ->
            responseOf(
                req,
                200,
                """[{"stream_id":101,"name":"Movie One","container_extension":"mp4"}]<br><b>Notice</b>: trailing"""
            )
        }
        val xtream = XtreamClient(client)
        val collected = mutableListOf<VodEntity>()
        val (count, _) = xtream.fetchMoviesBatched(
            subId = 1L,
            baseUrl = "http://xtream.test",
            user = "u",
            pass = "p",
            categories = emptyMap()
        ) { collected.addAll(it) }
        assertEquals(1, count)
        assertEquals("Movie One", collected.first().title)
        assertTrue(collected.first().streamUrl.endsWith("/101.mp4"))
    }

    @Test
    fun xtreamSeriesEpisodesHandlesNullExtensionAndRelativeDirectSource() = runBlocking {
        val payload = """
            {
              "info": {"cover": null},
              "episodes": {
                "1": [
                  {"id":"11","episode_num":1,"season":1,"title":"Ep 1","container_extension":null,"direct_source":"/series/u/p/11.mkv"},
                  {"id":"12","episode_num":2,"season":1,"title":"Ep 2","container_extension":null,"direct_source":"//cdn.xtream.test/ep12.mp4"},
                  {"id":"13","episode_num":3,"season":1,"title":"Ep 3","container_extension":null,"direct_source":""}
                ]
              }
            }
        """.trimIndent()
        val client = fakeClient { req -> responseOf(req, 200, payload) }
        val xtream = XtreamClient(client)
        val eps = xtream.fetchSeriesEpisodes(1L, "s_55", "55", "http://xtream.test", "u", "p")
        assertEquals(3, eps.size)
        assertEquals("http://xtream.test/series/u/p/11.mkv", eps[0].streamUrl)
        assertEquals("http://cdn.xtream.test/ep12.mp4", eps[1].streamUrl)
        assertFalse(eps[2].streamUrl.endsWith(".null"))
        assertTrue(eps[2].streamUrl.endsWith("/13.mp4"))
    }

    @Test
    fun xtreamSeriesEpisodesThrowsWafDiagnosticOn403Html() = runBlocking {
        val client = fakeClient { req ->
            responseOf(
                req,
                403,
                "<html><head><title>Just a moment...</title></head><body>Cloudflare</body></html>",
                contentType = "text/html"
            )
        }
        val xtream = XtreamClient(client)
        var errorMessage = ""
        try {
            xtream.fetchSeriesEpisodes(1L, "s_55", "55", "http://xtream.test", "u", "p")
        } catch (e: IllegalStateException) {
            errorMessage = e.message.orEmpty()
        }
        assertTrue("Expected WAF/Cloudflare diagnostic, got: $errorMessage", errorMessage.contains("WAF"))
    }

    @Test
    fun xtreamShortEpgPreservesShortAsciiTitlesAndDecodesBase64() = runBlocking {
        val client = fakeClient { req ->
            responseOf(
                req,
                200,
                """
                {
                  "epg_listings": [
                    {"id":"1","title":"News","description":"LIVE","start_timestamp":"1700000000","stop_timestamp":"1700003600"},
                    {"id":"2","title":"SGVsbG8gd29ybGQ=","description":"R3JlYXQgc2hvdw==","start_timestamp":"1700003600","stop_timestamp":"1700007200"}
                  ]
                }
                """.trimIndent()
            )
        }
        val xtream = XtreamClient(client)
        val ch = ChannelEntity(
            id = "ch_1",
            subscriptionId = 1L,
            streamId = "1",
            name = "Test",
            category = "News",
            logoUrl = "",
            streamUrl = "http://xtream.test/1.ts"
        )
        val progs = xtream.fetchShortEpgForChannel(1L, ch, "http://xtream.test", "u", "p")
        assertEquals(2, progs.size)
        assertEquals("News", progs[0].title)
        assertEquals("LIVE", progs[0].description)
        assertEquals("Hello world", progs[1].title)
        assertEquals("Great show", progs[1].description)
    }

    @Test
    fun stalkerHandshakeRejectsJsonNullToken() = runBlocking {
        val client = fakeClient { req ->
            responseOf(req, 200, """{"js":{"token":null}}""")
        }
        val stalker = StalkerClient(client)
        val res = stalker.handshakeAndProfile("http://portal.test/portal.php", "00:1A:79:11:22:33")
        assertFalse(res.ok)
        assertTrue(res.token.isBlank())
    }

    @Test
    fun stalkerVodDropsNullIdAndNullCmdRows() = runBlocking {
        val client = fakeClient { req ->
            responseOf(
                req,
                200,
                """
                {
                  "js": {
                    "total_items": 3,
                    "data": [
                      {"id":null,"name":"Bad ID","cmd":"ffmpeg http://x/1.mkv"},
                      {"id":"2","name":"Bad CMD","cmd":null},
                      {"id":"3","name":"Good Movie","cmd":"ffmpeg http://x/3.mkv","year":"2025"}
                    ]
                  }
                }
                """.trimIndent()
            )
        }
        val stalker = StalkerClient(client)
        val vod = mutableListOf<VodEntity>()
        val count = stalker.fetchVodBatched(1L, "http://portal.test/portal.php", "00:1A:79:11:22:33", "tok123") {
            vod.addAll(it)
        }
        assertEquals(1, count)
        assertEquals("Good Movie", vod.first().title)
    }

    @Test
    fun stalkerResolvePlayableRefreshesExpiredSessionOnEmptyCmdAndDropsDeletedCookie() = runBlocking {
        val handshakeCalls = AtomicInteger(0)
        val linkCalls = AtomicInteger(0)
        val lastCookieHeader = AtomicReference("")
        val client = fakeClient { req ->
            val url = req.url.toString()
            when {
                url.contains("action=handshake") -> {
                    val n = handshakeCalls.incrementAndGet()
                    responseOf(
                        req,
                        200,
                        """{"js":{"token":"tok_$n"}}""",
                        headers = if (n == 1) {
                            listOf("Set-Cookie" to "sess=first; Path=/", "Set-Cookie" to "old=keep; Path=/")
                        } else {
                            listOf("Set-Cookie" to "sess=second; Path=/", "Set-Cookie" to "old=deleted; Path=/")
                        }
                    )
                }
                url.contains("action=get_profile") -> {
                    responseOf(req, 200, """{"js":{"status":1,"mac":"00:1A:79:11:22:33"}}""")
                }
                url.contains("action=create_link") -> {
                    val n = linkCalls.incrementAndGet()
                    lastCookieHeader.set(req.header("Cookie").orEmpty())
                    if (n == 1) {
                        // Simulate expired session returning HTTP 200 with empty cmd
                        responseOf(req, 200, """{"js":{"cmd":""}}""")
                    } else {
                        responseOf(req, 200, """{"js":{"cmd":"ffmpeg http://cdn.portal.test/live/ok.m3u8"}}""")
                    }
                }
                else -> responseOf(req, 200, """{"js":[]}""")
            }
        }
        val stalker = StalkerClient(client)
        // Prime cached session #1
        val initial = stalker.handshakeAndProfile("http://portal.test/portal.php", "00:1A:79:11:22:33")
        assertTrue(initial.ok)

        val resolved = stalker.resolvePlayableTargetWithHeaders(
            portalUrl = "http://portal.test/portal.php",
            mac = "00:1A:79:11:22:33",
            rawCmd = "ffrt http://portal.test/ch/1",
            mediaType = "itv"
        )
        assertEquals("http://cdn.portal.test/live/ok.m3u8", resolved.first)
        assertEquals(2, handshakeCalls.get())
        assertEquals(2, linkCalls.get())
        assertTrue(lastCookieHeader.get().contains("sess=second"))
        assertFalse(lastCookieHeader.get().contains("old=keep"))
    }

    @Test
    fun m3uParserDecodesWindows1256ArabicDetectsVodPathsAndNormalizesSeriesTitle() = runBlocking {
        val m3u = """
            #EXTM3U
            #EXTINF:-1 group-title="أخبار",قناة عربية
            http://m3u.test/live/1.ts
            #EXTINF:-1 group-title="General",Action Film
            http://m3u.test/movies/action_film.mp4
            #EXTINF:-1 group-title="Drama",My Show - S01E01
            http://m3u.test/series/show/1.mkv
            #EXTINF:-1 group-title="Drama",My Show S01E02
            http://m3u.test/series/show/2.mkv
        """.trimIndent()
        val encoded = m3u.toByteArray(Charset.forName("windows-1256"))
        val client = fakeClient { req ->
            byteResponseOf(req, 200, encoded, "audio/x-mpegurl; charset=windows-1256")
        }
        val parser = M3uParser(client)
        val channels = mutableListOf<ChannelEntity>()
        val movies = mutableListOf<VodEntity>()
        val series = mutableListOf<SeriesEntity>()
        val counts = parser.parseFromUrlChunked(1L, "http://m3u.test/list.m3u") { batch ->
            channels.addAll(batch.channels)
            movies.addAll(batch.movies)
            series.addAll(batch.series)
        }
        assertEquals(1, counts.channelsCount)
        assertEquals("قناة عربية", channels.first().name)
        assertEquals("أخبار", channels.first().category)
        assertEquals(1, counts.moviesCount)
        assertEquals("Action Film", movies.first().title)
        assertEquals(1, series.size)
        assertEquals("My Show", series.first().title)
    }

    @Test
    fun syncFullPreservesCachedCountsWhenServerReturnsEmptyCatalog() = runBlocking {
        val subId = db.dao().insertSubscription(
            SubscriptionEntity(
                name = "Cached Sub",
                type = SubscriptionType.XTREAM.name,
                serverUrl = "http://xtream.test",
                username = "u",
                encryptedPassword = CredentialVault.encrypt("p"),
                isActive = true,
                isDefault = true,
                channelsCount = 2,
                moviesCount = 0,
                seriesCount = 0,
                showLive = true,
                showMovies = false,
                showSeries = false
            )
        )
        db.dao().insertCatalogBatch(
            channels = listOf(
                ChannelEntity("c1", subId, "1", "Ch 1", "News", "", "http://xtream.test/live/u/p/1.ts"),
                ChannelEntity("c2", subId, "2", "Ch 2", "News", "", "http://xtream.test/live/u/p/2.ts")
            )
        )
        val client = fakeClient { req ->
            val u = req.url.toString()
            when {
                u.contains("action=get_live_categories") || u.contains("action=get_live_streams") ->
                    responseOf(req, 200, "[]")
                else -> responseOf(
                    req,
                    200,
                    """{"user_info":{"auth":1,"status":"Active","exp_date":"1893456000"},"server_info":{"allowed_output_formats":["ts"]}}"""
                )
            }
        }
        val repo = SubscriptionRepository(context, db.dao(), XtreamClient(client), M3uParser(client), StalkerClient(client))
        val res = repo.syncFull(subId)
        assertTrue(res.isSuccess)
        val updated = db.dao().getSubscriptionById(subId)!!
        assertEquals(2, updated.channelsCount)
        assertEquals(2, db.dao().countChannelsForSubscription(subId))
    }

    @Test
    fun failedEditOnWorkingSubscriptionKeepsCredentialsButAppliesSectionToggles() = runBlocking {
        val subId = db.dao().insertSubscription(
            SubscriptionEntity(
                name = "Working Sub",
                type = SubscriptionType.XTREAM.name,
                serverUrl = "http://good.test",
                username = "gooduser",
                encryptedPassword = CredentialVault.encrypt("goodpass"),
                isActive = true,
                isDefault = true,
                lastConnectedAt = 123456L,
                showLive = true,
                showMovies = true,
                showSeries = true
            )
        )
        val client = fakeClient { req ->
            responseOf(req, 200, """{"user_info":{"auth":0,"status":"Disabled"}}""")
        }
        val repo = SubscriptionRepository(context, db.dao(), XtreamClient(client), M3uParser(client), StalkerClient(client))
        repo.saveSubscription(
            existingId = subId,
            name = "Working Sub",
            type = SubscriptionType.XTREAM,
            serverUrl = "http://bad.test",
            username = "baduser",
            password = "badpass",
            macAddress = "",
            extraParams = "",
            setDefault = true,
            verifyBeforeSave = true,
            showLive = true,
            showMovies = false,
            showSeries = false
        )
        val after = db.dao().getSubscriptionById(subId)!!
        assertEquals("http://good.test", after.serverUrl)
        assertEquals("gooduser", after.username)
        assertTrue(after.showLive)
        assertFalse(after.showMovies)
        assertFalse(after.showSeries)
    }

    @Test
    fun verifySampleForStalkerUsesResolvedPortalUrlAndCookies() = runBlocking {
        val seenCookie = AtomicReference("")
        val seenUrl = AtomicReference("")
        val client = fakeClient { req ->
            val u = req.url.toString()
            when {
                u.contains("action=handshake") -> responseOf(
                    req,
                    200,
                    """{"js":{"token":"tok_ok"}}""",
                    headers = listOf("Set-Cookie" to "phpsess=xyz; Path=/")
                )
                u.contains("action=get_profile") -> responseOf(
                    req,
                    200,
                    """{"js":{"status":1,"mac":"00:1A:79:AA:BB:CC"}}"""
                )
                u.contains("action=get_ordered_list") -> {
                    seenUrl.set(u)
                    seenCookie.set(req.header("Cookie").orEmpty())
                    responseOf(req, 200, """{"js":{"data":[{"id":"1","name":"Ch1","cmd":"ffmpeg http://x/1.ts"}]}}""")
                }
                else -> responseOf(req, 200, """{"js":[]}""")
            }
        }
        val subId = db.dao().insertSubscription(
            SubscriptionEntity(
                name = "Stalker",
                type = SubscriptionType.STALKER.name,
                serverUrl = "http://stalker.test",
                username = "",
                encryptedPassword = "",
                macAddress = "00:1A:79:AA:BB:CC",
                isActive = true,
                isDefault = true
            )
        )
        val repo = SubscriptionRepository(context, db.dao(), XtreamClient(client), M3uParser(client), StalkerClient(client))
        val res = repo.verifySample(subId)
        assertTrue(res.isSuccess)
        assertTrue(seenUrl.get().contains("/portal.php"))
        assertTrue(seenCookie.get().contains("phpsess=xyz"))
    }

    @Test
    fun qrPhoneSenderSanitizesZeroWidthCharsBeforePosting() = runBlocking {
        val capturedBody = AtomicReference("")
        val client = fakeClient { req ->
            val buf = Buffer()
            req.body?.writeTo(buf)
            capturedBody.set(buf.readUtf8())
            responseOf(req, 200, """{"ok":true,"message":"ok"}""")
        }
        val sender = QrPhoneSender(client)
        val res = sender.pushToTv(
            transferUrl = "http://192.168.1.5:8765/transfer?token=abc123",
            payload = QrTransferPayload(
                name = "Test",
                type = SubscriptionType.XTREAM,
                serverUrl = "\u200Bhttp://xtream.test\uFEFF ",
                username = "\u200Buser1",
                password = "pass1\u200D",
                macAddress = ""
            )
        )
        assertTrue(res.isSuccess)
        val posted = JSONObject(capturedBody.get())
        assertEquals("http://xtream.test", posted.getString("serverUrl"))
        assertEquals("user1", posted.getString("username"))
        assertEquals("pass1", posted.getString("password"))
    }
}
