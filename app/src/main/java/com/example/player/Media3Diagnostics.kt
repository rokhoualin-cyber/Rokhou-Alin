package com.example.player

import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.HttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.extractor.DefaultExtractorsFactory
import androidx.media3.extractor.ts.DefaultTsPayloadReaderFactory
import java.util.Locale

internal val PLAYER_FALLBACK_USER_AGENTS = listOf(
    "RokhouDigitalPro/3.0",
    "IPTVSmartersPro/1.0",
    "VLC/3.0.20 LibVLC/3.0.20",
    "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 Chrome/124.0.0.0 Safari/537.36"
)

object Media3Diagnostics {

    fun inferMediaMimeType(streamUrl: String): String? {
        val cleanPath = streamUrl.trim()
            .substringBefore('?')
            .substringBefore('#')
            .lowercase(Locale.ROOT)
        return when {
            cleanPath.endsWith(".m3u8") -> MimeTypes.APPLICATION_M3U8
            cleanPath.endsWith(".mpd") -> MimeTypes.APPLICATION_MPD
            cleanPath.endsWith(".mp4") || cleanPath.endsWith(".m4v") -> MimeTypes.VIDEO_MP4
            cleanPath.endsWith(".mkv") -> MimeTypes.VIDEO_MATROSKA
            cleanPath.endsWith(".webm") -> MimeTypes.VIDEO_WEBM
            cleanPath.endsWith(".ts") -> MimeTypes.VIDEO_MP2T
            else -> null
        }
    }

    fun buildMediaItem(streamUrl: String): MediaItem {
        val builder = MediaItem.Builder().setUri(streamUrl.trim())
        inferMediaMimeType(streamUrl)?.let { builder.setMimeType(it) }
        return builder.build()
    }

    @OptIn(UnstableApi::class)
    fun createHttpDataSourceFactory(
        userAgent: String = PLAYER_FALLBACK_USER_AGENTS.first(),
        networkTimeoutSec: Int = 15,
        extraHeaders: Map<String, String> = emptyMap()
    ): DefaultHttpDataSource.Factory {
        val timeoutMs = networkTimeoutSec.coerceIn(5, 45) * 1000
        return DefaultHttpDataSource.Factory()
            .setUserAgent(userAgent)
            .setAllowCrossProtocolRedirects(true)
            .setConnectTimeoutMs(timeoutMs)
            .setReadTimeoutMs(timeoutMs + 8_000)
            .apply {
                if (extraHeaders.isNotEmpty()) {
                    setDefaultRequestProperties(extraHeaders)
                }
            }
    }

