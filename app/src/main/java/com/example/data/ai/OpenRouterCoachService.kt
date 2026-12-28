package com.example.data.ai

import android.util.Log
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
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.time.LocalDate
import java.util.Locale
import java.util.UUID
import kotlin.math.roundToInt

/**
 * Generates personalized health, sleep, recovery, and whole-food nutrition coaching
 * via OpenRouter using verified Room & Health Connect telemetry and the user's profile.
 *
 * Uses a user-supplied OpenRouter API key stored via [ApiKeyProvider] (Android Keystore
 * AES-256-GCM in production). No shared or build-time API key is used.
 */
class OpenRouterCoachService(
    private val dao: QoreDao,
    private val prefsRepo: UserPreferencesRepository,
    private val apiKeyProvider: ApiKeyProvider,
    private val transport: OpenRouterTransport = HttpUrlConnectionTransport()
) {
    private val generationMutex = Mutex()

    fun isApiKeyConfigured(): Boolean = apiKeyProvider.isKeyConfigured()

    fun getKeyStorageStatus(): ApiKeyStorageStatus = apiKeyProvider.getStorageStatus()

    /**
     * Validates the saved OpenRouter API key with a minimal authenticated GET request
     * to `/api/v1/key`. Never sends health metrics, profile info, or conversation history.
     */
    suspend fun testConnection(): ApiKeyValidationResult = withContext(Dispatchers.IO) {
        when (val keyResult = apiKeyProvider.readKey()) {
            ApiKeyReadResult.Missing -> ApiKeyValidationResult.ConfigurationError(
                AiCoachCopy.MISSING_API_KEY_MESSAGE
            )
            is ApiKeyReadResult.Corrupted -> ApiKeyValidationResult.ConfigurationError(
                keyResult.reason
            )
            is ApiKeyReadResult.Available -> keyResult.useAndClear { keyChars ->
                validateKeyOverNetwork(keyChars)
            }
        }
    }

    private fun validateKeyOverNetwork(keyChars: CharArray): ApiKeyValidationResult {
        val keyString = String(keyChars)
        return try {
            val response = transport.execute(
                method = "GET",
                url = OPENROUTER_KEY_CHECK_URL,
                headers = mapOf(
                    "Authorization" to "Bearer $keyString",
                    "Accept" to "application/json",
                    "HTTP-Referer" to "https://qorepulse.local",
                    "X-Title" to "QorePulse"
                ),
                body = null,
                connectTimeoutMs = 12_000,
                readTimeoutMs = 15_000
            )
            val status = response.statusCode
            when {
                status in 200..299 -> {
                    val dataObj = runCatching {
                        JSONObject(response.body).optJSONObject("data")
                    }.getOrNull()
                    val hasFiniteLimit = dataObj != null && !dataObj.isNull("limit")
                    val hasRemaining = dataObj != null && !dataObj.isNull("limit_remaining")
                    if (hasFiniteLimit && hasRemaining) {
                        val limit = dataObj.optDouble("limit", 0.0)
                        val remaining = dataObj.optDouble("limit_remaining", 1.0)
                        if (limit > 0.0 && remaining <= 0.0) {
                            return ApiKeyValidationResult.InsufficientCreditsOrLimit(
                                "Your OpenRouter key is valid, but its credit limit has been reached."
                            )
                        }
                    }
                    ApiKeyValidationResult.Connected(
                        summary = "Authenticated with OpenRouter. No health data was sent."
                    )
                }
                status == 401 || status == 403 -> {
                    ApiKeyValidationResult.InvalidApiKey(
                        "Invalid or unauthorized OpenRouter API key. Verify the key at openrouter.ai/keys."
                    )
                }
                status == 402 || status == 429 -> {
                    val rawMsg = parseOpenRouterErrorMessage(response.body, status)
                    val safeMsg = SecretSanitizer.sanitize(rawMsg, keyString)
                    ApiKeyValidationResult.InsufficientCreditsOrLimit(
                        if (status == 402) {
                            "Insufficient OpenRouter credits for this key. ($safeMsg)"
                        } else {
                            "OpenRouter rate or account limit reached. Please try again later."
                        }
                    )
                }
                status in 500..599 -> {
                    ApiKeyValidationResult.ServiceUnavailable(
                        "OpenRouter is temporarily unavailable (HTTP $status). Please try again shortly."
                    )
                }
                else -> {
                    val safeMsg = SecretSanitizer.sanitize(
                        parseOpenRouterErrorMessage(response.body, status),
                        keyString
                    )
                    ApiKeyValidationResult.ConfigurationError(
                        "Unexpected response from OpenRouter: $safeMsg"
                    )
                }
            }
        } catch (e: UnknownHostException) {
            ApiKeyValidationResult.NetworkUnavailable(
                "No internet connection or OpenRouter could not be reached."
            )
        } catch (e: SocketTimeoutException) {
            ApiKeyValidationResult.NetworkUnavailable(
                "Connection to OpenRouter timed out. Check your network and try again."
            )
        } catch (e: ConnectException) {
            ApiKeyValidationResult.NetworkUnavailable(
                "Unable to connect to OpenRouter right now. Check your network."
            )
        } catch (e: IOException) {
            ApiKeyValidationResult.NetworkUnavailable(
                "Network error while contacting OpenRouter."
            )
        } catch (e: Exception) {
            val safe = SecretSanitizer.sanitize(e.localizedMessage, keyString)
            ApiKeyValidationResult.ConfigurationError(
                safe.ifBlank { "Unable to verify OpenRouter API key." }
            )
        }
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
        val prefs = prefsRepo.preferences.first()
        val keyState = apiKeyProvider.readKey()
        if (keyState is ApiKeyReadResult.Missing) {
            return@withLock AiCoachGenerationResult.MissingApiKey
        }
        if (keyState is ApiKeyReadResult.Corrupted) {
            return@withLock AiCoachGenerationResult.KeyError(keyState.reason)
        }
        val availableKey = keyState as ApiKeyReadResult.Available
        if (!prefs.aiCoachConsentAccepted) {
            availableKey.clear()
            return@withLock AiCoachGenerationResult.ConsentRequired
        }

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
                availableKey.clear()
                return@withLock AiCoachGenerationResult.Success(
                    briefing = cached,
                    isFreshlyGenerated = false
                )
            }
        }

        val snapshot = collectContextSnapshot()
        if (!snapshot.hasEnoughData) {
            availableKey.clear()
            return@withLock AiCoachGenerationResult.InsufficientData
        }

        val apiResult = withContext(Dispatchers.IO) {
            availableKey.useAndClear { keyChars ->
                requestOpenRouterBriefing(
                    apiKeyChars = keyChars,
                    snapshot = snapshot,
                    trigger = trigger,
                    nowMillis = now,
                    todayIso = todayIso
                )
            }
        }

        return@withLock apiResult.fold(
            onSuccess = { briefing ->
                prefsRepo.saveAiCoachBriefing(briefing.toJson(), briefing.generatedAtMillis)
                AiCoachGenerationResult.Success(briefing = briefing, isFreshlyGenerated = true)
            },
            onFailure = { err ->
                AiCoachGenerationResult.Error(
                    SecretSanitizer.sanitize(err.localizedMessage)
                        .ifBlank { "Unable to reach OpenRouter AI Coach." }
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
        val keyState = apiKeyProvider.readKey()
        if (keyState is ApiKeyReadResult.Missing) {
            return AiCoachAskResult.MissingApiKey
        }
        if (keyState is ApiKeyReadResult.Corrupted) {
            return AiCoachAskResult.KeyError(keyState.reason)
        }
        val availableKey = keyState as ApiKeyReadResult.Available
        val prefs = prefsRepo.preferences.first()
        if (!prefs.aiCoachConsentAccepted) {
            availableKey.clear()
            return AiCoachAskResult.ConsentRequired
        }

        val snapshot = collectContextSnapshot()
        val todayIso = LocalDate.now().toString()
        val systemPrompt = buildInteractiveSystemPrompt()
        val userPrompt = buildInteractiveUserPrompt(snapshot, todayIso, cleanQuestion)
        val recentTurns = conversationHistory.takeLast(8)

        val apiResult = withContext(Dispatchers.IO) {
            availableKey.useAndClear { keyChars ->
                val apiKey = String(keyChars)
                var lastError: Throwable? = null
                for (modelId in OPENROUTER_MODEL_FALLBACKS) {
                    val attempt = executeChatCompletion(
                        apiKey = apiKey,
                        modelId = modelId,
                        systemPrompt = systemPrompt,
                        userPrompt = userPrompt,
                        jsonMode = false,
                        maxTokens = DEFAULT_CHAT_MAX_TOKENS,
                        temperature = 0.65,
                        history = recentTurns
                    )
                    if (attempt.isSuccess) {
                        val cleaned = stripMarkdownCodeFences(attempt.getOrThrow())
                            .replace("**", "")
                            .replace("__", "")
                            .trim()
                        if (!isInvalidAssistantText(cleaned)) {
                            return@useAndClear Result.success(cleaned)
                        }
                        lastError = OpenRouterRequestException(
                            userMessage = "OpenRouter returned an empty response. Please try again.",
                            retryNextModel = true,
                            errorCode = "empty_response"
                        )
                    } else {
                        val err = attempt.exceptionOrNull()
                        lastError = err
                        if (err is OpenRouterRequestException && !err.retryNextModel) {
                            break
                        }
                    }
                }
                Result.failure(lastError ?: IllegalStateException("OpenRouter free AI Coach request failed."))
            }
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
                AiCoachAskResult.Error(
                    SecretSanitizer.sanitize(err.localizedMessage)
                        .ifBlank { "Unable to reach OpenRouter AI Coach." }
                )
            }
        )
    }

    private fun requestOpenRouterBriefing(
        apiKeyChars: CharArray,
        snapshot: AiCoachContextMetrics,
        trigger: String,
        nowMillis: Long,
        todayIso: String
    ): Result<AiCoachBriefing> {
        val apiKey = String(apiKeyChars)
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
                val err = attempt.exceptionOrNull()
                lastError = err
                if (err is OpenRouterRequestException && !err.retryNextModel) {
                    break
                }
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
        maxTokens: Int = DEFAULT_BRIEFING_MAX_TOKENS,
        temperature: Double = 0.35,
        history: List<AiCoachChatMessage> = emptyList()
    ): Result<String> {
        return try {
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
                        if (msg.text.isBlank()) return@forEach
                        if (!msg.isUser && isInvalidAssistantText(msg.text)) return@forEach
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

            val response = transport.execute(
                method = "POST",
                url = OPENROUTER_CHAT_URL,
                headers = mapOf(
                    "Authorization" to "Bearer $apiKey",
                    "Content-Type" to "application/json",
                    "HTTP-Referer" to "https://qorepulse.local",
                    "X-Title" to "QorePulse"
                ),
                body = payload.toString(),
                connectTimeoutMs = 15_000,
                readTimeoutMs = 30_000
            )

            when (val parsed = parseChatCompletionResponse(
                statusCode = response.statusCode,
                responseBody = response.body,
                requestedModel = modelId,
                apiKey = apiKey
            )) {
                is ChatCompletionParseResult.Success -> {
                    logDiagnostic(
                        isError = false,
                        message = "status=${response.statusCode} model=${parsed.modelId} genId=${parsed.generationId ?: "none"} finish=${parsed.finishReason ?: "none"} outcome=ok"
                    )
                    Result.success(parsed.text)
                }
                is ChatCompletionParseResult.Failure -> {
                    logDiagnostic(
                        isError = true,
                        message = "status=${response.statusCode} model=${parsed.modelId ?: modelId} genId=${parsed.generationId ?: "none"} finish=${parsed.finishReason ?: "none"} errorCode=${parsed.errorCode ?: "none"} retry=${parsed.retryNextModel}"
                    )
                    Result.failure(
                        OpenRouterRequestException(
                            userMessage = parsed.userMessage,
                            retryNextModel = parsed.retryNextModel,
                            errorCode = parsed.errorCode
                        )
                    )
                }
            }
        } catch (e: UnknownHostException) {
            logDiagnostic(true, "model=$modelId errorCode=unknown_host retry=false")
            Result.failure(
                OpenRouterRequestException(
                    userMessage = "No internet connection or OpenRouter could not be reached.",
                    retryNextModel = false,
                    errorCode = "unknown_host"
                )
            )
        } catch (e: SocketTimeoutException) {
            logDiagnostic(true, "model=$modelId errorCode=timeout retry=false")
            Result.failure(
                OpenRouterRequestException(
                    userMessage = "Connection to OpenRouter timed out. Check your network and try again.",
                    retryNextModel = false,
                    errorCode = "timeout"
                )
            )
        } catch (e: ConnectException) {
            logDiagnostic(true, "model=$modelId errorCode=connect_failed retry=false")
            Result.failure(
                OpenRouterRequestException(
                    userMessage = "Unable to connect to OpenRouter right now. Check your network.",
                    retryNextModel = false,
                    errorCode = "connect_failed"
                )
            )
        } catch (e: IOException) {
            logDiagnostic(true, "model=$modelId errorCode=io_error retry=false")
            Result.failure(
                OpenRouterRequestException(
                    userMessage = "Network error while contacting OpenRouter. Please try again.",
                    retryNextModel = false,
                    errorCode = "io_error"
                )
            )
        } catch (e: Exception) {
            logDiagnostic(true, "model=$modelId errorCode=unexpected retry=false")
            val safeMessage = SecretSanitizer.sanitize(e.localizedMessage, apiKey)
                .ifBlank { "Unable to reach OpenRouter AI Coach." }
            Result.failure(
                OpenRouterRequestException(
                    userMessage = safeMessage,
                    retryNextModel = false,
                    errorCode = "unexpected"
                )
            )
        }
    }

    private fun parseOpenRouterErrorMessage(bodyText: String, status: Int): String {
        return runCatching {
            val errObj = JSONObject(bodyText).optJSONObject("error") ?: return@runCatching null
            errObj.optCleanString("message")
        }.getOrNull() ?: "OpenRouter HTTP $status"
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

            val greeting = obj.optCleanString("greeting") ?: defaultGreeting
            val notificationTitle = (obj.optCleanString("notificationTitle")
                ?: "$greeting · Daily Coach")
                .take(64)
            val headlineRaw = obj.optCleanString("headline")
            val notificationMessage = (obj.optCleanString("notificationMessage")
                ?: headlineRaw.orEmpty())
                .take(190)
            val headline = headlineRaw ?: notificationMessage
            val healthInsight = obj.optCleanString("healthInsight").orEmpty()
            val activityAdvice = obj.optCleanString("activityAdvice").orEmpty()
            val nutritionSummary = obj.optCleanString("nutritionSummary").orEmpty()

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
        private const val TAG = "OpenRouterCoach"
        const val OPENROUTER_CHAT_URL = "https://openrouter.ai/api/v1/chat/completions"
        const val OPENROUTER_KEY_CHECK_URL = "https://openrouter.ai/api/v1/key"
        internal const val DEFAULT_CHAT_MAX_TOKENS = 1024
        internal const val DEFAULT_BRIEFING_MAX_TOKENS = 1400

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

        internal fun logDiagnostic(isError: Boolean, message: String) {
            runCatching {
                if (isError) Log.w(TAG, message) else Log.i(TAG, message)
            }
        }

        internal fun parseChatCompletionResponse(
            statusCode: Int,
            responseBody: String,
            requestedModel: String,
            apiKey: String = ""
        ): ChatCompletionParseResult {
            val root = runCatching { JSONObject(responseBody) }.getOrNull()
            val generationId = root?.optCleanString("id")
            val responseModel = root?.optCleanString("model") ?: requestedModel

            if (statusCode !in 200..299) {
                val topError = root?.optJSONObject("error")
                val errCode = extractErrorCode(topError) ?: "http_$statusCode"
                val rawErrMsg = topError?.optCleanString("message")
                val safeDetail = rawErrMsg?.let { SecretSanitizer.sanitize(it, apiKey) }?.takeIf { it.isNotBlank() }
                val (message, shouldRetry) = formatHttpOrProviderError(
                    statusCode = statusCode,
                    errorCode = errCode,
                    detail = safeDetail,
                    modelId = responseModel
                )
                return ChatCompletionParseResult.Failure(
                    userMessage = message,
                    errorCode = errCode,
                    retryNextModel = shouldRetry,
                    generationId = generationId,
                    modelId = responseModel
                )
            }

            if (root == null) {
                return ChatCompletionParseResult.Failure(
                    userMessage = "OpenRouter returned an invalid response. Please try again.",
                    errorCode = "invalid_json",
                    retryNextModel = true,
                    modelId = responseModel
                )
            }

            // OpenRouter can return HTTP 200 with a top-level "error" object
            val topError = root.optJSONObject("error")
            if (topError != null) {
                val errCode = extractErrorCode(topError) ?: "provider_error"
                val rawErrMsg = topError.optCleanString("message")
                val safeDetail = rawErrMsg?.let { SecretSanitizer.sanitize(it, apiKey) }?.takeIf { it.isNotBlank() }
                val statusHint = errCode.toIntOrNull() ?: 0
                val (message, shouldRetry) = formatHttpOrProviderError(
                    statusCode = statusHint,
                    errorCode = errCode,
                    detail = safeDetail,
                    modelId = responseModel
                )
                return ChatCompletionParseResult.Failure(
                    userMessage = message,
                    errorCode = errCode,
                    retryNextModel = shouldRetry,
                    generationId = generationId,
                    modelId = responseModel
                )
            }

            val choices = root.optJSONArray("choices")
            val firstChoice = choices?.optJSONObject(0)
            if (firstChoice == null) {
                return ChatCompletionParseResult.Failure(
                    userMessage = "OpenRouter returned no reply choices from the model. Please try again.",
                    errorCode = "no_choices",
                    retryNextModel = true,
                    generationId = generationId,
                    modelId = responseModel
                )
            }

            val finishReason = firstChoice.optCleanString("finish_reason")
            val choiceError = firstChoice.optJSONObject("error")
            if (choiceError != null) {
                val errCode = extractErrorCode(choiceError) ?: "choice_error"
                val rawErrMsg = choiceError.optCleanString("message")
                val safeDetail = rawErrMsg?.let { SecretSanitizer.sanitize(it, apiKey) }?.takeIf { it.isNotBlank() }
                val statusHint = errCode.toIntOrNull() ?: 0
                val (message, shouldRetry) = formatHttpOrProviderError(
                    statusCode = statusHint,
                    errorCode = errCode,
                    detail = safeDetail,
                    modelId = responseModel
                )
                return ChatCompletionParseResult.Failure(
                    userMessage = message,
                    errorCode = errCode,
                    retryNextModel = shouldRetry,
                    finishReason = finishReason,
                    generationId = generationId,
                    modelId = responseModel
                )
            }

            val messageObj = firstChoice.optJSONObject("message")
            if (messageObj == null) {
                return ChatCompletionParseResult.Failure(
                    userMessage = "OpenRouter returned an empty message from the model. Please try again.",
                    errorCode = "missing_message",
                    retryNextModel = true,
                    finishReason = finishReason,
                    generationId = generationId,
                    modelId = responseModel
                )
            }

            val extractedContent = extractMessageContent(messageObj)
            if (extractedContent != null) {
                return ChatCompletionParseResult.Success(
                    text = extractedContent,
                    modelId = responseModel,
                    generationId = generationId,
                    finishReason = finishReason
                )
            }

            val toolCalls = messageObj.optJSONArray("tool_calls")
            if ((toolCalls != null && toolCalls.length() > 0) || finishReason == "tool_calls") {
                return ChatCompletionParseResult.Failure(
                    userMessage = "The model returned tool calls, which QorePulse AI Coach does not support yet.",
                    errorCode = "unsupported_tool_calls",
                    retryNextModel = true,
                    finishReason = finishReason,
                    generationId = generationId,
                    modelId = responseModel
                )
            }

            val refusal = messageObj.optCleanString("refusal")
            if (refusal != null) {
                val safeRefusal = SecretSanitizer.sanitize(refusal, apiKey)
                return ChatCompletionParseResult.Failure(
                    userMessage = safeRefusal.ifBlank { "The model declined to answer this request." },
                    errorCode = "refusal",
                    retryNextModel = false,
                    finishReason = finishReason,
                    generationId = generationId,
                    modelId = responseModel
                )
            }

            val hasReasoningOnly = messageObj.optCleanString("reasoning") != null ||
                messageObj.optCleanString("reasoning_content") != null

            return when (finishReason) {
                "length" -> ChatCompletionParseResult.Failure(
                    userMessage = if (hasReasoningOnly) {
                        "The model ran out of response tokens while reasoning and did not return a reply. Please try again."
                    } else {
                        "The model reached its response limit before producing a reply. Please try again."
                    },
                    errorCode = if (hasReasoningOnly) "reasoning_length_limit" else "length_limit",
                    retryNextModel = true,
                    finishReason = finishReason,
                    generationId = generationId,
                    modelId = responseModel
                )
                "content_filter" -> ChatCompletionParseResult.Failure(
                    userMessage = "The model response was blocked by a content filter.",
                    errorCode = "content_filter",
                    retryNextModel = false,
                    finishReason = finishReason,
                    generationId = generationId,
                    modelId = responseModel
                )
                "error" -> ChatCompletionParseResult.Failure(
                    userMessage = "The model provider encountered an error while generating a reply. Please try again.",
                    errorCode = "finish_error",
                    retryNextModel = true,
                    finishReason = finishReason,
                    generationId = generationId,
                    modelId = responseModel
                )
                else -> ChatCompletionParseResult.Failure(
                    userMessage = "OpenRouter returned an empty response from the model. Please try again.",
                    errorCode = "empty_content",
                    retryNextModel = true,
                    finishReason = finishReason,
                    generationId = generationId,
                    modelId = responseModel
                )
            }
        }

        private fun extractMessageContent(messageObj: JSONObject): String? {
            if (!messageObj.has("content") || messageObj.isNull("content")) return null
            val raw = messageObj.opt("content") ?: return null
            if (raw === JSONObject.NULL) return null
            val text = when (raw) {
                is String -> raw.trim()
                is JSONArray -> {
                    buildString {
                        for (i in 0 until raw.length()) {
                            val item = raw.opt(i) ?: continue
                            when (item) {
                                is String -> if (item.isNotBlank()) append(item)
                                is JSONObject -> {
                                    val partType = item.optCleanString("type")
                                    if (partType == null || partType == "text") {
                                        val partText = item.optCleanString("text", trim = false)
                                        if (partText != null) append(partText)
                                    }
                                }
                            }
                        }
                    }.trim()
                }
                else -> return null
            }
            return text.takeUnless { isInvalidAssistantText(it) }
        }

        private fun extractErrorCode(errorObj: JSONObject?): String? {
            if (errorObj == null || !errorObj.has("code") || errorObj.isNull("code")) return null
            val raw = errorObj.opt("code") ?: return null
            if (raw === JSONObject.NULL) return null
            return raw.toString().trim().takeIf { it.isNotBlank() && !it.equals("null", ignoreCase = true) }
        }

        private fun formatHttpOrProviderError(
            statusCode: Int,
            errorCode: String,
            detail: String?,
            modelId: String
        ): Pair<String, Boolean> {
            val lowerCode = errorCode.lowercase(Locale.US)
            return when {
                statusCode == 401 || statusCode == 403 -> {
                    "Invalid or unauthorized OpenRouter API key. Verify your key in AI Coach Settings." to false
                }
                statusCode == 402 || lowerCode.contains("insufficient_credits") -> {
                    val suffix = detail?.let { " ($it)" }.orEmpty()
                    "Insufficient OpenRouter credits for this key.$suffix" to false
                }
                statusCode == 404 || lowerCode.contains("model_not_found") -> {
                    "The model '$modelId' is invalid or unavailable right now." to true
                }
                statusCode == 429 || lowerCode.contains("rate_limit") -> {
                    "OpenRouter rate limit reached. Please wait a moment and try again." to true
                }
                statusCode in 500..599 -> {
                    "OpenRouter is temporarily unavailable (HTTP $statusCode). Please try again shortly." to true
                }
                !detail.isNullOrBlank() -> {
                    detail to true
                }
                statusCode > 0 -> {
                    "OpenRouter request failed (HTTP $statusCode). Please try again." to true
                }
                else -> {
                    "OpenRouter reported a provider error ($errorCode). Please try again." to true
                }
            }
        }
    }
}

internal sealed interface ChatCompletionParseResult {
    data class Success(
        val text: String,
        val modelId: String,
        val generationId: String?,
        val finishReason: String?
    ) : ChatCompletionParseResult

    data class Failure(
        val userMessage: String,
        val errorCode: String?,
        val retryNextModel: Boolean,
        val finishReason: String? = null,
        val generationId: String? = null,
        val modelId: String? = null
    ) : ChatCompletionParseResult
}

internal class OpenRouterRequestException(
    val userMessage: String,
    val retryNextModel: Boolean,
    val errorCode: String? = null
) : IllegalStateException(userMessage)
