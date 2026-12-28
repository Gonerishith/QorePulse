package com.example.data.ai

import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

data class FoodSuggestion(
    val mealTiming: String,
    val foodName: String,
    val portionNote: String,
    val benefitReason: String
) {
    fun toJsonObject(): JSONObject = JSONObject().apply {
        put("mealTiming", mealTiming)
        put("foodName", foodName)
        put("portionNote", portionNote)
        put("benefitReason", benefitReason)
    }

    companion object {
        fun fromJsonObject(obj: JSONObject): FoodSuggestion? {
            val name = obj.optCleanString("foodName") ?: return null
            return FoodSuggestion(
                mealTiming = obj.optCleanString("mealTiming") ?: "Daily",
                foodName = name,
                portionNote = obj.optCleanString("portionNote") ?: "1 serving",
                benefitReason = obj.optCleanString("benefitReason").orEmpty()
            )
        }
    }
}

data class AiCoachContextMetrics(
    val userName: String,
    val age: Int,
    val sexLabel: String,
    val bmi: Double,
    val fitnessFocus: String,
    val stepsToday: Long?,
    val stepGoal: Int,
    val activeCaloriesKcal: Double?,
    val totalCaloriesKcal: Double?,
    val distanceKm: Double?,
    val recentWorkoutsSummary: List<String>,
    val latestHeartRateBpm: Double?,
    val restingHrBpm: Double?,
    val isRestingHrFromSleep: Boolean,
    val hrvMs: Double?,
    val spo2Percent: Double?,
    val bodyTempCelsius: Double?,
    val skinTempDeltaCelsius: Double?,
    val respiratoryRateBrpm: Double?,
    val latestSleepDateIso: String?,
    val latestSleepMinutes: Int?,
    val sleepGoalMinutes: Int,
    val sleepScore: Int?,
    val deepSleepMinutes: Int?,
    val lightSleepMinutes: Int?,
    val remSleepMinutes: Int?,
    val awakeSleepMinutes: Int?,
    val overnightHrBpm: Double?,
    val overnightSpO2Percent: Double?,
    val overnightHrvMs: Double?,
    val avg7DaySteps: Long?,
    val avg7DaySleepMinutes: Int?,
    val recordedSignalCount: Int
) {
    val hasEnoughData: Boolean
        get() = recordedSignalCount > 0
}

