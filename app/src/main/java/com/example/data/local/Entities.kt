package com.example.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

enum class SubscriptionType {
    XTREAM, M3U, M3U8, STALKER;

    companion object {
        fun fromStringOrNull(raw: String?): SubscriptionType? =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) }
    }
}

enum class ExpiryStatus {
    ACTIVE, EXPIRED, UNKNOWN, REJECTED;

    companion object {
        fun fromStringOrDefault(raw: String?, fallback: ExpiryStatus = UNKNOWN): ExpiryStatus =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: fallback
    }
}

enum class SubscriptionStatus {
    ACTIVE,
    CONNECTED,
    UNKNOWN_EXPIRY,
    EXPIRED,
    EMPTY_CATALOG,
    NETWORK_ERROR,
    ERROR,
    DISABLED,
    AUTH_FAILED,
    UNREACHABLE,
    PARTIAL;

    companion object {
        fun fromStringOrDefault(raw: String?, fallback: SubscriptionStatus = UNKNOWN_EXPIRY): SubscriptionStatus =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: fallback
    }
}

@Entity(tableName = "subscriptions")
data class SubscriptionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val type: String, // SubscriptionType.name
    val serverUrl: String,
    val username: String = "",
    val encryptedPassword: String = "",
    val macAddress: String = "",
    val extraParamsJson: String = "",
    val isActive: Boolean = true,
    val isDefault: Boolean = false,
    val status: String = SubscriptionStatus.UNKNOWN_EXPIRY.name,
    val expiryStatus: String = ExpiryStatus.UNKNOWN.name,
    val expiryEpochSeconds: Long? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val lastValidatedAt: Long = 0L,
    val lastConnectedAt: Long = 0L,
    val channelsCount: Int = 0,
    val moviesCount: Int = 0,
    val seriesCount: Int = 0,
    val lastSyncAt: Long = 0L,
    val lastError: String = "",
    val showLive: Boolean = true,
    val showMovies: Boolean = true,
    val showSeries: Boolean = true
)

@Entity(
    tableName = "channels",
    indices = [Index("subscriptionId"), Index("category"), Index("isSport"), Index("isKids")]
)
data class ChannelEntity(
    @PrimaryKey val id: String, // "${subscriptionId}_live_${streamId}"
    val subscriptionId: Long,
    val streamId: String,
    val name: String,
    val streamUrl: String,
    val logoUrl: String = "",
    val category: String = "Général",
    val country: String = "",
    val bouquet: String = "",
    val epgChannelId: String = "",
    val currentProgram: String = "",
    val nextProgram: String = "",
    val currentProgramTime: String = "",
    val nextProgramTime: String = "",
    val hasCatchup: Boolean = false,
    val catchupDays: Int = 0,
    val catchupSourceTemplate: String = "",
    val isSport: Boolean = false,
    val isKids: Boolean = false,
    val isAdult: Boolean = false,
    val isAvailableVerified: Boolean? = null,
    val lastCheckedAt: Long = 0L
)

@Entity(
    tableName = "categories",
    indices = [Index("subscriptionId"), Index("mediaType")]
)
data class CategoryEntity(
    @PrimaryKey val id: String, // "${subscriptionId}_${mediaType}_${categoryId}"
    val subscriptionId: Long,
    val mediaType: String, // "LIVE", "VOD", "SERIES"
    val categoryId: String,
    val name: String,
    val sortOrder: Int = 0
)

@Entity(
    tableName = "vod_movies",
    indices = [Index("subscriptionId"), Index("genre"), Index("isKids")]
)
data class VodEntity(
    @PrimaryKey val id: String, // "${subscriptionId}_vod_${streamId}"
    val subscriptionId: Long,
    val streamId: String,
    val title: String,
    val description: String = "",
    val genre: String = "Cinéma",
    val year: String = "",
    val durationMinutes: Int = 0,
    val posterUrl: String = "",
    val backdropUrl: String = "",
    val streamUrl: String,
    val containerExtension: String = "mp4",
    val rating: String = "",
    val addedTimestamp: Long = 0L,
    val isPopular: Boolean = false,
    val isRecent: Boolean = false,
    val isKids: Boolean = false,
    val isAdult: Boolean = false
)

