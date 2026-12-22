package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.iptv.M3uParser
import com.example.data.iptv.StalkerClient
import com.example.data.iptv.SubscriptionRepository
import com.example.data.iptv.XtreamClient
import com.example.data.local.RokhouDatabase
import com.example.data.local.SubscriptionType
import com.example.data.prefs.UserPreferencesRepository
import com.example.data.services.BackupManager
import com.example.data.services.QrCodeGenerator
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.net.InetSocketAddress
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class FinalMasterUpgradeVerificationTest {

    private lateinit var context: Context
    private lateinit var db: RokhouDatabase
    private lateinit var server: HttpServer
    private lateinit var baseUrl: String

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, RokhouDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.start()
        baseUrl = "http://127.0.0.1:${server.address.port}"
    }

    @After
    fun tearDown() {
        server.stop(0)
        db.close()
    }

    @Test
    fun m3uStreamingHandlesSmallAndLarge5000EntryPlaylists() = runBlocking {
        val parser = M3uParser()
        val m3uBuilder = StringBuilder("#EXTM3U\n")
        for (i in 1..4000) {
            m3uBuilder.append("#EXTINF:-1 group-title=\"News\",Channel $i\n")
            m3uBuilder.append("$baseUrl/live/$i.m3u8\n")
        }
        for (i in 1..600) {
            m3uBuilder.append("#EXTINF:-1 group-title=\"VOD Movies\",Movie $i (2024)\n")
            m3uBuilder.append("$baseUrl/movie/$i.mp4\n")
        }
        for (i in 1..400) {
            val sNum = ((i - 1) / 20) + 1
            val epNum = ((i - 1) % 20) + 1
            val epStr = epNum.toString().padStart(2, '0')
            m3uBuilder.append("#EXTINF:-1 group-title=\"Series\",Show$sNum S01E$epStr\n")
            m3uBuilder.append("$baseUrl/series/$i.mkv\n")
        }
        val payload = m3uBuilder.toString().toByteArray(Charsets.UTF_8)
        server.createContext("/large.m3u") { ex ->
            ex.responseHeaders.add("Content-Type", "audio/x-mpegurl")
            ex.sendResponseHeaders(200, payload.size.toLong())
            ex.responseBody.use { it.write(payload) }
        }

        val batchSizes = mutableListOf<Int>()
        var totalEpisodes = 0
        val counts = parser.parseFromUrlChunked(
            subId = 1L,
            url = "$baseUrl/large.m3u?token=abc123",
            timeoutSec = 15,
            batchSize = 600,
            firstBatchSize = 120,
            cacheDir = context.cacheDir,
            validateHeaderInline = true
        ) { batch ->
            totalEpisodes += batch.episodes.size
            batchSizes.add(batch.channels.size + batch.movies.size + batch.series.size)
        }

        assertEquals(4000, counts.channelsCount)
        assertEquals(600, counts.moviesCount)
        assertEquals(20, counts.seriesCount)
        assertEquals(400, totalEpisodes)
        assertTrue("Expected fast first batch flush", batchSizes.first() <= 120)
        assertTrue("Expected progressive multi-batch streaming", batchSizes.size >= 8)
    }

    @Test
    fun xtreamMoviesAndSeriesEmitFirstBatchQuicklyAndPreserveMetadata() = runBlocking {
        val vodJson = buildString {
            append("[")
            for (i in 1..350) {
                if (i > 1) append(",")
                append(
                    """{"stream_id":$i,"name":"Film $i (2023)","category_id":"10","container_extension":"mp4","rating":"8.1","plot":"Plot $i","year":"2023","stream_icon":"/posters/v$i.jpg"}"""
                )
            }
            append("]")
        }.toByteArray(Charsets.UTF_8)

        val seriesJson = buildString {
            append("[")
            for (i in 1..280) {
                if (i > 1) append(",")
                append(
                    """{"series_id":$i,"name":"Drama $i","category_id":"20","rating":"8.5","plot":"Summary $i","release_date":"2022-05-01","cover":"/posters/s$i.jpg"}"""
                )
            }
            append("]")
        }.toByteArray(Charsets.UTF_8)

        server.createContext("/player_api.php") { ex ->
            val q = ex.requestURI.rawQuery.orEmpty()
            val body = when {
                q.contains("action=get_vod_streams") -> vodJson
                q.contains("action=get_series") -> seriesJson
                else -> """{"user_info":{"auth":1,"status":"Active","exp_date":"0"}}""".toByteArray(Charsets.UTF_8)
            }
            ex.responseHeaders.add("Content-Type", "application/json")
            ex.sendResponseHeaders(200, body.size.toLong())
            ex.responseBody.use { it.write(body) }
        }

        val client = XtreamClient()
        val auth = client.authenticate(baseUrl, "u", "p", timeoutSec = 10)
        assertTrue("Unlimited/0 exp_date must be accepted", auth.ok)

        val vodBatches = mutableListOf<Int>()
        val (vodCount, _) = client.fetchMoviesBatched(
            subId = 1L, baseUrl = baseUrl, user = "u", pass = "p",
            categories = mapOf("10" to "Action"), timeoutSec = 10, batchSize = 600, firstBatchSize = 100
        ) { chunk ->
            if (vodBatches.isEmpty()) {
                assertEquals("2023", chunk.first().year)
                assertEquals("Plot 1", chunk.first().description)
                assertTrue(chunk.first().posterUrl.startsWith(baseUrl))
            }
            vodBatches.add(chunk.size)
        }
        assertEquals(350, vodCount)
        assertEquals("First VOD batch must flush immediately at 100 items", 100, vodBatches.first())
        assertTrue(vodBatches.size >= 2)

        val seriesBatches = mutableListOf<Int>()
        val (seriesCount, _) = client.fetchSeriesBatched(
            subId = 1L, baseUrl = baseUrl, user = "u", pass = "p",
            categories = mapOf("20" to "Drama"), timeoutSec = 10, batchSize = 600, firstBatchSize = 100
        ) { chunk ->
            if (seriesBatches.isEmpty()) {
                assertEquals("2022", chunk.first().year)
                assertTrue(chunk.first().posterUrl.startsWith(baseUrl))
            }
            seriesBatches.add(chunk.size)
        }
        assertEquals(280, seriesCount)
        assertEquals("First Series batch must flush immediately at 100 items", 100, seriesBatches.first())
        assertTrue(seriesBatches.size >= 2)
    }

    @Test
    fun xtreamEpisodesParseObjectOfArraysObjectOfObjectsAndStringifiedJson() = runBlocking {
        val objOfObjects = """
            {
              "info": {"cover": "/img/show.jpg"},
              "episodes": {
                "1": {
                  "a": {"id":"101","episode_num":1,"title":"Ep 1","container_extension":"mp4","info":{"duration_secs":2400,"plot":"Intro"}},
                  "b": {"id":"102","episode_num":2,"title":"Ep 2","container_extension":"mkv","info":{"duration_secs":2700}}
                }
              }
            }
        """.trimIndent()
        val stringified = """
            {
              "episodes": "{\"2\":[{\"id\":\"201\",\"episode_num\":1,\"title\":\"S2E1\",\"container_extension\":\"mp4\"}]}"
            }
        """.trimIndent()

        server.createContext("/player_api.php") { ex ->
            val q = ex.requestURI.rawQuery.orEmpty()
            val body = if (q.contains("series_id=77")) objOfObjects else stringified
            val bytes = body.toByteArray(Charsets.UTF_8)
            ex.responseHeaders.add("Content-Type", "application/json")
            ex.sendResponseHeaders(200, bytes.size.toLong())
            ex.responseBody.use { it.write(bytes) }
        }

        val client = XtreamClient()
        val eps1 = client.fetchSeriesEpisodes(1L, "1_s_77", "77", baseUrl, "u", "p", timeoutSec = 10)
        assertEquals(2, eps1.size)
        assertEquals(40, eps1.first().durationMinutes)
        assertTrue(eps1.first().posterUrl.startsWith(baseUrl))

        val eps2 = client.fetchSeriesEpisodes(1L, "1_s_88", "88", baseUrl, "u", "p", timeoutSec = 10)
        assertEquals(1, eps2.size)
        assertEquals(2, eps2.first().seasonNumber)
        assertEquals("S2E1", eps2.first().title)
    }

    @Test
    fun syncFullSeparatesVodErrorFromLiveTvAndRetryOnlyRefreshesVodSeries() = runBlocking {
        val vodShouldFail = AtomicBoolean(true)
        val liveCallsDuringRetry = AtomicInteger(0)
        val trackingRetryPhase = AtomicBoolean(false)

        server.createContext("/player_api.php") { ex ->
            val q = ex.requestURI.rawQuery.orEmpty()
            if (trackingRetryPhase.get() && q.contains("get_live_streams")) {
                liveCallsDuringRetry.incrementAndGet()
            }
            if (q.contains("action=get_vod_streams") && vodShouldFail.get()) {
                val msg = "Internal Error".toByteArray(Charsets.UTF_8)
                ex.sendResponseHeaders(500, msg.size.toLong())
                ex.responseBody.use { it.write(msg) }
                return@createContext
            }
            val body = when {
                q.contains("action=get_live_categories") -> """[{"category_id":"1","category_name":"News"}]"""
                q.contains("action=get_live_streams") -> """[{"stream_id":11,"name":"Live One","category_id":"1"}]"""
                q.contains("action=get_vod_categories") -> """[{"category_id":"2","category_name":"Movies"}]"""
                q.contains("action=get_vod_streams") -> """[{"stream_id":22,"name":"Movie Recovered (2025)","category_id":"2","container_extension":"mp4"}]"""
                q.contains("action=get_series_categories") -> """[{"category_id":"3","category_name":"Series"}]"""
                q.contains("action=get_series") -> """[{"series_id":33,"name":"Series One","category_id":"3"}]"""
                else -> """{"user_info":{"auth":1,"status":"Active","exp_date":""},"server_info":{"url":"127.0.0.1"}}"""
            }.toByteArray(Charsets.UTF_8)
            ex.responseHeaders.add("Content-Type", "application/json")
            ex.sendResponseHeaders(200, body.size.toLong())
            ex.responseBody.use { it.write(body) }
        }

        val repo = SubscriptionRepository(context, db.dao(), timeoutSecondsProvider = { 10 })
        val subId = repo.saveSubscription(
            name = "Test Xtream",
            type = SubscriptionType.XTREAM,
            serverUrl = baseUrl,
            username = "u",
            password = "p",
            verifyBeforeSave = true
        )
        val firstRes = repo.syncFull(subId)
        assertTrue(firstRes.isSuccess)
        val progressAfterFirst = repo.syncProgress.value
        assertEquals("Live TV must have no error", "", progressAfterFirst.liveError)
        assertTrue("VOD error must be recorded separately", progressAfterFirst.vodError.isNotBlank())
        assertEquals("Series must have no error", "", progressAfterFirst.seriesError)
        assertEquals(1, db.dao().countChannelsForSubscription(subId))
        assertEquals(0, db.dao().countMoviesForSubscription(subId))
        assertEquals(1, db.dao().countSeriesForSubscription(subId))

        // Retry ONLY Movies & Series without touching Live TV
        vodShouldFail.set(false)
        trackingRetryPhase.set(true)
        val retryRes = repo.syncMoviesAndSeriesOnly(subId)
        assertTrue(retryRes.isSuccess)
        assertEquals("Live TV endpoint must NOT be called during VOD/Series-only retry", 0, liveCallsDuringRetry.get())
        assertEquals(1, db.dao().countMoviesForSubscription(subId))
        assertEquals("", repo.syncProgress.value.vodError)
        assertEquals(1, db.dao().countChannelsForSubscription(subId))
    }

    @Test
    fun stalkerMultiPageVodRetriesTransientPage2ResolvesPostersAndReusesCookies() = runBlocking {
        val page2FailedOnce = AtomicBoolean(false)
        val seenEpisodeCookie = AtomicReference("")

        server.createContext("/portal.php") { ex ->
            val q = ex.requestURI.rawQuery.orEmpty()
            val cookieHdr = ex.requestHeaders.getFirst("Cookie").orEmpty()
            if (q.contains("action=get_categories")) {
                val b = """{"js":[{"id":"5","title":"Cinema"}]}""".toByteArray(Charsets.UTF_8)
                ex.sendResponseHeaders(200, b.size.toLong())
                ex.responseBody.use { it.write(b) }
                return@createContext
            }
            if (q.contains("type=vod") && q.contains("action=get_ordered_list")) {
                val page = Regex("""p=(\d+)""").find(q)?.groupValues?.get(1)?.toIntOrNull() ?: 1
                if (page == 2 && !page2FailedOnce.getAndSet(true)) {
                    val err = "Bad Gateway".toByteArray(Charsets.UTF_8)
                    ex.sendResponseHeaders(502, err.size.toLong())
                    ex.responseBody.use { it.write(err) }
                    return@createContext
                }
                val items = when (page) {
                    1 -> (1..3).joinToString(",") {
                        """{"id":"$it","name":"Stalker Movie $it","cmd":"http://cdn/m$it.mp4","category_id":"5","screenshot_uri":"/img/m$it.jpg","year":"2024"}"""
                    }
                    2 -> (4..5).joinToString(",") {
                        """{"id":"$it","name":"Stalker Movie $it","cmd":"http://cdn/m$it.mp4","category_id":"5","screenshot_uri":"/img/m$it.jpg","year":"2025"}"""
                    }
                    else -> (4..5).joinToString(",") { // duplicate fingerprint -> must stop cleanly!
                        """{"id":"$it","name":"Stalker Movie $it","cmd":"http://cdn/m$it.mp4","category_id":"5","screenshot_uri":"/img/m$it.jpg","year":"2025"}"""
                    }
                }
                val body = """{"js":{"total_items":"5","data":[$items]}}""".toByteArray(Charsets.UTF_8)
                ex.sendResponseHeaders(200, body.size.toLong())
                ex.responseBody.use { it.write(body) }
                return@createContext
            }
            if (q.contains("type=series") && q.contains("movie_id=99")) {
                seenEpisodeCookie.set(cookieHdr)
                val body = """{"js":{"total_items":1,"data":[{"id":"501","name":"Ep 1","cmd":"http://cdn/ep1.mp4","season_number":1,"series_number":1,"screenshot_uri":"/img/ep1.jpg"}]}}"""
                    .toByteArray(Charsets.UTF_8)
                ex.sendResponseHeaders(200, body.size.toLong())
                ex.responseBody.use { it.write(body) }
                return@createContext
            }
            val empty = """{"js":{"token":"tok123","data":[]}}""".toByteArray(Charsets.UTF_8)
            ex.sendResponseHeaders(200, empty.size.toLong())
            ex.responseBody.use { it.write(empty) }
        }

        val client = StalkerClient()
        val collected = mutableListOf<String>()
        val count = client.fetchVodBatched(
            subId = 2L,
            portalUrl = "$baseUrl/portal.php",
            mac = "00:1A:79:11:22:33",
            token = "tok123",
            timeoutSec = 10,
            initialCookies = mapOf("PHPSESSID" to "sess999")
        ) { batch ->
            batch.forEach {
                assertTrue("Relative Stalker poster must resolve to full URL", it.posterUrl.startsWith("$baseUrl/img/"))
                collected.add(it.streamId)
            }
        }
        assertEquals(5, count)
        assertTrue("Page 2 must have retried once after 502", page2FailedOnce.get())
        assertEquals(listOf("1", "2", "3", "4", "5"), collected)

        val eps = client.fetchSeriesEpisodes(
            subId = 2L,
            seriesDbId = "2_series_99",
            seriesId = "99",
            portalUrl = "$baseUrl/portal.php",
            mac = "00:1A:79:11:22:33",
            token = "tok123",
            timeoutSec = 10,
            initialCookies = mapOf("PHPSESSID" to "sess999")
        )
        assertEquals(1, eps.size)
        assertTrue("Session cookie must be forwarded on series episodes fetch", seenEpisodeCookie.get().contains("PHPSESSID=sess999"))
        assertTrue("Episode relative poster must resolve", eps.first().posterUrl.startsWith("$baseUrl/img/"))
    }

    @Test
    fun subscriptionSwitchingPreservesPreviousAndWatchLaterBackupExcludesSecrets() = runBlocking {
        val repo = SubscriptionRepository(context, db.dao())
        val firstId = repo.saveSubscription(
            name = "Sub A", type = SubscriptionType.M3U, serverUrl = "http://example.com/a.m3u", verifyBeforeSave = false
        )
        val secondId = repo.saveSubscription(
            name = "Sub B", type = SubscriptionType.M3U8, serverUrl = "http://example.com/b.m3u8", verifyBeforeSave = false
        )
        val all = db.dao().getAllSubscriptionsOnce()
        assertEquals(2, all.size)
        assertTrue(all.first { it.id == secondId }.isDefault)
        assertFalse(all.first { it.id == firstId }.isDefault)
        assertTrue("Previous subscription must remain preserved", all.any { it.id == firstId })

        val qrBitmap = QrCodeGenerator.generate("http://192.168.1.10:8080/send?token=test123", sizePx = 128)
        assertNotNull(qrBitmap)

        val prefs = UserPreferencesRepository(context)
        prefs.toggleWatchLater("VOD", "1_vod_42")
        prefs.updateSmartSuggestionsEnabled(false)
        val prevCount1 = prefs.recordSeriesEpisodeCount("1_series_7", 10)
        val prevCount2 = prefs.recordSeriesEpisodeCount("1_series_7", 12)
        assertEquals(-1, prevCount1)
        assertEquals(10, prevCount2)

        val backupManager = BackupManager(context, db.dao(), prefs)
        val json = backupManager.exportLauncherConfigJson()
        assertFalse("Secret-free backup must never include password", json.contains("password", ignoreCase = true))
        assertFalse("Secret-free backup must never include pin hash", json.contains("pinHash", ignoreCase = true))
        assertTrue(json.contains("VOD:1_vod_42"))
        assertTrue(json.contains("\"smartSuggestionsEnabled\": false"))

        // Mutate then restore from backup JSON
        prefs.updateSmartSuggestionsEnabled(true)
        val imported = backupManager.importLauncherConfigJson(json)
        assertTrue(imported.isSuccess)
        val restored = prefs.settingsFlow.first()
        assertFalse(restored.smartSuggestionsEnabled)
        assertTrue(restored.watchLaterKeys.contains("VOD:1_vod_42"))
    }
}
