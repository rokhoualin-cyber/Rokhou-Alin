package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.iptv.ConnectionTestReport
import com.example.data.iptv.M3uParser
import com.example.data.iptv.StalkerClient
import com.example.data.iptv.SubscriptionRepository
import com.example.data.iptv.SyncProgress
import com.example.data.iptv.XtreamClient
import com.example.data.iptv.executeWithTransientRetry
import com.example.data.local.ChannelEntity
import com.example.data.local.ExpiryStatus
import com.example.data.local.RokhouDatabase
import com.example.data.local.SeriesEntity
import com.example.data.local.SubscriptionEntity
import com.example.data.local.SubscriptionStatus
import com.example.data.local.SubscriptionType
import com.example.data.local.VodEntity
import com.example.data.services.SportsScheduleService
import com.example.data.services.WorldStremioService
import com.example.i18n.AppLanguage
import com.example.i18n.StringsProvider
import com.example.ui.screens.DocumentaryScreen
import com.example.ui.screens.RamadanScreen
import com.example.ui.screens.SubscriptionsScreen
import com.example.ui.theme.RokhouProTheme
import kotlinx.coroutines.flow.first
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
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.net.SocketTimeoutException
import java.util.concurrent.atomic.AtomicInteger

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class IptvDiagnosticsAndPriorityFeaturesTest {

    @get:Rule
    val composeRule = createComposeRule()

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

    private fun makeResponse(req: okhttp3.Request, code: Int, body: String, type: String = "application/json", msg: String = ""): Response =
        Response.Builder()
            .request(req)
            .protocol(Protocol.HTTP_1_1)
            .code(code)
            .message(msg.ifBlank { if (code in 200..299) "OK" else "Error $code" })
            .header("Server", "cloudflare")
            .body(body.toResponseBody(type.toMediaType()))
            .build()

    @Test
    fun http_518_and_885_diagnostics_ua_fallback_and_forensic_trace_logging() = runBlocking {
        // 1) Persistent HTTP 518 on M3U -> explicit diagnostic, trace logged, subscription still saved cleanly
        val http518 = OkHttpClient.Builder().addInterceptor { chain ->
            makeResponse(chain.request(), 518, "Upstream error", "text/plain")
        }.build()
        val m3u518 = M3uParser(http518)
        val probe518 = m3u518.testM3uUrlForensic("http://iptv518.test/list.m3u")
        assertFalse(probe518.ok)
        assertEquals(SubscriptionStatus.NETWORK_ERROR, probe518.status)
        assertTrue(probe518.message.contains("518"))
        assertFalse(probe518.message.contains("Accepté", ignoreCase = true))
        assertNotNull(probe518.trace)
        assertEquals(518, probe518.trace?.httpCode)

        // 2) Persistent HTTP 885 on M3U -> explicit non-standard HTTP code message & zero "Accepté" text
        val http885 = OkHttpClient.Builder().addInterceptor { chain ->
            makeResponse(chain.request(), 885, "Blocked UA", "text/plain")
        }.build()
        val repo885 = SubscriptionRepository(context, db.dao(), m3uParser = M3uParser(http885))
        val saved885Id = repo885.saveSubscription(
            name = "Test 885",
            type = SubscriptionType.M3U,
            serverUrl = "http://iptv885.test/list.m3u"
        )
        val sub885 = db.dao().getSubscriptionById(saved885Id)!!
        assertEquals(SubscriptionStatus.ERROR.name, sub885.status)
        assertTrue(sub885.lastError.contains("885"))
        assertFalse(sub885.lastError.contains("Accepté", ignoreCase = true))

        val logs = db.dao().observeLogs().first()
        assertTrue(logs.any { it.message.contains("HTTP 885") && it.message.contains("Server=cloudflare") })

        // 3) User-Agent fallback succeeds when Rokhou UA gets 885 / 518 and VLC UA gets 200 M3U!
        val uaRecoveryHttp = OkHttpClient.Builder().addInterceptor { chain ->
            val ua = chain.request().header("User-Agent").orEmpty()
            if (ua.contains("VLC")) {
                makeResponse(
                    chain.request(),
                    200,
                    "#EXTM3U\n#EXTINF:-1,TF1 HD\nhttp://stream.test/tf1.m3u8",
                    "application/x-mpegurl"
                )
            } else {
                makeResponse(chain.request(), 885, "Blocked non-player UA", "text/plain")
            }
        }.build()
        val recovered = M3uParser(uaRecoveryHttp).testM3uUrlForensic("http://ua-fallback.test/playlist.m3u")
        assertTrue("Expected UA fallback recovery: ${recovered.message}", recovered.ok)

        // 4) Provider-specific HTTP 884 must also try the alternate client User-Agents.
        val waf884RecoveryHttp = OkHttpClient.Builder().addInterceptor { chain ->
            val ua = chain.request().header("User-Agent").orEmpty()
            if (ua.contains("VLC")) {
                makeResponse(
                    chain.request(),
                    200,
                    "#EXTM3U\n#EXTINF:-1,News HD\nhttp://stream.test/news.m3u8",
                    "application/x-mpegurl"
                )
            } else {
                makeResponse(chain.request(), 884, "Request denied by provider WAF", "text/plain")
            }
        }.build()
        val recovered884 = M3uParser(waf884RecoveryHttp)
            .testM3uUrlForensic("http://ua-884-fallback.test/playlist.m3u")
        assertTrue("Expected recovery from provider HTTP 884 via alternate User-Agent: ${recovered884.message}", recovered884.ok)
    }

    @Test
    fun stalker_provider_http_884_tries_alternate_user_agent() = runBlocking {
        val seenAgents = mutableListOf<String>()
        val http = OkHttpClient.Builder().addInterceptor { chain ->
            val request = chain.request()
            val ua = request.header("User-Agent").orEmpty()
            seenAgents.add(ua)
            if (ua.contains("VLC")) {
                makeResponse(
                    request,
                    200,
                    """{"js":{"data":[{"id":"77","name":"News HD","tv_genre_id":"1","cmd":"ffrt http://stream.test/77.ts"}]}}"""
                )
            } else {
                makeResponse(request, 884, "Request denied by provider WAF", "text/plain")
            }
        }.build()

        val channels = StalkerClient(http).fetchItvChannels(
            subId = 77L,
            portalUrl = "http://stalker-884.test",
            mac = "00:1A:79:AA:BB:CC",
            token = "test-token"
        )

        assertEquals(1, channels.size)
        assertEquals("News HD", channels.first().name)
        assertTrue("Expected VLC fallback after provider HTTP 884; agents=$seenAgents", seenAgents.any { it.contains("VLC") })
    }

    @Test
    fun xtream_http_518_and_885_user_agent_fallback_and_non_blocking_save_without_test() = runBlocking {
        val uaRecoveryXtream = OkHttpClient.Builder().addInterceptor { chain ->
            val ua = chain.request().header("User-Agent").orEmpty()
            if (ua.contains("VLC")) {
                makeResponse(chain.request(), 200, """{"user_info":{"auth":1,"status":"Active","exp_date":""}}""")
            } else {
                makeResponse(chain.request(), 518, "WAF 518", "text/plain")
            }
        }.build()
        val res = XtreamClient(uaRecoveryXtream).authenticate("http://xtream-waf.test", "user", "pass")
        assertTrue("Xtream UA fallback should recover on HTTP 518", res.ok)
        assertEquals(SubscriptionStatus.UNKNOWN_EXPIRY, res.status)
        assertEquals(ExpiryStatus.UNKNOWN, res.expiryStatus)

        // verifyBeforeSave = false allows saving cleanly without network roundtrip
        val repo = SubscriptionRepository(context, db.dao())
        val offlineSavedId = repo.saveSubscription(
            name = "Offline Entry",
            type = SubscriptionType.M3U8,
            serverUrl = "http://offline-later.test/stream.m3u8",
            verifyBeforeSave = false
        )
        val offlineSub = db.dao().getSubscriptionById(offlineSavedId)!!
        assertEquals(SubscriptionStatus.UNKNOWN_EXPIRY.name, offlineSub.status)
        assertEquals("", offlineSub.lastError)
    }

    @Test
    fun stalker_unlimited_pagination_over_50_pages_and_itv_ordered_list_fallback() = runBlocking {
        val http = OkHttpClient.Builder().addInterceptor { chain ->
            val url = chain.request().url.toString()
            val p = chain.request().url.queryParameter("p")?.toIntOrNull() ?: 1
            val type = chain.request().url.queryParameter("type").orEmpty()
            val action = chain.request().url.queryParameter("action").orEmpty()
            val body = when {
                action == "handshake" -> """{"js":{"token":"tok65"}}"""
                action == "get_profile" -> """{"js":{"status":1,"tariff_expired_date":""}}"""
                type == "itv" && action == "get_all_channels" -> return@addInterceptor makeResponse(chain.request(), 404, "Not found")
                type == "itv" && action == "get_ordered_list" -> {
                    if (p == 1) """{"js":{"total_items":2,"data":[{"id":"10","name":"Chaine 10","cmd":"ffmpeg http://s/10.ts"},{"id":"11","name":"Chaine 11","cmd":"ffmpeg http://s/11.ts"}]}}"""
                    else """{"js":{"total_items":2,"data":[]}}"""
                }
                type == "vod" && action == "get_ordered_list" -> {
                    if (p <= 65) """{"js":{"total_items":65,"data":[{"id":"v$p","name":"Film $p","cmd":"ffmpeg http://s/v$p.mp4"}]}}"""
                    else """{"js":{"total_items":65,"data":[]}}"""
                }
                type == "series" && action == "get_ordered_list" -> {
                    if (p <= 65) """{"js":{"total_items":65,"data":[{"id":"s$p","name":"Série $p"}]}}"""
                    else """{"js":{"total_items":65,"data":[]}}"""
                }
                else -> """{"js":{"data":[]}}"""
            }
            makeResponse(chain.request(), 200, body)
        }.build()

        val client = StalkerClient(http)
        val channels = client.fetchItvChannels(1L, "http://stalker.test", "00:1A:79:11:22:33", "tok65")
        assertEquals(2, channels.size)

        val vod = client.fetchVod(1L, "http://stalker.test", "00:1A:79:11:22:33", "tok65")
        assertEquals("Stalker VOD must not cap at 50 pages", 65, vod.size)

        val series = client.fetchSeries(1L, "http://stalker.test", "00:1A:79:11:22:33", "tok65")
        assertEquals("Stalker Series must not cap at 50 pages", 65, series.size)
    }

    @Test
    fun strings_and_subscriptions_ui_never_display_accepte_with_network_errors() {
        for (lang in AppLanguage.entries) {
            val s = StringsProvider.get(lang)
            assertFalse("unknownExpiry must not say Accepté/Accepted", s.unknownExpiry.contains("Accepté", true))
            assertFalse(s.unknownExpiry.contains("Accepted", true))
            assertFalse(s.unknownExpiry.contains("مقبول", true))
        }

        val errSub = SubscriptionEntity(
            id = 42L,
            name = "Panel 518",
            type = SubscriptionType.M3U.name,
            serverUrl = "http://err518.test/list.m3u",
            status = SubscriptionStatus.NETWORK_ERROR.name,
            expiryStatus = ExpiryStatus.UNKNOWN.name,
            lastError = "Erreur serveur IPTV HTTP 518 : blocage proxy amont ou User-Agent."
        )
        composeRule.setContent {
            RokhouProTheme {
                SubscriptionsScreen(
                    subscriptions = listOf(errSub),
                    syncProgress = SyncProgress(),
                    onTestConnection = { _, _, _, _, _ -> ConnectionTestReport(false, SubscriptionStatus.NETWORK_ERROR, null, "HTTP 518") },
                    onSaveSubscription = { _, _, _, _, _, _, _, _, _ -> },
                    onImportM3uFile = { _, _ -> },
                    onVerifySample = {},
                    onSyncFull = {},
                    onToggleActive = {},
                    onSetDefault = {},
                    onDelete = {},
                    onOpenQrTransfer = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Enregistré").assertIsDisplayed()
        composeRule.onNodeWithTag("subscription_error_42").assertIsDisplayed()
        assertEquals(0, composeRule.onAllNodesWithText("Accepté", substring = true).fetchSemanticsNodes().size)
    }

    @Test
    fun priority_2_documentary_sport_world_ramadan_and_24_destinations(): Unit = runBlocking {
        // 1) 25 AppDestinations including DOCUMENTARY and AI_HUB
        assertEquals(25, AppDestination.entries.size)
        assertTrue(AppDestination.mainMenuRubrics.contains(AppDestination.DOCUMENTARY))
        assertTrue(AppDestination.mainMenuRubrics.contains(AppDestination.AI_HUB))

        // 2) SportsScheduleService JSON parsing (real ESPN format, zero hardcoded matches)
        val espnSample = """
            {"events":[{
              "id":"evt_999",
              "date":"2026-03-10T20:00Z",
              "competitions":[{
                "competitors":[
                  {"homeAway":"home","team":{"shortDisplayName":"PSG"},"score":"2"},
                  {"homeAway":"away","team":{"shortDisplayName":"Real Madrid"},"score":"1"}
                ],
                "status":{"type":{"state":"in","shortDetail":"78'"}},
                "venue":{"fullName":"Parc des Princes"},
                "broadcasts":[{"names":["Canal+","beIN Sports"]}]
              }]
            }]}
        """.trimIndent()
        val parsedMatches = SportsScheduleService().parseEspnScoreboardJson(espnSample, "Champions League")
        assertTrue(parsedMatches.isSuccess)
        val m = parsedMatches.getOrThrow().single()
        assertEquals("PSG", m.homeTeam)
        assertEquals("Real Madrid", m.awayTeam)
        assertTrue(m.isLive)
        assertEquals("Parc des Princes", m.venue)

        // 3) WorldStremioService open public M3U streams (via local file://)
        val m3uFile = File(context.cacheDir, "open_world_test.m3u")
        m3uFile.writeText("#EXTM3U\n#EXTINF:-1 group-title=\"Doc\",Arte Libre\nhttp://open.test/arte.m3u8\n")
        val openRes = WorldStremioService().fetchOpenPublicStreams(m3uFile.toURI().toString())
        m3uFile.delete()
        assertTrue(openRes.isSuccess)
        assertEquals("Arte Libre", openRes.getOrThrow().single().title)
        assertEquals("GRATUIT / OUVERT", openRes.getOrThrow().single().categoryLabel)

        // 4) DocumentaryScreen + RamadanScreen 3rd tab UI verification
        var playedDocChannel: String? = null
        composeRule.setContent {
            RokhouProTheme {
                DocumentaryScreen(
                    channels = listOf(
                        ChannelEntity(id = "1_live_1", subscriptionId = 1L, streamId = "1", name = "Nat Geo Wild", streamUrl = "http://s/nat.ts", category = "Nature & Documentaire"),
                        ChannelEntity(id = "1_live_2", subscriptionId = 1L, streamId = "2", name = "BeIN Sport 1", streamUrl = "http://s/sport.ts", category = "Sport", isSport = true)
                    ),
                    movies = listOf(
                        VodEntity(id = "1_vod_1", subscriptionId = 1L, streamId = "10", title = "Cosmos Voyage", streamUrl = "http://s/cosmos.mp4", genre = "Espace & Science")
                    ),
                    series = listOf(
                        SeriesEntity(id = "1_ser_1", subscriptionId = 1L, seriesId = "20", title = "Planète Terre II", genre = "Nature Documentaire")
                    ),
                    onPlayChannel = { playedDocChannel = it.name },
                    onPlayMovie = {},
                    onOpenSeries = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Nat Geo Wild").assertIsDisplayed()
        composeRule.onNodeWithTag("doc_cat_NATURE").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("documentary_search_input").performTextInput("Nat")
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Nat Geo Wild").assertIsDisplayed()
    }

    @Test
    fun ramadan_third_tab_displays_subscription_ramadan_catalog_and_quran_shortcut() {
        var openedQuran = false
        composeRule.setContent {
            RokhouProTheme {
                RamadanScreen(
                    selectedCityId = "casablanca",
                    imsakNotifyEnabled = true,
                    iftarNotifyEnabled = true,
                    onSelectCity = {},
                    onUpdateNotifications = { _, _ -> },
                    onTriggerNotification = { _, _ -> },
                    channels = listOf(
                        ChannelEntity("1_live_5", 1L, "5", "Makkah Quran TV", "http://s/makkah.ts", category = "Religieux")
                    ),
                    series = listOf(
                        SeriesEntity("1_ser_5", 1L, "50", "Série Ramadan El Hayba", genre = "Ramadan Drame")
                    ),
                    onOpenQuran = { openedQuran = true }
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("ramadan_open_quran_button").performClick()
        assertTrue(openedQuran)

        composeRule.onNodeWithTag("ramadan_tab_RAMADAN_CATALOG").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Makkah Quran TV").assertIsDisplayed()
        composeRule.onNodeWithTag("ramadan_screen")
            .performScrollToNode(hasText("Série Ramadan El Hayba"))
        composeRule.onNodeWithText("Série Ramadan El Hayba").assertIsDisplayed()
    }
    @Test
    fun socket_timeout_is_reported_immediately_without_repeating_slow_subscription_request() {
        val attempts = AtomicInteger(0)
        val http = OkHttpClient.Builder().addInterceptor {
            attempts.incrementAndGet()
            throw SocketTimeoutException("read timed out")
        }.build()
        val request = okhttp3.Request.Builder()
            .url("http://slow-provider.test/player_api.php")
            .build()

        var timedOut = false
        try {
            executeWithTransientRetry(http, request) { response -> response.code }
        } catch (_: SocketTimeoutException) {
            timedOut = true
        }

        assertTrue("Socket timeout must be surfaced for a precise slow-server diagnostic", timedOut)
        assertEquals("A timed-out request must not be replayed three times", 1, attempts.get())
    }

}
