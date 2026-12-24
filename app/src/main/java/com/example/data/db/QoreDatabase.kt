package com.example.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        DailyActivityEntity::class,
        SleepSessionEntity::class,
        SleepStageEntity::class,
        VitalSampleEntity::class,
        WorkoutSessionEntity::class,
        SyncLogEntity::class,
        BleDeviceEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class QoreDatabase : RoomDatabase() {
    abstract fun qoreDao(): QoreDao

    companion object {
        @Volatile
        private var INSTANCE: QoreDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `workout_sessions` (
                        `sessionId` TEXT NOT NULL,
                        `dateIso` TEXT NOT NULL,
                        `startEpochMillis` INTEGER NOT NULL,
                        `endEpochMillis` INTEGER NOT NULL,
                        `durationMinutes` INTEGER NOT NULL,
                        `exerciseType` INTEGER NOT NULL,
                        `exerciseLabel` TEXT NOT NULL,
                        `title` TEXT,
                        `activeCaloriesKcal` REAL,
                        `distanceMeters` REAL,
                        `avgHeartRateBpm` REAL,
                        `maxHeartRateBpm` REAL,
                        `sourcePackage` TEXT NOT NULL,
                        `updatedAtMillis` INTEGER NOT NULL,
                        PRIMARY KEY(`sessionId`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_workout_sessions_dateIso` ON `workout_sessions` (`dateIso`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_workout_sessions_startEpochMillis` ON `workout_sessions` (`startEpochMillis`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_workout_sessions_sourcePackage` ON `workout_sessions` (`sourcePackage`)")
            }
        }

        fun getInstance(context: Context): QoreDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    QoreDatabase::class.java,
                    "qorepulse_archive.db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
