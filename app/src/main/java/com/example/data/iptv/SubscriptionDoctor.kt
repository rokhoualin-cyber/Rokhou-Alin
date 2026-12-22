package com.example.data.iptv

import com.example.data.local.ChannelEntity
import java.util.Locale

data class DoctorProbe(
    val stage: String,
    val ok: Boolean,
    val httpCode: Int? = null,
    val latencyMs: Long = 0L,
    val detail: String
)

data class SubscriptionDoctorReport(
    val subscriptionId: Long,
    val subscriptionName: String,
    val subscriptionType: String,
    val maskedHost: String,
    val overallStatus: String,
    val winningStrategy: String,
    val dnsOk: Boolean,
    val probes: List<DoctorProbe>,
    val liveCount: Int = 0,
    val vodCount: Int = 0,
    val seriesCount: Int = 0,
    val suggestedFallbackMode: String = "",
    val redactedSummary: String = ""
)

/**
 * Normalizes channel display names to locate backup / alternative quality streams
 * across the user's loaded catalog when a live stream stalls or fails.
 */
fun normalizeChannelMatchKey(rawName: String): String {
    var cleaned = rawName.lowercase(Locale.ROOT)
        .replace(Regex("""\[[^\]]*]|\([^)]*\)"""), " ")
        .replace(Regex("""\b(4k|uhd|fhd|hd|sd|hevc|h\.?265|vip|raw|backup|alt|low|plus|fr|ar|en|uk|us|tr|dz|ma|tn|es|de|it|pt|vip)\b"""), " ")
        .replace(Regex("""[^a-z0-9\u0600-\u06FF]+"""), " ")
        .trim()
    cleaned = cleaned.replace(Regex("""\s+"""), " ")
    return cleaned
}

fun findAlternativeChannels(
    target: ChannelEntity,
    allChannels: List<ChannelEntity>,
    maxResults: Int = 6
): List<ChannelEntity> {
    val targetKey = normalizeChannelMatchKey(target.name)
    if (targetKey.length < 3) return emptyList()
    return allChannels
        .asSequence()
        .filter { it.id != target.id && it.streamUrl != target.streamUrl && it.streamUrl.isNotBlank() }
        .filter { candidate ->
            val key = normalizeChannelMatchKey(candidate.name)
            key.length >= 3 && (key == targetKey || key.startsWith("$targetKey ") || targetKey.startsWith("$key "))
        }
        .sortedWith(
            compareByDescending<ChannelEntity> { it.isAvailableVerified != false }
                .thenByDescending { it.subscriptionId != target.subscriptionId }
                .thenBy { it.name.length }
        )
        .take(maxResults)
        .toList()
}
