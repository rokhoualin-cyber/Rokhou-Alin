package com.example

import android.content.Context
import android.net.Uri
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.HttpDataSource
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.data.iptv.M3uParser
import com.example.data.iptv.StalkerClient
import com.example.data.iptv.SubscriptionRepository
import com.example.data.iptv.XtreamClient
import com.example.data.local.CategoryEntity
import com.example.data.local.ChannelEntity
import com.example.data.local.EpisodeEntity
import com.example.data.local.RokhouDatabase
import com.example.data.local.SeriesEntity
import com.example.data.local.SubscriptionEntity
import com.example.data.local.SubscriptionStatus
import com.example.data.local.SubscriptionType
import com.example.data.local.VodEntity
import com.example.data.prefs.BackdropStyle
import com.example.data.services.InternetQrRelayClient
import com.example.data.services.QrSessionState
import com.example.data.services.QrTransferPayload
import com.example.data.services.RelayPollOutcome
import com.example.player.Media3Diagnostics
import com.example.ui.components.RubricVisualSpec
import com.example.ui.components.WallpaperCatalog
import com.example.ui.components.resolveBackdropDrawable
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.graphics.Color
import com.example.ui.screens.LiveTvScreen
import com.example.ui.screens.MoviesScreen
import com.example.ui.screens.QrTransferScreen
import com.example.ui.screens.SeriesScreen
import com.example.ui.theme.RokhouProTheme
import com.example.ui.theme.RoyalBluePrimary
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class RokhouRepairsVerificationTest {

    private lateinit var context: Context
    private lateinit var db: RokhouDatabase

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, RokhouDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun teardown() {
        db.close()
    }

    private fun makeResponse(
        req: Request,
        code: Int,
        body: String,
        contentType: String = "application/json; charset=utf-8"
    ): Response = Response.Builder()
        .request(req)
        .protocol(Protocol.HTTP_1_1)
        .code(code)
        .message(if (code in 200..299) "OK" else "HTTP $code")
        .header("Content-Type", contentType)
        .body(body.toResponseBody(contentType.toMediaType()))
        .build()

    @Test
    fun room_migration_3_to_4_creates_categories_table_and_preserves_subscriptions() = runBlocking {
        val dbName = "migration_v3_v4_test.db"
        context.deleteDatabase(dbName)
        val callback = object : SupportSQLiteOpenHelper.Callback(3) {
            override fun onCreate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `subscriptions` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `name` TEXT NOT NULL,
                        `type` TEXT NOT NULL,
                        `serverUrl` TEXT NOT NULL,
                        `username` TEXT NOT NULL,
                        `encryptedPassword` TEXT NOT NULL,
                        `macAddress` TEXT NOT NULL,
                        `extraParamsJson` TEXT NOT NULL,
                        `isActive` INTEGER NOT NULL,
                        `isDefault` INTEGER NOT NULL,
                        `status` TEXT NOT NULL,
                        `expiryStatus` TEXT NOT NULL DEFAULT 'UNKNOWN',
                        `expiryEpochSeconds` INTEGER,
                        `channelsCount` INTEGER NOT NULL,
                        `moviesCount` INTEGER NOT NULL,
                        `seriesCount` INTEGER NOT NULL,
                        `lastSyncAt` INTEGER NOT NULL,
                        `lastConnectedAt` INTEGER NOT NULL DEFAULT 0,
                        `lastValidatedAt` INTEGER NOT NULL DEFAULT 0,
                        `lastError` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE TABLE IF NOT EXISTS `channels` (`id` TEXT NOT NULL, `subscriptionId` INTEGER NOT NULL, `streamId` TEXT NOT NULL, `name` TEXT NOT NULL, `streamUrl` TEXT NOT NULL, `logoUrl` TEXT NOT NULL, `category` TEXT NOT NULL, `country` TEXT NOT NULL, `bouquet` TEXT NOT NULL, `epgChannelId` TEXT NOT NULL, `currentProgram` TEXT NOT NULL, `nextProgram` TEXT NOT NULL, `currentProgramTime` TEXT NOT NULL, `nextProgramTime` TEXT NOT NULL, `hasCatchup` INTEGER NOT NULL, `catchupDays` INTEGER NOT NULL, `catchupSourceTemplate` TEXT NOT NULL, `isSport` INTEGER NOT NULL, `isKids` INTEGER NOT NULL, `isAdult` INTEGER NOT NULL, `isAvailableVerified` INTEGER, `lastCheckedAt` INTEGER NOT NULL, PRIMARY KEY(`id`))")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_channels_subscriptionId` ON `channels` (`subscriptionId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_channels_category` ON `channels` (`category`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_channels_isSport` ON `channels` (`isSport`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_channels_isKids` ON `channels` (`isKids`)")
                db.execSQL("CREATE TABLE IF NOT EXISTS `vod_movies` (`id` TEXT NOT NULL, `subscriptionId` INTEGER NOT NULL, `streamId` TEXT NOT NULL, `title` TEXT NOT NULL, `description` TEXT NOT NULL, `genre` TEXT NOT NULL, `year` TEXT NOT NULL, `durationMinutes` INTEGER NOT NULL, `posterUrl` TEXT NOT NULL, `backdropUrl` TEXT NOT NULL, `streamUrl` TEXT NOT NULL, `containerExtension` TEXT NOT NULL, `rating` TEXT NOT NULL, `addedTimestamp` INTEGER NOT NULL, `isPopular` INTEGER NOT NULL, `isRecent` INTEGER NOT NULL, `isKids` INTEGER NOT NULL, `isAdult` INTEGER NOT NULL, PRIMARY KEY(`id`))")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_vod_movies_subscriptionId` ON `vod_movies` (`subscriptionId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_vod_movies_genre` ON `vod_movies` (`genre`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_vod_movies_isKids` ON `vod_movies` (`isKids`)")
                db.execSQL("CREATE TABLE IF NOT EXISTS `series_items` (`id` TEXT NOT NULL, `subscriptionId` INTEGER NOT NULL, `seriesId` TEXT NOT NULL, `title` TEXT NOT NULL, `summary` TEXT NOT NULL, `genre` TEXT NOT NULL, `year` TEXT NOT NULL, `posterUrl` TEXT NOT NULL, `backdropUrl` TEXT NOT NULL, `rating` TEXT NOT NULL, `lastModified` INTEGER NOT NULL, `isPopular` INTEGER NOT NULL, `isRecent` INTEGER NOT NULL, `isKids` INTEGER NOT NULL, `isAdult` INTEGER NOT NULL, PRIMARY KEY(`id`))")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_series_items_subscriptionId` ON `series_items` (`subscriptionId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_series_items_genre` ON `series_items` (`genre`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_series_items_isKids` ON `series_items` (`isKids`)")
                db.execSQL("CREATE TABLE IF NOT EXISTS `series_episodes` (`id` TEXT NOT NULL, `seriesDbId` TEXT NOT NULL, `subscriptionId` INTEGER NOT NULL, `seasonNumber` INTEGER NOT NULL, `episodeNumber` INTEGER NOT NULL, `title` TEXT NOT NULL, `summary` TEXT NOT NULL, `durationMinutes` INTEGER NOT NULL, `streamUrl` TEXT NOT NULL, `posterUrl` TEXT NOT NULL, PRIMARY KEY(`id`))")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_series_episodes_seriesDbId` ON `series_episodes` (`seriesDbId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_series_episodes_subscriptionId` ON `series_episodes` (`subscriptionId`)")
                db.execSQL("CREATE TABLE IF NOT EXISTS `epg_programs` (`id` TEXT NOT NULL, `subscriptionId` INTEGER NOT NULL, `channelStreamId` TEXT NOT NULL, `channelName` TEXT NOT NULL, `epgChannelId` TEXT NOT NULL, `title` TEXT NOT NULL, `description` TEXT NOT NULL, `startEpochSeconds` INTEGER NOT NULL, `endEpochSeconds` INTEGER NOT NULL, `hasArchive` INTEGER NOT NULL, `archiveUrl` TEXT NOT NULL, PRIMARY KEY(`id`))")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_epg_programs_subscriptionId` ON `epg_programs` (`subscriptionId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_epg_programs_channelStreamId` ON `epg_programs` (`channelStreamId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_epg_programs_hasArchive` ON `epg_programs` (`hasArchive`)")
                db.execSQL("CREATE TABLE IF NOT EXISTS `favorites` (`key` TEXT NOT NULL, `mediaType` TEXT NOT NULL, `itemId` TEXT NOT NULL, `subscriptionId` INTEGER NOT NULL, `title` TEXT NOT NULL, `subtitle` TEXT NOT NULL, `posterUrl` TEXT NOT NULL, `streamUrl` TEXT NOT NULL, `addedAt` INTEGER NOT NULL, PRIMARY KEY(`key`))")
                db.execSQL("CREATE TABLE IF NOT EXISTS `watch_history` (`key` TEXT NOT NULL, `mediaType` TEXT NOT NULL, `itemId` TEXT NOT NULL, `subscriptionId` INTEGER NOT NULL, `title` TEXT NOT NULL, `subtitle` TEXT NOT NULL, `posterUrl` TEXT NOT NULL, `streamUrl` TEXT NOT NULL, `positionMs` INTEGER NOT NULL, `durationMs` INTEGER NOT NULL, `seriesDbId` TEXT NOT NULL, `seasonNumber` INTEGER NOT NULL, `episodeNumber` INTEGER NOT NULL, `watchedAt` INTEGER NOT NULL, PRIMARY KEY(`key`))")
                db.execSQL("CREATE TABLE IF NOT EXISTS `license_records` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `planId` TEXT NOT NULL, `planName` TEXT NOT NULL, `licenseKey` TEXT NOT NULL, `status` TEXT NOT NULL, `devicesAllowed` INTEGER NOT NULL, `startAt` INTEGER NOT NULL, `endAt` INTEGER NOT NULL, `priceLabel` TEXT NOT NULL, `paymentProvider` TEXT NOT NULL, `receiptRef` TEXT NOT NULL, `createdAt` INTEGER NOT NULL)")
                db.execSQL("CREATE TABLE IF NOT EXISTS `diagnostic_logs` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `timestamp` INTEGER NOT NULL, `level` TEXT NOT NULL, `source` TEXT NOT NULL, `message` TEXT NOT NULL)")
                db.execSQL("CREATE TABLE IF NOT EXISTS `app_notifications` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `title` TEXT NOT NULL, `body` TEXT NOT NULL, `category` TEXT NOT NULL, `isRead` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL)")
                db.execSQL("CREATE TABLE IF NOT EXISTS `radio_stations` (`id` TEXT NOT NULL, `name` TEXT NOT NULL, `streamUrl` TEXT NOT NULL, `country` TEXT NOT NULL, `category` TEXT NOT NULL, `logoUrl` TEXT NOT NULL, `isQuranRadio` INTEGER NOT NULL, `isFavorite` INTEGER NOT NULL, `addedAt` INTEGER NOT NULL, PRIMARY KEY(`id`))")
                db.execSQL("CREATE TABLE IF NOT EXISTS `stremio_addons` (`addonId` TEXT NOT NULL, `name` TEXT NOT NULL, `version` TEXT NOT NULL, `description` TEXT NOT NULL, `manifestUrl` TEXT NOT NULL, `baseUrl` TEXT NOT NULL, `catalogsJson` TEXT NOT NULL, `typesCsv` TEXT NOT NULL, `addedAt` INTEGER NOT NULL, PRIMARY KEY(`addonId`))")
                db.execSQL(
                    """
                    INSERT INTO `subscriptions` (
                        `id`, `name`, `type`, `serverUrl`, `username`, `encryptedPassword`, `macAddress`, `extraParamsJson`,
                        `isActive`, `isDefault`, `status`, `expiryStatus`, `expiryEpochSeconds`,
                        `channelsCount`, `moviesCount`, `seriesCount`, `lastSyncAt`, `lastConnectedAt`, `lastValidatedAt`, `lastError`, `createdAt`
                    ) VALUES (
                        11, 'V3 Royal Sub', 'XTREAM', 'http://v3.test', 'usr', 'enc', '', '',
                        1, 1, 'ACTIVE', 'ACTIVE', NULL, 250, 40, 12, 0, 0, 0, '', 1000
                    )
                    """.trimIndent()
                )
            }

            override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
        }
        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(callback)
                .build()
        )
        helper.writableDatabase.close()

        val migrated = Room.databaseBuilder(context, RokhouDatabase::class.java, dbName)
            .addMigrations(
                RokhouDatabase.MIGRATION_1_2,
                RokhouDatabase.MIGRATION_2_3,
                RokhouDatabase.MIGRATION_3_4,
                RokhouDatabase.MIGRATION_4_5
            )
            .allowMainThreadQueries()
            .build()
        try {
            val sub = migrated.dao().getSubscriptionById(11L)
            assertNotNull(sub)
            assertEquals("V3 Royal Sub", sub!!.name)
            assertTrue(sub.showLive)
            assertTrue(sub.showMovies)
            assertTrue(sub.showSeries)

            migrated.dao().replaceCategoriesForSubscription(
                subId = 11L,
                mediaType = "LIVE",
                categories = listOf(
                    CategoryEntity("11_LIVE_1", 11L, "LIVE", "1", "Sport Royal", 0),
                    CategoryEntity("11_LIVE_2", 11L, "LIVE", "2", "Bouquet Vide", 1)
                )
            )
            val activeCats = migrated.dao().observeActiveCategories("LIVE").first()
            assertEquals(2, activeCats.size)
            assertEquals("Bouquet Vide", activeCats[1].name)
        } finally {
            migrated.close()
            context.deleteDatabase(dbName)
        }
    }

    @Test
    fun xtream_waf_html_403_vs_real_auth_403_ua_fallback_and_category_ids_array() = runBlocking {
        // 1. HTML Cloudflare/WAF 403 -> NETWORK_ERROR (not AUTH_FAILED)
        val wafHttp = OkHttpClient.Builder().addInterceptor { chain ->
            makeResponse(
                chain.request(),
                403,
                "<html><head><title>Just a moment...</title></head><body>Cloudflare</body></html>",
                "text/html"
            )
        }.build()
        val wafReport = XtreamClient(wafHttp).authenticate("http://panel.test", "u", "p")
        assertFalse(wafReport.ok)
        assertEquals(SubscriptionStatus.NETWORK_ERROR, wafReport.status)

        // 2. Real JSON 401 -> AUTH_FAILED
        val authHttp = OkHttpClient.Builder().addInterceptor { chain ->
            makeResponse(chain.request(), 401, """{"user_info":{"auth":0}}""")
        }.build()
        val authReport = XtreamClient(authHttp).authenticate("http://panel.test", "u", "bad")
        assertFalse(authReport.ok)
        assertEquals(SubscriptionStatus.AUTH_FAILED, authReport.status)

        // 3. UA fallback recovers from default UA 403 when VLC UA succeeds + category_ids array + relative icon URL
        val seenUas = mutableListOf<String>()
        val fallbackHttp = OkHttpClient.Builder().addInterceptor { chain ->
            val req = chain.request()
            val ua = req.header("User-Agent").orEmpty()
            seenUas.add(ua)
            if (ua.startsWith("RokhouDigitalPro")) {
                return@addInterceptor makeResponse(req, 403, "Blocked", "text/plain")
            }
            val action = req.url.queryParameter("action").orEmpty()
            val body = when (action) {
                "" -> """{"user_info":{"auth":1,"status":"Expired","exp_date":"1000000"},"server_info":{"url":"panel.test","port":"8080"}}"""
                "get_live_categories" -> """[{"category_id":"10","category_name":"FR Sport"},{"category_id":"99","category_name":"Empty Bouquet"}]"""
                "get_live_streams" -> """[{"stream_id":501,"name":"Canal Royal","category_ids":["10"],"stream_icon":"/logos/canal.png","tv_archive":1}]"""
                else -> "[]"
            }
            makeResponse(req, 200, body)
        }.build()

        val client = XtreamClient(fallbackHttp)
        val okAuth = client.authenticate("http://panel.test:8080", "u", "p")
        assertTrue("Expired Xtream account must remain allowed to connect", okAuth.ok)
        assertTrue("Should retry with fallback UA", seenUas.any { it.contains("VLC") })

        val repo = SubscriptionRepository(context, db.dao(), xtreamClient = client)
        val subId = repo.saveSubscription(
            name = "Xtream Repaired",
            type = SubscriptionType.XTREAM,
            serverUrl = "http://panel.test:8080",
            username = "u",
            password = "p"
        )
        val syncRes = repo.syncFull(subId)
        assertTrue("syncFull failed: ${syncRes.exceptionOrNull()}", syncRes.isSuccess)

        val channels = db.dao().observeActiveChannels(true).first()
        assertEquals(1, channels.size)
        assertEquals("FR Sport", channels.first().category)
        assertEquals("http://panel.test:8080/logos/canal.png", channels.first().logoUrl)

        val liveCats = db.dao().observeActiveCategories("LIVE").first()
        assertEquals(2, liveCats.size)
        assertTrue("Empty bouquet must be persisted", liveCats.any { it.name == "Empty Bouquet" })
    }

    @Test
    fun stalker_categories_and_create_link_playback_resolution_work() = runBlocking {
        var sawCreateLink = false
        var sawRefererHeader = false
        var sawCookieMac = false

        val stalkerHttp = OkHttpClient.Builder().addInterceptor { chain ->
            val req = chain.request()
            if (!req.header("Referer").isNullOrBlank()) sawRefererHeader = true
            if (req.header("Cookie").orEmpty().contains("mac=")) sawCookieMac = true
            val type = req.url.queryParameter("type")
            val action = req.url.queryParameter("action")
            val body = when {
                type == "stb" && action == "handshake" -> """{"js":{"token":"tok_stalker_99"}}"""
                type == "stb" && action == "get_profile" -> """{"js":{"status":"active"}}"""
                type == "itv" && action == "get_genres" -> """{"js":[{"id":"1","title":"Sport Live"},{"id":"2","title":"Bouquet Vide Stalker"}]}"""
                type == "vod" && action == "get_categories" -> """[{"id":"7","title":"Action 4K"}]"""
                type == "series" && action == "get_categories" -> """{"js":[{"id":"8","title":"Drames"}]}"""
                type == "itv" && action == "create_link" -> {
                    sawCreateLink = true
                    """{"js":{"cmd":"ffmpeg http://edge.stalker.test:8080/live/play.ts?token=abc"}}"""
                }
                else -> """{"js":{"data":[]}}"""
            }
            makeResponse(req, 200, body)
        }.build()

        val stalkerClient = StalkerClient(stalkerHttp)
        val cats = stalkerClient.fetchAllCategories("http://portal.test/c/", "00:1A:79:11:22:33", "tok_stalker_99")
        assertEquals("Sport Live", cats.first["1"])
        assertEquals("Bouquet Vide Stalker", cats.first["2"])
        assertEquals("Action 4K", cats.second["7"])
        assertEquals("Drames", cats.third["8"])

        val repo = SubscriptionRepository(context, db.dao(), stalkerClient = stalkerClient)
        val subId = repo.saveSubscription(
            name = "Stalker Repaired",
            type = SubscriptionType.STALKER,
            serverUrl = "http://portal.test/c/",
            macAddress = "00:1A:79:11:22:33",
            verifyBeforeSave = false
        )
        val (resolvedUrl, headers) = repo.resolvePlaybackTarget(subId, "ffmpeg http://localhost/ch/42", "LIVE")
        assertTrue(sawCreateLink)
        assertTrue(sawRefererHeader)
        assertTrue(sawCookieMac)
        assertEquals("http://edge.stalker.test:8080/live/play.ts?token=abc", resolvedUrl)
        assertTrue(headers.containsKey("Referer"))
        assertTrue(headers.containsKey("Cookie"))
        assertTrue(headers.containsKey("X-User-Agent"))
    }

    @Test
    fun m3u_streaming_chunked_persists_categories_and_ua_fallback_reachability() = runBlocking {
        val m3uBody = """
            #EXTM3U
            #EXTINF:-1 group-title="Sport",beIN Sports 1
            http://stream.test/bein1.m3u8
            #EXTINF:-1 group-title="Cinéma",Film Royal (2025)
            http://stream.test/film.mp4
            #EXTINF:-1 group-title="Séries",Série Royale S01E01
            http://stream.test/s01e01.mkv
        """.trimIndent()

        var reachAttempts = 0
        val http = OkHttpClient.Builder().addInterceptor { chain ->
            val req = chain.request()
            val ua = req.header("User-Agent").orEmpty()
            if (req.url.encodedPath.endsWith(".m3u")) {
                return@addInterceptor makeResponse(req, 200, m3uBody, "audio/x-mpegurl")
            }
            reachAttempts++
            if (ua.startsWith("RokhouDigitalPro")) {
                makeResponse(req, 403, "UA blocked", "text/plain")
            } else {
                makeResponse(req, 200, "", "video/mp2t")
            }
        }.build()

        val parser = M3uParser(http)
        val repo = SubscriptionRepository(context, db.dao(), m3uParser = parser)
        val subId = repo.saveSubscription(
            name = "M3U Streaming",
            type = SubscriptionType.M3U,
            serverUrl = "http://m3u.test/playlist.m3u",
            verifyBeforeSave = false
        )
        val syncRes = repo.syncFull(subId)
        assertTrue(syncRes.isSuccess)
        assertEquals(listOf("Sport"), db.dao().observeActiveCategories("LIVE").first().map { it.name })
        assertEquals(listOf("Cinéma"), db.dao().observeActiveCategories("VOD").first().map { it.name })
        assertEquals(listOf("Séries"), db.dao().observeActiveCategories("SERIES").first().map { it.name })

        assertTrue(parser.verifyStreamReachability("http://stream.test/bein1.m3u8"))
        assertTrue(reachAttempts >= 2)
    }

    @Test
    fun media3_diagnostics_mime_inference_ua_retry_and_french_messages() {
        assertEquals(MimeTypes.APPLICATION_M3U8, Media3Diagnostics.inferMediaMimeType("https://cdn.test/live/ch.m3u8?token=abc"))
        assertEquals(MimeTypes.APPLICATION_MPD, Media3Diagnostics.inferMediaMimeType("https://cdn.test/dash/manifest.mpd"))
        assertEquals(MimeTypes.VIDEO_MP4, Media3Diagnostics.inferMediaMimeType("https://cdn.test/vod/movie.mp4"))
        assertEquals(MimeTypes.VIDEO_MATROSKA, Media3Diagnostics.inferMediaMimeType("https://cdn.test/vod/ep.mkv"))
        assertEquals(MimeTypes.VIDEO_MP2T, Media3Diagnostics.inferMediaMimeType("https://cdn.test/live/101.ts"))
        assertNull(Media3Diagnostics.inferMediaMimeType("http://xtream.test:8080/user/pass/101"))

        val http403Cause = HttpDataSource.InvalidResponseCodeException(
            403,
            "Forbidden",
            null,
            emptyMap(),
            DataSpec(Uri.parse("http://stream.test/live.ts")),
            ByteArray(0)
        )
        val err403 = PlaybackException("HTTP 403", http403Cause, PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS)
        assertEquals(403, Media3Diagnostics.extractHttpStatusCode(err403))
        assertTrue(Media3Diagnostics.shouldRetryWithFallbackUserAgent(err403))
        assertTrue(Media3Diagnostics.formatPlayerErrorDiagnostic(err403).contains("403"))

        val timeoutErr = PlaybackException("Timeout", null, PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT)
        assertFalse(Media3Diagnostics.shouldRetryWithFallbackUserAgent(timeoutErr))
        assertTrue(Media3Diagnostics.formatPlayerErrorDiagnostic(timeoutErr).contains("Délai réseau"))
    }

    @Test
    fun internet_qr_poll_does_not_consume_token_before_explicit_confirmation() = runBlocking {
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
                    .message("OK")
                    .body(obj.toString().toResponseBody(jsonType))
                    .build()

            when {
                req.method == "POST" && path == "/v1/qr-sessions" ->
                    okJson(JSONObject().put("sessionId", "s1").put("singleUseToken", "t1").put("scope", InternetQrRelayClient.SCOPE_ADD_SUBSCRIPTION_ONLY).put("expiresInSeconds", 300))
                req.method == "GET" && path == "/v1/qr-sessions/s1" ->
                    if (consumed) okJson(JSONObject().put("status", "CONSUMED"), 410)
                    else okJson(
                        JSONObject().put("status", "SUBMITTED")
                            .put("scope", InternetQrRelayClient.SCOPE_ADD_SUBSCRIPTION_ONLY)
                            .put("token", "t1")
                            .put("payload", JSONObject().put("name", "QR Test").put("type", "M3U").put("serverUrl", "http://m3u.test/list.m3u"))
                    )
                req.method == "POST" && path == "/v1/qr-sessions/s1/consume" -> {
                    consumed = true
                    okJson(JSONObject().put("ok", true))
                }
                else -> okJson(JSONObject(), 404)
            }
        }
        val client = InternetQrRelayClient(OkHttpClient.Builder().addInterceptor(relayInterceptor).build())
        val created = client.createSession("https://relay.test").getOrThrow()

        // First poll returns Submitted and does NOT call server /consume yet
        assertTrue(client.pollSession(created) is RelayPollOutcome.Submitted)
        assertFalse("Server /consume must not be called during poll", consumed)

        // Local anti-replay rejects a second poll of the same single-use token, while server remains unconsumed
        assertEquals(RelayPollOutcome.ExpiredOrConsumed, client.pollSession(created))
        assertFalse(consumed)

        // Only after explicit consumeOrRejectSession is the server session marked consumed
        assertTrue(client.consumeOrRejectSession(created.relayBaseUrl, created.sessionId, created.singleUseToken, accepted = true).isSuccess)
        assertTrue(consumed)
    }

    @Test
    fun m3u_handles_commas_in_channel_titles_and_preserves_room_on_midstream_download_failure() = runBlocking {
        val m3uValid = """
            #EXTM3U
            #EXTINF:-1 tvg-id="cnn.int" group-title="Info, News",CNN, International HD
            http://stream.test/cnn.m3u8
        """.trimIndent()
        var failDownload = false
        val http = OkHttpClient.Builder().addInterceptor { chain ->
            val req = chain.request()
            if (failDownload) {
                makeResponse(req, 503, "Service Unavailable", "text/plain")
            } else {
                makeResponse(req, 200, m3uValid, "audio/x-mpegurl")
            }
        }.build()

        val parser = M3uParser(http, context)
        val repo = SubscriptionRepository(context, db.dao(), m3uParser = parser)
        val subId = repo.saveSubscription(
            name = "M3U Comma Test",
            type = SubscriptionType.M3U,
            serverUrl = "http://m3u.test/comma.m3u",
            verifyBeforeSave = false
        )
        assertTrue(repo.syncFull(subId).isSuccess)
        val initialChannels = db.dao().observeActiveChannels(true).first()
        assertEquals(1, initialChannels.size)
        assertEquals("CNN, International HD", initialChannels.first().name)
        assertEquals("Info, News", initialChannels.first().category)

        // Now simulate remote server error on re-sync: existing Room channels must NOT be wiped!
        failDownload = true
        val resync = repo.syncFull(subId)
        assertTrue(resync.isFailure)
        val afterFailChannels = db.dao().observeActiveChannels(true).first()
        assertEquals(1, afterFailChannels.size)
        assertEquals("CNN, International HD", afterFailChannels.first().name)
    }

    @Test
    fun xtream_retries_429_reports_402_reason_uses_direct_source_and_propagates_episode_errors() = runBlocking {
        var authCalls = 0
        val retryHttp = OkHttpClient.Builder().addInterceptor { chain ->
            val req = chain.request()
            val action = req.url.queryParameter("action").orEmpty()
            if (action.isBlank()) {
                authCalls++
                if (authCalls == 1) {
                    return@addInterceptor Response.Builder()
                        .request(req)
                        .protocol(Protocol.HTTP_1_1)
                        .code(429)
                        .message("Too Many Requests")
                        .header("Retry-After", "0")
                        .body("""{"message":"rate limit"}""".toResponseBody("application/json".toMediaType()))
                        .build()
                }
                return@addInterceptor makeResponse(
                    req,
                    200,
                    """{"user_info":{"auth":1,"status":"Active","exp_date":"2027-12-31 23:59:59"},"server_info":{"url":"panel.test","port":"8080"}}"""
                )
            }
            when (action) {
                "get_live_streams" -> makeResponse(
                    req,
                    200,
                    """[{"stream_id":10,"name":"Direct Channel","direct_source":"https://cdn.direct.test/live/ch10.m3u8"}]"""
                )
                "get_series_info" -> makeResponse(req, 500, """{"error":"series db offline"}""")
                else -> makeResponse(req, 200, "[]")
            }
        }.build()

        val client = XtreamClient(retryHttp)
        val auth = client.authenticate("http://panel.test:8080", "u", "p")
        assertTrue(auth.ok)
        assertEquals(2, authCalls)
        assertNotNull(auth.expiryEpochSeconds)

        val live = client.fetchLiveChannels(1L, "http://panel.test:8080", "u", "p", emptyMap())
        assertEquals(1, live.size)
        assertEquals("https://cdn.direct.test/live/ch10.m3u8", live.first().streamUrl)

        var episodeFailure: Throwable? = null
        try {
            client.fetchSeriesEpisodes(1L, "1_s_1", "99", "http://panel.test:8080", "u", "p")
        } catch (t: Throwable) {
            episodeFailure = t
        }
        assertNotNull("fetchSeriesEpisodes must propagate HTTP errors", episodeFailure)

        val http402 = OkHttpClient.Builder().addInterceptor { chain ->
            makeResponse(chain.request(), 402, """{"message":"Payment required on http://panel.test/player_api.php?token=secret123"}""")
        }.build()
        val res402 = XtreamClient(http402).authenticate("http://panel.test:8080", "u", "p")
        assertFalse(res402.ok)
        assertTrue(res402.serverMessage.contains("402"))
        assertTrue(res402.serverMessage.contains("Payment required"))
        assertFalse(res402.serverMessage.contains("secret123"))
    }

    @Test
    fun stalker_cookies_persist_pagination_stops_on_repeat_and_preserves_page1_on_page2_error() = runBlocking {
        var createLinkCookies = ""
        val stalkerHttp = OkHttpClient.Builder().addInterceptor { chain ->
            val req = chain.request()
            val type = req.url.queryParameter("type")
            val action = req.url.queryParameter("action")
            val page = req.url.queryParameter("p")?.toIntOrNull() ?: 1
            when {
                type == "stb" && action == "handshake" -> Response.Builder()
                    .request(req)
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .header("Set-Cookie", "PHPSESSID=sess_xyz; Path=/")
                    .body("""{"js":{"token":"tok_s1"}}""".toResponseBody("application/json".toMediaType()))
                    .build()
                type == "stb" && action == "get_profile" -> makeResponse(req, 200, """{"js":{"status":"active"}}""")
                type == "vod" && action == "get_ordered_list" && page == 1 ->
                    makeResponse(req, 200, """{"js":{"total_items":2,"data":[{"id":"m1","name":"Movie One","cmd":"ffmpeg http://edge.test/m1.mp4"}]}}""")
                type == "vod" && action == "get_ordered_list" && page == 2 ->
                    makeResponse(req, 500, "Server overload", "text/plain")
                type == "itv" && action == "get_ordered_list" ->
                    // Always echoes same channel regardless of page -> must break via repeated-page fingerprint
                    makeResponse(req, 200, """{"js":{"total_items":999,"data":[{"id":"c1","name":"Channel 1","cmd":"ffmpeg http://edge.test/c1.ts"}]}}""")
                type == "itv" && action == "create_link" -> {
                    createLinkCookies = req.header("Cookie").orEmpty()
                    makeResponse(req, 200, """{"js":{"cmd":"ffmpeg http://edge.test/live/c1.ts?tok=ok"}}""")
                }
                else -> makeResponse(req, 200, """{"js":{"data":[]}}""")
            }
        }.build()

        val client = StalkerClient(stalkerHttp)
        val movies = client.fetchVod(1L, "http://portal.test/c/", "00:1A:79:11:22:33", "tok_s1")
        assertEquals("Page 1 movies must be preserved if page 2 fails", 1, movies.size)
        assertEquals("Movie One", movies.first().title)

        val channels = client.fetchItvChannels(1L, "http://portal.test/c/", "00:1A:79:11:22:33", "tok_s1")
        assertEquals("Repeated page fingerprint must terminate pagination cleanly", 1, channels.size)

        val resolved = client.resolvePlayableTargetWithHeaders(
            portalUrl = "http://portal.test/c/",
            mac = "00:1A:79:11:22:33",
            rawCmd = "ffmpeg http://localhost/ch/1",
            mediaType = "LIVE"
        )
        assertTrue(createLinkCookies.contains("PHPSESSID=sess_xyz"))
        assertTrue(resolved.second["Cookie"].orEmpty().contains("PHPSESSID=sess_xyz"))
        assertEquals("http://edge.test/live/c1.ts?tok=ok", resolved.first)
    }

    @Test
    fun multi_subscription_sync_preserves_existing_active_subscriptions_and_media3_candidates() = runBlocking {
        val repo = SubscriptionRepository(context, db.dao())
        val sub1 = repo.saveSubscription(
            name = "Sub Un",
            type = SubscriptionType.M3U,
            serverUrl = "http://m3u.test/1.m3u",
            verifyBeforeSave = false
        )
        repo.activateAndSetDefaultPreservingOthers(sub1)

        val sub2 = repo.saveSubscription(
            name = "Sub Deux",
            type = SubscriptionType.M3U,
            serverUrl = "http://m3u.test/2.m3u",
            verifyBeforeSave = false
        )
        repo.activateAndSetDefaultPreservingOthers(sub2)

        val all = db.dao().observeSubscriptions().first()
        val s1 = all.first { it.id == sub1 }
        val s2 = all.first { it.id == sub2 }
        assertTrue("First active subscription must stay active when adding a second one", s1.isActive)
        assertTrue(s2.isActive)
        assertFalse(s1.isDefault)
        assertTrue(s2.isDefault)

        // Media3 stream candidate swapping + network connection failed retry
        val candidates = Media3Diagnostics.buildStreamCandidates("http://panel.test:8080/live/u/p/101.m3u8?token=x")
        assertEquals(
            listOf(
                "http://panel.test:8080/live/u/p/101.m3u8?token=x",
                "http://panel.test:8080/live/u/p/101.ts?token=x",
                "http://panel.test:8080/live/u/p/101?token=x"
            ),
            candidates
        )
        val netFailed = PlaybackException("Failed", null, PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED)
        assertTrue(Media3Diagnostics.shouldRetryWithStreamOrUserAgentFallback(netFailed))
        val timeoutErr = PlaybackException("Timeout", null, PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT)
        assertFalse(Media3Diagnostics.shouldRetryWithFallbackUserAgent(timeoutErr))
        assertFalse(Media3Diagnostics.shouldRetryWithStreamOrUserAgentFallback(timeoutErr))
    }

    @Test
    fun all_rubrics_and_five_new_section_backdrops_map_cleanly_across_catalog_and_chrome() {
        assertEquals(65, WallpaperCatalog.wallpapers.size)
        RubricVisualSpec.entries.forEach { spec ->
            assertTrue("Banner drawable missing for ${spec.key}", spec.bannerDrawableRes != 0)
            val resolved = resolveBackdropDrawable(BackdropStyle.AUTO_BY_RUBRIC, spec.key)
            assertNotNull("Chrome backdrop null for ${spec.key}", resolved)
            val catalogSpec = WallpaperCatalog.resolveForRubric(
                style = BackdropStyle.AUTO_BY_RUBRIC,
                selectedWallpaperId = "",
                activeRubricKey = spec.key
            )
            assertNotNull("Catalog spec drawable null for ${spec.key}", catalogSpec.drawableRes)
        }

        val expectedDedicated = mapOf(
            "DOCUMENTARY" to R.drawable.img_bg_documentary_1797594974313,
            "RADIO" to R.drawable.img_bg_radio_studio_1797594975360,
            "GAMES" to R.drawable.img_bg_games_arena_1797594973076,
            "DAILY_WORLD" to R.drawable.img_bg_daily_world_1797594976004,
            "RAMADAN" to R.drawable.img_bg_ramadan_night_1797594975257
        )
        expectedDedicated.forEach { (rubricKey, drawableId) ->
            assertEquals(drawableId, RubricVisualSpec.valueOf(rubricKey).bannerDrawableRes)
            assertEquals(drawableId, resolveBackdropDrawable(BackdropStyle.AUTO_BY_RUBRIC, rubricKey))
            assertEquals(
                drawableId,
                WallpaperCatalog.resolveForRubric(BackdropStyle.AUTO_BY_RUBRIC, "", rubricKey).drawableRes
            )
        }
    }

    @Test
    fun new_subscription_saved_without_test_auto_activates_as_default_while_preserving_existing() = runBlocking {
        val repo = SubscriptionRepository(context, db.dao())
        val firstId = repo.saveSubscription(
            name = "Premier Abonnement",
            type = SubscriptionType.M3U,
            serverUrl = "http://first.test/list.m3u",
            verifyBeforeSave = false,
            setDefault = true
        )
        val first = db.dao().getSubscriptionById(firstId)!!
        assertTrue("First new subscription must auto-activate", first.isActive)
        assertTrue("First new subscription must become default", first.isDefault)

        val secondId = repo.saveSubscription(
            name = "Deuxième Abonnement",
            type = SubscriptionType.M3U,
            serverUrl = "http://second.test/list.m3u",
            verifyBeforeSave = false,
            setDefault = true
        )
        val firstAfter = db.dao().getSubscriptionById(firstId)!!
        val secondAfter = db.dao().getSubscriptionById(secondId)!!
        assertTrue("Existing active subscription must stay active", firstAfter.isActive)
        assertFalse("Previous default shifts when new subscription becomes default", firstAfter.isDefault)
        assertTrue("Second new subscription must auto-activate", secondAfter.isActive)
        assertTrue("Second new subscription must become default", secondAfter.isDefault)
    }

    @Test
    fun all_28_app_destinations_are_preserved() {
        assertEquals(28, AppDestination.entries.size)
        val expected = setOf(
            "HOME", "AI_HUB", "LIVE_TV", "MOVIES", "SERIES", "SPORT", "KIDS", "REPLAY",
            "FAVORITES", "HISTORY", "SEARCH", "SUBSCRIPTIONS", "STORE",
            "SETTINGS", "SUPPORT", "QR_TRANSFER", "ADMIN", "WORLD",
            "DAILY_WORLD", "COUNTRIES", "RADIO", "QURAN", "RAMADAN",
            "GAMES", "DOCUMENTARY", "APPS", "DIAGNOSTICS", "FREE_CHANNELS"
        )
        assertEquals(expected, AppDestination.entries.map { it.name }.toSet())
    }

    @Test
    fun xtream_auth_recovers_from_ua_401_invisible_chars_boolean_auth_and_embedded_get_php_creds() = runBlocking {
        val seenRequests = mutableListOf<Pair<String, String>>() // ua to query
        val client = OkHttpClient.Builder()
            .addInterceptor { chain ->
                val req = chain.request()
                val ua = req.header("User-Agent").orEmpty()
                seenRequests.add(ua to req.url.toString())
                if (ua.startsWith("RokhouDigitalPro") || ua.startsWith("VLC")) {
                    makeResponse(req, 401, """{"error":"ua_blocked"}""")
                } else {
                    makeResponse(
                        req,
                        200,
                        """<br /><b>Notice</b>: php warning<br />{"user_info":{"auth":true,"status":"Active"}}""",
                        "text/html; charset=utf-8"
                    )
                }
            }
            .build()
        val xtream = XtreamClient(client)

        val res = xtream.authenticate(
            baseUrl = "http://panel.test:8080/get.php?username=u1&password=p1&type=m3u_plus\u200F",
            user = "  \u200E\uFEFF  ",
            pass = "\n\u200B"
        )
        assertTrue("Expected auth recovery on HTTP 401 UA fallback: ${res.serverMessage}", res.ok)
        assertEquals(SubscriptionStatus.UNKNOWN_EXPIRY, res.status)
        assertTrue("Expected initial UA attempt", seenRequests.any { it.first.startsWith("RokhouDigitalPro") })
        assertTrue("Expected IPTVSmartersPro retry", seenRequests.any { it.first.startsWith("IPTVSmartersPro") })
        val successUrl = seenRequests.last().second
        assertTrue("Expected extracted username u1 in $successUrl", successUrl.contains("username=u1"))
        assertTrue("Expected extracted password p1 in $successUrl", successUrl.contains("password=p1"))

        val dirtyRes = xtream.authenticate(
            baseUrl = "\u200Ehttp://panel.test:8080\u200F",
            user = "\u200Ealice\uFEFF\n",
            pass = " sec\u200Bret \r"
        )
        assertTrue(dirtyRes.ok)
        val dirtyUrl = seenRequests.last().second
        assertTrue("Expected sanitized username alice in $dirtyUrl", dirtyUrl.contains("username=alice"))
        assertTrue("Expected sanitized password secret in $dirtyUrl", dirtyUrl.contains("password=secret"))
        assertFalse(dirtyUrl.contains("%E2%80%8E"))
        assertFalse(dirtyUrl.contains("%EF%BB%BF"))
    }

    @Test
    fun m3u_streams_60000_channels_in_batches_without_truncation() = runBlocking {
        val sb = StringBuilder(60_000 * 80)
        sb.append("#EXTM3U\n")
        for (i in 1..60_000) {
            sb.append("#EXTINF:-1 group-title=\"Group ${i % 20}\",Channel $i\n")
            sb.append("http://stream.test/live/$i.ts\n")
            if (i == 100 || i == 25_000) {
                sb.append("#EXTINF:-1,Broken Entry With Bad Line\n")
                sb.append("NOT_A_VALID_URL\n")
            }
        }
        val bytes = sb.toString().toByteArray(Charsets.UTF_8)
        var batchedCount = 0
        var lastProgress = 0
        val counts = M3uParser().parseStreamChunked(
            subId = 99L,
            inputStream = bytes.inputStream(),
            batchSize = 2000,
            onProgress = { lastProgress = it }
        ) { batch ->
            batchedCount += batch.channels.size
        }
        assertEquals(60_000, counts.channelsCount)
        assertEquals(60_000, batchedCount)
        assertEquals(60_000, lastProgress)
    }

    @Test
    fun save_subscription_deduplicates_repeated_save_of_same_source() = runBlocking {
        val repo = SubscriptionRepository(context, db.dao())
        val firstId = repo.saveSubscription(
            name = "My Xtream",
            type = SubscriptionType.XTREAM,
            serverUrl = "http://dup.test:8080/",
            username = "user1",
            password = "pw1",
            verifyBeforeSave = false,
            setDefault = true
        )
        val secondId = repo.saveSubscription(
            name = "My Xtream Updated",
            type = SubscriptionType.XTREAM,
            serverUrl = "http://dup.test:8080",
            username = "user1",
            password = "",
            verifyBeforeSave = false,
            setDefault = true
        )
        assertEquals("Repeated save must update existing row instead of duplicating", firstId, secondId)
        assertEquals(1, db.dao().getAllSubscriptionsOnce().size)
    }

    @Test
    fun stalker_forwards_handshake_cookies_and_retries_401_ua() = runBlocking {
        var categoryCookieSeen = ""
        val catUserAgents = mutableListOf<String>()
        val client = OkHttpClient.Builder()
            .addInterceptor { chain ->
                val req = chain.request()
                val url = req.url.toString()
                val ua = req.header("User-Agent").orEmpty()
                when {
                    url.contains("action=handshake") -> Response.Builder()
                        .request(req)
                        .protocol(Protocol.HTTP_1_1)
                        .code(200)
                        .message("OK")
                        .header("Content-Type", "application/json")
                        .addHeader("Set-Cookie", "PHPSESSID=abc123; path=/")
                        .body("""{"js":{"token":"tok-1"}}""".toResponseBody("application/json".toMediaType()))
                        .build()

                    url.contains("action=get_profile") -> makeResponse(
                        req,
                        200,
                        """{"js":{"id":1,"status":0}}"""
                    )

                    url.contains("action=get_genres") -> {
                        catUserAgents.add(ua)
                        categoryCookieSeen = req.header("Cookie").orEmpty()
                        if (catUserAgents.size == 1) {
                            makeResponse(req, 401, """{"error":"ua_rejected"}""")
                        } else {
                            makeResponse(req, 200, """{"js":[{"id":"10","title":"Sport"}]}""")
                        }
                    }

                    else -> makeResponse(req, 200, """{"js":[]}""")
                }
            }
            .build()

        val stalker = StalkerClient(client)
        val handshake = stalker.handshakeAndProfile("http://portal.test/c/", "00:1A:79:11:22:33")
        assertTrue("Expected handshake ok: ${handshake.message}", handshake.ok)
        assertEquals("abc123", handshake.sessionCookies["PHPSESSID"])

        val cats = stalker.fetchAllCategories(
            portalUrl = "http://portal.test/c/",
            mac = "00:1A:79:11:22:33",
            token = handshake.token,
            initialCookies = handshake.sessionCookies
        )
        assertTrue("Expected PHPSESSID forwarded in Cookie header: $categoryCookieSeen", categoryCookieSeen.contains("PHPSESSID=abc123"))
        assertTrue("Expected UA retry after HTTP 401", catUserAgents.size >= 2)
        assertEquals("Sport", cats.first["10"])
    }

    @Test
    fun media3_retries_fallback_user_agent_and_stream_candidates_on_http_401() {
        val cause = HttpDataSource.InvalidResponseCodeException(
            401,
            "Unauthorized",
            null,
            emptyMap(),
            DataSpec(Uri.parse("http://tv.test/live/u/p/123.ts")),
            ByteArray(0)
        )
        val err401 = PlaybackException("HTTP 401", cause, PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS)
        assertTrue(Media3Diagnostics.shouldRetryWithFallbackUserAgent(err401))
        assertTrue(Media3Diagnostics.shouldRetryWithStreamOrUserAgentFallback(err401))
        assertTrue(com.example.player.PLAYER_FALLBACK_USER_AGENTS.first().startsWith("RokhouDigitalPro"))
        assertTrue(com.example.player.PLAYER_FALLBACK_USER_AGENTS.any { it.startsWith("IPTVSmartersPro") })
        val diag = Media3Diagnostics.formatPlayerErrorDiagnostic(err401)
        assertTrue("Expected 401 in diagnostic: $diag", diag.contains("401"))
    }

    @Test
    fun m3u_sync_full_uses_single_http_get_accepts_text_html_and_auto_activates() = runBlocking {
        var getCount = 0
        val playlistBody = """
            #EXTM3U
            #EXTINF:-1 tvg-id="bein1" group-title="Sport Royal",BeIN Sports 1 HD
            http://tv.test/live/bein1.ts
            #EXTINF:-1 group-title="Films",Movie Night
            http://vod.test/movies/night.mp4
        """.trimIndent()
        val http = OkHttpClient.Builder().addInterceptor { chain ->
            getCount++
            makeResponse(chain.request(), 200, playlistBody, "text/html; charset=utf-8")
        }.build()
        val repo = SubscriptionRepository(
            context = context,
            dao = db.dao(),
            m3uParser = M3uParser(http = http, appContext = context)
        )
        val subId = db.dao().insertSubscription(
            SubscriptionEntity(
                name = "SinglePass M3U",
                type = SubscriptionType.M3U.name,
                serverUrl = "http://panel.test/get.php?username=u1&password=p1&type=m3u_plus",
                isActive = false,
                isDefault = false
            )
        )
        val res = repo.syncFull(subId)
        assertTrue("Expected single-pass M3U sync success, got: ${res.exceptionOrNull()}", res.isSuccess)
        assertEquals("M3U syncFull must download the playlist only once", 1, getCount)
        val updated = db.dao().getSubscriptionById(subId)!!
        assertTrue("Synced subscription with content must auto-activate", updated.isActive)
        assertEquals(1, updated.channelsCount)
        assertEquals(1, updated.moviesCount)
        val activeChannels = db.dao().observeActiveChannels(true).first()
        assertEquals(1, activeChannels.size)
        assertEquals("BeIN Sports 1 HD", activeChannels.first().name)
    }

    @Test
    fun xtream_sync_full_forwards_embedded_get_php_credentials_and_auto_activates() = runBlocking {
        val seenMissingCreds = mutableListOf<String>()
        val http = OkHttpClient.Builder().addInterceptor { chain ->
            val req = chain.request()
            val u = req.url.queryParameter("username")
            val p = req.url.queryParameter("password")
            if (u != "embuser" || p != "embpass") {
                seenMissingCreds.add(req.url.toString())
                return@addInterceptor makeResponse(req, 401, """{"user_info":{"auth":0}}""")
            }
            val action = req.url.queryParameter("action").orEmpty()
            val body = when (action) {
                "" -> """{"user_info":{"auth":1,"status":"Active","exp_date":null,"allowed_output_formats":["ts"]}}"""
                "get_live_categories" -> """[{"category_id":"10","category_name":"News"}]"""
                "get_live_streams" -> """[{"stream_id":101,"name":"Royal News","category_id":"10"}]"""
                else -> "[]"
            }
            makeResponse(req, 200, body)
        }.build()
        val repo = SubscriptionRepository(
            context = context,
            dao = db.dao(),
            xtreamClient = XtreamClient(http)
        )
        val subId = db.dao().insertSubscription(
            SubscriptionEntity(
                name = "Embedded Xtream",
                type = SubscriptionType.XTREAM.name,
                serverUrl = "http://panel.test:8080/get.php?username=embuser&password=embpass&type=m3u_plus",
                username = "",
                encryptedPassword = "",
                isActive = false,
                isDefault = false
            )
        )
        val res = repo.syncFull(subId)
        assertTrue("Expected embedded Xtream syncFull success, got: ${res.exceptionOrNull()}", res.isSuccess)
        assertTrue("All Xtream calls must forward embedded creds, missing on: $seenMissingCreds", seenMissingCreds.isEmpty())
        val updated = db.dao().getSubscriptionById(subId)!!
        assertTrue("Synced Xtream subscription with content must auto-activate", updated.isActive)
        assertEquals(1, updated.channelsCount)
    }

    @Test
    fun stalker_handshake_falls_back_to_stalker_portal_endpoint_and_sanitizes_invisible_mac() = runBlocking {
        val seenPaths = mutableListOf<String>()
        val http = OkHttpClient.Builder().addInterceptor { chain ->
            val req = chain.request()
            val path = req.url.encodedPath
            seenPaths.add(path)
            if (path.contains("/stalker_portal/server/load.php")) {
                val action = req.url.queryParameter("action").orEmpty()
                val body = when (action) {
                    "handshake" -> """{"js":{"token":"tok-fallback-99"}}"""
                    "get_profile" -> """{"js":{"id":"7","status":1,"mac":"00:1A:79:11:22:33"}}"""
                    else -> """{"js":[]}"""
                }
                makeResponse(req, 200, body)
            } else {
                makeResponse(req, 404, "Not Found", "text/plain")
            }
        }.build()
        val client = StalkerClient(http)
        val res = client.handshakeAndProfile(
            portalUrl = "http://stb.test",
            mac = "\u200B00:1A:79: 11:22:33\u00A0"
        )
        assertTrue("Expected Stalker fallback handshake to succeed, got: ${res.message}", res.ok)
        assertEquals("tok-fallback-99", res.token)
        assertTrue(
            "Expected resolvedPortalUrl to use /stalker_portal/server/load.php, got: ${res.resolvedPortalUrl}",
            res.resolvedPortalUrl.contains("/stalker_portal/server/load.php")
        )
        assertTrue("Expected fallback probing across endpoints: $seenPaths", seenPaths.size >= 2)
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w840dp-h720dp-xhdpi")
class RokhouRepairsUiVerificationTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun live_movies_and_series_display_persisted_empty_categories_and_explicit_episode_play_button() {
        val emptyLiveCat = CategoryEntity("1_LIVE_99", 1L, "LIVE", "99", "Bouquet Vide Live", 0)
        val liveCh = ChannelEntity("1_live_1", 1L, "1", "TF1", "http://tv.test/1.ts", category = "Général")
        composeRule.setContent {
            RokhouProTheme {
                LiveTvScreen(
                    channels = listOf(liveCh),
                    subscriptions = emptyList(),
                    favorites = emptyList(),
                    persistedCategories = listOf(emptyLiveCat),
                    onPlayFullscreen = {},
                    onToggleFavorite = {},
                    onGoSubscriptions = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Bouquet Vide Live").assertIsDisplayed()
    }

    @Test
    fun movies_and_series_support_persisted_categories_and_explicit_lire_button() {
        val emptyMovieCat = CategoryEntity("1_VOD_55", 1L, "VOD", "55", "Bouquet Vide VOD", 0)
        val movie = VodEntity("1_vod_1", 1L, "1", "Film Royal", genre = "Action", streamUrl = "http://vod.test/1.mp4")
        composeRule.setContent {
            RokhouProTheme {
                MoviesScreen(
                    movies = listOf(movie),
                    persistedCategories = listOf(emptyMovieCat),
                    favorites = emptyList(),
                    history = emptyList(),
                    onPlayMovie = { _, _ -> },
                    onToggleFavorite = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("movies_toggle_filters_chip").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Bouquet Vide VOD").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Aucun film dans « Bouquet Vide VOD »").assertIsDisplayed()
        composeRule.onNodeWithText("Réinitialiser les filtres").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Film Royal").assertIsDisplayed()
    }

    @Test
    fun series_explicit_lire_button_triggers_episode_playback() {
        val series = SeriesEntity("1_s_1", 1L, "1", "Série Test", genre = "Drame")
        val ep = EpisodeEntity("1_ep_1", "1_s_1", 1L, 1, 1, "Pilote", streamUrl = "http://vod.test/ep1.mp4")
        var playedId: String? = null
        composeRule.setContent {
            RokhouProTheme {
                SeriesScreen(
                    series = listOf(series),
                    selectedSeries = series,
                    episodes = listOf(ep),
                    favorites = emptyList(),
                    history = emptyList(),
                    onOpenSeries = {},
                    onCloseSeries = {},
                    onPlayEpisode = { _, e -> playedId = e.id },
                    onToggleFavorite = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("episode_play_button_1_ep_1").performClick()
        composeRule.waitForIdle()
        assertEquals("1_ep_1", playedId)
    }

    @Test
    fun qr_transfer_receiver_shows_recovery_cta_when_lan_token_consumed() {
        var restarted = false
        composeRule.setContent {
            RokhouProTheme {
                QrTransferScreen(
                    sessionState = QrSessionState(
                        isRunning = true,
                        transferUrl = "http://192.168.1.25:8080/transfer?token=usedtok",
                        sessionToken = "usedtok",
                        receivedSubscriptionName = "Royal VIP"
                    ),
                    onStartReceiver = { restarted = true },
                    onStopReceiver = {},
                    onSendToTv = { _, _ -> }
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription("QR Code Transfert LAN").assertDoesNotExist()
        composeRule.onNodeWithText("Générer un nouveau QR").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        assertTrue(restarted)
    }

    @Test
    fun luminous_royal_blue_theme_excludes_black_and_crimson_backgrounds() {
        var primary = Color.Unspecified
        var background = Color.Unspecified
        var surface = Color.Unspecified
        composeRule.setContent {
            RokhouProTheme(isLightIvoryTheme = false) {
                primary = MaterialTheme.colorScheme.primary
                background = MaterialTheme.colorScheme.background
                surface = MaterialTheme.colorScheme.surface
            }
        }
        composeRule.waitForIdle()
        assertEquals(RoyalBluePrimary, primary)
        val forbidden = setOf(
            Color(0xFF000000),
            Color(0xFF07080D),
            Color(0xFF0D0F16),
            Color(0xFFA50021),
            Color(0xFF7A091F),
            Color(0xFFC81336)
        )
        assertFalse("Background must not be black or dark red", forbidden.contains(background))
        assertFalse("Surface must not be black or dark red", forbidden.contains(surface))
        assertFalse("Primary must not be dark red or black", forbidden.contains(primary))
    }
}