    @OptIn(UnstableApi::class)
    fun createLoadControl(): DefaultLoadControl =
        DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                10_000, // minBufferMs
                45_000, // maxBufferMs
                1_500,  // bufferForPlaybackMs
                3_500   // bufferForPlaybackAfterRebufferMs
            )
            .setPrioritizeTimeOverSizeThresholds(true)
            .build()

    @OptIn(UnstableApi::class)
    fun createExtractorsFactory(): DefaultExtractorsFactory =
        DefaultExtractorsFactory()
            .setTsExtractorFlags(DefaultTsPayloadReaderFactory.FLAG_ALLOW_NON_IDR_KEYFRAMES)
            .setConstantBitrateSeekingEnabled(true)

    @OptIn(UnstableApi::class)
    fun extractHttpStatusCode(error: PlaybackException): Int? {
        var cursor: Throwable? = error.cause ?: error
        var depth = 0
        while (cursor != null && depth < 10) {
            if (cursor is HttpDataSource.InvalidResponseCodeException) {
                return cursor.responseCode
            }
            cursor = cursor.cause
            depth++
        }
        return null
    }

    fun buildStreamCandidates(primaryUrl: String): List<String> {
        val trimmed = primaryUrl.trim()
        if (trimmed.isBlank()) return emptyList()
        val splitIdx = trimmed.indexOfAny(charArrayOf('?', '#'))
        val cleanPath = if (splitIdx >= 0) trimmed.substring(0, splitIdx) else trimmed
        val suffix = if (splitIdx >= 0) trimmed.substring(splitIdx) else ""
        val lowerPath = cleanPath.lowercase(Locale.ROOT)
        val candidates = mutableListOf(trimmed)
        when {
            lowerPath.endsWith(".m3u8") -> {
                val stem = cleanPath.dropLast(5)
                candidates.add("$stem.ts$suffix")
                if (lowerPath.contains("/live/")) {
                    candidates.add("$stem$suffix")
                }
            }
            lowerPath.endsWith(".ts") -> {
                val stem = cleanPath.dropLast(3)
                candidates.add("$stem.m3u8$suffix")
                if (lowerPath.contains("/live/")) {
                    candidates.add("$stem$suffix")
                }
            }
            lowerPath.contains("/live/") -> {
                val lastSegment = cleanPath.substringAfterLast('/')
                if (!lastSegment.contains('.')) {
                    candidates.add("$cleanPath.ts$suffix")
                    candidates.add("$cleanPath.m3u8$suffix")
                }
            }
        }
        return candidates.distinct()
    }

    @OptIn(UnstableApi::class)
    fun shouldRetryWithFallbackUserAgent(error: PlaybackException): Boolean {
        val httpCode = extractHttpStatusCode(error) ?: return false
        return httpCode == 401 || httpCode == 403 || httpCode == 406 || httpCode == 518 || httpCode >= 600
    }

    @OptIn(UnstableApi::class)
    fun shouldRetryWithStreamOrUserAgentFallback(error: PlaybackException): Boolean {
        if (shouldRetryWithFallbackUserAgent(error)) return true
        val httpCode = extractHttpStatusCode(error)
        if (httpCode != null && (httpCode == 404 || httpCode == 410 || httpCode in 500..599)) {
            return true
        }
        return when (error.errorCode) {
            PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
            PlaybackException.ERROR_CODE_IO_UNSPECIFIED,
            PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED,
            PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED,
            PlaybackException.ERROR_CODE_PARSING_MANIFEST_MALFORMED,
            PlaybackException.ERROR_CODE_PARSING_MANIFEST_UNSUPPORTED -> true
            else -> false
        }
    }

    @OptIn(UnstableApi::class)
    fun formatPlayerErrorDiagnostic(error: PlaybackException): String {
        val httpCode = extractHttpStatusCode(error)
        if (httpCode != null) {
            return when {
                httpCode == 401 || httpCode == 403 ->
                    "Accès flux refusé (HTTP $httpCode) : identifiants incorrects, connexions actives dépassées, jeton expiré ou User-Agent bloqué."
                httpCode == 404 || httpCode == 410 ->
                    "Flux introuvable ou expiré sur le serveur IPTV (HTTP $httpCode)."
                httpCode == 429 ->
                    "Trop de connexions simultanées autorisées sur cet abonnement (HTTP 429)."
                httpCode == 518 || httpCode >= 600 ->
                    "Blocage proxy / WAF fournisseur (HTTP $httpCode) : essayez Reconnecter ou vérifiez l'abonnement."
                httpCode in 500..599 ->
                    "Erreur temporaire du serveur IPTV (HTTP $httpCode)."
                else ->
                    "Erreur serveur de diffusion (HTTP $httpCode)."
            }
        }
        return when (error.errorCode) {
            PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT ->
                "Délai réseau dépassé : le flux met trop de temps à répondre."
            PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
            PlaybackException.ERROR_CODE_IO_CLEARTEXT_NOT_PERMITTED ->
                "Connexion réseau impossible vers ce flux vidéo (Code ${error.errorCode})."
            PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED,
            PlaybackException.ERROR_CODE_PARSING_MANIFEST_MALFORMED,
            PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED,
            PlaybackException.ERROR_CODE_PARSING_MANIFEST_UNSUPPORTED ->
                "Format vidéo, manifeste HLS ou flux TS incompatible (Code ${error.errorCode})."
            PlaybackException.ERROR_CODE_DECODER_INIT_FAILED,
            PlaybackException.ERROR_CODE_DECODING_FAILED,
            PlaybackException.ERROR_CODE_AUDIO_TRACK_INIT_FAILED ->
                "Décodeur matériel de l'appareil incompatible avec ce codec."
            else ->
                error.localizedMessage?.takeIf { it.isNotBlank() }
                    ?: "Flux momentanément indisponible (${error.errorCodeName})."
        }
    }
}
