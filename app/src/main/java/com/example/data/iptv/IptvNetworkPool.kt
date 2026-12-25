package com.example.data.iptv

import okhttp3.ConnectionPool
import okhttp3.Dispatcher
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

/**
 * Shared OkHttp client pool for all IPTV protocols (M3U/M3U8, Xtream Codes, Stalker Portal).
 *
 * Centralizing the pool avoids creating 3 independent DNS caches, thread pools, and
 * TCP connection pools, while capping concurrent requests per host to avoid overloading
 * fragile IPTV servers or triggering HTTP 429/WAF throttling.
 */
object IptvNetworkPool {
    private const val DEFAULT_CONNECT_TIMEOUT_SEC = 20L
    private const val DEFAULT_READ_TIMEOUT_SEC = 75L
    private const val DEFAULT_CALL_TIMEOUT_SEC = 180L

    @Volatile
    private var lowRamConfigured: Boolean = false

    private val sharedDispatcher: Dispatcher = Dispatcher().apply {
        maxRequests = 12
        maxRequestsPerHost = 4
    }

    private val sharedConnectionPool: ConnectionPool = ConnectionPool(
        maxIdleConnections = 6,
        keepAliveDuration = 5,
        timeUnit = TimeUnit.MINUTES
    )

    val sharedClient: OkHttpClient = OkHttpClient.Builder()
        .dispatcher(sharedDispatcher)
        .connectionPool(sharedConnectionPool)
        .connectTimeout(DEFAULT_CONNECT_TIMEOUT_SEC, TimeUnit.SECONDS)
        .readTimeout(DEFAULT_READ_TIMEOUT_SEC, TimeUnit.SECONDS)
        .callTimeout(DEFAULT_CALL_TIMEOUT_SEC, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    /**
     * Scales concurrency bounds down on low-RAM Android TV boxes (1-2 GB RAM)
     * to prevent socket/buffer spikes and background OOM kills.
     */
    fun configureForLowRam(isLowRam: Boolean) {
        lowRamConfigured = isLowRam
        if (isLowRam) {
            sharedDispatcher.maxRequests = 8
            sharedDispatcher.maxRequestsPerHost = 3
        } else {
            sharedDispatcher.maxRequests = 12
            sharedDispatcher.maxRequestsPerHost = 4
        }
    }

    fun isLowRamMode(): Boolean = lowRamConfigured

    /**
     * Derives a lightweight client sharing the same pool and dispatcher with bounded timeouts.
     * Uses a longer read window for slow IPTV responses while retaining a hard call-time limit.
     */
    fun clientFor(baseClient: OkHttpClient, timeoutSec: Int?): OkHttpClient {
        val sec = timeoutSec?.coerceIn(10, 90)?.toLong() ?: return baseClient
        val connectSec = (sec / 3L).coerceIn(10L, 20L)
        // IPTV providers often pause while generating large playlists/catalog pages.
        // Allow a longer quiet read window without increasing parser buffers or parallelism.
        val readSec = (sec * 5L / 4L).coerceIn(30L, 90L)
        // Keep a hard upper bound so a dead provider cannot freeze the UI indefinitely.
        val callSec = (sec * 2L).coerceIn(60L, 180L)
        return baseClient.newBuilder()
            .connectTimeout(connectSec, TimeUnit.SECONDS)
            .readTimeout(readSec, TimeUnit.SECONDS)
            .callTimeout(callSec, TimeUnit.SECONDS)
            .build()
    }

    /**
     * Derives a client sharing this pool/dispatcher for auxiliary services (QR, diagnostics, updates).
     * Avoids allocating extra thread pools and DNS caches per service.
     */
    fun deriveClient(
        connectTimeoutSec: Long = 10L,
        readTimeoutSec: Long = 15L,
        writeTimeoutSec: Long = 15L,
        callTimeoutSec: Long = 25L
    ): OkHttpClient {
        return sharedClient.newBuilder()
            .connectTimeout(connectTimeoutSec, TimeUnit.SECONDS)
            .readTimeout(readTimeoutSec, TimeUnit.SECONDS)
            .writeTimeout(writeTimeoutSec, TimeUnit.SECONDS)
            .callTimeout(callTimeoutSec, TimeUnit.SECONDS)
            .build()
    }

    /**
     * Bounded image client sharing the common OkHttp pool so Coil does not spawn a second idle pool.
     */
    fun createSharedImageClient(): OkHttpClient {
        return deriveClient(
            connectTimeoutSec = 10L,
            readTimeoutSec = 15L,
            writeTimeoutSec = 10L,
            callTimeoutSec = 25L
        )
    }

    /**
     * Fast-fail client for lightweight metadata/EPG probes so slow endpoints never block sync.
     */
    fun fastProbeClient(baseClient: OkHttpClient): OkHttpClient {
        return baseClient.newBuilder()
            .connectTimeout(8L, TimeUnit.SECONDS)
            .readTimeout(12L, TimeUnit.SECONDS)
            .callTimeout(20L, TimeUnit.SECONDS)
            .build()
    }

    fun evictIdleConnections() {
        runCatching { sharedConnectionPool.evictAll() }
    }
}
