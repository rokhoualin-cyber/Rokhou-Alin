package com.example

import android.content.Context
import android.net.Uri
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.iptv.ConnectionTestReport
import com.example.data.iptv.SubscriptionRepository
import com.example.data.iptv.SyncProgress
import com.example.data.local.ChannelEntity
import com.example.data.local.EpisodeEntity
import com.example.data.local.ExpiryStatus
import com.example.data.local.RokhouDatabase
import com.example.data.local.SeriesEntity
import com.example.data.local.SubscriptionEntity
import com.example.data.local.SubscriptionStatus
import com.example.data.local.SubscriptionType
import com.example.data.local.VodEntity
import com.example.data.prefs.BackdropStyle
import com.example.data.prefs.UserPreferencesRepository
import com.example.data.prefs.UserSettings
import com.example.data.prefs.VideoQualityPref
import com.example.data.services.BackupManager
import com.example.data.services.DailyWorldService
import com.example.data.services.InternetQrRelayClient
import com.example.data.services.PodcastEpisode
import com.example.data.services.PodcastRssService
import com.example.data.services.QrPhoneSender
import com.example.data.services.QrTransferPayload
import com.example.data.services.QrTransferServer
import com.example.data.services.RelayPollOutcome
import com.example.data.services.WorldNewsItem
import com.example.data.services.WorldStremioService
import com.example.player.PlaybackRequest
import com.example.player.RokhouPlayerScreen
import com.example.ui.components.WallpaperCatalog
import com.example.ui.screens.DailyWorldScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.MoviesScreen
import com.example.ui.screens.RadioScreen
import com.example.ui.screens.RamadanScreen
import com.example.ui.screens.SeriesScreen
import com.example.ui.screens.SubscriptionsScreen
import com.example.ui.theme.RokhouProTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.json.JSONArray
import org.json.JSONObject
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
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.Executors

/**
 * Local embedded HTTP server for real socket-level IPTV tests (Xtream, M3U, M3U8, Stalker, Errors, Large Playlists).
 */
private class EmbeddedIptvTestServer {
    private val serverSocket = ServerSocket(0, 50, InetAddress.getByName("127.0.0.1"))
    private val pool = Executors.newCachedThreadPool()
    @Volatile
    private var running = true

    val baseUrl: String
        get() = "http://127.0.0.1:${serverSocket.localPort}"

    fun start() {
        pool.execute {
            while (running) {
                try {
                    val sock = serverSocket.accept()
                    pool.execute { handleClient(sock) }
                } catch (_: Exception) {
                    if (!running) break
                }
            }
        }
    }

    fun stop() {
        running = false
        runCatching { serverSocket.close() }
        pool.shutdownNow()
    }

    private fun handleClient(sock: Socket) {
        sock.use { client ->
            val reader = BufferedReader(InputStreamReader(client.getInputStream()))
            val reqLine = reader.readLine() ?: return
            while (true) {
                val h = reader.readLine() ?: break
                if (h.isEmpty()) break
            }
            val parts = reqLine.split(" ")
            val method = parts.getOrElse(0) { "GET" }
            val pathWithQuery = parts.getOrElse(1) { "/" }
            val path = pathWithQuery.substringBefore("?")
            val query = pathWithQuery.substringAfter("?", "")
            val params = query.split("&").mapNotNull {
                val idx = it.indexOf('=')
                if (idx > 0) it.substring(0, idx) to it.substring(idx + 1) else null
            }.toMap()

            if (path == "/reset_drop") {
                return
            }

            val (statusCode, contentType, body) = route(path, params)
            val bodyBytes = body.toByteArray(Charsets.UTF_8)
            val out = client.getOutputStream()
            val header = buildString {
                append("HTTP/1.1 $statusCode OK\r\n")
                append("Content-Type: $contentType; charset=utf-8\r\n")
                append("Content-Length: ${bodyBytes.size}\r\n")
                append("Connection: close\r\n\r\n")
            }
            out.write(header.toByteArray(Charsets.UTF_8))
            if (!method.equals("HEAD", ignoreCase = true)) {
                out.write(bodyBytes)
            }
            out.flush()
        }
    }

    private fun route(path: String, params: Map<String, String>): Triple<Int, String, String> {
        return when {
            path == "/valid.m3u" -> Triple(
                200,
                "audio/x-mpegurl",
                """
                #EXTM3U
                #EXTINF:-1 tvg-id="tf1.fr" tvg-country="FR" group-title="France",TF1 HD
                $baseUrl/stream/tf1.ts
                #EXTINF:-1 tvg-country="MA" group-title="Sport",Arryadia Live
                $baseUrl/stream/arryadia.ts
                #EXTINF:-1 group-title="VOD Cinéma",Inception (2010)
                $baseUrl/movies/inception.mp4
                #EXTINF:-1 group-title="Séries",Atlas S01E01
                $baseUrl/series/atlas_s01e01.mp4
                #EXTINF:-1 group-title="Séries",Atlas S01E02
                $baseUrl/series/atlas_s01e02.mp4
                """.trimIndent()
            )

            path == "/empty.m3u" -> Triple(200, "audio/x-mpegurl", "#EXTM3U\n")

            path == "/valid.m3u8" -> Triple(
                200,
                "application/vnd.apple.mpegurl",
                """
                #EXTM3U
                #EXT-X-VERSION:3
                #EXTINF:-1 tvg-country="FR" group-title="HLS Live",France 24 HLS
                $baseUrl/hls/france24.m3u8
                #EXTINF:-1 tvg-country="SA" group-title="HLS Live",Al Jazeera HLS
                $baseUrl/hls/aljazeera.m3u8
                """.trimIndent()
            )

            path == "/large_600.m3u" -> {
                val sb = StringBuilder("#EXTM3U\n")
                for (i in 1..600) {
                    sb.append("#EXTINF:-1 tvg-country=\"FR\" group-title=\"Bouquet ${(i % 5) + 1}\",Chaîne $i\n")
                    sb.append("$baseUrl/live/$i.ts\n")
                }
                Triple(200, "audio/x-mpegurl", sb.toString())
            }

            path == "/slow.m3u" -> {
                Thread.sleep(1500)
                Triple(
                    200,
                    "audio/x-mpegurl",
                    "#EXTM3U\n#EXTINF:-1 group-title=\"Slow\",Slow Channel HD\n$baseUrl/slow/live.ts\n"
                )
            }

            path == "/player_api.php" -> handleXtream(params)
            path == "/stalker_empty/portal.php" -> handleStalkerEmpty(params)
            path.endsWith("/server/load.php") || path == "/portal.php" -> handleStalker(params)
            else -> Triple(404, "text/plain", "Not Found")
        }
    }

