package com.example

import android.content.Context
import android.net.Uri
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.data.iptv.M3uParser
import com.example.data.iptv.StalkerClient
import com.example.data.iptv.SubscriptionRepository
import com.example.data.iptv.XtreamClient
import com.example.data.iptv.redactSensitiveCredentials
import com.example.data.local.ChannelEntity
import com.example.data.local.ExpiryStatus
import com.example.data.local.FavoriteEntity
import com.example.data.local.HistoryEntity
import com.example.data.local.RokhouDatabase
import com.example.data.local.SubscriptionEntity
import com.example.data.local.SubscriptionStatus
import com.example.data.local.SubscriptionType
import com.example.data.prefs.UserPreferencesRepository
import com.example.data.services.BackupManager
import com.example.data.services.QrPhoneSender
import com.example.data.services.QrTransferPayload
import com.example.data.services.QrTransferServer
import com.example.security.BackupCrypto
import com.example.security.CredentialVault
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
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
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.concurrent.atomic.AtomicInteger
import javax.net.ssl.SSLException

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class SubscriptionForensicMatrixTest {

    private lateinit var context: Context
    private lateinit var db: RokhouDatabase

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences("rokhou_subscriptions", Context.MODE_PRIVATE).edit().clear().commit()
        db = Room.inMemoryDatabaseBuilder(context, RokhouDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun teardown() {
        db.close()
    }

    private fun jsonResponse(req: Request, code: Int, body: String, contentType: String = "application/json; charset=utf-8"): Response =
        Response.Builder()
            .request(req)
            .protocol(Protocol.HTTP_1_1)
            .code(code)
            .message(if (code in 200..299) "OK" else "Err")
            .header("Content-Type", contentType)
            .body(body.toResponseBody(contentType.toMediaType()))
            .build()

    @Test
    fun xtream_valid_auth_special_chars_and_server_info() = runBlocking {
        var capturedUser: String? = null
        var capturedPass: String? = null
        val futureEpoch = (System.currentTimeMillis() / 1000L) + 86400L * 30L
        val http = OkHttpClient.Builder().addInterceptor { chain ->
            val req = chain.request()
            capturedUser = req.url.queryParameter("username")
            capturedPass = req.url.queryParameter("password")
            val body = """
                {
                  "user_info": {
                    "auth": 1,
                    "status": "Active",
                    "exp_date": "$futureEpoch",
                    "active_cons": "1",
                    "max_connections": "3",
                    "allowed_output_formats": ["m3u8", "ts"]
                  },
                  "server_info": {
                    "url": "cdn.royal.test",
                    "port": "8080",
                    "server_protocol": "http",
                    "timezone": "Europe/Paris"
                  }
                }
            """.trimIndent()
            jsonResponse(req, 200, body)
        }.build()

        val client = XtreamClient(http)
        val specialUser = "ali+vip@rokhou"
        val specialPass = "p@ss&w=0 rd#1"
        val res = client.authenticate("http://panel.royal.test:8080/player_api.php", specialUser, specialPass)

        assertTrue(res.ok)
        assertEquals(SubscriptionStatus.ACTIVE, res.status)
        assertEquals(ExpiryStatus.ACTIVE, res.expiryStatus)
        assertEquals(futureEpoch, res.expiryEpochSeconds)
        assertEquals(specialUser, capturedUser)
        assertEquals(specialPass, capturedPass)
        assertEquals("cdn.royal.test", res.serverHost)
        assertEquals("http", res.serverProtocol)
        assertEquals("8080", res.serverPort)
        assertEquals("Europe/Paris", res.serverTimezone)
        assertEquals("m3u8", res.preferredLiveExtension)
    }

    @Test
    fun xtream_invalid_disabled_and_banned_accounts_rejected() = runBlocking {
        val payloads = listOf(
            """{"user_info":{"auth":0,"status":"Active","message":"Bad password"}}""",
            """{"user_info":{"auth":1,"status":"Disabled"}}""",
            """{"user_info":{"auth":1,"status":"Banned"}}"""
        )
        for (json in payloads) {
            val http = OkHttpClient.Builder().addInterceptor { chain ->
                jsonResponse(chain.request(), 200, json)
            }.build()
            val res = XtreamClient(http).authenticate("http://panel.royal.test", "u", "p")
            assertFalse("Expected auth failure for $json", res.ok)
            assertEquals(SubscriptionStatus.AUTH_FAILED, res.status)
            assertEquals(ExpiryStatus.REJECTED, res.expiryStatus)
        }
    }

    @Test
    fun xtream_expiry_matrix_treats_missing_null_zero_unlimited_invalid_as_unknown_and_ok() = runBlocking {
        val unknownExpValues = listOf(null, "", "null", "0", "-1", "unlimited", "infinite", "not-a-timestamp")
        for (expVal in unknownExpValues) {
            val expField = if (expVal == null) "" else """"exp_date": "$expVal","""
            val body = """{"user_info":{"auth":1,"status":"Active",$expField"allowed_output_formats":["m3u8"]}}"""
            val http = OkHttpClient.Builder().addInterceptor { chain ->
                jsonResponse(chain.request(), 200, body)
            }.build()
            val res = XtreamClient(http).authenticate("http://panel.test", "u", "p")
            assertTrue("Expected ok=true when exp_date=$expVal", res.ok)
            assertEquals(SubscriptionStatus.UNKNOWN_EXPIRY, res.status)
            assertEquals(ExpiryStatus.UNKNOWN, res.expiryStatus)
            assertNull(res.expiryEpochSeconds)
        }

        // Confirmed past timestamp -> EXPIRED metadata, non-blocking ok=true
        val pastHttp = OkHttpClient.Builder().addInterceptor { chain ->
            jsonResponse(chain.request(), 200, """{"user_info":{"auth":1,"status":"Active","exp_date":"100000"}}""")
        }.build()
        val pastRes = XtreamClient(pastHttp).authenticate("http://panel.test", "u", "p")
        assertTrue(pastRes.ok)
        assertEquals(SubscriptionStatus.EXPIRED, pastRes.status)
        assertEquals(ExpiryStatus.EXPIRED, pastRes.expiryStatus)
    }

    @Test
    fun http_error_diagnostics_and_network_tls_dns_failures() = runBlocking {
        suspend fun probeHttp(code: Int, body: String = "", contentType: String = "application/json") =
            XtreamClient(
                OkHttpClient.Builder().addInterceptor { chain ->
                    jsonResponse(chain.request(), code, body, contentType)
                }.build()
            ).authenticate("http://panel.test", "u", "p")

        assertEquals(SubscriptionStatus.AUTH_FAILED, probeHttp(401).status)
        assertEquals(SubscriptionStatus.AUTH_FAILED, probeHttp(402).status)
        assertEquals(SubscriptionStatus.AUTH_FAILED, probeHttp(403).status)
        assertEquals(SubscriptionStatus.ERROR, probeHttp(404).status)
        assertEquals(SubscriptionStatus.NETWORK_ERROR, probeHttp(429).status)
        assertEquals(SubscriptionStatus.NETWORK_ERROR, probeHttp(500).status)
        assertEquals(SubscriptionStatus.NETWORK_ERROR, probeHttp(884).status)
        assertTrue(probeHttp(884).serverMessage.contains("884"))
        assertEquals(SubscriptionStatus.ERROR, probeHttp(204).status)
        val htmlRes = probeHttp(200, "<!doctype html><html><body>Login</body></html>", "text/html")
        assertFalse(htmlRes.ok)
        assertEquals(SubscriptionStatus.ERROR, htmlRes.status)

        // DNS, TLS, and Timeout retry exhaustion
        val dnsClient = XtreamClient(OkHttpClient.Builder().addInterceptor { throw UnknownHostException("missing.host") }.build())
        assertEquals(SubscriptionStatus.UNREACHABLE, dnsClient.authenticate("http://missing.host", "u", "p").status)

        val tlsClient = XtreamClient(OkHttpClient.Builder().addInterceptor { throw SSLException("cert failed") }.build())
        assertEquals(SubscriptionStatus.NETWORK_ERROR, tlsClient.authenticate("https://badcert.test", "u", "p").status)

        val attempts = AtomicInteger(0)
        val timeoutRetryClient = XtreamClient(OkHttpClient.Builder().addInterceptor {
            attempts.incrementAndGet()
            throw SocketTimeoutException("read timed out")
        }.build())
        val timeoutRes = timeoutRetryClient.authenticate("http://slow.test", "u", "p")
        assertEquals(SubscriptionStatus.UNREACHABLE, timeoutRes.status)
        assertEquals(3, attempts.get())
    }

    @Test
    fun m3u_empty_malformed_html_relative_url_and_category_first_classification() = runBlocking {
        // HTML returned instead of M3U
        val htmlHttp = OkHttpClient.Builder().addInterceptor { chain ->
            jsonResponse(chain.request(), 200, "<html><body>Portal Login</body></html>", "text/html")
        }.build()
        val (okHtml, statusHtml, _) = M3uParser(htmlHttp).testM3uUrlDetailed("http://m3u.test/list.m3u")
        assertFalse(okHtml)
        assertEquals(SubscriptionStatus.ERROR, statusHtml)

        // Relative URL + category-first Sport/Kids rules
        val playlistBody = """
            #EXTM3U
            #EXTINF:-1 group-title="Sports HD",beIN Sport 1
            live/bein1.m3u8
            #EXTINF:-1 group-title="Actualités News",Sport Tonight Debate
            http://cdn.test/news/debate.m3u8
            #EXTINF:-1 group-title="Jeunesse",Dessins Animés HD
            /vod/cartoon.mp4
        """.trimIndent()
        val playlistHttp = OkHttpClient.Builder().addInterceptor { chain ->
            jsonResponse(chain.request(), 200, playlistBody, "audio/x-mpegurl")
        }.build()
        val parsed = M3uParser(playlistHttp).parseFromUrl(1L, "http://host.test:8080/playlists/list.m3u")
        assertEquals(2, parsed.channels.size)
        assertEquals(1, parsed.movies.size)

        val bein = parsed.channels.first { it.name == "beIN Sport 1" }
        assertTrue(bein.isSport)
        assertEquals("http://host.test:8080/playlists/live/bein1.m3u8", bein.streamUrl)

        val newsDebate = parsed.channels.first { it.name == "Sport Tonight Debate" }
        assertFalse("Category 'Actualités News' must take priority over 'Sport' in title", newsDebate.isSport)

        val kidsVod = parsed.movies.first()
        assertTrue(kidsVod.isKids)
        assertEquals("http://host.test:8080/vod/cartoon.mp4", kidsVod.streamUrl)
    }

    @Test
    fun m3u_60000_entries_chunked_streaming_import_without_truncation() = runBlocking {
        val sb = StringBuilder("#EXTM3U\n")
        for (i in 1..60_000) {
            sb.append("#EXTINF:-1 group-title=\"MassBouquet\",Channel ").append(i).append('\n')
            sb.append("http://cdn.mass.test/live/").append(i).append(".ts\n")
        }
        val m3uBytes = sb.toString().toByteArray(Charsets.UTF_8)
        val http = OkHttpClient.Builder().addInterceptor { chain ->
            Response.Builder()
                .request(chain.request())
                .protocol(Protocol.HTTP_1_1)
                .code(200)
                .message("OK")
                .header("Content-Type", "application/x-mpegurl")
                .body(m3uBytes.toResponseBody("application/x-mpegurl".toMediaType()))
                .build()
        }.build()

        val repo = SubscriptionRepository(context, db.dao(), m3uParser = M3uParser(http))
        val subId = repo.saveSubscription(
            name = "Large 60k Playlist",
            type = SubscriptionType.M3U,
            serverUrl = "http://cdn.mass.test/huge.m3u"
        )
        val syncRes = repo.syncFull(subId)
        assertTrue("Expected 60k sync success, got ${syncRes.exceptionOrNull()}", syncRes.isSuccess)

        val savedSub = db.dao().getSubscriptionById(subId)!!
        assertEquals(60_000, savedSub.channelsCount)
        assertEquals(60_000, db.dao().countActiveChannels(includeAdult = true))
        assertEquals(60_000, db.dao().countChannelsForSubscription(subId))
        val activeChannels = db.dao().observeActiveChannels(includeAdult = true).first()
        assertEquals(10_000, activeChannels.size)
    }

    @Test
    fun stalker_handshake_blocked_auth_mac_normalization_and_mid_sync_token_refresh() = runBlocking {
        val stalkerClient = StalkerClient()
        assertEquals("00:1A:79:AA:BB:CC", stalkerClient.normalizeMacAddress("001a79aabbcc"))
        assertEquals("00:1A:79:11:22:33", stalkerClient.normalizeMacAddress("00-1a-79-11-22-33"))
        assertFalse(stalkerClient.isValidMacAddress("invalid-mac"))

        // Blocked Stalker account -> AUTH_FAILED & REJECTED
        val blockedHttp = OkHttpClient.Builder().addInterceptor { chain ->
            val url = chain.request().url.toString()
            when {
                url.contains("action=handshake") -> jsonResponse(chain.request(), 200, """{"js":{"token":"tok_blk"}}""")
                url.contains("action=get_profile") -> jsonResponse(chain.request(), 200, """{"js":{"blocked":1}}""")
                else -> jsonResponse(chain.request(), 404, "{}")
            }
        }.build()
        val blockedRes = StalkerClient(blockedHttp).handshakeAndProfile("http://portal.test/c/", "001a79aabbcc")
        assertFalse(blockedRes.ok)
        assertEquals(SubscriptionStatus.AUTH_FAILED, blockedRes.status)
        assertEquals(ExpiryStatus.REJECTED, blockedRes.expiryStatus)

        // Mid-sync token expiration -> automatic handshake refresh retry succeeds
        val handshakeCount = AtomicInteger(0)
        var itvAttempts = 0
        val refreshHttp = OkHttpClient.Builder().addInterceptor { chain ->
            val req = chain.request()
            val url = req.url.toString()
            val authHeader = req.header("Authorization").orEmpty()
            when {
                url.contains("action=handshake") -> {
                    val count = handshakeCount.incrementAndGet()
                    jsonResponse(req, 200, """{"js":{"token":"tok_$count"}}""")
                }
                url.contains("action=get_profile") -> jsonResponse(req, 200, """{"js":{"blocked":0,"expire_billing_date":""}}""")
                url.contains("action=get_genres") -> jsonResponse(req, 200, """{"js":[{"id":"10","title":"Sport Live"}]}""")
                url.contains("type=itv") && url.contains("action=get_all_channels") -> {
                    itvAttempts++
                    if (itvAttempts == 1 && authHeader == "Bearer tok_1") {
                        jsonResponse(req, 401, """{"error":"expired token"}""")
                    } else {
                        jsonResponse(
                            req,
                            200,
                            """{"js":{"data":[{"id":"99","name":"Canal Stalker","tv_genre_id":"10","cmd":"ffrt http://stream.test/99.ts"}]}}"""
                        )
                    }
                }
                url.contains("type=vod") -> jsonResponse(req, 200, """{"js":{"total_items":0,"data":[]}}""")
                url.contains("type=series") -> jsonResponse(req, 200, """{"js":{"total_items":0,"data":[]}}""")
                else -> jsonResponse(req, 200, """{"js":[]}""")
            }
        }.build()

        val repo = SubscriptionRepository(context, db.dao(), stalkerClient = StalkerClient(refreshHttp))
        val subId = repo.saveSubscription(
            name = "Stalker Refresh Test",
            type = SubscriptionType.STALKER,
            serverUrl = "http://stalker.refresh.test/c/",
            macAddress = "001a79aabbcc"
        )
        val syncRes = repo.syncFull(subId)
        assertTrue("Expected Stalker mid-sync refresh to succeed, got ${syncRes.exceptionOrNull()}", syncRes.isSuccess)
        assertTrue("Expected at least 2 handshakes due to mid-sync 401", handshakeCount.get() >= 2)
        val syncedSub = db.dao().getSubscriptionById(subId)!!
        assertEquals("00:1A:79:AA:BB:CC", syncedSub.macAddress)
        assertEquals(1, syncedSub.channelsCount)
    }

    @Test
    fun duplicate_detection_failed_sub_preservation_and_legacy_prefs_migration() = runBlocking {
        // Seed legacy SharedPreferences before repository calls migrateLegacySharedPreferencesIfNeeded
        val legacyArray = JSONArray().apply {
            put(
                JSONObject().apply {
                    put("name", "Legacy Xtream")
                    put("type", "XTREAM")
                    put("serverUrl", "http://legacy.iptv.test:8080")
                    put("username", "legacy_user")
                    put("password", "legacy_secret")
                }
            )
            // Corrupted entry without serverUrl must be safely skipped
            put(JSONObject().apply { put("name", "Broken Legacy") })
        }
        context.getSharedPreferences("rokhou_subscriptions", Context.MODE_PRIVATE)
            .edit()
            .putBoolean("migrated_to_room", false)
            .putString("subscriptions", legacyArray.toString())
            .commit()

        val okOrFailHttp = OkHttpClient.Builder().addInterceptor { chain ->
            val url = chain.request().url.toString()
            if (url.contains("bad.provider")) {
                jsonResponse(chain.request(), 401, "{}")
            } else {
                jsonResponse(chain.request(), 200, """{"user_info":{"auth":1,"status":"Active"}}""")
            }
        }.build()

        val repo = SubscriptionRepository(context, db.dao(), xtreamClient = XtreamClient(okOrFailHttp))
        repo.migrateLegacySharedPreferencesIfNeeded()

        val afterMigrate = db.dao().getAllSubscriptionsOnce()
        assertEquals(1, afterMigrate.size)
        val legacySub = afterMigrate.first()
        assertEquals("Legacy Xtream", legacySub.name)
        assertTrue(legacySub.isActive)
        assertEquals("legacy_secret", CredentialVault.decrypt(legacySub.encryptedPassword))

        // Duplicate detection checks normalized host + username
        val dup = repo.findDuplicateSubscription(SubscriptionType.XTREAM, "http://legacy.iptv.test:8080/player_api.php", "legacy_user", "")
        assertNotNull(dup)
        assertEquals(legacySub.id, dup!!.id)

        // Saving a brand-new failing subscription must NOT deactivate the existing working subscription
        val failedId = repo.saveSubscription(
            name = "Broken New Sub",
            type = SubscriptionType.XTREAM,
            serverUrl = "http://bad.provider.test:8080",
            username = "wrong",
            password = "wrong"
        )
        val reloadedLegacy = db.dao().getSubscriptionById(legacySub.id)!!
        val reloadedFailed = db.dao().getSubscriptionById(failedId)!!
        assertTrue("Existing working sub must stay active", reloadedLegacy.isActive)
        assertFalse("New failed sub must remain inactive", reloadedFailed.isActive)
        assertEquals(ExpiryStatus.REJECTED.name, reloadedFailed.expiryStatus)
    }

    @Test
    fun room_migration_2_to_3_preserves_existing_subscriptions() {
        val dbName = "migration_test_${System.currentTimeMillis()}.db"
        val factory = FrameworkSQLiteOpenHelperFactory()
        val helper = factory.create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(object : SupportSQLiteOpenHelper.Callback(2) {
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
                                `expiryEpochSeconds` INTEGER,
                                `channelsCount` INTEGER NOT NULL,
                                `moviesCount` INTEGER NOT NULL,
                                `seriesCount` INTEGER NOT NULL,
                                `lastSyncAt` INTEGER NOT NULL,
                                `lastError` TEXT NOT NULL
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
                            INSERT INTO `subscriptions`
                            (`id`,`name`,`type`,`serverUrl`,`username`,`encryptedPassword`,`macAddress`,`extraParamsJson`,`isActive`,`isDefault`,`status`,`expiryEpochSeconds`,`channelsCount`,`moviesCount`,`seriesCount`,`lastSyncAt`,`lastError`)
                            VALUES (7,'Existing V2 Sub','XTREAM','http://v2.test','user2','enc2','','',1,1,'ACTIVE',1999999999,42,10,3,1000,'')
                            """.trimIndent()
                        )
                    }

                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                })
                .build()
        )
        val rawDb = helper.writableDatabase
        rawDb.close()
        helper.close()

        val migratedRoom = Room.databaseBuilder(context, RokhouDatabase::class.java, dbName)
            .addMigrations(
                RokhouDatabase.MIGRATION_1_2,
                RokhouDatabase.MIGRATION_2_3,
                RokhouDatabase.MIGRATION_3_4,
                RokhouDatabase.MIGRATION_4_5
            )
            .allowMainThreadQueries()
            .build()
        try {
            runBlocking {
                val loaded = migratedRoom.dao().getSubscriptionById(7L)
                assertNotNull(loaded)
                assertEquals("Existing V2 Sub", loaded!!.name)
                assertEquals("UNKNOWN", loaded.expiryStatus)
                assertEquals(42, loaded.channelsCount)
                assertTrue(loaded.showLive)
                assertTrue(loaded.showMovies)
                assertTrue(loaded.showSeries)
            }
        } finally {
            migratedRoom.close()
            context.deleteDatabase(dbName)
        }
    }

    @Test
    fun credential_redaction_never_leaks_passwords_to_logs_or_errors() = runBlocking {
        val secretPass = "SuperSecretPass_9988!"
        val rawMsg = "Failed http://user:$secretPass@tv.test:8080/live/user/$secretPass/12.ts?password=$secretPass&token=tok123"
        val redacted = redactSensitiveCredentials(rawMsg)
        assertFalse(redacted.contains(secretPass))
        assertFalse(redacted.contains("tok123"))

        val repo = SubscriptionRepository(
            context,
            db.dao(),
            xtreamClient = XtreamClient(
                OkHttpClient.Builder().addInterceptor {
                    throw IllegalStateException("Auth failed for http://u:$secretPass@panel.test/player_api.php?password=$secretPass")
                }.build()
            )
        )
        val subId = repo.saveSubscription(
            name = "Leak Check",
            type = SubscriptionType.XTREAM,
            serverUrl = "http://panel.test",
            username = "u",
            password = secretPass
        )
        val sub = db.dao().getSubscriptionById(subId)!!
        assertFalse(sub.lastError.contains(secretPass))
        val logs = db.dao().observeLogs().first()
        assertTrue(logs.none { it.message.contains(secretPass) })
    }

    @Test
    fun qr_lan_single_use_replay_rejected_and_validation_enforced() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val receivedCount = AtomicInteger(0)
        val server = QrTransferServer(scope) { receivedCount.incrementAndGet() }
        try {
            server.startSession()
            var attempts = 0
            while (!server.state.value.isRunning && attempts < 40) {
                kotlinx.coroutines.delay(25)
                attempts++
            }
            val localUrl = server.state.value.transferUrl.replace(Regex("^http://[^:]+:"), "http://127.0.0.1:")
            val sender = QrPhoneSender(OkHttpClient())

            // Invalid Stalker MAC rejected locally before HTTP call
            val badMac = sender.pushToTv(
                localUrl,
                QrTransferPayload("Bad", SubscriptionType.STALKER, "http://portal.test/c/", macAddress = "BADMAC")
            )
            assertTrue(badMac.isFailure)

            // Valid push succeeds and consumes token
            val validPayload = QrTransferPayload("Valid QR", SubscriptionType.M3U8, "https://cdn.test/live.m3u8")
            val firstPush = sender.pushToTv(localUrl, validPayload)
            assertTrue("First push failed: ${firstPush.exceptionOrNull()}", firstPush.isSuccess)
            assertEquals(1, receivedCount.get())

            // Replay attempt with same single-use token is rejected with 403
            val replayPush = sender.pushToTv(localUrl, validPayload)
            assertTrue("Replay push should fail with 403", replayPush.isFailure)
            assertEquals(1, receivedCount.get())
        } finally {
            server.stopSession()
            scope.cancel()
        }
    }

    @Test
    fun backup_manager_min_passphrase_remaps_sub_ids_and_preserves_episode_history(): Unit = runBlocking {
        val prefsRepo = UserPreferencesRepository(context)
        val backupMgr = BackupManager(context, db.dao(), prefsRepo)
        val file = File(context.cacheDir, "forensic_backup_test.rkb")
        file.delete()

        val oldSubId = db.dao().insertSubscription(
            SubscriptionEntity(
                id = 55L,
                name = "Royal Backup Sub",
                type = SubscriptionType.XTREAM.name,
                serverUrl = "http://backup.test:8080",
                username = "bk_user",
                encryptedPassword = CredentialVault.encrypt("bk_secret")
            )
        )
        db.dao().upsertFavorite(
            FavoriteEntity(
                key = "VOD:55_vod_9",
                mediaType = "VOD",
                itemId = "55_vod_9",
                subscriptionId = oldSubId,
                title = "Favorite Movie",
                streamUrl = "http://backup.test/9.mp4"
            )
        )
        db.dao().upsertHistory(
            HistoryEntity(
                key = "EPISODE:55_ep_4",
                mediaType = "EPISODE",
                itemId = "55_ep_4",
                subscriptionId = oldSubId,
                title = "Series S2E4",
                streamUrl = "http://backup.test/ep4.mp4",
                positionMs = 45000L,
                durationMs = 2400000L,
                seriesDbId = "55_series_2",
                seasonNumber = 2,
                episodeNumber = 4
            )
        )

        // Short passphrase rejected
        assertTrue(backupMgr.exportEncryptedBackup(Uri.fromFile(file), "123", true).isFailure)

        val exportRes = backupMgr.exportEncryptedBackup(Uri.fromFile(file), "RoyalStrongPass99", true)
        assertTrue("Export failed: ${exportRes.exceptionOrNull()}", exportRes.isSuccess)

        // Inject one corrupted sub record into encrypted payload to verify import tolerance + subId remapping
        val decrypted = JSONObject(BackupCrypto.decryptWithPassphrase(file.readText(), "RoyalStrongPass99"))
        decrypted.getJSONArray("subscriptions").put(JSONObject().apply { put("name", "Corrupted No URL") })
        file.writeText(BackupCrypto.encryptWithPassphrase(decrypted.toString(), "RoyalStrongPass99"))

        // Import into clean state -> Room auto-assigns a new subscription ID != 55, and favorites/history must remap to it!
        val importRes = backupMgr.importEncryptedBackup(Uri.fromFile(file), "RoyalStrongPass99")
        assertTrue("Import failed: ${importRes.exceptionOrNull()}", importRes.isSuccess)

        val restoredSubs = db.dao().getAllSubscriptionsOnce()
        assertEquals(1, restoredSubs.size)
        val newSubId = restoredSubs.first().id
        assertEquals("bk_secret", CredentialVault.decrypt(restoredSubs.first().encryptedPassword))

        val restoredFav = db.dao().getAllFavoritesOnce().first()
        assertEquals(newSubId, restoredFav.subscriptionId)

        val restoredHist = db.dao().getAllHistoryOnce().first()
        assertEquals(newSubId, restoredHist.subscriptionId)
        assertEquals("55_series_2", restoredHist.seriesDbId)
        assertEquals(2, restoredHist.seasonNumber)
        assertEquals(4, restoredHist.episodeNumber)
        file.delete()
    }

    @Test
    fun m3u_bom_malformed_lines_dedup_and_xtream_malformed_item_recovery() = runBlocking {
        // 1. M3U with UTF-8 BOM, malformed lines, duplicate URLs, and 2,600 unique entries
        val sb = StringBuilder("\uFEFF#EXTM3U\n")
        sb.append("#EXTINF:-1 malformed-no-comma\n")
        sb.append("not-a-valid-url-line\n")
        sb.append("#EXTINF:-1 group-title=\"News\",Dup Channel A\nhttp://m3u.dedup.test/live/dup.ts\n")
        sb.append("#EXTINF:-1 group-title=\"News\",Dup Channel B\nhttp://m3u.dedup.test/live/dup.ts\n")
        for (i in 1..2_599) {
            sb.append("#EXTINF:-1 group-title=\"General\",Ch ").append(i).append('\n')
            sb.append("http://m3u.dedup.test/live/").append(i).append(".ts\n")
        }
        val m3uBytes = sb.toString().toByteArray(Charsets.UTF_8)
        val m3uHttp = OkHttpClient.Builder().addInterceptor { chain ->
            Response.Builder()
                .request(chain.request())
                .protocol(Protocol.HTTP_1_1)
                .code(200)
                .message("OK")
                .header("Content-Type", "application/x-mpegurl; charset=utf-8")
                .body(m3uBytes.toResponseBody("application/x-mpegurl".toMediaType()))
                .build()
        }.build()
        val parsed = M3uParser(m3uHttp).parseFromUrl(7L, "http://m3u.dedup.test/list.m3u")
        assertEquals(2_600, parsed.channels.size)

        // 2. Xtream live stream response with leading PHP warning and malformed items mid-array
        val noisyXtreamJson = """
            <br /><b>Warning</b>: Undefined index foo in /var/www/player_api.php on line 12<br />
            [
              {"stream_id":101,"name":"Valid One","category_id":"1"},
              "malformed_string_entry",
              12345,
              {"stream_id":102,"name":"Valid Two","category_id":"1","nested":{"a":[1,2,3]}},
              null,
              {"stream_id":103,"name":"Valid Three","category_id":"1"}
            ]
        """.trimIndent()
        val xtreamHttp = OkHttpClient.Builder().addInterceptor { chain ->
            jsonResponse(chain.request(), 200, noisyXtreamJson, "application/json")
        }.build()
        val collected = mutableListOf<ChannelEntity>()
        val (count, _) = XtreamClient(xtreamHttp).fetchLiveChannelsSmartBatched(
            subId = 8L,
            baseUrl = "http://xtream.recover.test",
            user = "u",
            pass = "p",
            categories = mapOf("1" to "General"),
            batchSize = 2
        ) { chunk ->
            collected.addAll(chunk)
        }
        assertEquals(3, count)
        assertEquals(listOf("Valid One", "Valid Two", "Valid Three"), collected.map { it.name })
    }

    @Test
    fun working_sub_preserved_on_failed_edit_and_concurrent_sync_deduped() = runBlocking {
        val callCount = java.util.concurrent.atomic.AtomicInteger(0)
        val shouldFailAuth = java.util.concurrent.atomic.AtomicBoolean(false)
        val http = OkHttpClient.Builder().addInterceptor { chain ->
            val req = chain.request()
            val url = req.url.toString()
            if (shouldFailAuth.get()) {
                return@addInterceptor jsonResponse(req, 401, """{"user_info":{"auth":0}}""")
            }
            if (url.contains("action=get_live_categories")) {
                return@addInterceptor jsonResponse(req, 200, """[{"category_id":"1","category_name":"General"}]""")
            }
            if (url.contains("action=get_live_streams")) {
                callCount.incrementAndGet()
                Thread.sleep(200L)
                return@addInterceptor jsonResponse(req, 200, """[{"stream_id":1,"name":"Stable Ch","category_id":"1"}]""")
            }
            if (url.contains("action=get_vod_categories") || url.contains("action=get_series_categories") ||
                url.contains("action=get_vod_streams") || url.contains("action=get_series")
            ) {
                return@addInterceptor jsonResponse(req, 200, "[]")
            }
            jsonResponse(
                req,
                200,
                """{"user_info":{"auth":1,"status":"Active","exp_date":"1999999999","allowed_output_formats":["m3u8"]}}"""
            )
        }.build()

        val repo = SubscriptionRepository(context, db.dao(), xtreamClient = XtreamClient(http))
        val subId = repo.saveSubscription(
            name = "Working Sub",
            type = SubscriptionType.XTREAM,
            serverUrl = "http://good.edit.test",
            username = "good_u",
            password = "good_p"
        )
        assertTrue(repo.syncFull(subId).isSuccess)
        assertEquals(1, db.dao().countChannelsForSubscription(subId))

        // Attempt to edit with wrong credentials -> must preserve old URL, username, password, AND cached channel
        shouldFailAuth.set(true)
        repo.saveSubscription(
            existingId = subId,
            name = "Broken Edit",
            type = SubscriptionType.XTREAM,
            serverUrl = "http://bad.edit.test",
            username = "bad_u",
            password = "bad_p",
            verifyBeforeSave = true
        )
        val preserved = db.dao().getSubscriptionById(subId)!!
        assertEquals("http://good.edit.test", preserved.serverUrl)
        assertEquals("good_u", preserved.username)
        assertEquals("good_p", CredentialVault.decrypt(preserved.encryptedPassword))
        assertEquals(1, db.dao().countChannelsForSubscription(subId))

        // Concurrent syncFull calls on same subId must deduplicate (only 1 live fetch executes)
        shouldFailAuth.set(false)
        callCount.set(0)
        val r1 = async(Dispatchers.IO) { repo.syncFull(subId) }
        val r2 = async(Dispatchers.IO) { repo.syncFull(subId) }
        val outcomes = listOf(r1.await(), r2.await())
        assertEquals(1, outcomes.count { it.isSuccess })
        assertEquals(1, outcomes.count { it.isFailure })
        assertEquals(1, callCount.get())
    }
}
