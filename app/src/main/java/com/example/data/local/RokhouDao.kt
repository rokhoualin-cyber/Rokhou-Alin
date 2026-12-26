package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface RokhouDao {

    // Subscriptions
    @Query("SELECT * FROM subscriptions ORDER BY isDefault DESC, id DESC")
    fun observeSubscriptions(): Flow<List<SubscriptionEntity>>

    @Query("SELECT * FROM subscriptions WHERE isActive = 1 ORDER BY isDefault DESC, id DESC")
    suspend fun getActiveSubscriptions(): List<SubscriptionEntity>

    @Query("SELECT * FROM subscriptions")
    suspend fun getAllSubscriptionsOnce(): List<SubscriptionEntity>

    @Query("SELECT * FROM subscriptions WHERE id = :id")
    suspend fun getSubscriptionById(id: Long): SubscriptionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSubscription(sub: SubscriptionEntity): Long

    @Update
    suspend fun updateSubscription(sub: SubscriptionEntity)

    @Query("UPDATE subscriptions SET isDefault = (id = :id)")
    suspend fun setDefaultSubscription(id: Long)

    @Query("UPDATE subscriptions SET isActive = CASE WHEN id = :id THEN 1 ELSE isActive END, isDefault = (id = :id)")
    suspend fun activateAndSetDefaultPreservingOthers(id: Long)

    @Query("UPDATE subscriptions SET isActive = (id = :id), isDefault = (id = :id)")
    suspend fun activateOnlySubscription(id: Long)

    @Query("UPDATE subscriptions SET showLive = :showLive, showMovies = :showMovies, showSeries = :showSeries WHERE id = :id")
    suspend fun updateSubscriptionSections(id: Long, showLive: Boolean, showMovies: Boolean, showSeries: Boolean)

    @Query("DELETE FROM subscriptions WHERE id = :id")
    suspend fun deleteSubscriptionById(id: Long)

    // Channels
    @Query("""
        SELECT c.* FROM channels c
        INNER JOIN subscriptions s ON c.subscriptionId = s.id
        WHERE s.isActive = 1 AND s.showLive = 1 AND (:includeAdult = 1 OR c.isAdult = 0)
        ORDER BY c.name ASC
        LIMIT 10000
    """)
    fun observeActiveChannels(includeAdult: Boolean): Flow<List<ChannelEntity>>

    @Query("""
        SELECT COUNT(*) FROM channels c
        INNER JOIN subscriptions s ON c.subscriptionId = s.id
        WHERE s.isActive = 1 AND s.showLive = 1 AND (:includeAdult = 1 OR c.isAdult = 0)
    """)
    suspend fun countActiveChannels(includeAdult: Boolean): Int

    @Query("SELECT COUNT(*) FROM channels WHERE subscriptionId = :subId")
    suspend fun countChannelsForSubscription(subId: Long): Int

    @Query("SELECT COUNT(*) FROM vod_movies WHERE subscriptionId = :subId")
    suspend fun countMoviesForSubscription(subId: Long): Int

    @Query("SELECT COUNT(*) FROM series_items WHERE subscriptionId = :subId")
    suspend fun countSeriesForSubscription(subId: Long): Int

    @Query("SELECT * FROM channels WHERE id = :id")
    suspend fun getChannelById(id: String): ChannelEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertChannels(channels: List<ChannelEntity>)

    @Transaction
    suspend fun insertChannelsBatched(channels: List<ChannelEntity>, clearSubId: Long? = null) {
        if (clearSubId != null) deleteChannelsForSubscription(clearSubId)
        channels.chunked(450).forEach { insertChannels(it) }
    }

    @Query("DELETE FROM channels WHERE subscriptionId = :subId")
    suspend fun deleteChannelsForSubscription(subId: Long)

    @Query("UPDATE channels SET id = CAST(:targetId AS TEXT) || substr(id, length(CAST(:stagingId AS TEXT)) + 1), subscriptionId = :targetId WHERE subscriptionId = :stagingId")
    suspend fun moveStagedChannels(targetId: Long, stagingId: Long)

    @Query("UPDATE vod_movies SET id = CAST(:targetId AS TEXT) || substr(id, length(CAST(:stagingId AS TEXT)) + 1), subscriptionId = :targetId WHERE subscriptionId = :stagingId")
    suspend fun moveStagedMovies(targetId: Long, stagingId: Long)

    @Query("UPDATE series_items SET id = CAST(:targetId AS TEXT) || substr(id, length(CAST(:stagingId AS TEXT)) + 1), subscriptionId = :targetId WHERE subscriptionId = :stagingId")
    suspend fun moveStagedSeries(targetId: Long, stagingId: Long)

    @Query("UPDATE series_episodes SET id = CAST(:targetId AS TEXT) || substr(id, length(CAST(:stagingId AS TEXT)) + 1), seriesDbId = CAST(:targetId AS TEXT) || substr(seriesDbId, length(CAST(:stagingId AS TEXT)) + 1), subscriptionId = :targetId WHERE subscriptionId = :stagingId")
    suspend fun moveStagedEpisodes(targetId: Long, stagingId: Long)

    @Query("UPDATE epg_programs SET id = CAST(:targetId AS TEXT) || substr(id, length(CAST(:stagingId AS TEXT)) + 1), subscriptionId = :targetId WHERE subscriptionId = :stagingId")
    suspend fun moveStagedEpg(targetId: Long, stagingId: Long)

    @Query("UPDATE categories SET id = CAST(:targetId AS TEXT) || substr(id, length(CAST(:stagingId AS TEXT)) + 1), subscriptionId = :targetId WHERE subscriptionId = :stagingId")
    suspend fun moveStagedCategories(targetId: Long, stagingId: Long)

    @Query("UPDATE channels SET isAvailableVerified = :available, lastCheckedAt = :checkedAt WHERE id = :channelId")
    suspend fun updateChannelAvailability(channelId: String, available: Boolean, checkedAt: Long)

    @Query("UPDATE channels SET currentProgram = :current, nextProgram = :next WHERE id = :channelId")
    suspend fun updateChannelEpgSummary(channelId: String, current: String, next: String)

    @Transaction
    suspend fun updateChannelsEpgSummaries(updates: List<Triple<String, String, String>>) {
        updates.forEach { (channelId, current, next) ->
            updateChannelEpgSummary(channelId, current, next)
        }
    }

    /**
     * Inserts a mixed catalog batch in a single SQLite transaction to avoid per-table fsync overhead.
     */
    @Transaction
    suspend fun insertCatalogBatch(
        channels: List<ChannelEntity> = emptyList(),
        movies: List<VodEntity> = emptyList(),
        series: List<SeriesEntity> = emptyList(),
        episodes: List<EpisodeEntity> = emptyList()
    ) {
        if (channels.isNotEmpty()) channels.chunked(450).forEach { insertChannels(it) }
        if (movies.isNotEmpty()) movies.chunked(450).forEach { insertMovies(it) }
        if (series.isNotEmpty()) series.chunked(450).forEach { insertSeries(it) }
        if (episodes.isNotEmpty()) episodes.chunked(450).forEach { insertEpisodes(it) }
    }

    // Categories & Bouquets
    @Query("""
        SELECT cat.* FROM categories cat
        INNER JOIN subscriptions s ON cat.subscriptionId = s.id
        WHERE s.isActive = 1
          AND cat.mediaType = :mediaType
          AND (
              (:mediaType = 'LIVE' AND s.showLive = 1)
              OR (:mediaType = 'VOD' AND s.showMovies = 1)
              OR (:mediaType = 'SERIES' AND s.showSeries = 1)
          )
        ORDER BY cat.sortOrder ASC, cat.name ASC
    """)
    fun observeActiveCategories(mediaType: String): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM categories WHERE subscriptionId = :subId ORDER BY mediaType ASC, sortOrder ASC, name ASC")
    suspend fun getCategoriesForSubscriptionOnce(subId: Long): List<CategoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCategories(categories: List<CategoryEntity>)

    @Query("DELETE FROM categories WHERE subscriptionId = :subId")
    suspend fun deleteCategoriesForSubscription(subId: Long)

    @Query("DELETE FROM categories WHERE subscriptionId = :subId AND mediaType = :mediaType")
    suspend fun deleteCategoriesForSubscriptionByType(subId: Long, mediaType: String)

    @Transaction
    suspend fun replaceCategoriesForSubscription(subId: Long, mediaType: String, categories: List<CategoryEntity>) {
        deleteCategoriesForSubscriptionByType(subId, mediaType)
        categories.chunked(400).forEach { insertCategories(it) }
    }

    // VOD Movies
    @Query("""
        SELECT v.* FROM vod_movies v
        INNER JOIN subscriptions s ON v.subscriptionId = s.id
        WHERE s.isActive = 1 AND s.showMovies = 1 AND (:includeAdult = 1 OR v.isAdult = 0)
        ORDER BY v.addedTimestamp DESC, v.title ASC
        LIMIT 6000
    """)
    fun observeActiveMovies(includeAdult: Boolean): Flow<List<VodEntity>>

    @Query("SELECT * FROM vod_movies WHERE id = :id")
    suspend fun getMovieById(id: String): VodEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMovies(movies: List<VodEntity>)

    @Transaction
    suspend fun insertMoviesBatched(movies: List<VodEntity>, clearSubId: Long? = null) {
        if (clearSubId != null) deleteMoviesForSubscription(clearSubId)
        movies.chunked(450).forEach { insertMovies(it) }
    }

    @Query("DELETE FROM vod_movies WHERE subscriptionId = :subId")
    suspend fun deleteMoviesForSubscription(subId: Long)

    // Series & Episodes
    @Query("""
        SELECT sr.* FROM series_items sr
        INNER JOIN subscriptions s ON sr.subscriptionId = s.id
        WHERE s.isActive = 1 AND s.showSeries = 1 AND (:includeAdult = 1 OR sr.isAdult = 0)
        ORDER BY sr.lastModified DESC, sr.title ASC
        LIMIT 6000
    """)
    fun observeActiveSeries(includeAdult: Boolean): Flow<List<SeriesEntity>>

    @Query("SELECT * FROM series_items WHERE id = :id")
    suspend fun getSeriesById(id: String): SeriesEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSeries(series: List<SeriesEntity>)

    @Transaction
    suspend fun insertSeriesBatched(series: List<SeriesEntity>, clearSubId: Long? = null) {
        if (clearSubId != null) deleteSeriesForSubscription(clearSubId)
        series.chunked(450).forEach { insertSeries(it) }
    }

    @Query("DELETE FROM series_items WHERE subscriptionId = :subId")
    suspend fun deleteSeriesForSubscription(subId: Long)

    @Query("SELECT * FROM series_episodes WHERE seriesDbId = :seriesDbId ORDER BY seasonNumber ASC, episodeNumber ASC")
    fun observeEpisodesForSeries(seriesDbId: String): Flow<List<EpisodeEntity>>

    @Query("SELECT * FROM series_episodes WHERE seriesDbId = :seriesDbId ORDER BY seasonNumber ASC, episodeNumber ASC")
    suspend fun getEpisodesForSeriesOnce(seriesDbId: String): List<EpisodeEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEpisodes(episodes: List<EpisodeEntity>)

    @Transaction
    suspend fun insertEpisodesBatched(episodes: List<EpisodeEntity>) {
        episodes.chunked(450).forEach { insertEpisodes(it) }
    }

    @Query("DELETE FROM series_episodes WHERE subscriptionId = :subId")
    suspend fun deleteEpisodesForSubscription(subId: Long)

    // EPG & Replay
    @Query("""
        SELECT e.* FROM epg_programs e
        INNER JOIN subscriptions s ON e.subscriptionId = s.id
        WHERE s.isActive = 1 AND s.showLive = 1 AND e.hasArchive = 1
        ORDER BY e.startEpochSeconds DESC
        LIMIT 500
    """)
    fun observeReplayPrograms(): Flow<List<EpgProgramEntity>>

    @Query("SELECT * FROM epg_programs WHERE subscriptionId = :subId AND channelStreamId = :streamId ORDER BY startEpochSeconds ASC")
    fun observeEpgForChannel(subId: Long, streamId: String): Flow<List<EpgProgramEntity>>

    @Query("""
        SELECT e.* FROM epg_programs e
        INNER JOIN subscriptions s ON e.subscriptionId = s.id
        WHERE s.isActive = 1 AND s.showLive = 1
        ORDER BY e.startEpochSeconds ASC
        LIMIT 1500
    """)
    fun observeAllActiveEpg(): Flow<List<EpgProgramEntity>>

    @Query("""
        SELECT e.* FROM epg_programs e
        INNER JOIN subscriptions s ON e.subscriptionId = s.id
        WHERE s.isActive = 1 AND s.showLive = 1 AND (e.title LIKE '%' || :query || '%' OR e.channelName LIKE '%' || :query || '%')
        LIMIT 40
    """)
    suspend fun searchEpg(query: String): List<EpgProgramEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEpgPrograms(programs: List<EpgProgramEntity>)

    @Query("DELETE FROM epg_programs WHERE subscriptionId = :subId")
    suspend fun deleteEpgForSubscription(subId: Long)

    // Favorites
    @Query("SELECT * FROM favorites ORDER BY addedAt DESC")
    fun observeFavorites(): Flow<List<FavoriteEntity>>

    @Query("SELECT * FROM favorites")
    suspend fun getAllFavoritesOnce(): List<FavoriteEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFavorite(favorite: FavoriteEntity)

    @Query("DELETE FROM favorites WHERE `key` = :key")
    suspend fun removeFavorite(key: String)

    @Query("DELETE FROM favorites")
    suspend fun clearFavorites()

    // Watch History
    @Query("SELECT * FROM watch_history ORDER BY watchedAt DESC")
    fun observeHistory(): Flow<List<HistoryEntity>>

    @Query("SELECT * FROM watch_history")
    suspend fun getAllHistoryOnce(): List<HistoryEntity>

    @Query("SELECT * FROM watch_history WHERE `key` = :key")
    suspend fun getHistoryByKey(key: String): HistoryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertHistory(history: HistoryEntity)

    @Query("DELETE FROM watch_history WHERE `key` = :key")
    suspend fun deleteHistoryItem(key: String)

    @Query("DELETE FROM watch_history")
    suspend fun clearHistory()

    // Licenses
    @Query("SELECT * FROM license_records ORDER BY createdAt DESC")
    fun observeLicenses(): Flow<List<LicenseRecordEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLicense(record: LicenseRecordEntity): Long

    // Diagnostics & Notifications
    @Query("SELECT * FROM diagnostic_logs ORDER BY timestamp DESC LIMIT 200")
    fun observeLogs(): Flow<List<DiagnosticLogEntity>>

    @Insert
    suspend fun insertLog(log: DiagnosticLogEntity)

    @Query("DELETE FROM diagnostic_logs")
    suspend fun clearLogs()

    @Query("SELECT * FROM app_notifications ORDER BY createdAt DESC LIMIT 50")
    fun observeNotifications(): Flow<List<AppNotificationEntity>>

    @Insert
    suspend fun insertNotification(notification: AppNotificationEntity)

    @Query("UPDATE app_notifications SET isRead = 1")
    suspend fun markAllNotificationsRead()

    @Transaction
    suspend fun replaceChannelsForSubscription(subId: Long, channels: List<ChannelEntity>) {
        deleteChannelsForSubscription(subId)
        channels.chunked(400).forEach { insertChannels(it) }
    }

    @Transaction
    suspend fun replaceMoviesForSubscription(subId: Long, movies: List<VodEntity>) {
        deleteMoviesForSubscription(subId)
        movies.chunked(400).forEach { insertMovies(it) }
    }

    @Transaction
    suspend fun replaceSeriesForSubscription(subId: Long, series: List<SeriesEntity>) {
        deleteSeriesForSubscription(subId)
        series.chunked(400).forEach { insertSeries(it) }
    }

    @Transaction
    suspend fun replaceEpisodesForSubscription(subId: Long, episodes: List<EpisodeEntity>) {
        deleteEpisodesForSubscription(subId)
        episodes.chunked(400).forEach { insertEpisodes(it) }
    }

    @Transaction
    suspend fun replaceEpgForSubscription(subId: Long, epg: List<EpgProgramEntity>) {
        deleteEpgForSubscription(subId)
        epg.chunked(400).forEach { insertEpgPrograms(it) }
    }

    @Transaction
    suspend fun replaceSubscriptionContent(
        subId: Long,
        channels: List<ChannelEntity>,
        movies: List<VodEntity>,
        series: List<SeriesEntity>,
        epg: List<EpgProgramEntity>,
        episodes: List<EpisodeEntity> = emptyList()
    ) {
        deleteChannelsForSubscription(subId)
        deleteMoviesForSubscription(subId)
        deleteSeriesForSubscription(subId)
        deleteEpisodesForSubscription(subId)
        deleteEpgForSubscription(subId)
        channels.chunked(400).forEach { insertChannels(it) }
        movies.chunked(400).forEach { insertMovies(it) }
        series.chunked(400).forEach { insertSeries(it) }
        if (episodes.isNotEmpty()) {
            episodes.chunked(400).forEach { insertEpisodes(it) }
        }
        epg.chunked(400).forEach { insertEpgPrograms(it) }
    }

    @Transaction
    suspend fun clearSubscriptionCache(subId: Long) {
        deleteChannelsForSubscription(subId)
        deleteMoviesForSubscription(subId)
        deleteSeriesForSubscription(subId)
        deleteEpisodesForSubscription(subId)
        deleteEpgForSubscription(subId)
        deleteCategoriesForSubscription(subId)
    }

    /**
     * Atomically swaps a fully parsed M3U staging subscription into the real subscription.
     * The caller must only invoke this after the complete parse and category writes succeed.
     */
    @Transaction
    suspend fun commitStagedM3uCatalog(targetId: Long, stagingId: Long) {
        deleteChannelsForSubscription(targetId)
        deleteMoviesForSubscription(targetId)
        deleteSeriesForSubscription(targetId)
        deleteEpisodesForSubscription(targetId)
        deleteEpgForSubscription(targetId)
        deleteCategoriesForSubscription(targetId)

        moveStagedChannels(targetId, stagingId)
        moveStagedMovies(targetId, stagingId)
        moveStagedSeries(targetId, stagingId)
        moveStagedEpisodes(targetId, stagingId)
        moveStagedEpg(targetId, stagingId)
        moveStagedCategories(targetId, stagingId)
        deleteSubscriptionById(stagingId)
    }

    @Transaction
    suspend fun commitStagedChannels(targetId: Long, stagingId: Long) {
        deleteChannelsForSubscription(targetId)
        moveStagedChannels(targetId, stagingId)
    }

    @Transaction
    suspend fun commitStagedMovies(targetId: Long, stagingId: Long) {
        deleteMoviesForSubscription(targetId)
        moveStagedMovies(targetId, stagingId)
    }

    @Transaction
    suspend fun commitStagedSeries(targetId: Long, stagingId: Long) {
        deleteSeriesForSubscription(targetId)
        moveStagedSeries(targetId, stagingId)
    }

    @Query("DELETE FROM channels")
    suspend fun purgeAllChannels()

    @Query("DELETE FROM vod_movies")
    suspend fun purgeAllMovies()

    @Query("DELETE FROM series_items")
    suspend fun purgeAllSeries()

    @Query("DELETE FROM series_episodes")
    suspend fun purgeAllEpisodes()

    @Query("DELETE FROM epg_programs")
    suspend fun purgeAllEpg()

    @Query("DELETE FROM categories")
    suspend fun purgeAllCategories()

    // Radio & Quran Radios
    @Query("SELECT * FROM radio_stations ORDER BY isFavorite DESC, isQuranRadio DESC, name ASC")
    fun observeRadioStations(): Flow<List<RadioStationEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRadioStations(stations: List<RadioStationEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRadioStation(station: RadioStationEntity)

    @Query("UPDATE radio_stations SET isFavorite = NOT isFavorite WHERE id = :id")
    suspend fun toggleRadioFavorite(id: String)

    @Query("DELETE FROM radio_stations WHERE id = :id")
    suspend fun deleteRadioStation(id: String)

    // World Stremio Addons
    @Query("SELECT * FROM stremio_addons ORDER BY addedAt DESC")
    fun observeStremioAddons(): Flow<List<StremioAddonEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertStremioAddon(addon: StremioAddonEntity)

    @Query("DELETE FROM stremio_addons WHERE addonId = :addonId")
    suspend fun deleteStremioAddon(addonId: String)
}
