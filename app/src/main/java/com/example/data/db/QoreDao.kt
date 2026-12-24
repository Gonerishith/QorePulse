package com.example.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface QoreDao {

    // ── Activity ──────────────────────────────────────────────────────────────

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertActivities(items: List<DailyActivityEntity>)

    @Query(
        """
        SELECT * FROM daily_activity
        WHERE dateIso BETWEEN :startIso AND :endIso
          AND (:source IS NULL OR sourcePackage = :source)
        ORDER BY dateIso ASC, sourcePackage ASC
        """
    )
    fun observeActivities(startIso: String, endIso: String, source: String?): Flow<List<DailyActivityEntity>>

    @Query(
        """
        SELECT * FROM daily_activity
        WHERE dateIso BETWEEN :startIso AND :endIso
          AND (:source IS NULL OR sourcePackage = :source)
        ORDER BY dateIso ASC
        """
    )
    suspend fun getActivitiesSnapshot(startIso: String, endIso: String, source: String?): List<DailyActivityEntity>

    @Query("SELECT * FROM daily_activity ORDER BY dateIso ASC")
    suspend fun getAllActivities(): List<DailyActivityEntity>

    // ── Sleep ─────────────────────────────────────────────────────────────────

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSleepSessions(sessions: List<SleepSessionEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSleepStages(stages: List<SleepStageEntity>)

    @Query("DELETE FROM sleep_stages WHERE sessionId IN (:sessionIds)")
    suspend fun deleteStagesForSessions(sessionIds: List<String>)

    @Transaction
    suspend fun replaceSleepData(sessions: List<SleepSessionEntity>, stages: List<SleepStageEntity>) {
        if (sessions.isEmpty()) return
        upsertSleepSessions(sessions)
        deleteStagesForSessions(sessions.map { it.sessionId })
        if (stages.isNotEmpty()) insertSleepStages(stages)
    }

    @Query(
        """
        SELECT * FROM sleep_sessions
        WHERE dateIso BETWEEN :startIso AND :endIso
          AND (:source IS NULL OR sourcePackage = :source)
        ORDER BY endEpochMillis DESC
        """
    )
    fun observeSleepSessions(startIso: String, endIso: String, source: String?): Flow<List<SleepSessionEntity>>

    @Query(
        """
        SELECT * FROM sleep_sessions
        WHERE dateIso BETWEEN :startIso AND :endIso
          AND (:source IS NULL OR sourcePackage = :source)
        ORDER BY endEpochMillis DESC
        """
    )
    suspend fun getSleepSessionsSnapshot(startIso: String, endIso: String, source: String?): List<SleepSessionEntity>

    @Query("SELECT * FROM sleep_stages WHERE sessionId IN (:sessionIds) ORDER BY startEpochMillis ASC")
    suspend fun getStagesForSessions(sessionIds: List<String>): List<SleepStageEntity>

    @Query("SELECT * FROM sleep_sessions ORDER BY endEpochMillis DESC")
    suspend fun getAllSleepSessions(): List<SleepSessionEntity>

    @Query("SELECT * FROM sleep_stages ORDER BY startEpochMillis ASC")
    suspend fun getAllSleepStages(): List<SleepStageEntity>

    // ── Vitals ────────────────────────────────────────────────────────────────

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertVitals(samples: List<VitalSampleEntity>)

    @Query(
        """
        SELECT * FROM vital_samples
        WHERE dateIso BETWEEN :startIso AND :endIso
          AND (:source IS NULL OR sourcePackage = :source)
        ORDER BY timestampMillis ASC
        """
    )
    fun observeVitals(startIso: String, endIso: String, source: String?): Flow<List<VitalSampleEntity>>

    @Query(
        """
        SELECT * FROM vital_samples
        WHERE metricType = :metricType
          AND dateIso BETWEEN :startIso AND :endIso
          AND (:source IS NULL OR sourcePackage = :source)
        ORDER BY timestampMillis ASC
        """
    )
    fun observeVitalsByType(
        metricType: String,
        startIso: String,
        endIso: String,
        source: String?
    ): Flow<List<VitalSampleEntity>>

    @Query(
        """
        SELECT * FROM vital_samples
        WHERE dateIso BETWEEN :startIso AND :endIso
          AND (:source IS NULL OR sourcePackage = :source)
        ORDER BY timestampMillis DESC
        """
    )
    suspend fun getVitalsSnapshot(startIso: String, endIso: String, source: String?): List<VitalSampleEntity>

    @Query("SELECT * FROM vital_samples ORDER BY timestampMillis ASC")
    suspend fun getAllVitals(): List<VitalSampleEntity>

    @Query(
        """
        SELECT * FROM vital_samples
        WHERE metricType = :metricType
          AND timestampMillis BETWEEN :startMillis AND :endMillis
          AND (:source IS NULL OR sourcePackage = :source)
        ORDER BY timestampMillis ASC
        """
    )
    suspend fun getVitalsBetweenMillis(
        metricType: String,
        startMillis: Long,
        endMillis: Long,
        source: String?
    ): List<VitalSampleEntity>

    // ── Workouts (ExerciseSessionRecord) ──────────────────────────────────────

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWorkouts(items: List<WorkoutSessionEntity>)

    @Query(
        """
        SELECT * FROM workout_sessions
        WHERE dateIso BETWEEN :startIso AND :endIso
          AND (:source IS NULL OR sourcePackage = :source)
        ORDER BY startEpochMillis DESC
        """
    )
    fun observeWorkouts(startIso: String, endIso: String, source: String?): Flow<List<WorkoutSessionEntity>>

    @Query("SELECT * FROM workout_sessions ORDER BY startEpochMillis DESC")
    suspend fun getAllWorkouts(): List<WorkoutSessionEntity>

    // ── Data Sources & Metadata ───────────────────────────────────────────────

    @Query(
        """
        SELECT sourcePackage FROM daily_activity
        UNION
        SELECT sourcePackage FROM sleep_sessions
        UNION
        SELECT sourcePackage FROM vital_samples
        UNION
        SELECT sourcePackage FROM workout_sessions
        """
    )
    fun observeDistinctSources(): Flow<List<String>>

    @Query("SELECT COUNT(*) FROM daily_activity")
    fun observeActivityRowCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM sleep_sessions")
    fun observeSleepCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM vital_samples")
    fun observeVitalCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM workout_sessions")
    fun observeWorkoutCount(): Flow<Int>

    @Query("SELECT MIN(dateIso) FROM daily_activity")
    fun observeEarliestActivityDate(): Flow<String?>

    // ── Sync Logs ─────────────────────────────────────────────────────────────

    @Insert
    suspend fun insertSyncLog(log: SyncLogEntity)

    @Query("SELECT * FROM sync_logs ORDER BY finishedAtMillis DESC LIMIT 25")
    fun observeRecentSyncLogs(): Flow<List<SyncLogEntity>>

    // ── BLE Devices ───────────────────────────────────────────────────────────

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBleDevice(device: BleDeviceEntity)

    @Query("SELECT * FROM ble_devices ORDER BY lastSeenMillis DESC")
    fun observeBleDevices(): Flow<List<BleDeviceEntity>>

    @Query("DELETE FROM ble_devices WHERE address = :address")
    suspend fun deleteBleDevice(address: String)

    // ── Wipe Archive ──────────────────────────────────────────────────────────

    @Query("DELETE FROM daily_activity")
    suspend fun clearActivities()

    @Query("DELETE FROM sleep_stages")
    suspend fun clearSleepStages()

    @Query("DELETE FROM sleep_sessions")
    suspend fun clearSleepSessions()

    @Query("DELETE FROM vital_samples")
    suspend fun clearVitals()

    @Query("DELETE FROM workout_sessions")
    suspend fun clearWorkouts()

    @Query("DELETE FROM sync_logs")
    suspend fun clearSyncLogs()

    @Transaction
    suspend fun clearAllHealthData() {
        clearSleepStages()
        clearSleepSessions()
        clearActivities()
        clearVitals()
        clearWorkouts()
        clearSyncLogs()
    }
}