data class AiCoachBriefing(
    val id: String,
    val generatedAtMillis: Long,
    val generatedDateIso: String,
    val trigger: String,
    val modelUsed: String,
    val greeting: String,
    val notificationTitle: String,
    val notificationMessage: String,
    val headline: String,
    val healthInsight: String,
    val activityAdvice: String,
    val nutritionSummary: String,
    val suggestedFoods: List<FoodSuggestion>,
    val metricsSnapshotNote: String
) {
    fun toJson(): String = JSONObject().apply {
        put("id", id)
        put("generatedAtMillis", generatedAtMillis)
        put("generatedDateIso", generatedDateIso)
        put("trigger", trigger)
        put("modelUsed", modelUsed)
        put("greeting", greeting)
        put("notificationTitle", notificationTitle)
        put("notificationMessage", notificationMessage)
        put("headline", headline)
        put("healthInsight", healthInsight)
        put("activityAdvice", activityAdvice)
        put("nutritionSummary", nutritionSummary)
        put("metricsSnapshotNote", metricsSnapshotNote)
        put("suggestedFoods", JSONArray().apply {
            suggestedFoods.forEach { put(it.toJsonObject()) }
        })
    }.toString()

    fun formatForAnalysisCard(): String {
        val sb = StringBuilder()
        sb.append(greeting).append(" — ").append(headline)
        if (healthInsight.isNotBlank()) {
            sb.append("\n\n").append(healthInsight)
        }
        if (activityAdvice.isNotBlank()) {
            sb.append("\n\nActivity: ").append(activityAdvice)
        }
        if (nutritionSummary.isNotBlank()) {
            sb.append("\n\nNutrition: ").append(nutritionSummary)
        }
        if (suggestedFoods.isNotEmpty()) {
            sb.append("\n\nSuggested foods:")
            suggestedFoods.take(4).forEach { food ->
                sb.append("\n• ").append(food.mealTiming).append(": ")
                    .append(food.foodName)
                if (food.portionNote.isNotBlank()) {
                    sb.append(" (").append(food.portionNote).append(")")
                }
                if (food.benefitReason.isNotBlank()) {
                    sb.append(" — ").append(food.benefitReason)
                }
            }
        }
        return sb.toString()
    }

    fun formatForExpandedNotification(): String {
        val sb = StringBuilder()
        sb.append(notificationMessage)
        if (activityAdvice.isNotBlank()) {
            sb.append("\n\nActivity: ").append(activityAdvice)
        }
        if (suggestedFoods.isNotEmpty()) {
            val topFoods = suggestedFoods.take(3).joinToString(" · ") {
                "${it.mealTiming}: ${it.foodName}"
            }
            sb.append("\n\nFood picks: ").append(topFoods)
        }
        return sb.toString()
    }

    fun formattedGeneratedTime(): String {
        val fmt = DateTimeFormatter.ofPattern("MMM d, HH:mm", Locale.getDefault())
        return Instant.ofEpochMilli(generatedAtMillis)
            .atZone(ZoneId.systemDefault())
            .format(fmt)
    }

    companion object {
        fun fromJson(raw: String?): AiCoachBriefing? {
            if (raw.isNullOrBlank()) return null
            return runCatching {
                val obj = JSONObject(raw)
                val foodsArr = obj.optJSONArray("suggestedFoods") ?: JSONArray()
                val foods = buildList {
                    for (i in 0 until foodsArr.length()) {
                        val item = foodsArr.optJSONObject(i) ?: continue
                        FoodSuggestion.fromJsonObject(item)?.let { add(it) }
                    }
                }
                AiCoachBriefing(
                    id = obj.optCleanString("id") ?: "coach_cached",
                    generatedAtMillis = obj.optLong("generatedAtMillis", 0L),
                    generatedDateIso = obj.optCleanString("generatedDateIso").orEmpty(),
                    trigger = obj.optCleanString("trigger") ?: "app_open",
                    modelUsed = obj.optCleanString("modelUsed").orEmpty(),
                    greeting = obj.optCleanString("greeting") ?: "Hello",
                    notificationTitle = obj.optCleanString("notificationTitle").orEmpty(),
                    notificationMessage = obj.optCleanString("notificationMessage").orEmpty(),
                    headline = obj.optCleanString("headline").orEmpty(),
                    healthInsight = obj.optCleanString("healthInsight").orEmpty(),
                    activityAdvice = obj.optCleanString("activityAdvice").orEmpty(),
                    nutritionSummary = obj.optCleanString("nutritionSummary").orEmpty(),
                    suggestedFoods = foods,
                    metricsSnapshotNote = obj.optCleanString("metricsSnapshotNote").orEmpty()
                )
            }.getOrNull()
        }
    }
}

enum class AiCoachStatus {
    IDLE,
    LOADING,
    READY,
    MISSING_API_KEY,
    CONSENT_REQUIRED,
    KEY_ERROR,
    INSUFFICIENT_DATA,
    ERROR
}

data class AiCoachQuickPrompt(
    val id: String,
    val label: String,
    val prompt: String
)

