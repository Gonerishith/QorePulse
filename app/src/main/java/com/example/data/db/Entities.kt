package com.example.data.db

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "daily_activity",
    primaryKeys = ["dateIso", "sourcePackage"],
    indices = [Index("dateIso"), Index("sourcePackage")]
)
data class DailyActivityEntity(
    val dateIso: String,
    val sourcePackage: String,
    val steps: Long?,
    val distanceMeters: Double?,
    val activeCaloriesKcal: Double?,
    val totalCaloriesKcal: Double?,
    val updatedAtMillis: Long
)

@Entity(
    tableName = "sleep_sessions",
    indices = [Index("dateIso"), Index("sourcePackage"), Index("startEpochMillis")]
)
data class SleepSessionEntity(
    @PrimaryKey val sessionId: String,
    val dateIso: String,
    val startEpochMillis: Long,
    val endEpochMillis: Long,
    val totalMinutes: Int,
    val deepMinutes: Int?,
    val lightMinutes: Int?,
    val remMinutes: Int?,
    val awakeMinutes: Int?,
    val sourcePackage: String,
    val updatedAtMillis: Long
)

@Entity(
    tableName = "sleep_stages",
    foreignKeys = [
        ForeignKey(
            entity = SleepSessionEntity::class,
            parentColumns = ["sessionId"],
            childColumns = ["sessionId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("sessionId")]
)
data class SleepStageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sessionId: String,
    val stageType: String,
    val startEpochMillis: Long,
    val endEpochMillis: Long
)

@Entity(
    tableName = "vital_samples",
    indices = [Index("metricType"), Index("dateIso"), Index("timestampMillis"), Index("sourcePackage")]
)
data class VitalSampleEntity(
    @PrimaryKey val sampleId: String,
    val metricType: String,
    val dateIso: String,
    val timestampMillis: Long,
    val value: Double,
    val unit: String,
    val sourcePackage: String
)

@Entity(tableName = "sync_logs")
data class SyncLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val startedAtMillis: Long,
    val finishedAtMillis: Long,
    val status: String,
    val recordsSynced: Int,
    val message: String
)

@Entity(tableName = "ble_devices")
data class BleDeviceEntity(
    @PrimaryKey val address: String,
    val name: String,
    val lastRssi: Int,
    val lastSeenMillis: Long,
    val lastBatteryPercent: Int?,
    val servicesJson: String?
)

@Entity(
    tableName = "workout_sessions",
    indices = [Index("dateIso"), Index("startEpochMillis"), Index("sourcePackage")]
)
data class WorkoutSessionEntity(
    @PrimaryKey val sessionId: String,
    val dateIso: String,
    val startEpochMillis: Long,
    val endEpochMillis: Long,
    val durationMinutes: Int,
    val exerciseType: Int,
    val exerciseLabel: String,
    val title: String?,
    val activeCaloriesKcal: Double?,
    val distanceMeters: Double?,
    val avgHeartRateBpm: Double?,
    val maxHeartRateBpm: Double?,
    val sourcePackage: String,
    val updatedAtMillis: Long
)
