package com.example.core.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        MediaItemEntity::class,
        PlaylistEntity::class,
        PlaylistItemEntity::class,
        DownloadItemEntity::class,
        SearchHistoryEntity::class,
        YoutubeRecordEntity::class,
        ScanLogEntity::class,
        AppNotificationEntity::class,
        TempoProfileEntity::class,
        StemProjectEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class LembataDatabase : RoomDatabase() {
    abstract fun mediaDao(): MediaDao
    abstract fun playlistDao(): PlaylistDao
    abstract fun downloadDao(): DownloadDao
    abstract fun searchHistoryDao(): SearchHistoryDao
    abstract fun youtubeRecordDao(): YoutubeRecordDao
    abstract fun scanLogDao(): ScanLogDao
    abstract fun notificationDao(): NotificationDao
    abstract fun tempoProfileDao(): TempoProfileDao
    abstract fun stemProjectDao(): StemProjectDao

    companion object {
        @Volatile
        private var INSTANCE: LembataDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `tempo_profiles` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `mediaUri` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `bpm` REAL NOT NULL,
                        `timeSignature` TEXT NOT NULL,
                        `confidence` REAL NOT NULL,
                        `tempoStability` REAL NOT NULL,
                        `isVariableTempo` INTEGER NOT NULL,
                        `genreHint` TEXT NOT NULL,
                        `durationMs` INTEGER NOT NULL,
                        `beatOffsetShift` REAL NOT NULL,
                        `savedAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_tempo_profiles_mediaUri` ON `tempo_profiles` (`mediaUri`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_tempo_profiles_savedAt` ON `tempo_profiles` (`savedAt`)")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `stem_projects` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `sourceUri` TEXT NOT NULL,
                        `sourceTitle` TEXT NOT NULL,
                        `modeLabel` TEXT NOT NULL,
                        `stemLabel` TEXT NOT NULL,
                        `outputUri` TEXT NOT NULL,
                        `outputFileName` TEXT NOT NULL,
                        `durationMs` INTEGER NOT NULL,
                        `processingTimeMs` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_stem_projects_sourceUri` ON `stem_projects` (`sourceUri`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_stem_projects_createdAt` ON `stem_projects` (`createdAt`)")
            }
        }

        fun getInstance(context: Context): LembataDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    LembataDatabase::class.java,
                    "lembata_prime.db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .fallbackToDestructiveMigrationOnDowngrade(true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}

