package com.example.player

import androidx.compose.runtime.Immutable

@Immutable
data class PlaybackRequest(
    val mediaType: String, // LIVE, VOD, EPISODE, REPLAY
    val itemId: String,
    val subscriptionId: Long,
    val title: String,
    val subtitle: String = "",
    val posterUrl: String = "",
    val streamUrl: String,
    val resumePositionMs: Long = 0L,
    val seriesDbId: String = "",
    val seasonNumber: Int = 0,
    val episodeNumber: Int = 0,
    val programInfo: String = "",
    val headers: Map<String, String> = emptyMap(),
    val allowUserAgentFallback: Boolean = true
)

@Immutable
data class TrackOption(
    val groupIndex: Int,
    val trackIndex: Int,
    val label: String,
    val isSelected: Boolean
)

/** Playback speed choices inspired by TiviMate / OTT Navigator. */
object PlaybackSpeedController {
    val options: List<Float> = listOf(0.25f, 0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 1.75f, 2.0f)

    fun normalize(speed: Float): Float =
        options.minByOrNull { kotlin.math.abs(it - speed) } ?: 1.0f

    fun step(current: Float, delta: Int): Float {
        val index = options.indexOf(normalize(current))
        return options[(index + delta).coerceIn(0, options.lastIndex)]
    }

    fun label(speed: Float): String {
        val normalized = normalize(speed)
        return if (normalized == normalized.toInt().toFloat()) "${normalized.toInt()}x"
        else "${normalized.toString().trimEnd('0')}x"
    }
}

/** TV remote / D-pad shortcuts shared by player UI and tests. */
enum class PlayerShortcut(val description: String) {
    PLAY_PAUSE("Lecture / Pause"),
    SEEK_BACK_10("Reculer 10s"),
    SEEK_FORWARD_10("Avancer 10s"),
    SEEK_BACK_30("Reculer 30s"),
    SEEK_FORWARD_30("Avancer 30s"),
    SPEED_UP("Vitesse +"),
    SPEED_DOWN("Vitesse -"),
    ASPECT_NEXT("Format d'image"),
    CHANNEL_UP("Chaîne suivante"),
    CHANNEL_DOWN("Chaîne précédente")
}

/** Aspect ratio modes for Media3 PlayerView. */
enum class VideoAspectMode(val label: String, val tag: String) {
    FIT("Ajuster à l'écran", "fit"),
    FILL("Remplir (étirer)", "fill"),
    ZOOM("Zoom (recadrer)", "zoom");

    fun next(): VideoAspectMode = entries[(ordinal + 1) % entries.size]
}

/**
 * Accumulates digits typed on a TV remote to zap directly to a channel number.
 * Kept pure so the numeric zapping logic can be unit tested without a device.
 */
object ChannelNumberZap {
    const val MAX_DIGITS = 4

    fun append(current: String, digit: Char, maxDigits: Int = MAX_DIGITS): String {
        if (digit !in '0'..'9' || maxDigits <= 0) return current
        return (current + digit).takeLast(maxDigits)
    }

    fun parse(buffer: String): Int? =
        buffer.takeIf { it.isNotBlank() && it.all { ch -> ch in '0'..'9' } }
            ?.toIntOrNull()
            ?.takeIf { it > 0 }

    /** Returns the zero-based channel index for a 1-based channel number, or null if out of range. */
    fun resolveIndex(buffer: String, channelCount: Int): Int? {
        val number = parse(buffer) ?: return null
        if (channelCount <= 0) return null
        val index = number - 1
        return index.takeIf { it in 0 until channelCount }
    }
}
