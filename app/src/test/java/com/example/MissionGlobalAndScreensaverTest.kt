package com.example

import android.content.Context
import androidx.compose.ui.graphics.ImageBitmapConfig
import androidx.test.core.app.ApplicationProvider
import com.example.data.iptv.IptvNetworkPool
import com.example.data.iptv.M3uParser
import com.example.data.iptv.StalkerClient
import com.example.data.iptv.XtreamClient
import com.example.data.launcher.InstalledAppsRepository
import com.example.data.local.SubscriptionStatus
import com.example.data.local.SubscriptionType
import com.example.data.services.CreatedRelaySession
import com.example.data.services.InternetQrRelayClient
import com.example.data.services.QrPhoneSender
import com.example.data.services.QrTransferPayload
import com.example.data.services.QrTransferServer
import com.example.data.services.RelayPollOutcome
import com.example.ui.components.SampledBackdropCache
import com.example.ui.components.ScreensaverCatalog
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.net.InetSocketAddress
import java.util.concurrent.atomic.AtomicInteger

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MissionGlobalAndScreensaverTest {

    private lateinit var context: Context
    private lateinit var server: HttpServer
    private lateinit var baseUrl: String

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences(ScreensaverCatalog.PREFS_NAME, Context.MODE_PRIVATE)
            .edit().clear().commit()
        server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.start()
        baseUrl = "http://127.0.0.1:${server.address.port}"
    }

    @After
    fun tearDown() {
        IptvNetworkPool.configureForLowRam(false)
        SampledBackdropCache.configureForLowRam(false)
        InstalledAppsRepository.configureForLowRam(false)
        server.stop(0)
    }

    // -------------------------------------------------------------------------
    // PARTIE 1 — Low-RAM & Cache Pool Optimization
    // -------------------------------------------------------------------------

    @Test
    fun lowRamConfigurationScalesCachesAndSharesDispatcher() {
        IptvNetworkPool.configureForLowRam(true)
        SampledBackdropCache.configureForLowRam(true)
        InstalledAppsRepository.configureForLowRam(true)

        assertTrue(IptvNetworkPool.isLowRamMode())
        assertEquals(8, IptvNetworkPool.sharedClient.dispatcher.maxRequests)
        assertEquals(3, IptvNetworkPool.sharedClient.dispatcher.maxRequestsPerHost)
        assertEquals(3 * 1024, SampledBackdropCache.maxSizeKb())
        assertEquals(2 * 1024, InstalledAppsRepository.maxIconCacheKb())

        val derived = IptvNetworkPool.deriveClient(5, 8, 5, 10)
        assertSame(IptvNetworkPool.sharedClient.dispatcher, derived.dispatcher)
        assertSame(IptvNetworkPool.sharedClient.connectionPool, derived.connectionPool)

        val imageClient = IptvNetworkPool.createSharedImageClient()
        assertSame(IptvNetworkPool.sharedClient.dispatcher, imageClient.dispatcher)
        assertSame(IptvNetworkPool.sharedClient.connectionPool, imageClient.connectionPool)

        IptvNetworkPool.configureForLowRam(false)
        SampledBackdropCache.configureForLowRam(false)
        InstalledAppsRepository.configureForLowRam(false)

        assertFalse(IptvNetworkPool.isLowRamMode())
        assertEquals(12, IptvNetworkPool.sharedClient.dispatcher.maxRequests)
        assertEquals(4, IptvNetworkPool.sharedClient.dispatcher.maxRequestsPerHost)
        assertEquals(6 * 1024, SampledBackdropCache.maxSizeKb())
        assertEquals(4 * 1024, InstalledAppsRepository.maxIconCacheKb())
    }

    // -------------------------------------------------------------------------
    // PARTIE 19 — Cinematic Screen Saver
    // -------------------------------------------------------------------------

    @Test
    fun screensaverCatalogHasEightUniqueValidOfflineScenesAndPersistsRotation() {
        val scenes = ScreensaverCatalog.scenes
        assertEquals(8, scenes.size)
        assertEquals(60_000L, ScreensaverCatalog.ROTATION_INTERVAL_MS)
        assertEquals(scenes.size, scenes.map { it.id }.toSet().size)
        assertEquals(scenes.size, scenes.map { it.drawableRes }.toSet().size)

        // All 8 bundled drawables must exist and decode safely
        scenes.forEach { scene ->
            val bitmap = ScreensaverCatalog.decodeSceneBitmap(
                context = context,
                resId = scene.drawableRes,
                targetWidthPx = 960,
                targetHeightPx = 540,
                isLowRam = true
            )
            assertNotNull("Expected drawable to decode for scene ${scene.id}", bitmap)
            assertEquals(ImageBitmapConfig.Rgb565, bitmap!!.config)
            assertTrue("Width must be positive for ${scene.id}", bitmap.width > 0)
            assertTrue("Height must be positive for ${scene.id}", bitmap.height > 0)
        }

        // Persistence & non-repeating start index
        assertEquals(0, ScreensaverCatalog.nextStartIndex(null))
        ScreensaverCatalog.saveLastSceneId(context, scenes[0].id)
        val saved = ScreensaverCatalog.readLastSceneId(context)
        assertEquals(scenes[0].id, saved)
        assertEquals(1, ScreensaverCatalog.nextStartIndex(saved))

        // Wrap-around on last scene
        assertEquals(0, ScreensaverCatalog.nextStartIndex(scenes.last().id))

        // Advance circularly without repeating
        for (i in scenes.indices) {
            val next = ScreensaverCatalog.advanceIndex(i)
            assertTrue("advanceIndex($i) should differ from $i", next != i)
            assertEquals((i + 1) % scenes.size, next)
        }
    }

    // -------------------------------------------------------------------------
    // PARTIE 2 — Xtream Codes Diagnostics & Bounded 518 Retry
    // -------------------------------------------------------------------------

    @Test
    fun xtreamThrowsClearErrorOnHttp200HtmlAndAuthZeroAndJsonError() = runBlocking {
        val client = XtreamClient()
        val htmlBody = "<html><title>Just a moment...</title><body>Cloudflare WAF</body></html>".toByteArray()
        val authZeroBody = """{"user_info":{"auth":0,"message":"Invalid credentials"}}""".toByteArray()
        val errorObjBody = """{"error":"Account limit reached"}""".toByteArray()

        server.createContext("/html/player_api.php") { ex ->
            ex.responseHeaders.add("Content-Type", "text/html; charset=utf-8")
            ex.sendResponseHeaders(200, htmlBody.size.toLong())
            ex.responseBody.use { it.write(htmlBody) }
        }
        server.createContext("/auth0/player_api.php") { ex ->
            ex.responseHeaders.add("Content-Type", "application/json")
            ex.sendResponseHeaders(200, authZeroBody.size.toLong())
            ex.responseBody.use { it.write(authZeroBody) }
        }
        server.createContext("/errobj/player_api.php") { ex ->
            ex.responseHeaders.add("Content-Type", "application/json")
            ex.sendResponseHeaders(200, errorObjBody.size.toLong())
            ex.responseBody.use { it.write(errorObjBody) }
        }

        // Live channels: HTTP 200 HTML must throw (never silent empty list)
        try {
            client.fetchLiveChannelsSmartBatched(
                subId = 1L,
                baseUrl = "$baseUrl/html",
                user = "u",
                pass = "p",
                categories = emptyMap()
            ) {}
            fail("Expected exception on HTTP 200 HTML for Xtream live channels")
        } catch (e: Exception) {
            assertTrue("Unexpected error message: ${e.message}", e.message.orEmpty().isNotBlank())
        }

        // Movies: HTTP 200 auth=0 must throw
        try {
            client.fetchMoviesBatched(
                subId = 1L,
                baseUrl = "$baseUrl/auth0",
                user = "u",
                pass = "p",
                categories = emptyMap()
            ) {}
            fail("Expected exception on HTTP 200 auth=0 for Xtream movies")
        } catch (e: Exception) {
            assertTrue("Unexpected error message: ${e.message}", e.message.orEmpty().isNotBlank())
        }

        // Series: HTTP 200 {"error":...} must throw
        try {
            client.fetchSeriesBatched(
                subId = 1L,
                baseUrl = "$baseUrl/errobj",
                user = "u",
                pass = "p",
                categories = emptyMap()
            ) {}
            fail("Expected exception on HTTP 200 JSON error for Xtream series")
        } catch (e: Exception) {
            assertTrue("Unexpected error message: ${e.message}", e.message.orEmpty().isNotBlank())
        }
    }

    @Test
    fun xtreamHttp518RotatesUserAgentsWithoutDoublingRequests() = runBlocking {
        val hitCount = AtomicInteger(0)
        val body = "Blocked".toByteArray()
        server.createContext("/waf518/player_api.php") { ex ->
            hitCount.incrementAndGet()
            ex.responseHeaders.add("Content-Type", "text/plain")
            ex.sendResponseHeaders(518, body.size.toLong())
            ex.responseBody.use { it.write(body) }
        }

        val client = XtreamClient()
        try {
            client.fetchLiveChannelsSmartBatched(
                subId = 2L,
                baseUrl = "$baseUrl/waf518",
                user = "u",
                pass = "p",
                categories = emptyMap()
            ) {}
            fail("Expected failure on HTTP 518")
        } catch (e: Exception) {
            assertTrue("Message should mention 518: ${e.message}", e.message.orEmpty().contains("518"))
        }

        // Should try at most 4 UAs (1 request per UA, no 2x retry multiplication on 518)
        assertTrue(
            "Expected bounded UA rotation (<=4 calls) on HTTP 518, got ${hitCount.get()}",
            hitCount.get() in 1..4
        )
    }

    // -------------------------------------------------------------------------
    // PARTIE 2 — Stalker Portal WAF & HTTP 200 HTML Diagnostics
    // -------------------------------------------------------------------------

    @Test
    fun stalkerDetectsWafHtmlOn403AndThrowsOnHttp200HtmlCatalog() = runBlocking {
        val wafHtml = "<html><title>Attention Required! | Cloudflare</title><body>Access denied</body></html>".toByteArray()
        server.createContext("/waf403/portal.php") { ex ->
            ex.responseHeaders.add("Content-Type", "text/html")
            ex.sendResponseHeaders(403, wafHtml.size.toLong())
            ex.responseBody.use { it.write(wafHtml) }
        }
        server.createContext("/html200/portal.php") { ex ->
            ex.responseHeaders.add("Content-Type", "text/html; charset=utf-8")
            ex.sendResponseHeaders(200, wafHtml.size.toLong())
            ex.responseBody.use { it.write(wafHtml) }
        }

        val stalker = StalkerClient()
        val res403 = stalker.handshakeAndProfile("$baseUrl/waf403", "00:1A:79:11:22:33", timeoutSec = 10)
        assertFalse(res403.ok)
        assertEquals(
            "Cloudflare WAF HTML on 403 must be NETWORK_ERROR, not AUTH_FAILED",
            SubscriptionStatus.NETWORK_ERROR,
            res403.status
        )

        val res200Html = stalker.handshakeAndProfile("$baseUrl/html200", "00:1A:79:11:22:33", timeoutSec = 10)
        assertFalse(res200Html.ok)
        assertTrue("Expected clear HTML/WAF diagnostic: ${res200Html.message}", res200Html.message.isNotBlank())

        try {
            stalker.fetchVodBatched(
                subId = 3L,
                portalUrl = "$baseUrl/html200",
                mac = "00:1A:79:11:22:33",
                token = "TOK123",
                timeoutSec = 10,
                preloadedCategories = emptyMap()
            ) {}
            fail("Expected exception on HTTP 200 HTML for Stalker VOD")
        } catch (e: Exception) {
            assertTrue("Unexpected Stalker VOD error: ${e.message}", e.message.orEmpty().isNotBlank())
        }

        try {
            stalker.fetchSeriesBatched(
                subId = 3L,
                portalUrl = "$baseUrl/html200",
                mac = "00:1A:79:11:22:33",
                token = "TOK123",
                timeoutSec = 10,
                preloadedCategories = emptyMap()
            ) {}
            fail("Expected exception on HTTP 200 HTML for Stalker Series")
        } catch (e: Exception) {
            assertTrue("Unexpected Stalker Series error: ${e.message}", e.message.orEmpty().isNotBlank())
        }
    }

    // -------------------------------------------------------------------------
    // PARTIE 2 — M3U Content-Type HTML & 503/403 Diagnostics
    // -------------------------------------------------------------------------

    @Test
    fun m3uChunkedRejectsHtmlContentTypeAndWaf503() = runBlocking {
        val html = "<html><body>Cloudflare Challenge</body></html>".toByteArray()
        server.createContext("/fake.m3u") { ex ->
            ex.responseHeaders.add("Content-Type", "text/html; charset=utf-8")
            ex.sendResponseHeaders(200, html.size.toLong())
            ex.responseBody.use { it.write(html) }
        }
        server.createContext("/err503.m3u") { ex ->
            ex.responseHeaders.add("Content-Type", "text/html")
            ex.sendResponseHeaders(503, html.size.toLong())
            ex.responseBody.use { it.write(html) }
        }

        val parser = M3uParser()
        try {
            parser.parseFromUrlChunked(
                subId = 4L,
                url = "$baseUrl/fake.m3u",
                timeoutSec = 10,
                cacheDir = context.cacheDir,
                validateHeaderInline = true
            ) {}
            fail("Expected exception on text/html response for M3U")
        } catch (e: Exception) {
            assertTrue("Expected HTML diagnostic: ${e.message}", e.message.orEmpty().isNotBlank())
        }

        try {
            parser.parseFromUrlChunked(
                subId = 4L,
                url = "$baseUrl/err503.m3u",
                timeoutSec = 10,
                cacheDir = context.cacheDir,
                validateHeaderInline = true
            ) {}
            fail("Expected exception on HTTP 503 response for M3U")
        } catch (e: Exception) {
            assertTrue("Expected 503 diagnostic: ${e.message}", e.message.orEmpty().contains("503"))
        }
    }

    // -------------------------------------------------------------------------
    // PARTIE 2 — QR Transfer 413 Oversized Payload & Relay 429/503 Messages
    // -------------------------------------------------------------------------

    @Test
    fun qrTransferServerRejectsOversizedPayloadWith413AndRedactsErrorCredentials() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val qrServer = QrTransferServer(scope) {}
        try {
            qrServer.startSession()
            var url = ""
            repeat(20) {
                url = qrServer.state.value.transferUrl
                if (url.isNotBlank()) return@repeat
                delay(50)
            }
            assertTrue("QR server failed to start", url.isNotBlank())
            val loopbackUrl = url.replace(Regex("^http://[^:/]+"), "http://127.0.0.1")

            val sender = QrPhoneSender()
            val oversizedName = "A".repeat(18_000)
            val result = sender.pushToTv(
                transferUrl = loopbackUrl,
                payload = QrTransferPayload(
                    name = oversizedName,
                    type = SubscriptionType.M3U,
                    serverUrl = "http://example.com/list.m3u?password=SECRET_PASSWORD_99"
                )
            )
            assertTrue("Expected failure on oversized QR payload", result.isFailure)
            val msg = result.exceptionOrNull()?.message.orEmpty()
            assertTrue("Expected oversized message, got: $msg", msg.contains("volumineux", ignoreCase = true) || msg.contains("413"))
            assertFalse("Password must never leak in error", msg.contains("SECRET_PASSWORD_99"))
        } finally {
            qrServer.stopSession()
            scope.cancel()
        }
    }

    @Test
    fun internetQrRelayReturnsExplicitFrenchMessagesFor429And503() = runBlocking {
        val statusCode = AtomicInteger(429)
        val mockHttp = OkHttpClient.Builder()
            .addInterceptor { chain ->
                val code = statusCode.get()
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(code)
                    .message("Error $code")
                    .body("".toResponseBody("application/json".toMediaType()))
                    .build()
            }
            .build()

        val relayClient = InternetQrRelayClient(http = mockHttp)
        val session = CreatedRelaySession(
            relayBaseUrl = "https://relay.example.com",
            sessionId = "sess-1",
            singleUseToken = "tok-1",
            expiresAtMs = System.currentTimeMillis() + 60_000L,
            pairingUrl = "https://relay.example.com/pair",
            ephemeralKeyBase64Url = relayClient.generateEphemeralKeyBase64Url()
        )

        statusCode.set(429)
        val out429 = relayClient.pollSession(session)
        assertTrue(out429 is RelayPollOutcome.Error)
        assertTrue((out429 as RelayPollOutcome.Error).message.contains("429"))

        statusCode.set(503)
        val out503 = relayClient.pollSession(session)
        assertTrue(out503 is RelayPollOutcome.Error)
        assertTrue((out503 as RelayPollOutcome.Error).message.contains("503"))
    }
}