object AiCoachQuickPrompts {
    val defaults: List<AiCoachQuickPrompt> = listOf(
        AiCoachQuickPrompt(
            id = "plan_tomorrow",
            label = "Plan tomorrow",
            prompt = "Create a concise plan for tomorrow (activity/steps target, sleep bedtime cue, and 2-3 simple food choices) based on my latest synced sleep, steps, workouts, HR, HRV, SpO2, and temperature."
        ),
        AiCoachQuickPrompt(
            id = "twenty_min_today",
            label = "Only 20 min today",
            prompt = "I only have 20 minutes to move today. Based on my current sleep, resting HR, HRV, SpO2, and recent workouts, suggest the best 20-minute session plus one quick recovery snack or drink."
        ),
        AiCoachQuickPrompt(
            id = "weight_stuck",
            label = "Weight stuck?",
            prompt = "Give me practical, realistic advice if my weight progress feels stuck, using my BMI, daily steps, calories burned, workouts, sleep, and suggesting simple whole-food swaps."
        ),
        AiCoachQuickPrompt(
            id = "what_to_eat",
            label = "What to eat?",
            prompt = "Suggest the best whole foods, meals, and hydration for me right now based on my latest sleep, activity load, heart rate, HRV, SpO2, and temperature."
        ),
        AiCoachQuickPrompt(
            id = "sleep_fix",
            label = "Sleep fix",
            prompt = "Analyze my latest sleep duration, sleep stages, and overnight vitals. Give me 2-3 quick things to do tonight—including an evening food or drink tip—to sleep better."
        ),
        AiCoachQuickPrompt(
            id = "recovery_check",
            label = "Recovery check",
            prompt = "Give me a quick recovery check summarizing how ready my body is today using my resting HR, HRV, SpO2, body/skin temperature, and sleep."
        )
    )
}

enum class AiCoachFeedback {
    UP,
    DOWN
}

data class AiCoachChatMessage(
    val id: String,
    val isUser: Boolean,
    val text: String,
    val promptLabel: String? = null,
    val timestampMillis: Long = System.currentTimeMillis(),
    val feedback: AiCoachFeedback? = null
) {
    fun toJsonObject(): JSONObject = JSONObject().apply {
        put("id", id)
        put("isUser", isUser)
        put("text", text)
        if (!promptLabel.isNullOrBlank()) put("promptLabel", promptLabel)
        put("timestampMillis", timestampMillis)
        if (feedback != null) put("feedback", feedback.name)
    }

    companion object {
        fun fromJsonObject(obj: JSONObject): AiCoachChatMessage? {
            val id = obj.optCleanString("id") ?: return null
            val text = obj.optCleanString("text", trim = false) ?: return null
            val fb = obj.optCleanString("feedback")?.let {
                runCatching { AiCoachFeedback.valueOf(it) }.getOrNull()
            }
            return AiCoachChatMessage(
                id = id,
                isUser = obj.optBoolean("isUser", false),
                text = text,
                promptLabel = obj.optCleanString("promptLabel"),
                timestampMillis = obj.optLong("timestampMillis", 0L),
                feedback = fb
            )
        }
    }
}

data class AiCoachChatSession(
    val id: String,
    val title: String,
    val createdAtMillis: Long,
    val updatedAtMillis: Long,
    val messages: List<AiCoachChatMessage>
) {
    fun toJsonObject(): JSONObject = JSONObject().apply {
        put("id", id)
        put("title", title)
        put("createdAtMillis", createdAtMillis)
        put("updatedAtMillis", updatedAtMillis)
        put("messages", JSONArray().apply {
            messages.forEach { put(it.toJsonObject()) }
        })
    }

    companion object {
        fun fromJsonObject(obj: JSONObject): AiCoachChatSession? {
            val id = obj.optCleanString("id") ?: return null
            val arr = obj.optJSONArray("messages") ?: JSONArray()
            val msgs = buildList {
                for (i in 0 until arr.length()) {
                    val m = arr.optJSONObject(i) ?: continue
                    AiCoachChatMessage.fromJsonObject(m)?.let { add(it) }
                }
            }
            return AiCoachChatSession(
                id = id,
                title = obj.optCleanString("title") ?: "Coach chat",
                createdAtMillis = obj.optLong("createdAtMillis", 0L),
                updatedAtMillis = obj.optLong("updatedAtMillis", 0L),
                messages = msgs
            )
        }
    }
}

