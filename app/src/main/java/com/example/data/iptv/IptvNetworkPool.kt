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
    private const val DEFAULT_CONNECT_TIMEOUT_SEC = 15L
    private const val DEFAULT_READ_TIMEOUT_SEC = 45L
    private const val DEFAULT_CALL_TIMEOUT_SEC = 180L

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
     * Derives a lightweight client sharing the same pool and dispatcher with bounded timeouts.
     * Prevents multi-minute stalls (previously hardcoded to 240s read / 600s call).
     */
    fun clientFor(baseClient: OkHttpClient, timeoutSec: Int?): OkHttpClient {
        val sec = timeoutSec?.coerceIn(10, 90)?.toLong() ?: return baseClient
        val connectSec = sec.coerceIn(10L, 20L)
        val readSec = (sec * 2L).coerceIn(25L, 90L)
        val callSec = (sec * 4L).coerceIn(90L, 240L)
        return baseClient.newBuilder()
            .connectTimeout(connectSec, TimeUnit.SECONDS)
            .readTimeout(readSec, TimeUnit.SECONDS)
            .callTimeout(callSec, TimeUnit.SECONDS)
            .build()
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
