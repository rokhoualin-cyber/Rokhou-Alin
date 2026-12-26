package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.iptv.IptvNetworkPool
import com.example.data.iptv.M3uParser
import com.example.data.iptv.StalkerClient
import com.example.data.iptv.StreamProbeError
import com.example.data.iptv.SubscriptionRepository
import com.example.data.iptv.XtreamClient
import com.example.data.iptv.classifyIptvNetworkError
import com.example.data.iptv.formatHttpErrorDiagnostic
import com.example.data.local.ExpiryStatus
import com.example.data.local.RokhouDatabase
import com.example.data.local.SubscriptionEntity
import com.example.data.local.SubscriptionStatus
import com.example.data.local.SubscriptionType
import com.example.security.CredentialVault
import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicBoolean

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SmartFastValidationTest {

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
        body: String = "",
        contentType: String = "application/json; charset=utf-8",
        headers: List<Pair<String, String>> = emptyList()
    ): Response {
        val builder = Response.Builder()
            .request(req)
            .protocol(Protocol.HTTP_1_1)
            .code(code)
            .message(if (code in 200..299) "OK" else "ERR")
            .header("Content-Type", contentType)
            .body(body.toResponseBody(contentType.toMediaType()))
        headers.forEach { (k, v) -> builder.addHeader(k, v) }
        return builder.build()
    }

    @Test
    fun smartValidationStopsImmediatelyWhenFirstChannelSucceeds() = runBlocking {
        val probedUrls = CopyOnWriteArrayList<String>()
        val sawCategoriesFetch = AtomicBoolean(false)
        val client = fakeClient { req ->
            val u = req.url.toString()
            when {
                u.contains("action=get_live_categories") -> {
                    sawCategoriesFetch.set(true)
                    responseOf(req, 200, "[]")
                }
                u.contains("action=get_live_streams") -> responseOf(
                    req,
                    200,
                    """[
                        {"stream_id":1,"name":"Ch 1","category_id":"1"},
                        {"stream_id":2,"name":"Ch 2","category_id":"1"},
                        {"stream_id":3,"name":"Ch 3","category_id":"1"},
                        {"stream_id":4,"name":"Ch 4","category_id":"1"}
                    ]"""
                )
                u.contains("/live/") -> {
                    probedUrls.add(u)
                    responseOf(req, 200, "", "video/mp2t")
                }
                else -> responseOf(
                    req,
                    200,
                    """{"user_info":{"auth":1,"status":"Active","exp_date":"0"},"server_info":{"allowed_output_formats":["m3u8"]}}"""
                )
            }
        }
        val subId = db.dao().insertSubscription(
            SubscriptionEntity(
                name = "Fast Xtream",
                type = SubscriptionType.XTREAM.name,
                serverUrl = "http://fast.test",
                username = "u",
                encryptedPassword = CredentialVault.encrypt("p"),
                isActive = true,
                isDefault = true
            )
        )
        val repo = SubscriptionRepository(context, db.dao(), XtreamClient(client), M3uParser(client), StalkerClient(client))
        val report = repo.validateSubscriptionSmart(subId)
        assertTrue(report.serverConnected)
        assertTrue(report.streamValidated)
        assertEquals(1, report.channelsTested)
        assertEquals("Ch 1", report.winningChannelName)
        assertEquals(1, probedUrls.size)
        assertFalse(sawCategoriesFetch.get())
        // exp_date="0" must NEVER mark as EXPIRED
        assertEquals(SubscriptionStatus.UNKNOWN_EXPIRY, report.status)
        assertEquals(ExpiryStatus.UNKNOWN, report.expiryStatus)
    }

    @Test
    fun smartValidationFallsBackToSecondChannelOnlyWhenFirstFails() = runBlocking {
        val probedUrls = CopyOnWriteArrayList<String>()
        val m3u = """
            #EXTM3U
            #EXTINF:-1,First Broken
            http://stream.test/ch1.m3u8
            #EXTINF:-1,Second Working
            http://stream.test/ch2.m3u8
            #EXTINF:-1,Third Never Touched
            http://stream.test/ch3.m3u8
        """.trimIndent()
        val client = fakeClient { req ->
            val u = req.url.toString()
            when {
                u.endsWith("/list.m3u8") -> responseOf(req, 200, m3u, "application/x-mpegurl")
                u.endsWith("/ch1.m3u8") -> {
                    probedUrls.add(u)
                    responseOf(req, 404, "not found", "text/plain")
                }
                u.endsWith("/ch2.m3u8") -> {
                    probedUrls.add(u)
                    responseOf(req, 200, "", "application/vnd.apple.mpegurl")
                }
                u.endsWith("/ch3.m3u8") -> {
                    probedUrls.add(u)
                    responseOf(req, 200, "", "application/vnd.apple.mpegurl")
                }
                else -> responseOf(req, 404)
            }
        }
        val subId = db.dao().insertSubscription(
            SubscriptionEntity(
                name = "Fast M3U8",
                type = SubscriptionType.M3U8.name,
                serverUrl = "http://playlist.test/list.m3u8",
                username = "",
                encryptedPassword = "",
                isActive = true,
                isDefault = true
            )
        )
        val repo = SubscriptionRepository(context, db.dao(), XtreamClient(client), M3uParser(client), StalkerClient(client))
        val report = repo.validateSubscriptionSmart(subId)
        assertTrue(report.serverConnected)
        assertTrue(report.streamValidated)
        assertEquals(2, report.channelsTested)
        assertEquals("Second Working", report.winningChannelName)
        assertTrue(probedUrls.none { it.contains("ch3.m3u8") })
    }

    @Test
    fun smartValidationSeparatesServerValidityFromDeadSampleStreamsAndCapsAtTwo() = runBlocking {
        val probedChannels = mutableSetOf<String>()
        val client = fakeClient { req ->
            val u = req.url.toString()
            when {
                u.contains("action=get_live_streams") -> responseOf(
                    req,
                    200,
                    """[
                        {"stream_id":10,"name":"Dead 1"},
                        {"stream_id":20,"name":"Dead 2"},
                        {"stream_id":30,"name":"Never 3"}
                    ]"""
                )
                u.contains("/live/") -> {
                    probedChannels.add(u.substringBefore('?'))
                    responseOf(req, 404, "missing", "text/plain")
                }
                else -> responseOf(req, 200, """{"user_info":{"auth":1,"status":"Active","exp_date":"-1"}}""")
            }
        }
        val subId = db.dao().insertSubscription(
            SubscriptionEntity(
                name = "Dead Samples",
                type = SubscriptionType.XTREAM.name,
                serverUrl = "http://live.test",
                username = "u",
                encryptedPassword = CredentialVault.encrypt("p"),
                isActive = true,
                isDefault = true
            )
        )
        val repo = SubscriptionRepository(context, db.dao(), XtreamClient(client), M3uParser(client), StalkerClient(client))
        val report = repo.validateSubscriptionSmart(subId)
        assertTrue(report.serverConnected)
        assertFalse(report.streamValidated)
        assertEquals(2, report.channelsTested)
        assertEquals(StreamProbeError.INVALID_STREAM, report.probeError)
        assertEquals(2, probedChannels.size)
        assertFalse(report.message.contains("trop lent", ignoreCase = true))
        assertFalse(report.message.contains("injouable", ignoreCase = true))
        assertTrue(db.dao().getSubscriptionById(subId)!!.lastConnectedAt > 0L)
    }

    @Test
    fun smartValidationResolvesStalkerCommandAndSendsAuthHeaders() = runBlocking {
        val seenAuth = mutableListOf<String>()
        val client = fakeClient { req ->
            val u = req.url.toString()
            when {
                u.contains("action=handshake") -> responseOf(
                    req,
                    200,
                    """{"js":{"token":"stk_tok"}}""",
                    headers = listOf("Set-Cookie" to "phpsess=s1; Path=/")
                )
                u.contains("action=get_profile") -> responseOf(req, 200, """{"js":{"status":1,"expire_billing_date":"null"}}""")
                u.contains("action=get_all_channels") -> responseOf(
                    req,
                    200,
                    """{"js":{"data":[
                        {"id":"1","name":"Stalker 1","cmd":"ffrt http://localhost/ch/1"},
                        {"id":"2","name":"Stalker 2","cmd":"ffrt http://localhost/ch/2"}
                    ]}}"""
                )
                u.contains("action=create_link") -> responseOf(req, 200, """{"js":{"cmd":"ffmpeg http://cdn.stalker.test/ok1.m3u8"}}""")
                u.contains("ok1.m3u8") -> {
                    seenAuth.add(req.header("Authorization").orEmpty())
                    responseOf(req, 200, "", "application/vnd.apple.mpegurl")
                }
                else -> responseOf(req, 200, """{"js":[]}""")
            }
        }
        val subId = db.dao().insertSubscription(
            SubscriptionEntity(
                name = "Stalker Fast",
                type = SubscriptionType.STALKER.name,
                serverUrl = "http://stalker.test/portal.php",
                username = "",
                encryptedPassword = "",
                macAddress = "00:1A:79:AA:BB:CC",
                isActive = true,
                isDefault = true
            )
        )
        val repo = SubscriptionRepository(context, db.dao(), XtreamClient(client), M3uParser(client), StalkerClient(client))
        val report = repo.validateSubscriptionSmart(subId)
        assertTrue(report.serverConnected)
        assertTrue(report.streamValidated)
        assertEquals(1, report.channelsTested)
        assertEquals("Stalker 1", report.winningChannelName)
        assertTrue(seenAuth.any { it == "Bearer stk_tok" })
        assertEquals(ExpiryStatus.UNKNOWN, report.expiryStatus)
    }

    @Test
    fun streamProbeDistinguishesWafHtml403401404503TimeoutAndOffline() = runBlocking {
        suspend fun probeWith(handler: (Request) -> Response): StreamProbeError {
            val parser = M3uParser(fakeClient(handler))
            return parser.verifyStreamReachabilityDetailed("http://probe.test/live.ts").error
        }
        assertEquals(StreamProbeError.WAF_BLOCKED, probeWith { responseOf(it, 200, "<html>Login</html>", "text/html") })
        assertEquals(StreamProbeError.WAF_BLOCKED, probeWith { responseOf(it, 403, "<html>Cloudflare</html>", "text/html") })
        assertEquals(StreamProbeError.HTTP_403, probeWith { responseOf(it, 403, """{"error":"geo"}""", "application/json") })
        assertEquals(StreamProbeError.AUTH_FAILED, probeWith { responseOf(it, 401, "unauth", "text/plain") })
        assertEquals(StreamProbeError.INVALID_STREAM, probeWith { responseOf(it, 404, "missing", "text/plain") })
        assertEquals(StreamProbeError.SLOW_SERVER, probeWith { responseOf(it, 503, "busy", "text/plain") })
        assertEquals(StreamProbeError.TIMEOUT, probeWith { throw SocketTimeoutException("timed out") })
        assertEquals(StreamProbeError.SERVER_OFFLINE, probeWith { throw UnknownHostException("offline.test") })
        assertEquals(StreamProbeError.SERVER_OFFLINE, probeWith { throw ConnectException("refused") })
    }

    @Test
    fun networkErrorDiagnosticsClearlySeparateOfflineTimeout401And403() {
        val (_, dnsMsg) = classifyIptvNetworkError(UnknownHostException("bad.host"))
        val (_, connMsg) = classifyIptvNetworkError(ConnectException("refused"))
        val (_, timeoutMsg) = classifyIptvNetworkError(SocketTimeoutException("read timed out"))
        val (_, msg401) = formatHttpErrorDiagnostic("Xtream", 401, "Unauthorized")
        val (_, msg403) = formatHttpErrorDiagnostic("Xtream", 403, "Forbidden", "application/json", "{}")
        val (_, msgWaf) = formatHttpErrorDiagnostic("Xtream", 403, "Forbidden", "text/html", "<html>Cloudflare</html>")

        assertTrue(dnsMsg.contains("hors ligne", ignoreCase = true))
        assertTrue(connMsg.contains("hors ligne", ignoreCase = true))
        assertTrue(timeoutMsg.contains("Timeout", ignoreCase = true))
        assertFalse(timeoutMsg.contains("trop lent", ignoreCase = true))
        assertTrue(msg401.contains("401"))
        assertTrue(msg403.contains("403"))
        assertTrue(msgWaf.contains("WAF", ignoreCase = true))

        IptvNetworkPool.configureForLowRam(true)
        assertTrue(IptvNetworkPool.isLowRamMode())
        IptvNetworkPool.configureForLowRam(false)
        assertFalse(IptvNetworkPool.isLowRamMode())
    }

    @Test
    fun emptyCategoriesReturnsServerConnectedWithoutFalseError() = runBlocking {
        val client = fakeClient { req ->
            val u = req.url.toString()
            when {
                u.contains("action=get_live_streams") -> responseOf(req, 200, "[]")
                else -> responseOf(req, 200, """{"user_info":{"auth":1,"status":"Active","exp_date":null}}""")
            }
        }
        val subId = db.dao().insertSubscription(
            SubscriptionEntity(
                name = "Empty Xtream",
                type = SubscriptionType.XTREAM.name,
                serverUrl = "http://empty.test",
                username = "u",
                encryptedPassword = CredentialVault.encrypt("p"),
                isActive = true,
                isDefault = true
            )
        )
        val repo = SubscriptionRepository(context, db.dao(), XtreamClient(client), M3uParser(client), StalkerClient(client))
        val report = repo.validateSubscriptionSmart(subId)
        assertTrue(report.serverConnected)
        assertFalse(report.streamValidated)
        assertEquals(0, report.channelsTested)
        assertEquals(SubscriptionStatus.UNKNOWN_EXPIRY, report.status)
    }
}
