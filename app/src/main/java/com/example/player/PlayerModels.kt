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