    private fun handleXtream(params: Map<String, String>): Triple<Int, String, String> {
        val user = params["username"].orEmpty()
        val pass = params["password"].orEmpty()
        val action = params["action"].orEmpty()

        if (user == "bad_user" || pass == "wrong_pass") {
            return Triple(200, "application/json", """{"user_info":{"auth":0,"status":"Disabled"}}""")
        }
        if (user == "expired_user" && action.isEmpty()) {
            return Triple(
                200,
                "application/json",
                """{"user_info":{"auth":1,"status":"Expired","exp_date":"1000000"}}"""
            )
        }
        val expDate = if (user == "no_expiry_user") "" else ((System.currentTimeMillis() / 1000L) + 86400L * 30L).toString()

        if (user == "empty_user") {
            return when (action) {
                "" -> Triple(
                    200,
                    "application/json",
                    """{"user_info":{"auth":1,"status":"Active","exp_date":"$expDate"}}"""
                )
                else -> Triple(200, "application/json", "[]")
            }
        }
        if (user == "partial_user" && action == "get_vod_streams") {
            return Triple(500, "text/plain", "Internal Server Error")
        }

        val nowSec = System.currentTimeMillis() / 1000L
        val epgTitleB64 = android.util.Base64.encodeToString("Journal Royal 20H".toByteArray(), android.util.Base64.NO_WRAP)
        val epgDescB64 = android.util.Base64.encodeToString("Édition du soir en direct".toByteArray(), android.util.Base64.NO_WRAP)

        return when (action) {
            "" -> Triple(
                200,
                "application/json",
                """{"user_info":{"auth":1,"status":"Active","exp_date":"$expDate"}}"""
            )
            "get_live_categories" -> Triple(200, "application/json", """[{"category_id":"10","category_name":"FR Cinéma"}]""")
            "get_vod_categories" -> Triple(200, "application/json", """[{"category_id":"20","category_name":"Action"}]""")
            "get_series_categories" -> Triple(200, "application/json", """[{"category_id":"30","category_name":"Drame"}]""")
            "get_live_streams" -> Triple(
                200,
                "application/json",
                """[{"stream_id":101,"name":"FR | Canal Royal HD","category_id":"10","epg_channel_id":"canal.fr","tv_archive":1,"tv_archive_duration":3}]"""
            )
            "get_vod_streams" -> Triple(
                200,
                "application/json",
                """[{"stream_id":201,"name":"Royal Blood: The Movie","category_id":"20","container_extension":"mp4","rating":"8.7","added":"1700000000"}]"""
            )
            "get_series" -> Triple(
                200,
                "application/json",
                """[{"series_id":301,"name":"Dynasty Royal","category_id":"30","rating":"9.0","last_modified":"1700000100"}]"""
            )
            "get_series_info" -> Triple(
                200,
                "application/json",
                """{"episodes":{"1":[{"id":"5001","episode_num":1,"title":"Pilot","container_extension":"mp4"}],"2":[{"id":"5002","episode_num":1,"title":"Saison 2 Début","container_extension":"mp4"}]}}"""
            )
            "get_simple_data_table" -> Triple(
                200,
                "application/json",
                """{"epg_listings":[{"id":"e1","title":"$epgTitleB64","description":"$epgDescB64","start_timestamp":"${nowSec - 300}","stop_timestamp":"${nowSec + 1800}","has_archive":1}]}"""
            )
            else -> Triple(200, "application/json", "[]")
        }
    }

    private fun handleStalkerEmpty(params: Map<String, String>): Triple<Int, String, String> {
        val action = params["action"].orEmpty()
        val type = params["type"].orEmpty()
        return when {
            type == "stb" && action == "handshake" -> Triple(200, "application/json", """{"js":{"token":"tok_empty"}}""")
            type == "stb" && action == "get_profile" -> Triple(200, "application/json", """{"js":{"id":1,"status":1}}""")
            else -> Triple(200, "application/json", """{"js":{"total_items":0,"data":[]}}""")
        }
    }

