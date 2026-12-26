package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        SubscriptionEntity::class,
        ChannelEntity::class,
        VodEntity::class,
        SeriesEntity::class,
        EpisodeEntity::class,
        EpgProgramEntity::class,
        CategoryEntity::class,
        FavoriteEntity::class,
        HistoryEntity::class,
        LicenseRecordEntity::class,
        DiagnosticLogEntity::class,
        AppNotificationEntity::class,
        RadioStationEntity::class,
        StremioAddonEntity::class
    ],
    version = 5,
    exportSchema = false
)
abstract class RokhouDatabase : RoomDatabase() {
    abstract fun dao(): RokhouDao

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `radio_stations` (
                        `id` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `streamUrl` TEXT NOT NULL,
                        `country` TEXT NOT NULL,
                        `category` TEXT NOT NULL,
                        `logoUrl` TEXT NOT NULL,
                        `isQuranRadio` INTEGER NOT NULL,
                        `isFavorite` INTEGER NOT NULL,
                        `addedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `stremio_addons` (
                        `addonId` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `version` TEXT NOT NULL,
                        `description` TEXT NOT NULL,
                        `manifestUrl` TEXT NOT NULL,
                        `baseUrl` TEXT NOT NULL,
                        `catalogsJson` TEXT NOT NULL,
                        `typesCsv` TEXT NOT NULL,
                        `addedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`addonId`)
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `subscriptions` ADD COLUMN `expiryStatus` TEXT NOT NULL DEFAULT 'UNKNOWN'")
                db.execSQL("ALTER TABLE `subscriptions` ADD COLUMN `createdAt` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `subscriptions` ADD COLUMN `lastValidatedAt` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `subscriptions` ADD COLUMN `lastConnectedAt` INTEGER NOT NULL DEFAULT 0")
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `categories` (
                        `id` TEXT NOT NULL,
                        `subscriptionId` INTEGER NOT NULL,
                        `mediaType` TEXT NOT NULL,
                        `categoryId` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `sortOrder` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_categories_subscriptionId` ON `categories` (`subscriptionId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_categories_mediaType` ON `categories` (`mediaType`)")
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `subscriptions` ADD COLUMN `showLive` INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE `subscriptions` ADD COLUMN `showMovies` INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE `subscriptions` ADD COLUMN `showSeries` INTEGER NOT NULL DEFAULT 1")
            }
        }

        @Volatile
        private var INSTANCE: RokhouDatabase? = null

        fun getInstance(context: Context): RokhouDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    RokhouDatabase::class.java,
                    "rokhou_digital_pro_v3.db"
                )
                    .setJournalMode(JournalMode.WRITE_AHEAD_LOGGING)
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
