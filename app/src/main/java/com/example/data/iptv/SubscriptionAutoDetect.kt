package com.example.data.iptv

import com.example.data.local.SubscriptionType

/** Subscription fields detected from any pasted link, QR payload or provider message. */
data class DetectedSubscription(
    val name: String = "",
    val type: SubscriptionType,
    val serverUrl: String = "",
    val username: String = "",
    val password: String = "",
    val macAddress: String = "",
    val complete: Boolean = true,
)

/**
 * Detects a subscription from free text using the universal parser:
 * Xtream links (get.php, player_api.php, panel_api.php, stream URLs, xtream://),
 * M3U/M3U8 playlists, Stalker portal + MAC, JSON/deep-link payloads and provider
 * messages with labelled credentials. Returns null when nothing usable is found.
 */
fun detectSubscriptionText(raw: String): DetectedSubscription? {
    val parsed = UniversalSubscriptionParser.parse(raw) ?: return null
    return when (parsed.type) {
        "xtream" -> DetectedSubscription(
            name = parsed.name,
            type = SubscriptionType.XTREAM,
            serverUrl = parsed.server,
            username = parsed.username,
            password = parsed.password,
            complete = parsed.server.isNotBlank() && parsed.username.isNotBlank() && parsed.password.isNotBlank(),
        )
        "m3u8" -> DetectedSubscription(
            name = parsed.name,
            type = SubscriptionType.M3U8,
            serverUrl = parsed.playlistUrl.ifBlank { parsed.server },
            complete = parsed.playlistUrl.ifBlank { parsed.server }.isNotBlank(),
        )
        "m3u" -> DetectedSubscription(
            name = parsed.name,
            type = SubscriptionType.M3U,
            serverUrl = parsed.playlistUrl.ifBlank { parsed.server },
            complete = parsed.playlistUrl.ifBlank { parsed.server }.isNotBlank(),
        )
        "stalker" -> DetectedSubscription(
            name = parsed.name,
            type = SubscriptionType.STALKER,
            serverUrl = UniversalSubscriptionParser.stalkerPortalBase(parsed.server),
            macAddress = parsed.mac,
            complete = parsed.server.isNotBlank() && parsed.mac.isNotBlank(),
        )
        else -> null
    }
}