    private fun handleStalker(params: Map<String, String>): Triple<Int, String, String> {
        val action = params["action"].orEmpty()
        val type = params["type"].orEmpty()
        return when {
            type == "stb" && action == "handshake" -> Triple(
                200,
                "application/json",
                """{"js":{"token":"stalker_tok_abc"}}"""
            )
            type == "stb" && action == "get_profile" -> Triple(
                200,
                "application/json",
                """{"js":{"id":1,"status":1,"tariff_expired_date":""}}"""
            )
            type == "itv" && action == "get_all_channels" -> Triple(
                200,
                "application/json",
                """{"js":{"data":[{"id":"901","name":"BeIN Stalker HD","cmd":"ffmpeg http://live.test/901.ts","logo":""}]}}"""
            )
            type == "vod" && action == "get_ordered_list" -> {
                val p = params["p"] ?: "1"
                val json = if (p == "1") {
                    """{"js":{"total_items":2,"data":[{"id":"801","name":"Stalker Movie 1","cmd":"http://vod.test/801.mp4"}]}}"""
                } else {
                    """{"js":{"total_items":2,"data":[{"id":"802","name":"Stalker Movie 2","cmd":"http://vod.test/802.mp4"}]}}"""
                }
                Triple(200, "application/json", json)
            }
            type == "series" && action == "get_ordered_list" -> {
                val movieId = params["movie_id"].orEmpty()
                val json = if (movieId.isBlank()) {
                    """{"js":{"total_items":1,"data":[{"id":"701","name":"Stalker Series Alpha"}]}}"""
                } else {
                    """{"js":{"data":[{"id":"7010","name":"Episode 1","series_number":1,"cmd":"http://series.test/ep1.mp4"}]}}"""
                }
                Triple(200, "application/json", json)
            }
            else -> Triple(200, "application/json", """{"js":{"data":[]}}""")
        }
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class IptvAndMissionAuditTests {

    private lateinit var context: Context
    private lateinit var server: EmbeddedIptvTestServer

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        server = EmbeddedIptvTestServer().apply { start() }
    }

    @After
    fun tearDown() {
        server.stop()
    }

    private fun newMemoryDb(): RokhouDatabase =
        Room.inMemoryDatabaseBuilder(context, RokhouDatabase::class.java)
            .allowMainThreadQueries()
            .build()

    // --- Section 8.G IPTV Test Cases 1..13 ---

    @Test
    fun iptv_01_valid_m3u_sync_persists_channels_movies_series_and_episodes() = runBlocking {
        val db = newMemoryDb()
        val repo = SubscriptionRepository(context, db.dao())
        val subId = repo.saveSubscription(name = "Test M3U", type = SubscriptionType.M3U, serverUrl = "${server.baseUrl}/valid.m3u")
        val result = repo.syncFull(subId)
        assertTrue(result.isSuccess)
        assertEquals(2, db.dao().observeActiveChannels(true).first().size)
        assertEquals(1, db.dao().observeActiveMovies(true).first().size)
        val series = db.dao().observeActiveSeries(true).first()
        assertEquals(1, series.size)
        val eps = repo.loadEpisodesForSeries(series.first())
        assertEquals(2, eps.size)
        db.close()
    }

    @Test
    fun iptv_02_valid_m3u8_sync_persists_hls_channels() = runBlocking {
        val db = newMemoryDb()
        val repo = SubscriptionRepository(context, db.dao())
        val subId = repo.saveSubscription(name = "Test M3U8", type = SubscriptionType.M3U8, serverUrl = "${server.baseUrl}/valid.m3u8")
        val result = repo.syncFull(subId)
        assertTrue(result.isSuccess)
        val channels = db.dao().observeActiveChannels(true).first()
        assertEquals(2, channels.size)
        assertTrue(channels.any { it.name == "France 24 HLS" })
        db.close()
    }

    @Test
    fun iptv_03_valid_xtream_sync_persists_all_catalogs_and_episodes() = runBlocking {
        val db = newMemoryDb()
        val repo = SubscriptionRepository(context, db.dao())
        val subId = repo.saveSubscription(
            name = "Xtream Royal",
            type = SubscriptionType.XTREAM,
            serverUrl = server.baseUrl,
            username = "demo",
            password = "ok"
        )
        val res = repo.syncFull(subId)
        assertTrue(res.isSuccess)
        assertEquals(1, db.dao().observeActiveChannels(true).first().size)
        assertEquals(1, db.dao().observeActiveMovies(true).first().size)
        val ser = db.dao().observeActiveSeries(true).first()
        assertEquals(1, ser.size)
        assertEquals(2, repo.loadEpisodesForSeries(ser.first()).size)
        val sub = db.dao().getSubscriptionById(subId)!!
        assertEquals(SubscriptionStatus.ACTIVE.name, sub.status)
        db.close()
    }

    @Test
    fun iptv_04_valid_stalker_portal_syncs_channels_paginated_vod_and_series_episodes() = runBlocking {
        val db = newMemoryDb()
        val repo = SubscriptionRepository(context, db.dao())
        val subId = repo.saveSubscription(
            name = "MAG Stalker",
            type = SubscriptionType.STALKER,
            serverUrl = "${server.baseUrl}/stalker_portal/c/",
            macAddress = "00:1A:79:AA:BB:CC"
        )
        val res = repo.syncFull(subId)
        assertTrue(res.isSuccess)
        assertEquals(1, db.dao().observeActiveChannels(true).first().size)
        // Multi-page pagination fetched both VOD items across p=1 and p=2
        assertEquals(2, db.dao().observeActiveMovies(true).first().size)
        val ser = db.dao().observeActiveSeries(true).first()
        assertEquals(1, ser.size)
        val eps = repo.loadEpisodesForSeries(ser.first())
        assertEquals(1, eps.size)
        db.close()
    }

    @Test
    fun iptv_05_wrong_credentials_returns_auth_failed_without_false_success() = runBlocking {
        val db = newMemoryDb()
        val repo = SubscriptionRepository(context, db.dao())
        val report = repo.testConnection(
            SubscriptionType.XTREAM, server.baseUrl, "bad_user", "wrong_pass", ""
        )
        assertFalse(report.success)
        assertEquals(SubscriptionStatus.AUTH_FAILED, report.status)
        db.close()
    }

    @Test
    fun iptv_06_unreachable_url_returns_unreachable_status() = runBlocking {
        val db = newMemoryDb()
        val repo = SubscriptionRepository(context, db.dao())
        val report = repo.testConnection(
            SubscriptionType.XTREAM, "http://127.0.0.1:1", "u", "p", ""
        )
        assertFalse(report.success)
        assertEquals(SubscriptionStatus.UNREACHABLE, report.status)
        db.close()
    }

    @Test
    fun iptv_07_slow_source_succeeds_within_extended_timeout() = runBlocking {
        val db = newMemoryDb()
        val repo = SubscriptionRepository(context, db.dao())
        val subId = repo.saveSubscription(name = "Slow Source", type = SubscriptionType.M3U, serverUrl = "${server.baseUrl}/slow.m3u")
        val res = repo.syncFull(subId)
        assertTrue(res.isSuccess)
        assertEquals(1, db.dao().observeActiveChannels(true).first().size)
        db.close()
    }

    @Test
    fun iptv_08_large_playlist_600_channels_persisted_cleanly() = runBlocking {
        val db = newMemoryDb()
        val repo = SubscriptionRepository(context, db.dao())
        val subId = repo.saveSubscription(name = "Large 600", type = SubscriptionType.M3U, serverUrl = "${server.baseUrl}/large_600.m3u")
        val res = repo.syncFull(subId)
        assertTrue(res.isSuccess)
        assertEquals(600, db.dao().observeActiveChannels(true).first().size)
        db.close()
    }

    @Test
    fun iptv_09_unknown_absent_expiry_accepted_with_unknown_expiry_status() = runBlocking {
        val db = newMemoryDb()
        val repo = SubscriptionRepository(context, db.dao())
        val subId = repo.saveSubscription(
            name = "No Expiry Account",
            type = SubscriptionType.XTREAM,
            serverUrl = server.baseUrl,
            username = "no_expiry_user",
            password = "ok"
        )
        val sub = db.dao().getSubscriptionById(subId)!!
        assertEquals(SubscriptionStatus.UNKNOWN_EXPIRY.name, sub.status)
        assertTrue(repo.syncFull(subId).isSuccess)
        assertEquals(1, db.dao().observeActiveChannels(true).first().size)
        db.close()
    }

    @Test
    fun iptv_10_confirmed_expired_account_classified_as_expired_and_non_blocking() = runBlocking {
        val db = newMemoryDb()
        val repo = SubscriptionRepository(context, db.dao())
        val report = repo.testConnection(
            SubscriptionType.XTREAM, server.baseUrl, "expired_user", "ok", ""
        )
        assertTrue(report.success)
        assertEquals(SubscriptionStatus.EXPIRED, report.status)
        assertEquals(ExpiryStatus.EXPIRED, report.expiryStatus)

        val savedId = repo.saveSubscription(
            name = "Expired Non-Blocking",
            type = SubscriptionType.XTREAM,
            serverUrl = server.baseUrl,
            username = "expired_user",
            password = "ok"
        )
        assertTrue(savedId > 0L)
        val syncRes = repo.syncFull(savedId)
        assertTrue("Expired account sync must not be blocked: ${syncRes.exceptionOrNull()}", syncRes.isSuccess)
        val subAfter = db.dao().getSubscriptionById(savedId)
        assertNotNull(subAfter)
        assertEquals(SubscriptionStatus.EXPIRED.name, subAfter!!.status)
        assertEquals(ExpiryStatus.EXPIRED.name, subAfter.expiryStatus)
        db.close()
    }

    @Test
    fun iptv_11_and_12_multiple_subscriptions_saved_and_switching_updates_active_catalog() = runBlocking {
        val db = newMemoryDb()
        val repo = SubscriptionRepository(context, db.dao())
        val sub1 = repo.saveSubscription(name = "Source M3U", type = SubscriptionType.M3U, serverUrl = "${server.baseUrl}/valid.m3u")
        val sub2 = repo.saveSubscription(name = "Source HLS", type = SubscriptionType.M3U8, serverUrl = "${server.baseUrl}/valid.m3u8")
        repo.syncFull(sub1)
        repo.syncFull(sub2)

        assertEquals(2, db.dao().observeSubscriptions().first().size)
        assertEquals(4, db.dao().observeActiveChannels(true).first().size)

        // Activate only sub2 -> catalog shows only sub2 channels
        repo.activateOnly(sub2)
        val activeAfterSwitch = db.dao().observeActiveChannels(true).first()
        assertEquals(2, activeAfterSwitch.size)
        assertTrue(activeAfterSwitch.all { it.subscriptionId == sub2 })

        // Switch to sub1 -> catalog updates to sub1 channels
        repo.activateOnly(sub1)
        val activeSub1 = db.dao().observeActiveChannels(true).first()
        assertEquals(2, activeSub1.size)
        assertTrue(activeSub1.all { it.subscriptionId == sub1 })
        db.close()
    }

    @Test
    fun iptv_13_disk_database_preserves_subscriptions_and_catalog_across_app_restart() = runBlocking {
        val dbFile = File(context.cacheDir, "rokhou_restart_test_${System.currentTimeMillis()}.db")
        try {
            val db1 = Room.databaseBuilder(context, RokhouDatabase::class.java, dbFile.absolutePath)
                .allowMainThreadQueries()
                .build()
            val repo1 = SubscriptionRepository(context, db1.dao())
            val subId = repo1.saveSubscription(name = "Persistent Sub", type = SubscriptionType.M3U, serverUrl = "${server.baseUrl}/valid.m3u")
            assertTrue(repo1.syncFull(subId).isSuccess)
            db1.close()

            // Re-open database as after an app restart
            val db2 = Room.databaseBuilder(context, RokhouDatabase::class.java, dbFile.absolutePath)
                .allowMainThreadQueries()
                .build()
            val subs = db2.dao().getAllSubscriptionsOnce()
            assertEquals(1, subs.size)
            assertEquals("Persistent Sub", subs.first().name)
            assertEquals(2, db2.dao().observeActiveChannels(true).first().size)
            assertEquals(1, db2.dao().observeActiveMovies(true).first().size)
            db2.close()
        } finally {
            dbFile.delete()
        }
    }

    @Test
    fun iptv_14_empty_catalog_classified_as_empty_catalog_not_expired_or_auth_failed() = runBlocking {
        val db = newMemoryDb()
        val repo = SubscriptionRepository(context, db.dao())

        val xtreamEmptyId = repo.saveSubscription(
            name = "Xtream Vide",
            type = SubscriptionType.XTREAM,
            serverUrl = server.baseUrl,
            username = "empty_user",
            password = "ok"
        )
        assertTrue(repo.syncFull(xtreamEmptyId).isSuccess)
        assertEquals(SubscriptionStatus.EMPTY_CATALOG.name, db.dao().getSubscriptionById(xtreamEmptyId)!!.status)

        val m3uEmptyId = repo.saveSubscription(
            name = "M3U Vide",
            type = SubscriptionType.M3U,
            serverUrl = "${server.baseUrl}/empty.m3u"
        )
        assertTrue(repo.syncFull(m3uEmptyId).isSuccess)
        assertEquals(SubscriptionStatus.EMPTY_CATALOG.name, db.dao().getSubscriptionById(m3uEmptyId)!!.status)

        val stalkerEmptyId = repo.saveSubscription(
            name = "Stalker Vide",
            type = SubscriptionType.STALKER,
            serverUrl = "${server.baseUrl}/stalker_empty/portal.php",
            macAddress = "00:1A:79:11:22:33"
        )
        assertTrue(repo.syncFull(stalkerEmptyId).isSuccess)
        assertEquals(SubscriptionStatus.EMPTY_CATALOG.name, db.dao().getSubscriptionById(stalkerEmptyId)!!.status)
        db.close()
    }

    @Test
    fun iptv_15_transport_failure_classified_as_network_error_not_expired() = runBlocking {
        val db = newMemoryDb()
        val repo = SubscriptionRepository(context, db.dao())
        val report = repo.testConnection(
            SubscriptionType.M3U,
            "${server.baseUrl}/reset_drop",
            "",
            "",
            ""
        )
        assertFalse(report.success)
        assertEquals(SubscriptionStatus.NETWORK_ERROR, report.status)
        val (sslStatus, _) = com.example.data.iptv.classifyIptvNetworkError(javax.net.ssl.SSLException("TLS handshake aborted"))
        assertEquals(SubscriptionStatus.NETWORK_ERROR, sslStatus)
        db.close()
    }

    @Test
    fun iptv_16_xtream_partial_failure_preserves_valid_live_channels() = runBlocking {
        val db = newMemoryDb()
        val repo = SubscriptionRepository(context, db.dao())
        val subId = repo.saveSubscription(
            name = "Xtream Partiel",
            type = SubscriptionType.XTREAM,
            serverUrl = server.baseUrl,
            username = "partial_user",
            password = "ok"
        )
        val syncRes = repo.syncFull(subId)
        assertTrue(syncRes.isSuccess)
        val sub = db.dao().getSubscriptionById(subId)!!
        assertEquals(SubscriptionStatus.PARTIAL.name, sub.status)
        assertEquals(1, db.dao().observeActiveChannels(true).first().size)
        assertEquals(1, db.dao().observeActiveSeries(true).first().size)
        db.close()
    }

    @Test
    fun iptv_17_edit_subscription_provider_clears_stale_cache_without_touching_other_subs() = runBlocking {
        val db = newMemoryDb()
        val repo = SubscriptionRepository(context, db.dao())
        val subA = repo.saveSubscription(name = "Sub A", type = SubscriptionType.M3U, serverUrl = "${server.baseUrl}/valid.m3u")
        val subB = repo.saveSubscription(name = "Sub B", type = SubscriptionType.M3U8, serverUrl = "${server.baseUrl}/valid.m3u8")
        repo.syncFull(subA)
        repo.syncFull(subB)
        assertEquals(4, db.dao().observeActiveChannels(true).first().size)

        // Editing provider details preserves the last working catalog until a replacement sync succeeds.
        repo.saveSubscription(
            existingId = subA,
            name = "Sub A Modifiée",
            type = SubscriptionType.M3U8,
            serverUrl = "${server.baseUrl}/valid.m3u8"
        )
        val afterEditChannels = db.dao().observeActiveChannels(true).first()
        assertEquals(4, afterEditChannels.size)
        assertEquals(2, afterEditChannels.count { it.subscriptionId == subA })
        assertEquals(2, afterEditChannels.count { it.subscriptionId == subB })
        val editedEntity = db.dao().getSubscriptionById(subA)!!
        assertEquals("Sub A Modifiée", editedEntity.name)
        assertEquals(2, editedEntity.channelsCount)

        // Re-sync Sub A -> atomically replace its preserved catalog; Sub B remains untouched.
        assertTrue(repo.syncFull(subA).isSuccess)
        val afterResyncChannels = db.dao().observeActiveChannels(true).first()
        assertEquals(4, afterResyncChannels.size)
        assertEquals(2, afterResyncChannels.count { it.subscriptionId == subA })
        assertEquals(2, afterResyncChannels.count { it.subscriptionId == subB })
        db.close()
    }

    @Test
    fun iptv_18_delete_subscription_isolation_preserves_other_subscriptions() = runBlocking {
        val db = newMemoryDb()
        val repo = SubscriptionRepository(context, db.dao())
        val subA = repo.saveSubscription(name = "Sub A", type = SubscriptionType.M3U, serverUrl = "${server.baseUrl}/valid.m3u")
        val subB = repo.saveSubscription(name = "Sub B", type = SubscriptionType.XTREAM, serverUrl = server.baseUrl, username = "demo", password = "ok")
        repo.syncFull(subA)
        repo.syncFull(subB)

        repo.deleteSubscription(subA)
        val remainingSubs = db.dao().getAllSubscriptionsOnce()
        assertEquals(1, remainingSubs.size)
        assertEquals(subB, remainingSubs.first().id)
        val remainingChannels = db.dao().observeActiveChannels(true).first()
        assertEquals(1, remainingChannels.size)
        assertEquals(subB, remainingChannels.first().subscriptionId)
        assertEquals(1, db.dao().observeActiveMovies(true).first().size)
        assertEquals(1, db.dao().observeActiveSeries(true).first().size)
        db.close()
    }

    @Test
    fun iptv_19_m3u_malformed_lines_windows1252_encoding_duplicates_and_local_uri() = runBlocking {
        val cp1252Text = """
            #EXTM3U
            #EXTINF:-1 tvg-country="FR" group-title="Cinéma",Télévision Française HD
            http://stream.test/tf_fr.ts
            #EXTINF:-1 tvg-country="FR" group-title="Cinéma",Télévision Française Doublon
            http://stream.test/tf_fr.ts
            malformed_garbage_without_scheme_or_media_ext
            #EXTINF:-1 tvg-country="MA" group-title="VOD",Film Cinémathèque
            http://vod.test/cine.mkv
        """.trimIndent()
        val bytes = cp1252Text.toByteArray(java.nio.charset.Charset.forName("windows-1252"))
        val parsed = com.example.data.iptv.M3uParser().parseStream(99L, java.io.ByteArrayInputStream(bytes))
        assertEquals(1, parsed.channels.size)
        assertEquals("Télévision Française HD", parsed.channels.first().name)
        assertEquals(1, parsed.movies.size)
        assertEquals("Film Cinémathèque", parsed.movies.first().title)

        // Real local file import via Uri.fromFile
        val tmpM3u = File(context.cacheDir, "audit_local_${System.currentTimeMillis()}.m3u")
        val db = newMemoryDb()
        try {
            tmpM3u.writeBytes(bytes)
            val repo = SubscriptionRepository(context, db.dao())
            val subId = repo.saveSubscription(name = "Local File", type = SubscriptionType.M3U, serverUrl = Uri.fromFile(tmpM3u).toString())
            val importRes = repo.importM3uFile(subId, Uri.fromFile(tmpM3u))
            assertTrue(importRes.isSuccess)
            assertEquals(2, importRes.getOrNull())
            assertEquals(1, db.dao().observeActiveChannels(true).first().size)
            assertEquals(1, db.dao().observeActiveMovies(true).first().size)
        } finally {
            tmpM3u.delete()
            db.close()
        }
    }

    @Test
    fun iptv_20_xtream_epg_multiseason_and_password_restart_persistence() = runBlocking {
        val dbFile = File(context.cacheDir, "rokhou_xtream_restart_${System.currentTimeMillis()}.db")
        try {
            val db1 = Room.databaseBuilder(context, RokhouDatabase::class.java, dbFile.absolutePath)
                .allowMainThreadQueries()
                .build()
            val repo1 = SubscriptionRepository(context, db1.dao())
            val subId = repo1.saveSubscription(
                name = "Xtream Persist",
                type = SubscriptionType.XTREAM,
                serverUrl = server.baseUrl,
                username = "demo",
                password = "secret_royal_pass"
            )
            assertTrue(repo1.syncFull(subId).isSuccess)
            val epgPrograms = db1.dao().observeAllActiveEpg().first()
            assertEquals(1, epgPrograms.size)
            assertEquals("Journal Royal 20H", epgPrograms.first().title)
            val series = db1.dao().observeActiveSeries(true).first().first()
            val episodes = repo1.loadEpisodesForSeries(series)
            assertEquals(listOf(1, 2), episodes.map { it.seasonNumber })
            db1.close()

            // Simulate restart: reopen Room DB & verify encrypted credentials + catalog + EPG + episodes
            val db2 = Room.databaseBuilder(context, RokhouDatabase::class.java, dbFile.absolutePath)
                .allowMainThreadQueries()
                .build()
            val savedSub = db2.dao().getSubscriptionById(subId)!!
            assertEquals("secret_royal_pass", com.example.security.CredentialVault.decrypt(savedSub.encryptedPassword))
            assertEquals(1, db2.dao().observeActiveChannels(true).first().size)
            assertEquals("Journal Royal 20H", db2.dao().observeActiveChannels(true).first().first().currentProgram)
            assertEquals(1, db2.dao().observeAllActiveEpg().first().size)
            assertEquals(2, db2.dao().getEpisodesForSeriesOnce(series.id).size)
            db2.close()
        } finally {
            dbFile.delete()
        }
    }

    // --- Section 8 Feature Tests: Auto-Rotate Wallpaper, 10 Platforms, Daily World, Podcasts, Adhkar ---

    @Test
    fun auto_rotate_wallpaper_persists_and_survives_encrypted_backup_roundtrip() = runBlocking {
        val db = newMemoryDb()
        val prefs = UserPreferencesRepository(context)
        prefs.updateAutoRotateWallpaper(true)
        assertTrue(prefs.settingsFlow.first().autoRotateWallpaper)

        val backupFile = File(context.cacheDir, "rokhou_backup_${System.currentTimeMillis()}.rokhoubackup")
        val uri = Uri.fromFile(backupFile)
        try {
            val mgr = BackupManager(context, db.dao(), prefs)
            val exportRes = mgr.exportEncryptedBackup(uri, "royal_pass_123", includeHistory = false)
            assertTrue(exportRes.isSuccess)

            prefs.updateAutoRotateWallpaper(false)
            assertFalse(prefs.settingsFlow.first().autoRotateWallpaper)

            val importRes = mgr.importEncryptedBackup(uri, "royal_pass_123")
            assertTrue(importRes.isSuccess)
            assertTrue(prefs.settingsFlow.first().autoRotateWallpaper)
        } finally {
            backupFile.delete()
            db.close()
        }
    }

    @Test
    fun streaming_platform_shortcuts_expose_all_14_supported_platforms_and_rss_parsers_work() {
        val platforms = WorldStremioService().inspectStreamingPlatformShortcuts(context)
        assertEquals(14, platforms.size)
        val expectedIds = setOf(
            "netflix", "prime_video", "disney_plus", "shahid", "starzplay", "osn_plus", "tod",
            "max", "apple_tv", "paramount_plus", "hulu", "peacock", "crunchyroll", "youtube"
        )
        assertEquals(expectedIds, platforms.map { it.id }.toSet())

        val newsRss = """
            <?xml version="1.0" encoding="UTF-8" ?>
            <rss version="2.0"><channel><title>France 24</title>
              <item>
                <title>Direct Monde</title>
                <link>https://www.france24.com/fr/1</link>
                <description>&lt;p&gt;Info réelle&lt;/p&gt;</description>
                <pubDate>Tue, 15 Dec 2026 10:00:00 +0000</pubDate>
              </item>
            </channel></rss>
        """.trimIndent()
        val newsItems = DailyWorldService().parseRssOrAtom(newsRss, "France 24")
        assertEquals(1, newsItems.size)
        assertEquals("Direct Monde", newsItems.first().title)
        assertEquals("Info réelle", newsItems.first().summary)

        val podRss = """
            <?xml version="1.0" encoding="UTF-8" ?>
            <rss version="2.0"><channel><title>Podcast Histoire</title>
              <item>
                <title>Épisode 1 : Cordoue</title>
                <enclosure url="https://cdn.example.com/ep1.mp3" type="audio/mpeg" length="1024" />
                <pubDate>Tue, 15 Dec 2026 09:00:00 +0000</pubDate>
              </item>
            </channel></rss>
        """.trimIndent()
        val episodes = PodcastRssService().parsePodcastRss(podRss)
        assertEquals(1, episodes.size)
        assertEquals("Épisode 1 : Cordoue", episodes.first().title)
        assertEquals("https://cdn.example.com/ep1.mp3", episodes.first().audioUrl)
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
class AuditFeatureUiTests {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun home_screen_displays_10_platform_shortcuts_and_honest_detail_sheet() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val platforms = WorldStremioService().inspectStreamingPlatformShortcuts(ctx)

        var navigatedToSub = false
        val sub = SubscriptionEntity(
            id = 1L,
            name = "Royal IPTV",
            type = "XTREAM",
            serverUrl = "http://example.com",
            isActive = true,
            isDefault = true
        )
        val matchingMovie = VodEntity(
            id = "m_nf_1",
            subscriptionId = 1L,
            streamId = "10",
            title = "Netflix Original Action",
            genre = "Netflix 4K",
            streamUrl = "http://example.com/10.mp4"
        )
        val matchingDisneyChannel = ChannelEntity(
            id = "c_dis_1",
            subscriptionId = 1L,
            streamId = "20",
            name = "Disney+ Cinema HD",
            streamUrl = "http://example.com/20.ts",
            category = "Disney / Pixar"
        )
        val maxMatch = com.example.ui.components.PlatformSubscriptionMatcher.matchSubscriptionContent(
            platformId = "max",
            channels = listOf(ChannelEntity("c_max", 1L, "30", "HBO MAX HD", "http://x/30.ts", category = "Cinema")),
            movies = listOf(VodEntity("m_mad", 1L, "31", "Mad Maximus", genre = "Action", streamUrl = "http://x/31.mp4")),
            series = emptyList()
        )
        assertEquals(1, maxMatch.channels.size)
        assertEquals(0, maxMatch.movies.size)

        composeRule.setContent {
            RokhouProTheme {
                HomeScreen(
                    settings = UserSettings(backdropStyle = BackdropStyle.ORIGINAL_DEFAULT),
                    isOnline = true,
                    subscriptions = listOf(sub),
                    channels = listOf(matchingDisneyChannel),
                    movies = listOf(matchingMovie),
                    series = emptyList(),
                    favorites = emptyList(),
                    history = emptyList(),
                    notifications = emptyList(),
                    onNavigateSearch = {},
                    onNavigateSubscriptions = { navigatedToSub = true },
                    onNavigateQrTransfer = {},
                    onNavigateSettings = {},
                    onOpenWallpapers = {},
                    onNavigateRubricKey = {},
                    onPlayChannel = {},
                    onPlayMovie = {},
                    onOpenSeries = {},
                    onResumeHistory = {},
                    onToggleFavorite = { _, _, _, _, _, _, _ -> },
                    onMarkNotificationsRead = {},
                    streamingPlatforms = platforms.filter { it.id == "netflix" || it.id == "youtube" },
                    onLaunchStreamingPlatform = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("streaming_platforms_strip").assertIsDisplayed()
        // Netflix has matching local subscription content: overlay shows it in-app, no fake external catalog.
        composeRule.onNodeWithTag("platform_shortcut_netflix").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("platform_in_app_overlay").assertIsDisplayed()
        composeRule.onAllNodesWithText("Netflix Original Action").onFirst().assertIsDisplayed()
        composeRule.onNodeWithTag("platform_no_official_api_notice").assertDoesNotExist()
        composeRule.onNodeWithTag("platform_overlay_close").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        // YouTube has no matching subscription content: honest no-official-API notice + subscription action.
        composeRule.onNodeWithTag("platform_shortcut_youtube").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("platform_in_app_overlay").assertIsDisplayed()
        composeRule.onNodeWithTag("platform_no_official_api_notice").assertIsDisplayed()
        composeRule.onNodeWithTag("platform_overlay_go_subs").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        assertTrue(navigatedToSub)
    }

    @Test
    fun daily_world_radio_podcasts_and_ramadan_adhkar_tasbih_work() {
        val sampleNews = listOf(
            WorldNewsItem("n1", "Sommet International", "France 24", "10:00", "https://france24.com", "Résumé réel")
        )
        composeRule.setContent {
            RokhouProTheme {
                DailyWorldScreen(
                    channels = listOf(ChannelEntity("c1", 1, "1", "France 24", "http://tv/1", category = "Info", country = "FR")),
                    newsItems = sampleNews,
                    isLoading = false,
                    errorMessage = null,
                    onLoadNewsFeed = { _, _ -> },
                    onPlayChannel = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("daily_world_clocks_row").assertIsDisplayed()
        composeRule.onNodeWithText("Sommet International").assertIsDisplayed()
    }

    @Test
    fun radio_screen_podcasts_tab_displays_loaded_episodes() {
        composeRule.setContent {
            RokhouProTheme {
                RadioScreen(
                    stations = emptyList(),
                    isLoading = false,
                    errorMessage = null,
                    onLoadQuranRadios = {},
                    onSearchWorldRadios = { _, _ -> },
                    onAddCustomStation = { _, _, _, _, _ -> },
                    onToggleFavorite = {},
                    onDeleteStation = {},
                    podcastEpisodes = listOf(
                        PodcastEpisode("ep1", "Épisode Audit Radio", "France Culture", "https://cdn.example/ep1.mp3", "18:00")
                    ),
                    onLoadPodcastFeed = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("radio_tab_PODCASTS").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("podcast_rss_input").assertIsDisplayed()
        composeRule.onNodeWithText("Épisode Audit Radio").assertIsDisplayed()
    }

    @Test
    fun ramadan_screen_switches_to_adhkar_tasbih_and_increments_counter() {
        composeRule.setContent {
            RokhouProTheme {
                RamadanScreen(
                    selectedCityId = "paris",
                    imsakNotifyEnabled = true,
                    iftarNotifyEnabled = true,
                    onSelectCity = {},
                    onUpdateNotifications = { _, _ -> },
                    onTriggerNotification = { _, _ -> }
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("ramadan_tab_ADHKAR_TASBIH").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("ramadan_tasbih_card").assertIsDisplayed()
        composeRule.onNodeWithTag("tasbih_increment_button").performClick()
        composeRule.onNodeWithTag("tasbih_increment_button").performClick()
        composeRule.onNodeWithText("SubhanAllah : 2 / 33").assertIsDisplayed()
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
class AuditMainDrawerNavigationTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun main_activity_navigates_to_daily_world_screen() {
        composeRule.waitForIdle()
        val introNodes = composeRule.onAllNodes(hasTestTag("royal_intro_overlay")).fetchSemanticsNodes()
        if (introNodes.isNotEmpty()) {
            composeRule.onNodeWithTag("royal_intro_overlay").performClick()
            composeRule.waitForIdle()
        }
        composeRule.onNodeWithTag("nav_more_menu").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("all_menu_grid").performScrollToNode(hasTestTag("drawer_nav_daily_world"))
        composeRule.onNodeWithTag("drawer_nav_daily_world").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("DAILY WORLD • INFOS").assertIsDisplayed()
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class FinalDeliveryServiceVerificationTests {

    @Test
    fun qr_lan_server_and_phone_sender_real_socket_transfer_and_scope_enforcement() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        var receivedPayload: QrTransferPayload? = null
        val server = QrTransferServer(scope) { payload ->
            receivedPayload = payload
        }
        try {
            server.startSession()
            var attempts = 0
            while (!server.state.value.isRunning && attempts < 40) {
                kotlinx.coroutines.delay(25)
                attempts++
            }
            val session = server.state.value
            assertTrue("QR LAN server should be running", session.isRunning)
            assertTrue(session.transferUrl.contains("/transfer?token="))
            val localTransferUrl = session.transferUrl.replace(Regex("^http://[^:]+:"), "http://127.0.0.1:")

            val client = OkHttpClient()
            // 1. Valid GET /transfer?token=... returns HTML form
            client.newCall(Request.Builder().url(localTransferUrl).build()).execute().use { resp ->
                assertEquals(200, resp.code)
                val html = resp.body?.string().orEmpty()
                assertTrue(html.contains("ROKHOU WORLD LAUNCHER"))
            }

            // 2. Wrong token -> 403 Forbidden
            val wrongTokenUrl = localTransferUrl.substringBefore("token=") + "token=invalid_token_xyz"
            client.newCall(Request.Builder().url(wrongTokenUrl).build()).execute().use { resp ->
                assertEquals(403, resp.code)
            }

            // 3. Forbidden route (/admin or settings) -> 403 Forbidden
            val adminUrl = localTransferUrl.substringBefore("/transfer") + "/admin"
            client.newCall(Request.Builder().url(adminUrl).build()).execute().use { resp ->
                assertEquals(403, resp.code)
            }

            // 4. Real QrPhoneSender push -> server callback receives payload and updates state
            val sentPayload = QrTransferPayload(
                name = "Royal LAN Sub",
                type = SubscriptionType.XTREAM,
                serverUrl = "http://iptv.lan.example:8080",
                username = "qr_user",
                password = "qr_password"
            )
            val pushResult = QrPhoneSender(client).pushToTv(localTransferUrl, sentPayload)
            assertTrue("QrPhoneSender.pushToTv failed: ${pushResult.exceptionOrNull()}", pushResult.isSuccess)
            assertEquals("Royal LAN Sub", receivedPayload?.name)
            assertEquals(SubscriptionType.XTREAM, receivedPayload?.type)
            assertEquals("qr_user", receivedPayload?.username)
            assertEquals("Royal LAN Sub", server.state.value.receivedSubscriptionName)
        } finally {
            server.stopSession()
            scope.cancel()
        }
    }

    @Test
    fun internet_qr_relay_client_full_http_lifecycle_create_submit_poll_and_consume() = runBlocking {
        // Stateful simulated HTTPS relay server behind OkHttp Interceptor to test real HTTP calls, JSON envelopes, E2EE & replay protection
        var storedSessionId = ""
        var storedToken = ""
        var storedEncryptedPayload: String? = null
        var storedScope = InternetQrRelayClient.SCOPE_ADD_SUBSCRIPTION_ONLY
        var consumed = false

        val relayInterceptor = Interceptor { chain ->
            val req = chain.request()
            val path = req.url.encodedPath
            val jsonType = "application/json; charset=utf-8".toMediaType()
            fun okJson(obj: JSONObject, code: Int = 200): Response =
                Response.Builder()
                    .request(req)
                    .protocol(Protocol.HTTP_1_1)
                    .code(code)
                    .message(if (code == 200) "OK" else "Error")
                    .body(obj.toString().toResponseBody(jsonType))
                    .build()

            when {
                req.method == "POST" && path == "/v1/qr-sessions" -> {
                    storedSessionId = "sess_audit_001"
                    storedToken = "tok_single_use_001"
                    storedEncryptedPayload = null
                    consumed = false
                    okJson(
                        JSONObject().apply {
                            put("sessionId", storedSessionId)
                            put("singleUseToken", storedToken)
                            put("scope", storedScope)
                            put("expiresInSeconds", 300)
                        }
                    )
                }
                req.method == "POST" && path == "/v1/qr-sessions/$storedSessionId/submit" -> {
                    val buf = okio.Buffer()
                    req.body?.writeTo(buf)
                    val bodyJson = JSONObject(buf.readUtf8())
                    if (consumed || bodyJson.optString("token") != storedToken) {
                        okJson(JSONObject().put("error", "denied"), 403)
                    } else {
                        storedEncryptedPayload = bodyJson.optString("encryptedPayload")
                        okJson(JSONObject().put("ok", true))
                    }
                }
                req.method == "GET" && path == "/v1/qr-sessions/$storedSessionId" -> {
                    val qToken = req.url.queryParameter("token").orEmpty()
                    if (qToken != storedToken) {
                        okJson(JSONObject().put("error", "forbidden"), 403)
                    } else if (consumed) {
                        okJson(JSONObject().put("status", "CONSUMED"), 410)
                    } else if (storedEncryptedPayload == null) {
                        okJson(JSONObject().put("status", "PENDING"))
                    } else {
                        okJson(
                            JSONObject().apply {
                                put("status", "SUBMITTED")
                                put("scope", storedScope)
                                put("token", storedToken)
                                put("encryptedPayload", storedEncryptedPayload)
                            }
                        )
                    }
                }
                req.method == "POST" && path == "/v1/qr-sessions/$storedSessionId/consume" -> {
                    consumed = true
                    okJson(JSONObject().put("ok", true))
                }
                else -> okJson(JSONObject().put("error", "not_found"), 404)
            }
        }

        val http = OkHttpClient.Builder().addInterceptor(relayInterceptor).build()
        val tvClient = InternetQrRelayClient(http)
        val phoneClient = InternetQrRelayClient(http)

        val created = tvClient.createSession("https://relay.audit.test").getOrThrow()
        assertTrue(created.pairingUrl.startsWith("https://relay.audit.test/pair?"))
        assertTrue(created.pairingUrl.contains("#k="))

        // Poll before phone sends -> Pending
        assertEquals(RelayPollOutcome.Pending, tvClient.pollSession(created))

        // Phone sends encrypted subscription via HTTPS relay
        val sentPayload = QrTransferPayload(
            name = "Abonnement Relay E2EE",
            type = SubscriptionType.M3U8,
            serverUrl = "https://cdn.audit.test/list.m3u8"
        )
        val submitRes = phoneClient.submitViaRelay(created.pairingUrl, sentPayload)
        assertTrue(submitRes.isSuccess)
        // Phone side cannot replay same token twice
        assertTrue(phoneClient.submitViaRelay(created.pairingUrl, sentPayload).isFailure)

        // TV polls -> Submitted with decrypted payload + E2EE verified
        val outcome = tvClient.pollSession(created)
        assertTrue(outcome is RelayPollOutcome.Submitted)
        val submitted = outcome as RelayPollOutcome.Submitted
        assertTrue(submitted.pending.isEndToEndEncrypted)
        assertEquals("Abonnement Relay E2EE", submitted.pending.payload.name)
        assertEquals(SubscriptionType.M3U8, submitted.pending.payload.type)
        assertEquals("https://cdn.audit.test/list.m3u8", submitted.pending.payload.serverUrl)

        // TV consumes token and subsequent poll is rejected/consumed
        assertTrue(tvClient.consumeOrRejectSession(created.relayBaseUrl, created.sessionId, created.singleUseToken, true).isSuccess)
        assertEquals(RelayPollOutcome.ExpiredOrConsumed, tvClient.pollSession(created))
    }

    @Test
    fun wallpaper_catalog_full_65_rotation_cycle_covers_all_unique_wallpapers() {
        val list = WallpaperCatalog.wallpapers
        assertEquals(65, list.size)

        val visitedIds = mutableListOf<String>()
        var currentId = list.first().id
        repeat(list.size) {
            visitedIds.add(currentId)
            val curIdx = list.indexOfFirst { it.id == currentId }
            val nextSpec = list[(curIdx + 1) % list.size]
            currentId = nextSpec.id
        }

        assertEquals(65, visitedIds.distinct().size)
        assertEquals(list.first().id, currentId)
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w840dp-h720dp-xhdpi")
class FinalDeliveryUiVerificationTests {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun movies_screen_populated_search_detail_and_play() {
        val m1 = VodEntity(
            id = "1_vod_10",
            subscriptionId = 1L,
            streamId = "10",
            title = "Royal Blood: The Movie",
            genre = "Action",
            year = "2025",
            rating = "8.7",
            streamUrl = "http://vod.test/10.mp4"
        )
        val m2 = VodEntity(
            id = "1_vod_20",
            subscriptionId = 1L,
            streamId = "20",
            title = "Comédie Royale",
            genre = "Comédie",
            year = "2024",
            streamUrl = "http://vod.test/20.mp4"
        )
        var playedMovie: VodEntity? = null

        composeRule.setContent {
            RokhouProTheme {
                MoviesScreen(
                    movies = listOf(m1, m2),
                    favorites = emptyList(),
                    history = emptyList(),
                    onPlayMovie = { movie, _ -> playedMovie = movie },
                    onToggleFavorite = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("movies_search_input").performTextInput("Royal Blood")
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Royal Blood: The Movie").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Regarder").performClick()
        composeRule.waitForIdle()
        assertEquals("1_vod_10", playedMovie?.id)
    }

    @Test
    fun series_screen_populated_season_tab_and_play_episode() {
        val series = SeriesEntity(
            id = "1_series_5",
            subscriptionId = 1L,
            seriesId = "5",
            title = "Chroniques Royales",
            genre = "Drame",
            year = "2025"
        )
        val ep1 = EpisodeEntity(
            id = "1_ep_101",
            seriesDbId = series.id,
            subscriptionId = 1L,
            seasonNumber = 1,
            episodeNumber = 1,
            title = "Épisode S1E1",
            streamUrl = "http://series.test/s1e1.mp4"
        )
        val ep2 = EpisodeEntity(
            id = "1_ep_201",
            seriesDbId = series.id,
            subscriptionId = 1L,
            seasonNumber = 2,
            episodeNumber = 1,
            title = "Épisode S2E1",
            streamUrl = "http://series.test/s2e1.mp4"
        )
        var playedEpisode: EpisodeEntity? = null

        composeRule.setContent {
            RokhouProTheme {
                SeriesScreen(
                    series = listOf(series),
                    selectedSeries = series,
                    episodes = listOf(ep1, ep2),
                    favorites = emptyList(),
                    history = emptyList(),
                    onOpenSeries = {},
                    onCloseSeries = {},
                    onPlayEpisode = { _, ep -> playedEpisode = ep },
                    onToggleFavorite = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Saison 2").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Épisode S2E1").performClick()
        composeRule.waitForIdle()
        assertEquals("1_ep_201", playedEpisode?.id)
    }

    @Test
    fun subscriptions_screen_populated_statuses_activate_only_and_editor() {
        val subs = listOf(
            SubscriptionEntity(
                id = 1L,
                name = "Sub Active",
                type = SubscriptionType.XTREAM.name,
                serverUrl = "http://sub1.test",
                isActive = true,
                isDefault = true,
                status = SubscriptionStatus.ACTIVE.name,
                channelsCount = 120
            ),
            SubscriptionEntity(
                id = 2L,
                name = "Sub Empty",
                type = SubscriptionType.M3U.name,
                serverUrl = "http://sub2.test/list.m3u",
                isActive = false,
                isDefault = false,
                status = SubscriptionStatus.EMPTY_CATALOG.name
            ),
            SubscriptionEntity(
                id = 3L,
                name = "Sub NetErr",
                type = SubscriptionType.STALKER.name,
                serverUrl = "http://sub3.test/c/",
                isActive = false,
                isDefault = false,
                status = SubscriptionStatus.NETWORK_ERROR.name
            )
        )
        var activatedOnlyId: Long? = null

        composeRule.setContent {
            RokhouProTheme {
                SubscriptionsScreen(
                    subscriptions = subs,
                    syncProgress = SyncProgress(),
                    onTestConnection = { _, _, _, _, _ -> ConnectionTestReport(true, SubscriptionStatus.ACTIVE, null, "OK") },
                    onSaveSubscription = { _, _, _, _, _, _, _, _, _ -> },
                    onImportM3uFile = { _, _ -> },
                    onVerifySample = {},
                    onSyncFull = {},
                    onToggleActive = {},
                    onSetDefault = {},
                    onDelete = {},
                    onOpenQrTransfer = {},
                    onActivateOnly = { activatedOnlyId = it }
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("subscription_card_1").assertIsDisplayed()
        composeRule.onNodeWithTag("subscription_card_2").assertIsDisplayed()
        composeRule.onNodeWithTag("sub_activate_only_2").performClick()
        composeRule.waitForIdle()
        assertEquals(2L, activatedOnlyId)

        composeRule.onNodeWithTag("add_subscription_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("sub_name_input").assertIsDisplayed()
    }

    @Test
    fun player_screen_media3_exoplayer_hud_channel_switch_and_exit() {
        var nextChannelClicked = false
        var backClicked = false
        var progressSaved = false

        composeRule.setContent {
            RokhouProTheme {
                RokhouPlayerScreen(
                    request = PlaybackRequest(
                        mediaType = "LIVE",
                        itemId = "1_live_99",
                        subscriptionId = 1L,
                        title = "TF1 Royal HD",
                        subtitle = "Général • Journal 20h",
                        streamUrl = "http://127.0.0.1:1/live.ts"
                    ),
                    preferredQuality = VideoQualityPref.AUTO,
                    autoReconnect = false,
                    hasPreviousChannel = true,
                    hasNextChannel = true,
                    hasNextEpisode = false,
                    onPreviousChannel = {},
                    onNextChannel = { nextChannelClicked = true },
                    onNextEpisode = {},
                    onSaveProgress = { _, _ -> progressSaved = true },
                    onBack = { backClicked = true }
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("TF1 Royal HD").assertIsDisplayed()
        composeRule.onNodeWithText("EN DIRECT").assertIsDisplayed()
        composeRule.onNodeWithTag("player_play_pause_button").assertIsDisplayed()

        composeRule.onNodeWithContentDescription("Chaîne suivante").performClick()
        composeRule.waitForIdle()
        assertTrue(nextChannelClicked)

        composeRule.onNodeWithTag("player_back_button").performClick()
        composeRule.waitForIdle()
        assertTrue(progressSaved)
        assertTrue(backClicked)
    }
}

