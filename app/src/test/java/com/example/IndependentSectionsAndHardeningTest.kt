package com.example

import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.data.iptv.StalkerClient
import com.example.data.iptv.SubscriptionRepository
import com.example.data.iptv.XtreamClient
import com.example.data.local.CategoryEntity
import com.example.data.local.ChannelEntity
import com.example.data.local.RokhouDatabase
import com.example.data.local.SeriesEntity
import com.example.data.local.SubscriptionEntity
import com.example.data.local.SubscriptionType
import com.example.data.local.VodEntity
import com.example.data.services.AppUpdateInfo
import com.example.data.services.InternetQrRelayClient
import com.example.data.services.QrTransferPayload
import com.example.data.services.UpdateManager
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import okio.BufferedSource
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.util.concurrent.atomic.AtomicInteger

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class IndependentSectionsAndHardeningTest {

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

    @Test
    fun migration4To5AddsSectionFlagsDefaultingToTrueAndPreservesRows() {
        val dbName = "test_mig_4_5_${System.nanoTime()}.db"
        val dbFile = context.getDatabasePath(dbName)
        dbFile.parentFile?.mkdirs()
        try {
            val helper = FrameworkSQLiteOpenHelperFactory().create(
                androidx.sqlite.db.SupportSQLiteOpenHelper.Configuration.builder(context)
                    .name(dbName)
                    .callback(object : androidx.sqlite.db.SupportSQLiteOpenHelper.Callback(4) {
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
                                    `expiryStatus` TEXT NOT NULL,
                                    `expiryEpochSeconds` INTEGER,
                                    `createdAt` INTEGER NOT NULL,
                                    `lastValidatedAt` INTEGER NOT NULL,
                                    `lastConnectedAt` INTEGER NOT NULL,
                                    `channelsCount` INTEGER NOT NULL,
                                    `moviesCount` INTEGER NOT NULL,
                                    `seriesCount` INTEGER NOT NULL,
                                    `lastSyncAt` INTEGER NOT NULL,
                                    `lastError` TEXT NOT NULL
                                )
                                """.trimIndent()
                            )
                            db.execSQL(
                                """
                                INSERT INTO `subscriptions` (
                                    id, name, type, serverUrl, username, encryptedPassword, macAddress, extraParamsJson,
                                    isActive, isDefault, status, expiryStatus, expiryEpochSeconds,
                                    createdAt, lastValidatedAt, lastConnectedAt,
                                    channelsCount, moviesCount, seriesCount, lastSyncAt, lastError
                                ) VALUES (
                                    1, 'Old Sub', 'XTREAM', 'http://old.invalid', 'u', 'p', '', '',
                                    1, 1, 'ACTIVE', 'ACTIVE', NULL,
                                    0, 0, 0,
                                    10, 20, 30, 0, ''
                                )
                                """.trimIndent()
                            )
                        }

                        override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                    })
                    .build()
            )
            val sqlite = helper.writableDatabase
            RokhouDatabase.MIGRATION_4_5.migrate(sqlite)
            sqlite.query("SELECT name, showLive, showMovies, showSeries, channelsCount FROM subscriptions WHERE id = 1").use { c ->
                assertTrue(c.moveToFirst())
                assertEquals("Old Sub", c.getString(0))
                assertEquals(1, c.getInt(1))
                assertEquals(1, c.getInt(2))
                assertEquals(1, c.getInt(3))
                assertEquals(10, c.getInt(4))
            }
            helper.close()
        } finally {
            dbFile.delete()
        }
    }

    @Test
    fun independentTogglesHideWithoutDeletingAndIsolatePerSubscription() = runBlocking {
        val dao = db.dao()
        val subA = dao.insertSubscription(
            SubscriptionEntity(
                name = "Sub A",
                type = "XTREAM",
                serverUrl = "http://a.invalid",
                isActive = true,
                isDefault = true,
                showLive = true,
                showMovies = true,
                showSeries = true
            )
        )
        val subB = dao.insertSubscription(
            SubscriptionEntity(
                name = "Sub B",
                type = "XTREAM",
                serverUrl = "http://b.invalid",
                isActive = true,
                isDefault = false,
                showLive = true,
                showMovies = true,
                showSeries = true
            )
        )

        dao.insertChannels(
            listOf(
                ChannelEntity(id = "${subA}_live_1", subscriptionId = subA, streamId = "1", name = "A Live", streamUrl = "http://a/live/1", category = "News", logoUrl = ""),
                ChannelEntity(id = "${subB}_live_1", subscriptionId = subB, streamId = "1", name = "B Live", streamUrl = "http://b/live/1", category = "Sport", logoUrl = "")
            )
        )
        dao.insertMovies(
            listOf(
                VodEntity(id = "${subA}_vod_1", subscriptionId = subA, streamId = "1", title = "A Movie", streamUrl = "http://a/movie/1", genre = "Action", posterUrl = "")
            )
        )
        dao.insertSeries(
            listOf(
                SeriesEntity(id = "${subA}_ser_1", subscriptionId = subA, seriesId = "1", title = "A Series", summary = "", genre = "Drama", year = "2024", posterUrl = "")
            )
        )
        dao.insertCategories(
            listOf(
                CategoryEntity(id = "${subA}_cat_live", subscriptionId = subA, mediaType = "LIVE", categoryId = "1", name = "A News", sortOrder = 0),
                CategoryEntity(id = "${subB}_cat_live", subscriptionId = subB, mediaType = "LIVE", categoryId = "2", name = "B Sport", sortOrder = 0),
                CategoryEntity(id = "${subA}_cat_vod", subscriptionId = subA, mediaType = "VOD", categoryId = "3", name = "A Action", sortOrder = 0),
                CategoryEntity(id = "${subA}_cat_ser", subscriptionId = subA, mediaType = "SERIES", categoryId = "4", name = "A Drama", sortOrder = 0)
            )
        )

        // Hide Live & Movies on Sub A, keep Series enabled on Sub A and everything enabled on Sub B
        dao.updateSubscriptionSections(subA, showLive = false, showMovies = false, showSeries = true)

        val visibleChannels = dao.observeActiveChannels(includeAdult = false).first()
        assertEquals(listOf("B Live"), visibleChannels.map { it.name })
        assertEquals("Sub A Live rows must NOT be deleted", 1, dao.countChannelsForSubscription(subA))
        assertEquals(listOf("B Sport"), dao.observeActiveCategories("LIVE").first().map { it.name })

        assertTrue(dao.observeActiveMovies(includeAdult = false).first().isEmpty())
        assertEquals("Sub A Movie rows must NOT be deleted", 1, dao.countMoviesForSubscription(subA))
        assertTrue(dao.observeActiveCategories("VOD").first().isEmpty())

        assertEquals(listOf("A Series"), dao.observeActiveSeries(includeAdult = false).first().map { it.title })
        assertEquals(listOf("A Drama"), dao.observeActiveCategories("SERIES").first().map { it.name })

        // Re-enable all on Sub A — rows come back immediately without re-sync
        dao.updateSubscriptionSections(subA, showLive = true, showMovies = true, showSeries = true)
        assertEquals(2, dao.observeActiveChannels(includeAdult = false).first().size)
        assertEquals(1, dao.observeActiveMovies(includeAdult = false).first().size)
        assertEquals(1, dao.observeActiveSeries(includeAdult = false).first().size)
    }

    @Test
    fun syncFullSkipsDisabledSectionsAndKeepsCachedDataWhenOneStageFails() = runBlocking {
        val dao = db.dao()
        val liveCalls = AtomicInteger(0)
        val vodCalls = AtomicInteger(0)
        val seriesCalls = AtomicInteger(0)

        val http = OkHttpClient.Builder()
            .addInterceptor { chain ->
                val url = chain.request().url.toString()
                val (code, body) = when {
                    url.contains("get_live_streams") -> {
                        liveCalls.incrementAndGet()
                        200 to """[{"stream_id":101,"name":"Ch 101","category_id":"1"}]"""
                    }
                    url.contains("get_vod_streams") -> {
                        vodCalls.incrementAndGet()
                        500 to """{"error":"vod down"}"""
                    }
                    url.contains("get_series") && !url.contains("get_series_categories") -> {
                        seriesCalls.incrementAndGet()
                        200 to """[{"series_id":301,"name":"Series 301","category_id":"3"}]"""
                    }
                    url.contains("get_live_categories") -> 200 to """[{"category_id":"1","category_name":"LiveCat"}]"""
                    url.contains("get_vod_categories") -> 200 to """[{"category_id":"2","category_name":"VodCat"}]"""
                    url.contains("get_series_categories") -> 200 to """[{"category_id":"3","category_name":"SerCat"}]"""
                    else -> 200 to """{"user_info":{"auth":1,"status":"Active","exp_date":"1893456000"}}"""
                }
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(code)
                    .message(if (code == 200) "OK" else "Error")
                    .header("Content-Type", "application/json")
                    .body(body.toResponseBody("application/json".toMediaType()))
                    .build()
            }
            .build()

        val repo = SubscriptionRepository(
            context = context,
            dao = dao,
            xtreamClient = XtreamClient(http = http),
            timeoutSecondsProvider = { 10 }
        )

        val subId = dao.insertSubscription(
            SubscriptionEntity(
                name = "Partial Sub",
                type = "XTREAM",
                serverUrl = "http://partial.invalid",
                username = "u",
                encryptedPassword = com.example.security.CredentialVault.encrypt("p"),
                isActive = true,
                isDefault = true,
                showLive = false, // Disabled: must be skipped and keep cached channel
                showMovies = true, // Enabled: fails HTTP 500, must keep cached movie
                showSeries = true, // Enabled: succeeds
                channelsCount = 1,
                moviesCount = 1,
                seriesCount = 0
            )
        )
        dao.insertChannels(listOf(ChannelEntity(id = "${subId}_live_old", subscriptionId = subId, streamId = "old", name = "Old Live", streamUrl = "http://old/1", category = "Old", logoUrl = "")))
        dao.insertMovies(listOf(VodEntity(id = "${subId}_vod_old", subscriptionId = subId, streamId = "old", title = "Old Movie", streamUrl = "http://old/m1", genre = "Old", posterUrl = "")))

        val res = repo.syncFull(subId)
        assertTrue("Sync must succeed partially when Series works", res.isSuccess)
        assertEquals("Disabled Live section must not be fetched", 0, liveCalls.get())
        assertTrue("Enabled Movies section should be attempted", vodCalls.get() >= 1)
        assertEquals("Enabled Series section must be fetched", 1, seriesCalls.get())

        assertEquals("Cached Live must remain intact", 1, dao.countChannelsForSubscription(subId))
        assertEquals("Cached Movie must remain intact after stage failure", 1, dao.countMoviesForSubscription(subId))
        assertEquals("New Series must be saved", 1, dao.countSeriesForSubscription(subId))
    }

    @Test
    fun internetQrRelayRoundTripPreservesSectionFlags() {
        val relay = InternetQrRelayClient()
        val key = relay.generateEphemeralKeyBase64Url()
        val original = QrTransferPayload(
            name = "Salon TV",
            type = SubscriptionType.XTREAM,
            serverUrl = "https://panel.example.com",
            username = "user1",
            password = "pw1",
            showLive = true,
            showMovies = false,
            showSeries = true
        )
        val encrypted = relay.encryptWithEphemeralKey(original, key)
        val decrypted = relay.decryptWithEphemeralKey(encrypted, key).getOrThrow()
        assertEquals(original.showLive, decrypted.showLive)
        assertEquals(original.showMovies, decrypted.showMovies)
        assertEquals(original.showSeries, decrypted.showSeries)
        assertEquals(original.name, decrypted.name)
    }

    @Test
    fun xtreamFetchSeriesEpisodesGuardsHtmlErrorAndSupportsDirectSource() = runBlocking {
        var mode = "html"
        val http = OkHttpClient.Builder()
            .addInterceptor { chain ->
                val (ct, body) = when (mode) {
                    "html" -> "text/html" to "<html><body>Cloudflare</body></html>"
                    "error" -> "application/json" to """{"error":"series_not_found"}"""
                    else -> "application/json" to """{
                        "episodes": {
                            "1": [
                                {"id":"","title":"Direct Ep","season":1,"episode_num":1,"direct_source":"https://cdn.example.com/ep1.mp4"}
                            ]
                        }
                    }"""
                }
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .header("Content-Type", ct)
                    .body(body.toResponseBody(ct.toMediaType()))
                    .build()
            }
            .build()
        val client = XtreamClient(http = http)

        val htmlFailed = runCatching {
            client.fetchSeriesEpisodes(1L, "1_series_9", "9", "http://xt.invalid", "u", "p", 10)
        }.isFailure
        assertTrue("HTTP 200 HTML/WAF must throw instead of silently returning empty", htmlFailed)

        mode = "error"
        val errFailed = runCatching {
            client.fetchSeriesEpisodes(1L, "1_series_9", "9", "http://xt.invalid", "u", "p", 10)
        }.isFailure
        assertTrue("JSON error payload must throw", errFailed)

        mode = "direct"
        val eps = client.fetchSeriesEpisodes(1L, "1_series_9", "9", "http://xt.invalid", "u", "p", 10)
        assertEquals(1, eps.size)
        assertEquals("https://cdn.example.com/ep1.mp4", eps.first().streamUrl)
        assertEquals("Direct Ep", eps.first().title)
    }

    @Test
    fun stalkerFetchVodContinuesPastPageWithBlankCmdItems() = runBlocking {
        val http = OkHttpClient.Builder()
            .addInterceptor { chain ->
                val url = chain.request().url.toString()
                val body = when {
                    url.contains("get_categories") -> """{"js":[{"id":"1","title":"Movies"}]}"""
                    url.contains("p=1") -> """{"js":{"total_items":3,"data":[
                        {"id":"1","name":"Broken1","cmd":"","category_id":"1"},
                        {"id":"2","name":"Broken2","cmd":"","category_id":"1"}
                    ]}}"""
                    url.contains("p=2") -> """{"js":{"total_items":3,"data":[
                        {"id":"3","name":"Good Movie","cmd":"ffmpeg http://s.invalid/m3.mp4","category_id":"1"}
                    ]}}"""
                    else -> """{"js":{"total_items":3,"data":[]}}"""
                }
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .header("Content-Type", "application/json")
                    .body(body.toResponseBody("application/json".toMediaType()))
                    .build()
            }
            .build()

        val client = StalkerClient(http = http)
        val collected = mutableListOf<VodEntity>()
        val total = client.fetchVodBatched(
            subId = 1L,
            portalUrl = "http://stalker.invalid/c/",
            mac = "00:1A:79:AA:BB:CC",
            token = "tok",
            timeoutSec = 10
        ) { collected.addAll(it) }

        assertEquals(1, total)
        assertEquals(listOf("Good Movie"), collected.map { it.title })
    }

    @Test
    fun updateManagerRejectsTruncatedAndWrongShaDownloadsAndCleansPartFile() = runBlocking {
        val payload = ByteArray(2048) { (it % 127).toByte() }
        val truncatedHttp = OkHttpClient.Builder()
            .addInterceptor { chain ->
                val partialBody = object : ResponseBody() {
                    override fun contentType() = "application/vnd.android.package-archive".toMediaType()
                    override fun contentLength(): Long = 4096L // Advertises 4096 bytes, sends 2048
                    override fun source(): BufferedSource = Buffer().write(payload)
                }
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .body(partialBody)
                    .build()
            }
            .build()

        val mgrTruncated = UpdateManager(context, truncatedHttp)
        val infoTrunc = AppUpdateInfo(
            versionCode = 999,
            versionName = "9.9.9",
            releaseNotes = "test",
            downloadUrl = "https://updates.example.com/app.apk",
            sha256 = ""
        )
        val truncRes = mgrTruncated.downloadAndVerifyPackage(infoTrunc)
        assertTrue("Truncated download must fail", truncRes.isFailure)
        val updatesDir = File(context.cacheDir, "updates")
        assertFalse("Truncated .part file must be deleted", File(updatesDir, "rokhou_update_999.apk.part").exists())

        val badShaHttp = OkHttpClient.Builder()
            .addInterceptor { chain ->
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .body(payload.toResponseBody("application/vnd.android.package-archive".toMediaType()))
                    .build()
            }
            .build()
        val mgrSha = UpdateManager(context, badShaHttp)
        val infoBadSha = AppUpdateInfo(
            versionCode = 1000,
            versionName = "10.0.0",
            releaseNotes = "test",
            downloadUrl = "https://updates.example.com/app.apk",
            sha256 = "0".repeat(64)
        )
        val shaRes = mgrSha.downloadAndVerifyPackage(infoBadSha)
        assertTrue("Mismatched SHA-256 must fail", shaRes.isFailure)
        assertTrue(shaRes.exceptionOrNull() is SecurityException)
        assertFalse("Bad SHA .part file must be deleted", File(updatesDir, "rokhou_update_1000.apk.part").exists())
    }
}