@Entity(
    tableName = "series_items",
    indices = [Index("subscriptionId"), Index("genre"), Index("isKids")]
)
data class SeriesEntity(
    @PrimaryKey val id: String, // "${subscriptionId}_series_${seriesId}"
    val subscriptionId: Long,
    val seriesId: String,
    val title: String,
    val summary: String = "",
    val genre: String = "Séries",
    val year: String = "",
    val posterUrl: String = "",
    val backdropUrl: String = "",
    val rating: String = "",
    val lastModified: Long = 0L,
    val isPopular: Boolean = false,
    val isRecent: Boolean = false,
    val isKids: Boolean = false,
    val isAdult: Boolean = false
)

@Entity(
    tableName = "series_episodes",
    indices = [Index("seriesDbId"), Index("subscriptionId")]
)
data class EpisodeEntity(
    @PrimaryKey val id: String,
    val seriesDbId: String,
    val subscriptionId: Long,
    val seasonNumber: Int,
    val episodeNumber: Int,
    val title: String,
    val summary: String = "",
    val durationMinutes: Int = 0,
    val streamUrl: String,
    val posterUrl: String = ""
)

@Entity(
    tableName = "epg_programs",
    indices = [Index("subscriptionId"), Index("channelStreamId"), Index("hasArchive")]
)
data class EpgProgramEntity(
    @PrimaryKey val id: String,
    val subscriptionId: Long,
    val channelStreamId: String,
    val channelName: String,
    val epgChannelId: String = "",
    val title: String,
    val description: String = "",
    val startEpochSeconds: Long,
    val endEpochSeconds: Long,
    val hasArchive: Boolean = false,
    val archiveUrl: String = ""
)

@Entity(tableName = "favorites")
data class FavoriteEntity(
    @PrimaryKey val key: String, // "${mediaType}:${itemId}"
    val mediaType: String, // LIVE, VOD, SERIES
    val itemId: String,
    val subscriptionId: Long,
    val title: String,
    val subtitle: String = "",
    val posterUrl: String = "",
    val streamUrl: String = "",
    val addedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "watch_history")
data class HistoryEntity(
    @PrimaryKey val key: String, // "${mediaType}:${itemId}"
    val mediaType: String, // LIVE, VOD, SERIES, EPISODE, REPLAY
    val itemId: String,
    val subscriptionId: Long,
    val title: String,
    val subtitle: String = "",
    val posterUrl: String = "",
    val streamUrl: String,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val seriesDbId: String = "",
    val seasonNumber: Int = 0,
    val episodeNumber: Int = 0,
    val watchedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "license_records")
data class LicenseRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val planId: String,
    val planName: String,
    val licenseKey: String,
    val status: String, // ACTIVE, PENDING_PAYMENT, EXPIRED
    val devicesAllowed: Int,
    val startAt: Long,
    val endAt: Long,
    val priceLabel: String,
    val paymentProvider: String,
    val receiptRef: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "diagnostic_logs")
data class DiagnosticLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestamp: Long = System.currentTimeMillis(),
    val level: String, // INFO, WARN, ERROR
    val source: String,
    val message: String
)

@Entity(tableName = "app_notifications")
data class AppNotificationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val body: String,
    val category: String, // UPDATE, SYNC, LICENSE, SYSTEM
    val isRead: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "radio_stations")
data class RadioStationEntity(
    @PrimaryKey val id: String,
    val name: String,
    val streamUrl: String,
    val country: String = "",
    val category: String = "Radio",
    val logoUrl: String = "",
    val isQuranRadio: Boolean = false,
    val isFavorite: Boolean = false,
    val addedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "stremio_addons")
data class StremioAddonEntity(
    @PrimaryKey val addonId: String,
    val name: String,
    val version: String,
    val description: String,
    val manifestUrl: String,
    val baseUrl: String,
    val catalogsJson: String,
    val typesCsv: String,
    val addedAt: Long = System.currentTimeMillis()
)
