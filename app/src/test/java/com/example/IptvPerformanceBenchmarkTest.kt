package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.iptv.M3uParser
import com.example.data.iptv.StalkerClient
import com.example.data.iptv.SubscriptionRepository
import com.example.data.iptv.XtreamClient
import com.example.data.local.ExpiryStatus
import com.example.data.local.RokhouDatabase
import com.example.data.local.SubscriptionEntity
import com.example.data.local.SubscriptionStatus
import com.example.data.local.SubscriptionType
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.OutputStreamWriter
import java.net.InetSocketAddress
import java.nio.charset.StandardCharsets
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class IptvPerformanceBenchmarkTest {

    private lateinit var context: Context
    private lateinit var db: RokhouDatabase
    private lateinit var repo: SubscriptionRepository
    private val servers = mutableListOf<HttpServer>()

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, RokhouDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repo = SubscriptionRepository(
            context = context,
            dao = db.dao(),
            timeoutSecondsProvider = { 30 }
        )
    }

    @After
    fun tearDown() {
        servers.forEach { runCatching { it.stop(0) } }
        servers.clear()
        db.close()
    }

    private fun startServer(): HttpServer {
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.executor = Executors.newFixedThreadPool(8)
        server.start()
        servers.add(server)
        return server
    }

    private fun usedHeapBytes(): Long {
        val rt = Runtime.getRuntime()
        return rt.totalMemory() - rt.freeMemory()
    }

    private inline fun <T> measureWithPeakHeap(block: () -> T): Triple<T, Long, Double> {
        System.gc()
        Thread.sleep(30)
        val baseline = usedHeapBytes()
        val peak = AtomicLong(baseline)
        val running = AtomicBoolean(true)
        val sampler = Thread {
            while (running.get()) {
                val cur = usedHeapBytes()
                var prev = peak.get()
                while (cur > prev && !peak.compareAndSet(prev, cur)) {
                    prev = peak.get()
                }
                try {
                    Thread.sleep(4)
                } catch (_: InterruptedException) {
                    break
                }
            }
        }
        sampler.isDaemon = true
        sampler.start()
        val t0 = System.nanoTime()
        val result = try {
            block()
        } finally {
            running.set(false)
            sampler.interrupt()
            sampler.join(200)
        }
        val elapsedMs = (System.nanoTime() - t0) / 1_000_000L
        val peakDeltaMb = ((peak.get() - baseline).coerceAtLeast(0L)).toDouble() / (1024.0 * 1024.0)
        return Triple(result, elapsedMs, peakDeltaMb)
    }

    private fun buildM3uPayload(channelCount: Int, host: String): ByteArray {
        val sb = StringBuilder(channelCount * 160)
        sb.append("#EXTM3U\n")
        for (i in 1..channelCount) {
            val group = when (i % 6) {
                0 -> "Sports HD"
                1 -> "Cinema FR"
                2 -> "News World"
                3 -> "Kids"
                4 -> "Documentaires"
                else -> "General"
            }
            sb.append("#EXTINF:-1 tvg-id=\"ch$i\" tvg-name=\"Channel $i\" tvg-logo=\"http://$host/logo/$i.png\" group-title=\"$group\",Channel $i HD\n")
            sb.append("http://$host/live/user/pass/$i.m3u8\n")
        }
        return sb.toString().toByteArray(StandardCharsets.UTF_8)
    }

    private fun buildXtreamLiveJson(count: Int): ByteArray {
        val sb = StringBuilder(count * 180)
        sb.append('[')
        for (i in 1..count) {
            if (i > 1) sb.append(',')
            val catId = (i % 6) + 1
            val catchup = if (i <= 20) 1 else 0
            sb.append(
                """{"num":$i,"name":"Live Ch $i","stream_type":"live","stream_id":$i,"stream_icon":"http://img/$i.png","epg_channel_id":"epg_$i","category_id":"$catId","tv_archive":$catchup,"tv_archive_duration":3}"""
            )
        }
        sb.append(']')
        return sb.toString().toByteArray(StandardCharsets.UTF_8)
    }

    private fun buildXtreamVodJson(count: Int): ByteArray {
        val sb = StringBuilder(count * 150)
        sb.append('[')
        for (i in 1..count) {
            if (i > 1) sb.append(',')
            val catId = (i % 4) + 1
            sb.append(
                """{"num":$i,"name":"Movie $i","stream_type":"movie","stream_id":${100000 + i},"stream_icon":"http://img/m$i.png","rating":"7.5","category_id":"$catId","container_extension":"mp4"}"""
            )
        }
        sb.append(']')
        return sb.toString().toByteArray(StandardCharsets.UTF_8)
    }

    private fun buildXtreamSeriesJson(count: Int): ByteArray {
        val sb = StringBuilder(count * 150)
        sb.append('[')
        for (i in 1..count) {
            if (i > 1) sb.append(',')
            val catId = (i % 4) + 1
            sb.append(
                """{"num":$i,"name":"Series $i","series_id":${200000 + i},"cover":"http://img/s$i.png","plot":"Plot $i","rating":"8.1","category_id":"$catId"}"""
            )
        }
        sb.append(']')
        return sb.toString().toByteArray(StandardCharsets.UTF_8)
    }

    @Test
    fun benchmarkM3u_smallMediumLarge_singlePassVsLegacyDoubleGet() = runBlocking {
        val sizes = listOf(500, 5_000, 25_000)
        for (size in sizes) {
            val httpCalls = AtomicInteger(0)
            val server = startServer()
            val port = server.address.port
            val payload = buildM3uPayload(size, "127.0.0.1:$port")
            server.createContext("/playlist.m3u") { ex ->
                httpCalls.incrementAndGet()
                ex.responseHeaders.add("Content-Type", "audio/x-mpegurl")
                ex.sendResponseHeaders(200, payload.size.toLong())
                ex.responseBody.use { it.write(payload) }
            }
            val url = "http://127.0.0.1:$port/playlist.m3u"

            // --- BEFORE-STYLE: testM3uUrlForensic (GET #1) + parseFromUrl full RAM list (GET #2) + replaceChannelsForSubscription ---
            val legacyParser = M3uParser()
            httpCalls.set(0)
            val legacySubId = db.dao().insertSubscription(
                SubscriptionEntity(name = "M3U Legacy $size", type = SubscriptionType.M3U.name, serverUrl = url)
            )
            val (_, legacyTotalMs, legacyPeakMb) = measureWithPeakHeap {
                runBlocking {
                    val probe = legacyParser.testM3uUrlForensic(url, timeoutSec = 30)
                    assertTrue(probe.ok)
                    val parsed = legacyParser.parseFromUrl(legacySubId, url, timeoutSec = 30)
                    db.dao().replaceChannelsForSubscription(legacySubId, parsed.channels)
                    parsed.channels.size
                }
            }
            val legacyCalls = httpCalls.get()
            val legacyStored = db.dao().countChannelsForSubscription(legacySubId)
            assertEquals(size, legacyStored)

            // --- AFTER: SubscriptionRepository.syncFull (single-pass inline validation + chunked Room insertCatalogBatch) ---
            httpCalls.set(0)
            val optSubId = db.dao().insertSubscription(
                SubscriptionEntity(name = "M3U Opt $size", type = SubscriptionType.M3U.name, serverUrl = url)
            )
            var firstBatchMs = -1L
            val tStart = System.nanoTime()
            val collector = launch(Dispatchers.Default) {
                repo.syncProgress.collect { p ->
                    if (p.subscriptionId == optSubId && p.channelsLoaded > 0 && firstBatchMs < 0L) {
                        firstBatchMs = (System.nanoTime() - tStart) / 1_000_000L
                    }
                }
            }
            val (optResult, optTotalMs, optPeakMb) = measureWithPeakHeap {
                runBlocking { repo.syncFull(optSubId) }
            }
            collector.cancelAndJoin()
            val optCalls = httpCalls.get()
            assertTrue("Expected M3U sync success: $optResult", optResult.isSuccess)
            val optStored = db.dao().countChannelsForSubscription(optSubId)
            assertEquals(size, optStored)
            assertEquals("Optimized M3U must perform exactly 1 HTTP GET", 1, optCalls)
            assertTrue("Legacy double GET expected >= 2 calls, got $legacyCalls", legacyCalls >= 2)

            println(
                "[BENCH][M3U][N=$size] payload=${payload.size / 1024}KB | " +
                    "BEFORE(doubleGET+fullRAM): calls=$legacyCalls total=${legacyTotalMs}ms peakHeap=${"%.2f".format(legacyPeakMb)}MB | " +
                    "AFTER(singlePass+chunked): calls=$optCalls firstBatch=${firstBatchMs}ms total=${optTotalMs}ms peakHeap=${"%.2f".format(optPeakMb)}MB | stored=$optStored"
            )
        }
    }

    @Test
    fun benchmarkM3u_slowChunkedStream_showsFirstBatchBeforeCompletion() = runBlocking {
        val server = startServer()
        val port = server.address.port
        val totalChannels = 1_500
        val httpCalls = AtomicInteger(0)
        server.createContext("/slow.m3u") { ex ->
            httpCalls.incrementAndGet()
            ex.responseHeaders.add("Content-Type", "audio/x-mpegurl")
            ex.sendResponseHeaders(200, 0) // chunked transfer
            OutputStreamWriter(ex.responseBody, StandardCharsets.UTF_8).use { writer ->
                writer.write("#EXTM3U\n")
                for (i in 1..totalChannels) {
                    writer.write("#EXTINF:-1 group-title=\"Slow\",Slow Channel $i\nhttp://127.0.0.1:$port/s/$i.m3u8\n")
                    if (i % 150 == 0) {
                        writer.flush()
                        Thread.sleep(60) // ~600ms total simulated slow server delivery
                    }
                }
            }
        }
        val url = "http://127.0.0.1:$port/slow.m3u"
        val subId = db.dao().insertSubscription(
            SubscriptionEntity(name = "M3U Slow", type = SubscriptionType.M3U.name, serverUrl = url)
        )
        var firstBatchMs = -1L
        val tStart = System.nanoTime()
        val collector = launch(Dispatchers.Default) {
            repo.syncProgress.collect { p ->
                if (p.subscriptionId == subId && p.channelsLoaded > 0 && firstBatchMs < 0L) {
                    firstBatchMs = (System.nanoTime() - tStart) / 1_000_000L
                }
            }
        }
        val (res, totalMs, peakMb) = measureWithPeakHeap {
            runBlocking { repo.syncFull(subId) }
        }
        collector.cancelAndJoin()
        assertTrue(res.isSuccess)
        assertEquals(1, httpCalls.get())
        assertEquals(totalChannels, db.dao().countChannelsForSubscription(subId))
        assertTrue("First batch ($firstBatchMs ms) should arrive before total ($totalMs ms)", firstBatchMs in 0L until totalMs)
        println(
            "[BENCH][M3U_SLOW][N=$totalChannels] calls=${httpCalls.get()} firstBatch=${firstBatchMs}ms total=${totalMs}ms peakHeap=${"%.2f".format(peakMb)}MB"
        )
    }

    @Test
    fun benchmarkXtream_smallMediumLarge_optimizedVsLegacySequential() = runBlocking {
        val configs = listOf(
            Triple(500, 100, 50),
            Triple(5_000, 1_000, 300),
            Triple(20_000, 2_000, 500)
        )
        for ((liveN, vodN, serN) in configs) {
            val server = startServer()
            val port = server.address.port
            val baseUrl = "http://127.0.0.1:$port"
            val liveBytes = buildXtreamLiveJson(liveN)
            val vodBytes = buildXtreamVodJson(vodN)
            val serBytes = buildXtreamSeriesJson(serN)
            val catsJson = """[{"category_id":"1","category_name":"Cat 1"},{"category_id":"2","category_name":"Cat 2"},{"category_id":"3","category_name":"Cat 3"},{"category_id":"4","category_name":"Cat 4"},{"category_id":"5","category_name":"Cat 5"},{"category_id":"6","category_name":"Cat 6"}]""".toByteArray()
            val authJson = """{"user_info":{"auth":1,"status":"Active","exp_date":null,"allowed_output_formats":["m3u8","ts"]},"server_info":{"url":"127.0.0.1","port":"$port"}}""".toByteArray()
            val epgJson = """{"epg_listings":[{"id":"1","title":"Tm93IFNob3c=","start_timestamp":${System.currentTimeMillis() / 1000L - 600},"stop_timestamp":${System.currentTimeMillis() / 1000L + 1800},"has_archive":1}]}""".toByteArray()

            val epgHits = AtomicInteger(0)
            server.createContext("/player_api.php") { ex ->
                val q = ex.requestURI.rawQuery.orEmpty()
                val body = when {
                    q.contains("action=get_live_categories") || q.contains("action=get_vod_categories") || q.contains("action=get_series_categories") -> catsJson
                    q.contains("action=get_live_streams") -> liveBytes
                    q.contains("action=get_vod_streams") -> vodBytes
                    q.contains("action=get_series") -> serBytes
                    q.contains("action=get_simple_data_table") || q.contains("action=get_short_epg") -> {
                        epgHits.incrementAndGet()
                        epgJson
                    }
                    else -> authJson
                }
                ex.responseHeaders.add("Content-Type", "application/json")
                ex.sendResponseHeaders(200, body.size.toLong())
                ex.responseBody.use { it.write(body) }
            }

            // --- BEFORE-STYLE: sequential full-list RAM + full replaceChannelsForSubscription for EPG ---
            val xtream = XtreamClient()
            val legSubId = db.dao().insertSubscription(
                SubscriptionEntity(name = "XT Legacy $liveN", type = SubscriptionType.XTREAM.name, serverUrl = baseUrl, username = "u", encryptedPassword = "p")
            )
            epgHits.set(0)
            var legAuthMs = 0L
            val (_, legTotalMs, legPeakMb) = measureWithPeakHeap {
                runBlocking {
                    val tA = System.nanoTime()
                    val auth = xtream.authenticate(baseUrl, "u", "p", timeoutSec = 30)
                    legAuthMs = (System.nanoTime() - tA) / 1_000_000L
                    assertTrue(auth.ok)
                    val lc = xtream.fetchLiveCategories(baseUrl, "u", "p", timeoutSec = 30)
                    val ch = xtream.fetchLiveChannels(legSubId, baseUrl, "u", "p", lc, timeoutSec = 30)
                    db.dao().replaceChannelsForSubscription(legSubId, ch)
                    val vc = xtream.fetchVodCategories(baseUrl, "u", "p", timeoutSec = 30)
                    val movies = xtream.fetchMovies(legSubId, baseUrl, "u", "p", vc, timeoutSec = 30)
                    db.dao().replaceMoviesForSubscription(legSubId, movies)
                    val sc = xtream.fetchSeriesCategories(baseUrl, "u", "p", timeoutSec = 30)
                    val series = xtream.fetchSeries(legSubId, baseUrl, "u", "p", sc, timeoutSec = 30)
                    db.dao().replaceSeriesForSubscription(legSubId, series)
                    val mutableCh = ch.toMutableList()
                    ch.take(12).forEachIndexed { idx, c ->
                        val p = xtream.fetchShortEpgForChannel(legSubId, c, baseUrl, "u", "p", timeoutSec = 30)
                        if (p.isNotEmpty()) mutableCh[idx] = c.copy(currentProgram = p.first().title)
                    }
                    db.dao().replaceChannelsForSubscription(legSubId, mutableCh)
                }
            }
            val legEpgCalls = epgHits.get()

            // --- AFTER: SubscriptionRepository.syncFull ---
            val optSubId = db.dao().insertSubscription(
                SubscriptionEntity(name = "XT Opt $liveN", type = SubscriptionType.XTREAM.name, serverUrl = baseUrl, username = "u", encryptedPassword = "p")
            )
            epgHits.set(0)
            var firstBatchMs = -1L
            var liveDoneMs = -1L
            val tStart = System.nanoTime()
            val collector = launch(Dispatchers.Default) {
                repo.syncProgress.collect { p ->
                    if (p.subscriptionId == optSubId) {
                        if (p.channelsLoaded > 0 && firstBatchMs < 0L) {
                            firstBatchMs = (System.nanoTime() - tStart) / 1_000_000L
                        }
                        if (p.liveStageDone && liveDoneMs < 0L) {
                            liveDoneMs = (System.nanoTime() - tStart) / 1_000_000L
                        }
                    }
                }
            }
            val (optRes, optTotalMs, optPeakMb) = measureWithPeakHeap {
                runBlocking { repo.syncFull(optSubId) }
            }
            collector.cancelAndJoin()
            val optEpgCalls = epgHits.get()
            assertTrue("Expected Xtream sync success: $optRes", optRes.isSuccess)
            assertEquals(liveN, db.dao().countChannelsForSubscription(optSubId))
            assertEquals(vodN, db.dao().countMoviesForSubscription(optSubId))
            assertEquals(serN, db.dao().countSeriesForSubscription(optSubId))

            println(
                "[BENCH][XTREAM][Live=$liveN,Vod=$vodN,Ser=$serN] " +
                    "BEFORE(fullRAM+rewriteAll): auth=${legAuthMs}ms epg=$legEpgCalls total=${legTotalMs}ms peakHeap=${"%.2f".format(legPeakMb)}MB | " +
                    "AFTER(stream+parallel+targetedEPG): firstBatch=${firstBatchMs}ms liveDone=${liveDoneMs}ms epg=$optEpgCalls total=${optTotalMs}ms peakHeap=${"%.2f".format(optPeakMb)}MB"
            )
        }
    }

    @Test
    fun benchmarkStalker_cookieReuseAndSingleCategoryFetch() = runBlocking {
        val server = startServer()
        val port = server.address.port
        val portalUrl = "http://127.0.0.1:$port/portal.php"
        val categoryCalls = AtomicInteger(0)
        val missingCookieCalls = AtomicInteger(0)
        val liveCount = 1_200
        val vodPages = 5
        val vodPerPage = 14
        val serPages = 3
        val serPerPage = 14

        server.createContext("/portal.php") { ex ->
            val q = ex.requestURI.rawQuery.orEmpty()
            val cookie = ex.requestHeaders.getFirst("Cookie").orEmpty()
            val respStr = when {
                q.contains("action=handshake") -> {
                    ex.responseHeaders.add("Set-Cookie", "PHPSESSID=test_sess_42; Path=/")
                    """{"js":{"token":"STK_TOK_42"}}"""
                }
                q.contains("action=get_profile") -> {
                    if (!cookie.contains("PHPSESSID=test_sess_42")) missingCookieCalls.incrementAndGet()
                    """{"js":{"id":"1","status":"1","end_date":"0"}}"""
                }
                q.contains("action=get_genres") -> {
                    categoryCalls.incrementAndGet()
                    if (!cookie.contains("PHPSESSID=test_sess_42")) missingCookieCalls.incrementAndGet()
                    """{"js":[{"id":"10","title":"Sport"},{"id":"11","title":"Cinema"}]}"""
                }
                q.contains("type=vod") && q.contains("action=get_categories") -> {
                    categoryCalls.incrementAndGet()
                    """{"js":[{"id":"20","title":"Action"}]}"""
                }
                q.contains("type=series") && q.contains("action=get_categories") -> {
                    categoryCalls.incrementAndGet()
                    """{"js":[{"id":"30","title":"Drama"}]}"""
                }
                q.contains("type=itv") && q.contains("action=get_all_channels") -> {
                    if (!cookie.contains("PHPSESSID=test_sess_42")) missingCookieCalls.incrementAndGet()
                    buildString {
                        append("""{"js":{"data":[""")
                        for (i in 1..liveCount) {
                            if (i > 1) append(',')
                            append("""{"id":"$i","name":"Stalker Ch $i","cmd":"ffmpeg http://stream/$i","tv_genre_id":"10","logo":""}""")
                        }
                        append("""]}}""")
                    }
                }
                q.contains("type=vod") && q.contains("action=get_ordered_list") -> {
                    val p = Regex("""p=(\d+)""").find(q)?.groupValues?.get(1)?.toIntOrNull() ?: 1
                    val items = if (p <= vodPages) {
                        (1..vodPerPage).joinToString(",") { idx ->
                            val id = (p - 1) * vodPerPage + idx
                            """{"id":"v$id","name":"Stalker Movie $id","cmd":"http://vod/$id","category_id":"20","screenshot_uri":""}"""
                        }
                    } else ""
                    """{"js":{"total_items":${vodPages * vodPerPage},"max_page_items":$vodPerPage,"data":[$items]}}"""
                }
                q.contains("type=series") && q.contains("action=get_ordered_list") -> {
                    val p = Regex("""p=(\d+)""").find(q)?.groupValues?.get(1)?.toIntOrNull() ?: 1
                    val items = if (p <= serPages) {
                        (1..serPerPage).joinToString(",") { idx ->
                            val id = (p - 1) * serPerPage + idx
                            """{"id":"s$id","name":"Stalker Series $id","cmd":"http://ser/$id","category_id":"30","screenshot_uri":""}"""
                        }
                    } else ""
                    """{"js":{"total_items":${serPages * serPerPage},"max_page_items":$serPerPage,"data":[$items]}}"""
                }
                else -> """{"js":[]}"""
            }
            val bytes = respStr.toByteArray(StandardCharsets.UTF_8)
            ex.responseHeaders.add("Content-Type", "application/json")
            ex.sendResponseHeaders(200, bytes.size.toLong())
            ex.responseBody.use { it.write(bytes) }
        }

        // --- BEFORE-STYLE: cookies dropped + categories fetched twice per type ---
        val stalker = StalkerClient()
        categoryCalls.set(0)
        missingCookieCalls.set(0)
        val legSubId = db.dao().insertSubscription(
            SubscriptionEntity(name = "Stalker Leg", type = SubscriptionType.STALKER.name, serverUrl = portalUrl, macAddress = "00:1A:79:AA:BB:CC")
        )
        val (_, legMs, legPeakMb) = measureWithPeakHeap {
            runBlocking {
                val hs = stalker.handshakeAndProfile(portalUrl, "00:1A:79:AA:BB:CC", timeoutSec = 30)
                assertTrue(hs.ok)
                stalker.fetchAllCategories(portalUrl, "00:1A:79:AA:BB:CC", hs.token, timeoutSec = 30)
                val ch = stalker.fetchItvChannels(legSubId, portalUrl, "00:1A:79:AA:BB:CC", hs.token, timeoutSec = 30)
                val vod = stalker.fetchVod(legSubId, portalUrl, "00:1A:79:AA:BB:CC", hs.token, timeoutSec = 30)
                val ser = stalker.fetchSeries(legSubId, portalUrl, "00:1A:79:AA:BB:CC", hs.token, timeoutSec = 30)
                db.dao().replaceChannelsForSubscription(legSubId, ch)
                db.dao().replaceMoviesForSubscription(legSubId, vod)
                db.dao().replaceSeriesForSubscription(legSubId, ser)
            }
        }
        val legCatCalls = categoryCalls.get()
        val legMissingCookies = missingCookieCalls.get()

        // --- AFTER: SubscriptionRepository.syncFull ---
        categoryCalls.set(0)
        missingCookieCalls.set(0)
        val optSubId = db.dao().insertSubscription(
            SubscriptionEntity(name = "Stalker Opt", type = SubscriptionType.STALKER.name, serverUrl = portalUrl, macAddress = "00:1A:79:AA:BB:CC")
        )
        var firstBatchMs = -1L
        val tStart = System.nanoTime()
        val collector = launch(Dispatchers.Default) {
            repo.syncProgress.collect { p ->
                if (p.subscriptionId == optSubId && p.channelsLoaded > 0 && firstBatchMs < 0L) {
                    firstBatchMs = (System.nanoTime() - tStart) / 1_000_000L
                }
            }
        }
        val (optRes, optMs, optPeakMb) = measureWithPeakHeap {
            runBlocking { repo.syncFull(optSubId) }
        }
        collector.cancelAndJoin()
        val optCatCalls = categoryCalls.get()
        val optMissingCookies = missingCookieCalls.get()

        assertTrue("Expected Stalker sync success: $optRes", optRes.isSuccess)
        assertEquals(liveCount, db.dao().countChannelsForSubscription(optSubId))
        assertEquals(vodPages * vodPerPage, db.dao().countMoviesForSubscription(optSubId))
        assertEquals(serPages * serPerPage, db.dao().countSeriesForSubscription(optSubId))
        assertEquals("Optimized Stalker must fetch each category endpoint exactly once", 3, optCatCalls)
        assertEquals("Optimized Stalker must reuse PHPSESSID session cookie on all calls", 0, optMissingCookies)
        assertTrue("Legacy Stalker duplicated category calls ($legCatCalls)", legCatCalls == 6)

        println(
            "[BENCH][STALKER][Live=$liveCount,Vod=${vodPages * vodPerPage},Ser=${serPages * serPerPage}] " +
                "BEFORE(dupCats+noCookie): catCalls=$legCatCalls missingCookie=$legMissingCookies total=${legMs}ms peakHeap=${"%.2f".format(legPeakMb)}MB | " +
                "AFTER(reusedCookie+streamJSON): catCalls=$optCatCalls missingCookie=$optMissingCookies firstBatch=${firstBatchMs}ms total=${optMs}ms peakHeap=${"%.2f".format(optPeakMb)}MB"
        )
    }

    @Test
    fun syncSafety_emptyAndAuthErrorPreserveExistingCatalog_andDuplicateSyncBlocked() = runBlocking {
        val server = startServer()
        val port = server.address.port
        val mode = AtomicInteger(0) // 0=valid, 1=empty, 2=401
        server.createContext("/dyn.m3u") { ex ->
            when (mode.get()) {
                0 -> {
                    val b = buildM3uPayload(50, "127.0.0.1:$port")
                    ex.sendResponseHeaders(200, b.size.toLong())
                    ex.responseBody.use { it.write(b) }
                }
                1 -> {
                    val b = "#EXTM3U\n".toByteArray(StandardCharsets.UTF_8)
                    ex.sendResponseHeaders(200, b.size.toLong())
                    ex.responseBody.use { it.write(b) }
                }
                else -> {
                    val b = "Unauthorized".toByteArray(StandardCharsets.UTF_8)
                    ex.sendResponseHeaders(401, b.size.toLong())
                    ex.responseBody.use { it.write(b) }
                }
            }
        }
        val url = "http://127.0.0.1:$port/dyn.m3u"
        val subId = db.dao().insertSubscription(
            SubscriptionEntity(
                name = "Safety Sub",
                type = SubscriptionType.M3U.name,
                serverUrl = url,
                status = SubscriptionStatus.UNKNOWN_EXPIRY.name,
                expiryStatus = ExpiryStatus.UNKNOWN.name
            )
        )

        // Initial valid sync
        assertTrue(repo.syncFull(subId).isSuccess)
        assertEquals(50, db.dao().countChannelsForSubscription(subId))

        // Empty playlist refresh must preserve existing 50 channels
        mode.set(1)
        val emptyRes = repo.syncFull(subId)
        assertTrue(emptyRes.isSuccess)
        assertEquals(50, db.dao().countChannelsForSubscription(subId))

        // 401 refresh must fail with AUTH_FAILED and preserve existing 50 channels
        mode.set(2)
        val authErrRes = repo.syncFull(subId)
        assertFalse(authErrRes.isSuccess)
        assertEquals(50, db.dao().countChannelsForSubscription(subId))
        assertEquals(SubscriptionStatus.PARTIAL.name, db.dao().getSubscriptionById(subId)?.status)

        // Duplicate concurrent sync guard
        val slowServer = startServer()
        val slowPort = slowServer.address.port
        slowServer.createContext("/block.m3u") { ex ->
            Thread.sleep(350)
            val b = buildM3uPayload(20, "127.0.0.1:$slowPort")
            ex.sendResponseHeaders(200, b.size.toLong())
            ex.responseBody.use { it.write(b) }
        }
        val slowSubId = db.dao().insertSubscription(
            SubscriptionEntity(name = "Dup Guard", type = SubscriptionType.M3U.name, serverUrl = "http://127.0.0.1:$slowPort/block.m3u")
        )
        val job1 = async(Dispatchers.IO) { repo.syncFull(slowSubId) }
        delay(60)
        val dupResult = repo.syncFull(slowSubId)
        assertFalse("Second concurrent sync must be rejected", dupResult.isSuccess)
        assertTrue(dupResult.exceptionOrNull()?.message?.contains("déjà en cours") == true)
        assertTrue(job1.await().isSuccess)
        assertFalse("syncProgress.isSyncing must reset to false", repo.syncProgress.value.isSyncing)
    }

    @Test
    fun expiryPolicy_emptyZeroMinusOneUnlimitedNull_neverBlocks() = runBlocking {
        val values = listOf("null", "\"\"", "\"0\"", "\"-1\"", "\"unlimited\"", "\"Unlimited\"", "\"infinite\"")
        for ((idx, rawExp) in values.withIndex()) {
            val server = startServer()
            val port = server.address.port
            server.createContext("/player_api.php") { ex ->
                val body = """{"user_info":{"auth":1,"status":"Active","exp_date":$rawExp},"server_info":{"url":"127.0.0.1","port":"$port"}}""".toByteArray()
                ex.responseHeaders.add("Content-Type", "application/json")
                ex.sendResponseHeaders(200, body.size.toLong())
                ex.responseBody.use { it.write(body) }
            }
            val res = XtreamClient().authenticate("http://127.0.0.1:$port", "u$idx", "p", timeoutSec = 10)
            assertTrue("Expiry value $rawExp must never block login: $res", res.ok)
            assertEquals(ExpiryStatus.UNKNOWN, res.expiryStatus)
        }
    }
}
