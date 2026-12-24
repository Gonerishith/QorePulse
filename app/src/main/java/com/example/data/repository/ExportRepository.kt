package com.example.data.repository

import android.content.Context
import android.net.Uri
import com.example.data.db.DailyActivityEntity
import com.example.data.db.QoreDao
import com.example.data.db.SleepSessionEntity
import com.example.data.db.VitalSampleEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

data class ExportResult(
    val recordCount: Int,
    val format: String
)

class ExportRepository(
    private val context: Context,
    private val dao: QoreDao
) {

    suspend fun exportToCsv(uri: Uri): ExportResult = withContext(Dispatchers.IO) {
        val activities = dao.getAllActivities()
        val sleeps = dao.getAllSleepSessions()
        val vitals = dao.getAllVitals()
        val content = buildCsv(activities, sleeps, vitals)
        context.contentResolver.openOutputStream(uri)?.use { stream ->
            stream.write(content.toByteArray(Charsets.UTF_8))
        } ?: error("Unable to open destination file for writing.")
        ExportResult(activities.size + sleeps.size + vitals.size, "CSV")
    }

    suspend fun exportToJson(uri: Uri): ExportResult = withContext(Dispatchers.IO) {
        val activities = dao.getAllActivities()
        val sleeps = dao.getAllSleepSessions()
        val stages = dao.getAllSleepStages().groupBy { it.sessionId }
        val vitals = dao.getAllVitals()

        val root = JSONObject().apply {
            put("app", "QorePulse")
            put("exportedAtMillis", System.currentTimeMillis())
            put("schemaVersion", 1)

            put("dailyActivity", JSONArray().apply {
                activities.forEach { a ->
                    put(JSONObject().apply {
                        put("date", a.dateIso)
                        put("source", a.sourcePackage)
                        put("steps", a.steps ?: JSONObject.NULL)
                        put("distanceMeters", a.distanceMeters ?: JSONObject.NULL)
                        put("activeCaloriesKcal", a.activeCaloriesKcal ?: JSONObject.NULL)
                        put("totalCaloriesKcal", a.totalCaloriesKcal ?: JSONObject.NULL)
                    })
                }
            })

            put("sleepSessions", JSONArray().apply {
                sleeps.forEach { s ->
                    put(JSONObject().apply {
                        put("sessionId", s.sessionId)
                        put("date", s.dateIso)
                        put("startEpochMillis", s.startEpochMillis)
                        put("endEpochMillis", s.endEpochMillis)
                        put("totalMinutes", s.totalMinutes)
                        put("deepMinutes", s.deepMinutes ?: JSONObject.NULL)
                        put("lightMinutes", s.lightMinutes ?: JSONObject.NULL)
                        put("remMinutes", s.remMinutes ?: JSONObject.NULL)
                        put("awakeMinutes", s.awakeMinutes ?: JSONObject.NULL)
                        put("source", s.sourcePackage)
                        put("stages", JSONArray().apply {
                            stages[s.sessionId].orEmpty().forEach { st ->
                                put(JSONObject().apply {
                                    put("stage", st.stageType)
                                    put("startEpochMillis", st.startEpochMillis)
                                    put("endEpochMillis", st.endEpochMillis)
                                })
                            }
                        })
                    })
                }
            })

            put("vitals", JSONArray().apply {
                vitals.forEach { v ->
                    put(JSONObject().apply {
                        put("sampleId", v.sampleId)
                        put("metricType", v.metricType)
                        put("date", v.dateIso)
                        put("timestampMillis", v.timestampMillis)
                        put("value", v.value)
                        put("unit", v.unit)
                        put("source", v.sourcePackage)
                    })
                }
            })
        }

        context.contentResolver.openOutputStream(uri)?.use { stream ->
            stream.write(root.toString(2).toByteArray(Charsets.UTF_8))
        } ?: error("Unable to open destination file for writing.")

        ExportResult(activities.size + sleeps.size + vitals.size, "JSON")
    }

    companion object {
        fun buildCsv(
            activities: List<DailyActivityEntity>,
            sleeps: List<SleepSessionEntity>,
            vitals: List<VitalSampleEntity>
        ): String {
            val sb = StringBuilder()
            sb.appendLine("record_type,date,timestamp_ms,metric,value,unit,source_package")
            activities.forEach { a ->
                a.steps?.let { sb.appendLine("activity,${a.dateIso},,steps,$it,count,${escapeCsv(a.sourcePackage)}") }
                a.distanceMeters?.let { sb.appendLine("activity,${a.dateIso},,distance,$it,m,${escapeCsv(a.sourcePackage)}") }
                a.activeCaloriesKcal?.let { sb.appendLine("activity,${a.dateIso},,active_calories,$it,kcal,${escapeCsv(a.sourcePackage)}") }
                a.totalCaloriesKcal?.let { sb.appendLine("activity,${a.dateIso},,total_calories,$it,kcal,${escapeCsv(a.sourcePackage)}") }
            }
            sleeps.forEach { s ->
                sb.appendLine("sleep,${s.dateIso},${s.endEpochMillis},total_duration,${s.totalMinutes},min,${escapeCsv(s.sourcePackage)}")
                s.deepMinutes?.let { sb.appendLine("sleep,${s.dateIso},${s.endEpochMillis},deep,$it,min,${escapeCsv(s.sourcePackage)}") }
                s.lightMinutes?.let { sb.appendLine("sleep,${s.dateIso},${s.endEpochMillis},light,$it,min,${escapeCsv(s.sourcePackage)}") }
                s.remMinutes?.let { sb.appendLine("sleep,${s.dateIso},${s.endEpochMillis},rem,$it,min,${escapeCsv(s.sourcePackage)}") }
                s.awakeMinutes?.let { sb.appendLine("sleep,${s.dateIso},${s.endEpochMillis},awake,$it,min,${escapeCsv(s.sourcePackage)}") }
            }
            vitals.forEach { v ->
                sb.appendLine("vital,${v.dateIso},${v.timestampMillis},${v.metricType},${v.value},${escapeCsv(v.unit)},${escapeCsv(v.sourcePackage)}")
            }
            return sb.toString()
        }

        private fun escapeCsv(raw: String): String =
            if (raw.contains(',') || raw.contains('"') || raw.contains('\n')) {
                "\"${raw.replace("\"", "\"\"")}\""
            } else raw
    }
}
