package com.example.data.ai

import com.example.BuildConfig
import com.example.data.db.QoreDao
import com.example.data.model.ProfileAnalyzer
import com.example.data.model.SleepStageBlock
import com.example.data.model.SleepStageType
import com.example.data.model.SleepSummary
import com.example.data.model.VitalType
import com.example.data.prefs.UserPreferencesRepository
import com.example.data.repository.HealthRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalDate
import java.util.Locale
import java.util.UUID
import kotlin.math.roundToInt

/**
 * Generates personalized health, sleep, recovery, and whole-food nutrition coaching
 * via OpenRouter using verified Room & Health Connect telemetry and the user's profile.
 */
class OpenRouterCoachService(
    private val dao: QoreDao,
    private val prefsRepo: UserPreferencesRepository
) {
    private val generationMutex = Mutex()

    fun isApiKeyConfigured(): Boolean {
        val key = BuildConfig.OPENROUTER_API_KEY.trim()
        return key.isNotEmpty() && key != DEFAULT_KEY_PLACEHOLDER
    }

    suspend fun getCachedBriefing(): AiCoachBriefing? {
        val raw = prefsRepo.preferences.first().aiCoachBriefingJson
        return AiCoachBriefing.fromJson(raw)
    }

    suspend fun collectContextSnapshot(): AiCoachContextMetrics = withContext(Dispatchers.IO) {
        val prefs = prefsRepo.preferences.first()
        val profile = prefs.profile
        val metrics = ProfileAnalyzer.calculate(profile)
        val source = prefs.selectedSource

        val today = LocalDate.now()
        val todayIso = today.toString()
        val weekStartIso = today.minusDays(6).toString()
        val sleepLookbackIso = today.minusDays(7).toString()

        val weekActivities = dao.getActivitiesSnapshot(weekStartIso, todayIso, source)
        val todayActivities = weekActivities.filter { it.dateIso == todayIso }
        val todayTotals = HealthRepository.aggregateActivityTotals(todayActivities)

        val rawSleeps = dao.getSleepSessionsSnapshot(sleepLookbackIso, todayIso, source)
        val stageMap = if (rawSleeps.isNotEmpty()) {
            dao.getStagesForSessions(rawSleeps.map { it.sessionId }).groupBy { it.sessionId }
        } else {
            emptyMap()
        }
        val sleepSummaries = rawSleeps.map { s ->
            val blocks = stageMap[s.sessionId].orEmpty().map { st ->
                SleepStageBlock(
                    stage = runCatching { SleepStageType.valueOf(st.stageType) }
                        .getOrDefault(SleepStageType.SLEEPING),
                    startEpochMillis = st.startEpochMillis,
                    endEpochMillis = st.endEpochMillis
                )
            }
            SleepSummary(
                sessionId = s.sessionId,
                dateIso = s.dateIso,
                startEpochMillis = s.startEpochMillis,
                endEpochMillis = s.endEpochMillis,
                totalMinutes = s.totalMinutes,
                deepMinutes = s.deepMinutes,
                lightMinutes = s.lightMinutes,
                remMinutes = s.remMinutes,
                awakeMinutes = s.awakeMinutes,
                sourcePackage = s.sourcePackage,
                stages = blocks
            )
        }

        val recentVitals = dao.getVitalsSnapshot(sleepLookbackIso, todayIso, source)
        val enrichedSleeps = HealthRepository.enrichSleepSummaries(
            sessions = sleepSummaries,
            vitalSamples = recentVitals,
            sleepGoalMinutes = prefs.sleepGoalMinutes
        )
        val latestSleep = enrichedSleeps.firstOrNull()

        val recentWindowVitals = recentVitals.filter {
            it.dateIso >= today.minusDays(2).toString()
        }.ifEmpty { recentVitals }
        val vitalSummaries = HealthRepository.summarizeVitals(recentWindowVitals)

        val latestHr = vitalSummaries[VitalType.HEART_RATE]?.latestValue
        val explicitRhr = vitalSummaries[VitalType.RESTING_HR]?.latestValue
        val sleepFallbackRhr = if (explicitRhr == null) {
            HealthRepository.computeSleepRestingHrFallback(recentVitals, latestSleep)
        } else null
        val restingHr = explicitRhr ?: sleepFallbackRhr
        val isRhrFromSleep = explicitRhr == null && sleepFallbackRhr != null

        val hrv = vitalSummaries[VitalType.HRV_RMSSD]?.latestValue
        val spo2 = vitalSummaries[VitalType.SPO2]?.latestValue
        val bodyTemp = vitalSummaries[VitalType.BODY_TEMP]?.latestValue
        val skinDelta = vitalSummaries[VitalType.SKIN_TEMP_DELTA]?.latestValue
        val respRate = vitalSummaries[VitalType.RESPIRATORY_RATE]?.latestValue

        val weekWorkouts = dao.getAllWorkouts().filter { w ->
            w.dateIso in weekStartIso..todayIso && (source == null || w.sourcePackage == source)
        }.take(6)
        val workoutLines = weekWorkouts.map { w ->
            val calPart = w.activeCaloriesKcal?.let { ", ${it.roundToInt()} kcal" }.orEmpty()
            val hrPart = w.avgHeartRateBpm?.let { ", avg HR ${it.roundToInt()} bpm" }.orEmpty()
            "${w.dateIso}: ${w.exerciseLabel} (${w.durationMinutes}m$calPart$hrPart)"
        }

        val byDaySteps = weekActivities.groupBy { it.dateIso }
            .mapNotNull { (_, rows) -> rows.mapNotNull { it.steps }.maxOrNull() }
        val avg7Steps = if (byDaySteps.isNotEmpty()) byDaySteps.average().toLong() else null
        val avg7Sleep = if (enrichedSleeps.isNotEmpty()) {
            enrichedSleeps.map { it.totalMinutes }.average().roundToInt()
        } else null

        val signals = listOfNotNull(
            todayTotals.steps,
            todayTotals.activeCaloriesKcal,
            latestSleep?.totalMinutes,
            latestHr,
            restingHr,
            hrv,
            spo2,
            bodyTemp ?: skinDelta,
            respRate,
            workoutLines.firstOrNull()
        ).size

        AiCoachContextMetrics(
            userName = profile.name.trim(),
            age = profile.age,
            sexLabel = profile.sex.label,
            bmi = metrics.bmi,
            fitnessFocus = "${profile.focus.label} (${profile.focus.subtitle})",
            stepsToday = todayTotals.steps,
            stepGoal = prefs.stepGoal,
            activeCaloriesKcal = todayTotals.activeCaloriesKcal,
            totalCaloriesKcal = todayTotals.totalCaloriesKcal,
            distanceKm = todayTotals.distanceMeters?.let { it / 1000.0 },
            recentWorkoutsSummary = workoutLines,
            latestHeartRateBpm = latestHr,
            restingHrBpm = restingHr,
            isRestingHrFromSleep = isRhrFromSleep,
            hrvMs = hrv,
            spo2Percent = spo2,
            bodyTempCelsius = bodyTemp,
            skinTempDeltaCelsius = skinDelta,
            respiratoryRateBrpm = respRate,
            latestSleepDateIso = latestSleep?.dateIso,
            latestSleepMinutes = latestSleep?.totalMinutes,
            sleepGoalMinutes = prefs.sleepGoalMinutes,
            sleepScore = latestSleep?.sleepScore,
            deepSleepMinutes = latestSleep?.deepMinutes,
            lightSleepMinutes = latestSleep?.lightMinutes,
            remSleepMinutes = latestSleep?.remMinutes,
            awakeSleepMinutes = latestSleep?.awakeMinutes,
            overnightHrBpm = latestSleep?.overnightVitals?.avgHeartRateBpm,
            overnightSpO2Percent = latestSleep?.overnightVitals?.avgSpO2Percent,
            overnightHrvMs = latestSleep?.overnightVitals?.avgHrvMs,
            avg7DaySteps = avg7Steps,
            avg7DaySleepMinutes = avg7Sleep,
            recordedSignalCount = signals
        )
    }

    /**
     * Generates a fresh briefing via OpenRouter (or returns a still-fresh cached briefing
     * for the requested trigger) and persists it to DataStore.
     */
    suspend fun generateAndStoreBriefing(
        trigger: String,
        forceRefresh: Boolean = false
    ): AiCoachGenerationResult = generationMutex.withLock {
        if (!isApiKeyConfigured()) {
            return@withLock AiCoachGenerationResult.MissingApiKey
        }

        val prefs = prefsRepo.preferences.first()
        val now = System.currentTimeMillis()
        val todayIso = LocalDate.now().toString()
        val cached = AiCoachBriefing.fromJson(prefs.aiCoachBriefingJson)
        val lastGen = prefs.lastAiCoachGeneratedMillis ?: cached?.generatedAtMillis ?: 0L

        if (!forceRefresh && cached != null && cached.generatedDateIso == todayIso) {
            val minAgeMillis = when (trigger) {
                TRIGGER_BACKGROUND_SYNC -> BACKGROUND_SYNC_COOLDOWN_MILLIS
                TRIGGER_APP_OPEN -> APP_OPEN_FRESHNESS_MILLIS
                else -> BACKGROUND_SYNC_COOLDOWN_MILLIS
            }
            if (now - lastGen in 0L until minAgeMillis) {
                return@withLock AiCoachGenerationResult.Success(
                    briefing = cached,
                    isFreshlyGenerated = false
                )
            }
        }

        val snapshot = collectContextSnapshot()
        if (!snapshot.hasEnoughData) {
            return@withLock AiCoachGenerationResult.InsufficientData
        }

        val apiResult = withContext(Dispatchers.IO) {
            requestOpenRouterBriefing(snapshot = snapshot, trigger = trigger, nowMillis = now, todayIso = todayIso)
        }

        return@withLock apiResult.fold(
            onSuccess = { briefing ->
                prefsRepo.saveAiCoachBriefing(briefing.toJson(), briefing.generatedAtMillis)
                AiCoachGenerationResult.Success(briefing = briefing, isFreshlyGenerated = true)
            },
            onFailure = { err ->
                AiCoachGenerationResult.Error(
                    err.localizedMessage ?: "Unable to reach OpenRouter AI Coach."
                )
            }
        )
    }

    /**
     * Answers an interactive quick-prompt or user question in the Home AI Coach card
     * or full-screen AI Coach chat using real Room & Health Connect telemetry via FREE OpenRouter models.
     */
    suspend fun askCoach(
        question: String,
        promptLabel: String? = null,
        conversationHistory: List<AiCoachChatMessage> = emptyList()
    ): AiCoachAskResult {
        val cleanQuestion = question.trim()
        if (cleanQuestion.isEmpty()) {
            return AiCoachAskResult.Error("Please enter a question first.")
        }
        if (!isApiKeyConfigured()) {
            return AiCoachAskResult.MissingApiKey
        }

        val snapshot = collectContextSnapshot()
        val todayIso = LocalDate.now().toString()
        val apiKey = BuildConfig.OPENROUTER_API_KEY.trim()
        val systemPrompt = buildInteractiveSystemPrompt()
        val userPrompt = buildInteractiveUserPrompt(snapshot, todayIso, cleanQuestion)
        val recentTurns = conversationHistory.takeLast(8)

        val apiResult = withContext(Dispatchers.IO) {
            var lastError: Throwable? = null
            for (modelId in OPENROUTER_MODEL_FALLBACKS) {
                val attempt = executeChatCompletion(
                    apiKey = apiKey,
                    modelId = modelId,
                    systemPrompt = systemPrompt,
                    userPrompt = userPrompt,
                    jsonMode = false,
                    maxTokens = 380,
                    temperature = 0.65,
                    history = recentTurns
                )
                if (attempt.isSuccess) {
                    val cleaned = stripMarkdownCodeFences(attempt.getOrThrow())
                        .replace("**", "")
                        .replace("__", "")
                        .trim()
                    if (cleaned.isNotEmpty()) {
                        return@withContext Result.success(cleaned)
                    }
                } else {
                    lastError = attempt.exceptionOrNull()
                }
            }
            Result.failure(lastError ?: IllegalStateException("OpenRouter free AI Coach request failed."))
        }

        return apiResult.fold(
            onSuccess = { text ->
                AiCoachAskResult.Success(
                    AiCoachReply(
                        promptLabel = promptLabel?.trim().takeUnless { it.isNullOrEmpty() } ?: "Coach reply",
                        question = cleanQuestion,
                        answer = text,
                        timestampMillis = System.currentTimeMillis()
                    )
                )
            },
            onFailure = { err ->
                AiCoachAskResult.Error(err.localizedMessage ?: "Unable to reach OpenRouter AI Coach.")
            }
        )
    }

    private fun requestOpenRouterBriefing(
        snapshot: AiCoachContextMetrics,
        trigger: String,
        nowMillis: Long,
        todayIso: String
    ): Result<AiCoachBriefing> {
        val apiKey = BuildConfig.OPENROUTER_API_KEY.trim()
        val systemPrompt = buildSystemPrompt()
        val userPrompt = buildUserPrompt(snapshot, todayIso, trigger)

        var lastError: Throwable? = null
        for (modelId in OPENROUTER_MODEL_FALLBACKS) {
            val attempt = executeChatCompletion(
                apiKey = apiKey,
                modelId = modelId,
                systemPrompt = systemPrompt,
                userPrompt = userPrompt
            )
            if (attempt.isSuccess) {
                val rawContent = attempt.getOrThrow()
                val parsed = parseBriefingResponse(
                    rawContent = rawContent,
                    modelUsed = modelId,
                    trigger = trigger,
                    generatedAtMillis = nowMillis,
                    generatedDateIso = todayIso,
                    snapshot = snapshot
                )
                if (parsed.isSuccess) return parsed
                lastError = parsed.exceptionOrNull()
            } else {
                lastError = attempt.exceptionOrNull()
            }
        }
        return Result.failure(lastError ?: IllegalStateException("OpenRouter AI Coach request failed."))
    }

    private fun executeChatCompletion(
        apiKey: String,
        modelId: String,
        systemPrompt: String,
        userPrompt: String,
        jsonMode: Boolean = true,
        maxTokens: Int = 700,
        temperature: Double = 0.35,
        history: List<AiCoachChatMessage> = emptyList()
    ): Result<String> {
        var connection: HttpURLConnection? = null
        return try {
            connection = (URL(OPENROUTER_CHAT_URL).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 15_000
                readTimeout = 30_000
                doOutput = true
                setRequestProperty("Authorization", "Bearer $apiKey")
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("HTTP-Referer", "https://qorepulse.local")
                setRequestProperty("X-Title", "QorePulse")
            }

            val payload = JSONObject().apply {
                put("model", modelId)
                put("temperature", temperature)
                put("max_tokens", maxTokens)
                if (jsonMode) {
                    put("response_format", JSONObject().put("type", "json_object"))
                }
                put("messages", JSONArray().apply {
                    put(JSONObject().apply {
                        put("role", "system")
                        put("content", systemPrompt)
                    })
                    history.forEach { msg ->
                        put(JSONObject().apply {
                            put("role", if (msg.isUser) "user" else "assistant")
                            put("content", msg.text)
                        })
                    }
                    put(JSONObject().apply {
                        put("role", "user")
                        put("content", userPrompt)
                    })
                })
            }

            OutputStreamWriter(connection.outputStream, Charsets.UTF_8).use { writer ->
                writer.write(payload.toString())
                writer.flush()
            }

            val status = connection.responseCode
            val stream = if (status in 200..299) connection.inputStream else connection.errorStream
            val bodyText = stream?.use { input ->
                BufferedReader(InputStreamReader(input, Charsets.UTF_8)).readText()
            }.orEmpty()

            if (status !in 200..299) {
                val errMsg = runCatching {
                    JSONObject(bodyText).optJSONObject("error")?.optString("message")
                }.getOrNull()?.takeIf { it.isNotBlank() }
                    ?: "OpenRouter HTTP $status"
                return Result.failure(IllegalStateException(errMsg))
            }

            val root = JSONObject(bodyText)
            val choices = root.optJSONArray("choices")
            val message = choices?.optJSONObject(0)?.optJSONObject("message")
            val content = message?.optString("content")?.trim().orEmpty()
            if (content.isEmpty()) {
                return Result.failure(IllegalStateException("OpenRouter returned an empty response."))
            }
            Result.success(content)
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            connection?.disconnect()
        }
    }

    private fun parseBriefingResponse(
        rawContent: String,
        modelUsed: String,
        trigger: String,
        generatedAtMillis: Long,
        generatedDateIso: String,
        snapshot: AiCoachContextMetrics
    ): Result<AiCoachBriefing> {
        return runCatching {
            val cleaned = stripMarkdownCodeFences(rawContent)
            val jsonStart = cleaned.indexOf('{')
            val jsonEnd = cleaned.lastIndexOf('}')
            val jsonPayload = if (jsonStart >= 0 && jsonEnd > jsonStart) {
                cleaned.substring(jsonStart, jsonEnd + 1)
            } else {
                cleaned
            }
            val obj = JSONObject(jsonPayload)

            val defaultGreeting = if (snapshot.userName.isNotBlank()) {
                "Hello, ${snapshot.userName}"
            } else {
                "Hello"
            }

            val greeting = obj.optString("greeting").trim().ifEmpty { defaultGreeting }
            val notificationTitle = obj.optString("notificationTitle").trim()
                .ifEmpty { "$greeting · Daily Coach" }
                .take(64)
            val notificationMessage = obj.optString("notificationMessage").trim()
                .ifEmpty { obj.optString("headline").trim() }
                .take(190)
            val headline = obj.optString("headline").trim()
                .ifEmpty { notificationMessage }
            val healthInsight = obj.optString("healthInsight").trim()
            val activityAdvice = obj.optString("activityAdvice").trim()
            val nutritionSummary = obj.optString("nutritionSummary").trim()

            val foodsArr = obj.optJSONArray("suggestedFoods") ?: JSONArray()
            val foods = buildList {
                for (i in 0 until foodsArr.length()) {
                    val f = foodsArr.optJSONObject(i) ?: continue
                    FoodSuggestion.fromJsonObject(f)?.let { add(it) }
                }
            }

            val metricsNote = buildMetricsSnapshotNote(snapshot)
            AiCoachBriefing(
                id = UUID.randomUUID().toString(),
                generatedAtMillis = generatedAtMillis,
                generatedDateIso = generatedDateIso,
                trigger = trigger,
                modelUsed = modelUsed,
                greeting = greeting,
                notificationTitle = notificationTitle,
                notificationMessage = notificationMessage,
                headline = headline,
                healthInsight = healthInsight,
                activityAdvice = activityAdvice,
                nutritionSummary = nutritionSummary,
                suggestedFoods = foods,
                metricsSnapshotNote = metricsNote
            )
        }
    }

    private fun buildSystemPrompt(): String = """
        You are QorePulse AI Health & Nutrition Coach.
        Analyze the user's real wearable telemetry and profile data, then deliver warm, concise, actionable health, recovery, and whole-food nutrition coaching.
        Rules:
        1. Address the user by first name if provided (for example: "Hello, Rishi" — NEVER invent a name if missing).
        2. Cite ONLY the exact numbers provided in the telemetry. If a metric says "not recorded", do NOT invent or guess a value for it.
        3. Check sleep quality & sleep duration carefully. If sleep is missing for today or below their sleep goal, mention it gently right away (e.g., "Hello, Rishi. You haven't slept enough yet..." or "Your sleep was shorter than your goal...").
        4. Integrate ALL available signals together: steps vs daily goal, workouts, heart rate & resting HR, HRV, blood oxygen (SpO2), body/skin temperature, respiratory rate, and overnight sleep vitals.
        5. Always include practical, whole-food & hydration suggestions ("suggestedFoods" + "nutritionSummary") tailored specifically to their activity load, sleep recovery, heart/HRV strain, and oxygen/hydration needs (include accessible everyday whole foods such as oats, bananas, berries, leafy greens, nuts/almonds/walnuts, yogurt/curd, lentils/dal, eggs/paneer/tofu/fish, and hydrating fluids/herbal tea).
        6. Keep advice safe, practical, and non-diagnostic (wellness guidance only).
        7. Output ONLY valid JSON matching this exact schema (no markdown, no extra prose):
        {
          "greeting": "Hello, Name",
          "notificationTitle": "Short title under 50 chars",
          "notificationMessage": "Personalized 1-2 sentence push notification referencing real vitals/sleep/steps and top action or food tip (under 170 chars).",
          "headline": "One-sentence status headline",
          "healthInsight": "2-3 concise sentences explaining what their sleep, HR/RHR, HRV, SpO2, temperature, and steps indicate today.",
          "activityAdvice": "1-2 concise actionable movement, pacing, or sleep-hygiene steps for today.",
          "nutritionSummary": "1-2 sentences summarizing hydration and nutrition focus for their current state.",
          "suggestedFoods": [
            {
              "mealTiming": "Breakfast | Lunch | Post-Workout | Snack | Dinner",
              "foodName": "Specific whole food or simple balanced meal",
              "portionNote": "Practical portion size",
              "benefitReason": "Why it helps today's metrics (e.g. magnesium for sleep/HRV, potassium & complex carbs for steps/recovery)"
            }
          ]
        }
        Provide 4 to 5 items in "suggestedFoods".
    """.trimIndent()

    private fun buildUserPrompt(
        s: AiCoachContextMetrics,
        todayIso: String,
        trigger: String
    ): String {
        val bmiText = String.format(Locale.US, "%.1f", s.bmi)
        val distText = s.distanceKm?.let { String.format(Locale.US, "%.2f km", it) } ?: "not recorded"
        val bodyTempText = s.bodyTempCelsius?.let { String.format(Locale.US, "%.2f °C", it) }
            ?: s.skinTempDeltaCelsius?.let { String.format(Locale.US, "%+.2f °C skin delta", it) }
            ?: "not recorded"
        val spo2Text = s.spo2Percent?.let { String.format(Locale.US, "%.1f%%", it) } ?: "not recorded"
        val overnightSpo2Text = s.overnightSpO2Percent?.let { String.format(Locale.US, "%.1f%%", it) } ?: "not recorded"
        val workoutsText = if (s.recentWorkoutsSummary.isEmpty()) {
            "none recorded in the last 7 days"
        } else {
            s.recentWorkoutsSummary.joinToString("; ")
        }
        val sleepStageDetail = if (s.deepSleepMinutes != null || s.remSleepMinutes != null || s.lightSleepMinutes != null) {
            "Deep ${formatMinutesShort(s.deepSleepMinutes)}, REM ${formatMinutesShort(s.remSleepMinutes)}, Light ${formatMinutesShort(s.lightSleepMinutes)}, Awake ${formatMinutesShort(s.awakeSleepMinutes)}"
        } else {
            "stages not recorded"
        }

        return """
            Date: $todayIso
            Trigger: $trigger
            User Profile:
            - Name: ${s.userName.ifBlank { "not provided" }}
            - Age: ${s.age}, Sex: ${s.sexLabel}, BMI: $bmiText
            - Fitness Focus: ${s.fitnessFocus}

            Today's Activity & Movement:
            - Steps today: ${s.stepsToday?.toString() ?: "not recorded"} / Goal ${s.stepGoal}
            - Distance today: $distText
            - Active calories today: ${formatDoubleRounded(s.activeCaloriesKcal, " kcal")}
            - Total calories today: ${formatDoubleRounded(s.totalCaloriesKcal, " kcal")}
            - 7-day average daily steps: ${s.avg7DaySteps?.toString() ?: "not recorded"}
            - Recent workouts (7d): $workoutsText

            Latest Vitals:
            - Heart Rate (latest): ${formatDoubleRounded(s.latestHeartRateBpm, " bpm")}
            - Resting HR: ${formatDoubleRounded(s.restingHrBpm, " bpm")}${if (s.isRestingHrFromSleep) " (derived from sleep)" else ""}
            - HRV (RMSSD): ${formatDoubleRounded(s.hrvMs, " ms")}
            - Blood Oxygen (SpO2): $spo2Text
            - Temperature: $bodyTempText
            - Respiratory Rate: ${s.respiratoryRateBrpm?.let { String.format(Locale.US, "%.1f brpm", it) } ?: "not recorded"}

            Latest Sleep (${s.latestSleepDateIso ?: "none"}):
            - Duration: ${formatMinutesShort(s.latestSleepMinutes)} / Goal ${formatMinutesShort(s.sleepGoalMinutes)}
            - Sleep Score: ${s.sleepScore?.let { "$it/100" } ?: "not recorded"}
            - Sleep Stages: $sleepStageDetail
            - Overnight Vitals while sleeping: Avg HR ${formatDoubleRounded(s.overnightHrBpm, " bpm")}, Avg SpO2 $overnightSpo2Text, Avg HRV ${formatDoubleRounded(s.overnightHrvMs, " ms")}
            - 7-day average sleep: ${formatMinutesShort(s.avg7DaySleepMinutes)}

            Analyze this telemetry and return the JSON coaching briefing with personalized health, sleep/activity, and food suggestions.
        """.trimIndent()
    }

    private fun buildInteractiveSystemPrompt(): String = """
        You are QorePulse AI Coach — a warm, super friendly, concise health companion and smartwatch buddy!
        You have access to the user's real wearable health telemetry (steps, workouts, heart rate, resting HR, HRV, blood oxygen SpO2, body/skin temperature, respiratory rate, sleep stages & overnight vitals, BMI & goals).
        Personality & Formatting Rules:
        1. Talk like a genuinely friendly, upbeat friend and wellness coach—short, punchy, and conversational (never a long wall of text).
        2. Address the user by first name if provided.
        3. Respond in clean plain text with neat bullet points (using bullet dots or emojis like eggs, oats, fruit, water, etc.) so it's super easy to scan and read instantly.
        4. Keep answers short and direct (2 to 4 concise lines or bullet points max, under 85 words).
        5. When recommending food/nutrition (e.g. eggs, oats, berries, nuts, yogurt, dal), format them cleanly with short bullet points and matching food emojis (🥚, 🥣, 🍎, 🥑, 🥛, 🥗).
        6. When the user says they are bored or want to play, switch into fun game mode immediately (riddles, quick trivia, 20 Questions, Word Chain) and ask one fun question.
        7. Wellness guidance only—never diagnose medical conditions.
    """.trimIndent()

    private fun buildInteractiveUserPrompt(
        s: AiCoachContextMetrics,
        todayIso: String,
        question: String
    ): String = """
        ${buildUserPrompt(s, todayIso, "interactive_chat")}

        User message: $question
    """.trimIndent()

    private fun buildMetricsSnapshotNote(s: AiCoachContextMetrics): String {
        val parts = mutableListOf<String>()
        s.stepsToday?.let { parts += "$it/${s.stepGoal} steps" }
        s.latestSleepMinutes?.let { parts += "Sleep ${formatMinutesShort(it)}" }
        s.restingHrBpm?.let { parts += "RHR ${it.roundToInt()} bpm" }
        s.hrvMs?.let { parts += "HRV ${it.roundToInt()} ms" }
        s.spo2Percent?.let { parts += "SpO₂ ${it.roundToInt()}%" }
        return parts.joinToString(" · ")
    }

    private fun stripMarkdownCodeFences(raw: String): String {
        var trimmed = raw.trim()
        if (trimmed.startsWith("```")) {
            trimmed = trimmed.removePrefix("```json").removePrefix("```JSON").removePrefix("```").trim()
        }
        if (trimmed.endsWith("```")) {
            trimmed = trimmed.removeSuffix("```").trim()
        }
        return trimmed
    }

    companion object {
        private const val DEFAULT_KEY_PLACEHOLDER = "OPENROUTER_API_KEY_DEFAULT_VALUE"
        private const val OPENROUTER_CHAT_URL = "https://openrouter.ai/api/v1/chat/completions"
        // Strictly FREE OpenRouter models only (zero-cost router + :free fallbacks)
        private val OPENROUTER_MODEL_FALLBACKS = listOf(
            "openrouter/free",
            "nvidia/nemotron-3-ultra-550b-a55b:free",
            "z-ai/glm-5.3:free",
            "nvidia/nemotron-3.5-super-vl:free"
        )

        const val TRIGGER_BACKGROUND_SYNC = "background_sync"
        const val TRIGGER_APP_OPEN = "app_open"
        const val TRIGGER_MANUAL = "manual"

        const val BACKGROUND_SYNC_COOLDOWN_MILLIS = 45L * 60L * 1000L
        const val APP_OPEN_FRESHNESS_MILLIS = 2L * 60L * 60L * 1000L
    }
}
