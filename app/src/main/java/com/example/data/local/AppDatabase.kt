package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        RunnerProfileEntity::class,
        WeightEntryEntity::class,
        TrainingProgramEntity::class,
        FavoriteProgramEntity::class,
        WorkoutEntity::class,
        BrowserBookmarkEntity::class,
        DlnaServerEntity::class,
        PlaybackProgressEntity::class,
        FavoriteRadioEntity::class,
    ],
    version = 3,
    exportSchema = false,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun runnerProfileDao(): RunnerProfileDao
    abstract fun weightEntryDao(): WeightEntryDao
    abstract fun trainingProgramDao(): TrainingProgramDao
    abstract fun favoriteProgramDao(): FavoriteProgramDao
    abstract fun workoutDao(): WorkoutDao
    abstract fun browserBookmarkDao(): BrowserBookmarkDao
    abstract fun dlnaServerDao(): DlnaServerDao
    abstract fun playbackProgressDao(): PlaybackProgressDao
    abstract fun favoriteRadioDao(): FavoriteRadioDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `favorite_radios` (
                        `stationUuid` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `streamUrl` TEXT NOT NULL,
                        `faviconUrl` TEXT NOT NULL,
                        `country` TEXT NOT NULL,
                        `tags` TEXT NOT NULL,
                        `bitrate` INTEGER NOT NULL,
                        `codec` TEXT NOT NULL,
                        `addedAtMillis` INTEGER NOT NULL,
                        PRIMARY KEY(`stationUuid`)
                    )
                    """.trimIndent()
                )
            }
        }

        fun getInstance(context: Context): AppDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "domyos_t900d_local.db",
                ).addMigrations(MIGRATION_2_3).fallbackToDestructiveMigration(dropAllTables = true).build().also { INSTANCE = it }
            }
    }
}