data class AiCoachReply(
    val promptLabel: String,
    val question: String,
    val answer: String,
    val timestampMillis: Long = System.currentTimeMillis()
)

data class AiCoachConfigUiState(
    val storageStatus: ApiKeyStorageStatus = ApiKeyStorageStatus.NOT_CONFIGURED,
    val connectionStatus: AiCoachConnectionStatus = AiCoachConnectionStatus.NOT_CONFIGURED,
    val statusDetail: String? = null,
    val isTesting: Boolean = false,
    val consentAccepted: Boolean = false,
    val consentUpdatedMillis: Long? = null,
    val errorMessage: String? = null,
    val infoMessage: String? = null,
    val saveRevision: Int = 0
) {
    val isKeyStored: Boolean
        get() = storageStatus == ApiKeyStorageStatus.CONFIGURED
}

data class AiCoachUiState(
    val status: AiCoachStatus = AiCoachStatus.IDLE,
    val briefing: AiCoachBriefing? = null,
    val statusMessage: String? = null,
    val isRefreshing: Boolean = false,
    val isAsking: Boolean = false,
    val activeReply: AiCoachReply? = null,
    val askError: String? = null,
    val isApiKeyConfigured: Boolean = false,
    val consentAccepted: Boolean = false,
    val activeSessionId: String? = null,
    val activeMessages: List<AiCoachChatMessage> = emptyList(),
    val chatSessions: List<AiCoachChatSession> = emptyList()
)

sealed interface AiCoachGenerationResult {
    data class Success(val briefing: AiCoachBriefing, val isFreshlyGenerated: Boolean) : AiCoachGenerationResult
    data object MissingApiKey : AiCoachGenerationResult
    data object ConsentRequired : AiCoachGenerationResult
    data class KeyError(val message: String) : AiCoachGenerationResult
    data object InsufficientData : AiCoachGenerationResult
    data class Error(val message: String) : AiCoachGenerationResult
}

sealed interface AiCoachAskResult {
    data class Success(val reply: AiCoachReply) : AiCoachAskResult
    data object MissingApiKey : AiCoachAskResult
    data object ConsentRequired : AiCoachAskResult
    data class KeyError(val message: String) : AiCoachAskResult
    data class Error(val message: String) : AiCoachAskResult
}

object AiCoachCopy {
    const val MISSING_API_KEY_MESSAGE =
        "Add your personal OpenRouter API key in AI Coach Settings to use AI features."
    const val PRIVACY_DISCLOSURE_MESSAGE =
        "AI Coach sends the information needed to answer your request to OpenRouter. This may include health metrics and your message. Your AI Coach history remains stored locally on this device."
    const val OPENROUTER_KEYS_URL = "https://openrouter.ai/keys"
}

internal fun formatMinutesShort(minutes: Int?): String {
    if (minutes == null) return "not recorded"
    val h = minutes / 60
    val m = minutes % 60
    return "${h}h ${m}m"
}

internal fun formatDoubleRounded(value: Double?, suffix: String = ""): String {
    if (value == null) return "not recorded"
    return "${value.roundToInt()}$suffix"
}

/**
 * Null-safe alternative to [JSONObject.optString].
 * In Android's org.json, optString() returns the literal string "null" when a key maps to JSON null.
 * This helper returns Kotlin null for missing keys, JSONObject.NULL, non-string null sentinels, or blank strings.
 */
internal fun JSONObject.optCleanString(key: String, trim: Boolean = true): String? {
    if (!has(key) || isNull(key)) return null
    val raw = opt(key) ?: return null
    if (raw === JSONObject.NULL) return null
    val text = when (raw) {
        is String -> if (trim) raw.trim() else raw
        else -> return null
    }
    return text.takeIf { it.isNotBlank() }
}

/**
 * Guards against persisting or rendering empty/blank assistant output or the literal "null" sentinel.
 */
internal fun isInvalidAssistantText(text: String?): Boolean {
    if (text.isNullOrBlank()) return true
    return text.trim().equals("null", ignoreCase = true)
}
