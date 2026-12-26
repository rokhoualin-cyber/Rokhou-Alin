package com.example

import androidx.compose.ui.graphics.Color
import com.example.data.iptv.XtreamClient
import com.example.data.iptv.executeWithTransientRetry
import com.example.data.iptv.isGenuineJsonAuthRejection
import com.example.ui.components.RokhouIconColors
import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.concurrent.atomic.AtomicInteger

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CompleteCorrectionVerificationTest {

    @Test
    fun allTwentyEightDepartmentsIncludingStoreArePresent() {
        val all = AppDestination.entries.toSet()
        assertEquals(28, all.size)
        assertTrue(all.contains(AppDestination.STORE))
        assertTrue(all.contains(AppDestination.HOME))
        assertTrue(all.contains(AppDestination.LIVE_TV))
        assertTrue(all.contains(AppDestination.MOVIES))
        assertTrue(all.contains(AppDestination.SERIES))
        assertTrue(all.contains(AppDestination.KIDS))
        assertTrue(all.contains(AppDestination.SPORT))
        assertTrue(all.contains(AppDestination.DOCUMENTARY))
        assertTrue(all.contains(AppDestination.FREE_CHANNELS))
        assertTrue(all.contains(AppDestination.SETTINGS))
        assertTrue(all.contains(AppDestination.SUBSCRIPTIONS))
        assertTrue(all.contains(AppDestination.DIAGNOSTICS))
        assertTrue(all.contains(AppDestination.QR_TRANSFER))
        assertTrue(all.contains(AppDestination.ADMIN))

        val reachable = (AppDestination.mainMenuRubrics + listOf(
            AppDestination.QR_TRANSFER,
            AppDestination.ADMIN
        )).toSet()
        assertEquals("Every department must remain reachable from navigation", all, reachable)
    }

    @Test
    fun globalIconColorSystemMatchesBlueNormalRedFocusedYellowGoldSelected() {
        val normal = RokhouIconColors.tint(focused = false, selected = false)
        val focused = RokhouIconColors.tint(focused = true, selected = false)
        val focusedSelected = RokhouIconColors.tint(focused = true, selected = true)
        val selected = RokhouIconColors.tint(focused = false, selected = true)

        assertEquals(RokhouIconColors.Normal, normal)
        assertEquals(RokhouIconColors.Focused, focused)
        assertEquals(RokhouIconColors.Focused, focusedSelected)
        assertEquals(RokhouIconColors.Selected, selected)

        assertTrue("Normal icon must be blue-dominant", normal.blue > normal.red)
        assertTrue("Focused icon must be red-dominant", focused.red > focused.blue && focused.red > focused.green)
        assertTrue(
            "Selected icon must be yellow-gold (high red & green, lower blue)",
            selected.red > selected.blue && selected.green > selected.blue
        )
        assertTrue("States must be distinct colors", normal != focused && focused != selected && normal != selected)
        assertTrue("Gold highlight must differ from pure black", RokhouIconColors.GoldBright != Color.Black)
    }

    @Test
    fun xtreamSeriesCategoriesAndEmptySeriesObjectDoNotAbortSync() = runBlocking {
        val stubHttp = OkHttpClient.Builder()
            .addInterceptor { chain ->
                val url = chain.request().url.toString()
                when {
                    url.contains("get_series_categories") -> Response.Builder()
                        .request(chain.request())
                        .protocol(Protocol.HTTP_1_1)
                        .code(404)
                        .message("Not Found")
                        .body("Not Found".toResponseBody("text/plain".toMediaType()))
                        .build()
                    else -> Response.Builder()
                        .request(chain.request())
                        .protocol(Protocol.HTTP_1_1)
                        .code(200)
                        .message("OK")
                        .header("Content-Type", "application/json")
                        .body("{}".toResponseBody("application/json".toMediaType()))
                        .build()
                }
            }
            .build()

        val client = XtreamClient(http = stubHttp)
        val base = "http://xtream.invalid"
        val cats = client.fetchSeriesCategories(base, "demo", "secret", timeoutSec = 10)
        assertTrue("Missing series categories must return empty map instead of crashing", cats.isEmpty())

        val (count, discovered) = client.fetchSeriesBatched(
            subId = 1L,
            baseUrl = base,
            user = "demo",
            pass = "secret",
            categories = cats,
            timeoutSec = 10
        ) {}
        assertEquals(0, count)
        assertTrue(discovered.isEmpty())
    }

    @Test
    fun executeWithTransientRetryRespectsRetryServer5xxFalse() {
        val calls = AtomicInteger(0)
        val client = OkHttpClient.Builder()
            .addInterceptor { chain ->
                calls.incrementAndGet()
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(503)
                    .message("Service Unavailable")
                    .body("temporary".toResponseBody("text/plain".toMediaType()))
                    .build()
            }
            .build()
        val req = Request.Builder().url("http://example.invalid/test").build()
        val code = executeWithTransientRetry(client, req, retryServer5xx = false) { it.code }
        assertEquals(503, code)
        assertEquals("Intermediate UA attempt must not double-sleep on 503", 1, calls.get())
    }

    @Test
    fun genuineJsonAuthRejectionStopsUserAgentCyclingWhileHtmlWafDoesNot() {
        val req = Request.Builder().url("http://example.invalid/player_api.php").build()
        val json401 = Response.Builder()
            .request(req)
            .protocol(Protocol.HTTP_1_1)
            .code(401)
            .message("Unauthorized")
            .header("Content-Type", "application/json")
            .body("""{"user_info":{"auth":0,"status":"Disabled"}}""".toResponseBody("application/json".toMediaType()))
            .build()
        val html403 = Response.Builder()
            .request(req)
            .protocol(Protocol.HTTP_1_1)
            .code(403)
            .message("Forbidden")
            .header("Content-Type", "text/html")
            .body("<html><body>Cloudflare Attention Required</body></html>".toResponseBody("text/html".toMediaType()))
            .build()

        assertTrue(isGenuineJsonAuthRejection(json401))
        assertFalse(isGenuineJsonAuthRejection(html403))
    }
}
