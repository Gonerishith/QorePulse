package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.ai.AiCoachAskResult
import com.example.data.ai.AiCoachChatMessage
import com.example.data.ai.AiCoachCopy
import com.example.data.ai.AiCoachGenerationResult
import com.example.data.ai.AiCoachHistoryRepository
import com.example.data.ai.ApiKeyCipher
import com.example.data.ai.ApiKeyDecryptionException
import com.example.data.ai.ApiKeyReadResult
import com.example.data.ai.ApiKeyStorageStatus
import com.example.data.ai.ApiKeyValidationResult
import com.example.data.ai.ChatCompletionParseResult
import com.example.data.ai.EncryptedKeyBlobStorage
import com.example.data.ai.EncryptedPayload
import com.example.data.ai.HttpTransportResponse
import com.example.data.ai.NoBackupFileBlobStorage
import com.example.data.ai.OpenRouterCoachService
import com.example.data.ai.OpenRouterTransport
import com.example.data.ai.SecretSanitizer
import com.example.data.ai.SecureApiKeyStore
import com.example.data.db.DailyActivityEntity
import com.example.data.db.QoreDao
import com.example.data.db.SleepSessionEntity
import com.example.data.db.VitalSampleEntity
import com.example.data.model.VitalType
import com.example.data.prefs.UserPreferencesRepository
import kotlinx.coroutines.test.runTest
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.lang.reflect.Proxy
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.security.SecureRandom
import java.time.LocalDate
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = android.app.Application::class)
class AiCoachByokTest {

    /**
     * JVM AES-256-GCM test double mirroring AndroidKeystoreCipher semantics
     * (fresh random 12-byte IV per encrypt, 128-bit GCM tag, invalidation toggle).
     */
    private class FakeAesGcmKeystoreCipher : ApiKeyCipher {
        private var key: SecretKey? = generateKey()
        var invalidated: Boolean = false
        var keyDeleted: Boolean = false

        private fun generateKey(): SecretKey {
            val gen = KeyGenerator.getInstance("AES")
            gen.init(256, SecureRandom())
            return gen.generateKey()
        }

        override fun encrypt(plaintext: ByteArray): EncryptedPayload {
            if (invalidated) {
                throw ApiKeyDecryptionException(
                    message = "Key permanently invalidated",
                    isKeyInvalidated = true
                )
            }
            val activeKey = key ?: generateKey().also { key = it }
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, activeKey)
            return EncryptedPayload(iv = cipher.iv, ciphertext = cipher.doFinal(plaintext))
        }

        override fun decrypt(payload: EncryptedPayload): ByteArray {
            if (invalidated || key == null) {
                throw ApiKeyDecryptionException(
                    message = "The device encryption key was invalidated. Please re-enter your OpenRouter API key.",
                    isKeyInvalidated = true
                )
            }
            return try {
                val cipher = Cipher.getInstance("AES/GCM/NoPadding")
                cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, payload.iv))
                cipher.doFinal(payload.ciphertext)
            } catch (e: AEADBadTagException) {
                throw ApiKeyDecryptionException(
                    message = "Saved API key failed integrity verification.",
                    isKeyInvalidated = false,
                    cause = e
                )
            }
        }

        override fun deleteKeyIfPresent() {
            key = null
            invalidated = false
            keyDeleted = true
        }
    }

    private class InMemoryBlobStorage : EncryptedKeyBlobStorage {
        var payload: EncryptedPayload? = null
        override fun read(): EncryptedPayload? = payload
        override fun write(payload: EncryptedPayload) {
            this.payload = EncryptedPayload(payload.iv.copyOf(), payload.ciphertext.copyOf())
        }
        override fun clear() {
            payload = null
        }
        override fun hasBlob(): Boolean = payload != null
    }

    private class RecordingTransport(
        private val handler: (String, String, Map<String, String>, String?) -> HttpTransportResponse
    ) : OpenRouterTransport {
        var callCount: Int = 0
        var lastMethod: String? = null
        var lastUrl: String? = null
        var lastHeaders: Map<String, String> = emptyMap()
        var lastBody: String? = null

        override fun execute(
            method: String,
            url: String,
            headers: Map<String, String>,
            body: String?,
            connectTimeoutMs: Int,
            readTimeoutMs: Int
        ): HttpTransportResponse {
            callCount++
            lastMethod = method
            lastUrl = url
            lastHeaders = headers
            lastBody = body
            return handler(method, url, headers, body)
        }
    }

    private fun fakeEmptyDao(): QoreDao {
        return Proxy.newProxyInstance(
            QoreDao::class.java.classLoader,
            arrayOf(QoreDao::class.java)
        ) { _, method, _ ->
            when (method.name) {
                "getActivitiesSnapshot",
                "getSleepSessionsSnapshot",
                "getStagesForSessions",
                "getVitalsSnapshot",
                "getAllWorkouts" -> emptyList<Any>()
                else -> when (method.returnType) {
                    List::class.java -> emptyList<Any>()
                    else -> null
                }
            }
        } as QoreDao
    }

    private fun freshPrefs(context: Context): UserPreferencesRepository {
        return UserPreferencesRepository(context)
    }

    private fun testKey(suffix: String = "alpha123456789"): CharArray =
        "sk-or-v1-test-$suffix".toCharArray()

    @Test
    fun encryptDecrypt_roundTripAndFreshIvPerSave() {
        val cipher = FakeAesGcmKeystoreCipher()
        val blob = InMemoryBlobStorage()
        val store = SecureApiKeyStore(cipher, blob)

        val key1 = testKey("roundtrip111111")
        assertTrue(store.saveKey(key1).isSuccess)
        val firstPayload = blob.payload
        assertNotNull(firstPayload)
        assertEquals(12, firstPayload!!.iv.size)

        val read1 = store.readKey()
        assertTrue(read1 is ApiKeyReadResult.Available)
        var captured1 = ""
        (read1 as ApiKeyReadResult.Available).useAndClear { chars ->
            captured1 = String(chars)
        }
        assertEquals("sk-or-v1-test-roundtrip111111", captured1)

        // Saving the exact same key again must generate a fresh random IV and ciphertext
        assertTrue(store.saveKey(testKey("roundtrip111111")).isSuccess)
        val secondPayload = blob.payload
        assertNotNull(secondPayload)
        assertFalse("Fresh IV must be generated on each encryption", firstPayload.iv.contentEquals(secondPayload!!.iv))
        assertFalse("Ciphertext must differ when IV changes", firstPayload.ciphertext.contentEquals(secondPayload.ciphertext))
    }

    @Test
    fun readKey_missingReturnsMissingAndNotConfigured() {
        val store = SecureApiKeyStore(FakeAesGcmKeystoreCipher(), InMemoryBlobStorage())
        assertEquals(ApiKeyStorageStatus.NOT_CONFIGURED, store.getStorageStatus())
        assertFalse(store.isKeyConfigured())
        assertTrue(store.readKey() is ApiKeyReadResult.Missing)
    }

    @Test
    fun readKey_tamperedCiphertextReturnsCorrupted() {
        val cipher = FakeAesGcmKeystoreCipher()
        val blob = InMemoryBlobStorage()
        val store = SecureApiKeyStore(cipher, blob)
        assertTrue(store.saveKey(testKey("tampertest1234")).isSuccess)

        val current = blob.payload!!
        val tampered = current.ciphertext.copyOf()
        tampered[0] = (tampered[0].toInt() xor 0xFF).toByte()
        blob.payload = EncryptedPayload(current.iv.copyOf(), tampered)

        assertEquals(ApiKeyStorageStatus.CORRUPTED, store.getStorageStatus())
        val read = store.readKey()
        assertTrue(read is ApiKeyReadResult.Corrupted)
    }

    @Test
    fun readKey_invalidatedKeystoreKeyHandledAndRecoveredOnReplace() {
        val cipher = FakeAesGcmKeystoreCipher()
        val blob = InMemoryBlobStorage()
        val store = SecureApiKeyStore(cipher, blob)
        assertTrue(store.saveKey(testKey("invalidated123")).isSuccess)

        cipher.invalidated = true
        assertEquals(ApiKeyStorageStatus.CORRUPTED, store.getStorageStatus())
        val read = store.readKey()
        assertTrue(read is ApiKeyReadResult.Corrupted)
        assertTrue((read as ApiKeyReadResult.Corrupted).isKeyInvalidated)

        // Replacing the key clears the invalidated Keystore entry and saves cleanly
        assertTrue(store.saveKey(testKey("recovered987654")).isSuccess)
        assertTrue(cipher.keyDeleted)
        assertEquals(ApiKeyStorageStatus.CONFIGURED, store.getStorageStatus())
    }

    @Test
    fun saveKey_rejectsPlaceholderAndInvalidInputs() {
        val store = SecureApiKeyStore(FakeAesGcmKeystoreCipher(), InMemoryBlobStorage())
        assertTrue(store.saveKey(SecretSanitizer.LEGACY_PLACEHOLDER.toCharArray()).isFailure)
        assertTrue(store.saveKey("   ".toCharArray()).isFailure)
        assertTrue(store.saveKey("short".toCharArray()).isFailure)
        assertTrue(store.saveKey("sk-or-has space-12345".toCharArray()).isFailure)
        assertEquals(ApiKeyStorageStatus.NOT_CONFIGURED, store.getStorageStatus())
    }

    @Test
    fun saveReplaceAndRemove_neverDeletesLocalCoachHistory() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val historyRepo = AiCoachHistoryRepository(context)
        historyRepo.clearAll()
        val savedSession = historyRepo.appendExchange(
            sessionId = null,
            userText = "How did I sleep?",
            promptLabel = "Sleep fix",
            assistantText = "You slept well.",
            timestampMillis = 123456L
        )
        assertEquals(1, historyRepo.sessions.value.size)

        val cipher = FakeAesGcmKeystoreCipher()
        val blobStorage = NoBackupFileBlobStorage(context)
        blobStorage.clear()
        val store = SecureApiKeyStore(cipher, blobStorage)

        // Save key & verify plaintext is NOT stored on disk
        val secretStr = "sk-or-v1-test-diskcheck-99999"
        assertTrue(store.saveKey(secretStr.toCharArray()).isSuccess)
        val blobFile = File(context.noBackupFilesDir, NoBackupFileBlobStorage.FILE_NAME)
        assertTrue(blobFile.exists())
        val rawFileText = blobFile.readText(Charsets.UTF_8)
        assertFalse("Plaintext API key must never appear on disk", rawFileText.contains(secretStr))
        assertTrue(rawFileText.contains("\"iv\""))
        assertTrue(rawFileText.contains("\"ct\""))

        // Replace key
        val replacement = "sk-or-v1-test-replaced-88888"
        assertTrue(store.saveKey(replacement.toCharArray()).isSuccess)
        val read = store.readKey() as ApiKeyReadResult.Available
        read.useAndClear { chars ->
            assertEquals(replacement, String(chars))
        }

        // Remove key — history must remain intact
        assertTrue(store.removeKey().isSuccess)
        assertFalse(blobFile.exists())
        assertEquals(ApiKeyStorageStatus.NOT_CONFIGURED, store.getStorageStatus())
        assertEquals(1, historyRepo.sessions.value.size)
        assertEquals(savedSession.id, historyRepo.sessions.value.first().id)
    }

    @Test
    fun askCoach_withoutKeyReturnsMissingApiKeyAndMakesZeroNetworkCalls() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val transport = RecordingTransport { _, _, _, _ ->
            HttpTransportResponse(200, "{}")
        }
        val service = OpenRouterCoachService(
            dao = fakeEmptyDao(),
            prefsRepo = freshPrefs(context),
            apiKeyProvider = SecureApiKeyStore(FakeAesGcmKeystoreCipher(), InMemoryBlobStorage()),
            transport = transport
        )

        val askResult = service.askCoach("What should I eat today?")
        assertEquals(AiCoachAskResult.MissingApiKey, askResult)
        val briefingResult = service.generateAndStoreBriefing(OpenRouterCoachService.TRIGGER_MANUAL, true)
        assertEquals(AiCoachGenerationResult.MissingApiKey, briefingResult)
        assertEquals(0, transport.callCount)
        assertTrue(AiCoachCopy.MISSING_API_KEY_MESSAGE.contains("AI Coach Settings"))
    }

    @Test
    fun askCoach_withKeyButWithoutConsentReturnsConsentRequiredAndMakesZeroNetworkCalls() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = freshPrefs(context)
        prefs.setAiCoachConsent(accepted = false)

        val store = SecureApiKeyStore(FakeAesGcmKeystoreCipher(), InMemoryBlobStorage())
        assertTrue(store.saveKey(testKey("consentgate123")).isSuccess)
        val transport = RecordingTransport { _, _, _, _ ->
            HttpTransportResponse(200, "{}")
        }
        val service = OpenRouterCoachService(
            dao = fakeEmptyDao(),
            prefsRepo = prefs,
            apiKeyProvider = store,
            transport = transport
        )

        val askResult = service.askCoach("How is my heart rate?")
        assertEquals(AiCoachAskResult.ConsentRequired, askResult)
        val genResult = service.generateAndStoreBriefing(OpenRouterCoachService.TRIGGER_BACKGROUND_SYNC, false)
        assertEquals(AiCoachGenerationResult.ConsentRequired, genResult)
        assertEquals(0, transport.callCount)
    }

    @Test
    fun testConnection_distinguishesSuccessInvalidCreditsNetworkAndServiceErrors() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = SecureApiKeyStore(FakeAesGcmKeystoreCipher(), InMemoryBlobStorage())
        val rawKey = "sk-or-v1-test-validate-77777"
        assertTrue(store.saveKey(rawKey.toCharArray()).isSuccess)

        // 1. Success — must hit /api/v1/key with GET, Authorization Bearer header, and null body (no health data)
        val okTransport = RecordingTransport { _, _, _, _ ->
            HttpTransportResponse(200, """{"data":{"label":"test-key","limit":null,"limit_remaining":null}}""")
        }
        val okService = OpenRouterCoachService(fakeEmptyDao(), freshPrefs(context), store, okTransport)
        val okRes = okService.testConnection()
        assertTrue(okRes is ApiKeyValidationResult.Connected)
        assertEquals("GET", okTransport.lastMethod)
        assertEquals(OpenRouterCoachService.OPENROUTER_KEY_CHECK_URL, okTransport.lastUrl)
        assertEquals("Bearer $rawKey", okTransport.lastHeaders["Authorization"])
        assertNull(okTransport.lastBody)
        assertFalse(okTransport.lastUrl!!.contains(rawKey))

        // 2. Invalid key (401)
        val invalidTransport = RecordingTransport { _, _, _, _ ->
            HttpTransportResponse(401, """{"error":{"message":"Invalid key $rawKey"}}""")
        }
        val invalidRes = OpenRouterCoachService(fakeEmptyDao(), freshPrefs(context), store, invalidTransport).testConnection()
        assertTrue(invalidRes is ApiKeyValidationResult.InvalidApiKey)
        assertFalse((invalidRes as ApiKeyValidationResult.InvalidApiKey).message.contains(rawKey))

        // 3. Insufficient credits (402) with secret echoed in upstream error body
        val creditsTransport = RecordingTransport { _, _, _, _ ->
            HttpTransportResponse(402, """{"error":{"message":"Out of credits for Bearer $rawKey"}}""")
        }
        val creditsRes = OpenRouterCoachService(fakeEmptyDao(), freshPrefs(context), store, creditsTransport).testConnection()
        assertTrue(creditsRes is ApiKeyValidationResult.InsufficientCreditsOrLimit)
        assertFalse((creditsRes as ApiKeyValidationResult.InsufficientCreditsOrLimit).message.contains(rawKey))

        // 4. Exhausted finite credit limit on 200 payload
        val exhaustedTransport = RecordingTransport { _, _, _, _ ->
            HttpTransportResponse(200, """{"data":{"limit":5.0,"limit_remaining":0.0}}""")
        }
        val exhaustedRes = OpenRouterCoachService(fakeEmptyDao(), freshPrefs(context), store, exhaustedTransport).testConnection()
        assertTrue(exhaustedRes is ApiKeyValidationResult.InsufficientCreditsOrLimit)

        // 5. Network failure
        val netTransport = RecordingTransport { _, _, _, _ ->
            throw UnknownHostException("openrouter.ai")
        }
        val netRes = OpenRouterCoachService(fakeEmptyDao(), freshPrefs(context), store, netTransport).testConnection()
        assertTrue(netRes is ApiKeyValidationResult.NetworkUnavailable)

        // 6. Service unavailable (503)
        val svcTransport = RecordingTransport { _, _, _, _ ->
            HttpTransportResponse(503, """{"error":{"message":"Overloaded"}}""")
        }
        val svcRes = OpenRouterCoachService(fakeEmptyDao(), freshPrefs(context), store, svcTransport).testConnection()
        assertTrue(svcRes is ApiKeyValidationResult.ServiceUnavailable)
    }

    @Test
    fun sanitizer_stripsApiKeysAndBearerTokensFromErrors() {
        val secret = "sk-or-v1-super-secret-value-123456"
        val raw = "Auth failed for Authorization: Bearer $secret (key=$secret)"
        val sanitized = SecretSanitizer.sanitize(raw, secret)
        assertFalse(sanitized.contains(secret))
        assertTrue(sanitized.contains(SecretSanitizer.REDACTED))
        assertNotEquals(raw, sanitized)

        // Even without passing the explicit secret, pattern-based redaction strips sk-or- keys
        val patternOnly = SecretSanitizer.sanitize("Upstream echoed sk-or-v1-another-leaked-token-99999")
        assertFalse(patternOnly.contains("another-leaked-token"))
        assertTrue(patternOnly.contains(SecretSanitizer.REDACTED))
    }

    @Test
    fun availableKeyHandle_clearsCharArrayAfterUse() {
        val backing = "sk-or-v1-memory-wipe-test".toCharArray()
        val handle = ApiKeyReadResult.Available(backing)
        handle.useAndClear { chars ->
            assertEquals("sk-or-v1-memory-wipe-test", String(chars))
        }
        assertTrue("Decrypted CharArray must be zeroed after use", backing.all { it == '\u0000' })
    }

    private fun fakeTelemetryDao(): QoreDao {
        val today = LocalDate.now().toString()
        val now = System.currentTimeMillis()
        val activities = listOf(
            DailyActivityEntity(
                dateIso = today,
                sourcePackage = "mock.watch",
                steps = 7420L,
                distanceMeters = 5200.0,
                activeCaloriesKcal = 310.0,
                totalCaloriesKcal = 1850.0,
                updatedAtMillis = now
            )
        )
        val sleeps = listOf(
            SleepSessionEntity(
                sessionId = "sleep_mock_1",
                dateIso = today,
                startEpochMillis = now - 7L * 3600_000L,
                endEpochMillis = now,
                totalMinutes = 420,
                deepMinutes = 85,
                lightMinutes = 240,
                remMinutes = 95,
                awakeMinutes = 15,
                sourcePackage = "mock.watch",
                updatedAtMillis = now
            )
        )
        val vitals = listOf(
            VitalSampleEntity(
                sampleId = "vital_hr_1",
                metricType = VitalType.RESTING_HR.name,
                dateIso = today,
                timestampMillis = now,
                value = 58.0,
                unit = "bpm",
                sourcePackage = "mock.watch"
            ),
            VitalSampleEntity(
                sampleId = "vital_hrv_1",
                metricType = VitalType.HRV_RMSSD.name,
                dateIso = today,
                timestampMillis = now,
                value = 52.0,
                unit = "ms",
                sourcePackage = "mock.watch"
            )
        )
        return Proxy.newProxyInstance(
            QoreDao::class.java.classLoader,
            arrayOf(QoreDao::class.java)
        ) { _, method, _ ->
            when (method.name) {
                "getActivitiesSnapshot" -> activities
                "getSleepSessionsSnapshot" -> sleeps
                "getVitalsSnapshot" -> vitals
                "getStagesForSessions", "getAllWorkouts" -> emptyList<Any>()
                else -> when (method.returnType) {
                    List::class.java -> emptyList<Any>()
                    else -> null
                }
            }
        } as QoreDao
    }

    @Test
    fun askCoach_simplePrompt_returnsExactContentAndUsesHigherTokenLimit() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = freshPrefs(context)
        prefs.setAiCoachConsent(accepted = true)
        val store = SecureApiKeyStore(FakeAesGcmKeystoreCipher(), InMemoryBlobStorage())
        val rawKey = "sk-or-v1-test-simple-prompt-111"
        assertTrue(store.saveKey(rawKey.toCharArray()).isSuccess)

        val transport = RecordingTransport { _, _, _, _ ->
            HttpTransportResponse(
                200,
                """
                {
                  "id": "gen-simple-1",
                  "model": "test/free-model",
                  "choices": [
                    {
                      "finish_reason": "stop",
                      "message": {
                        "role": "assistant",
                        "content": "Hello from QorePulse."
                      }
                    }
                  ]
                }
                """.trimIndent()
            )
        }
        val service = OpenRouterCoachService(fakeEmptyDao(), prefs, store, transport)
        val result = service.askCoach("Reply with exactly: Hello from QorePulse.")

        assertTrue(result is AiCoachAskResult.Success)
        assertEquals("Hello from QorePulse.", (result as AiCoachAskResult.Success).reply.answer)
        assertEquals(1, transport.callCount)
        assertEquals("Bearer $rawKey", transport.lastHeaders["Authorization"])
        val sentPayload = JSONObject(transport.lastBody!!)
        assertTrue("max_tokens should give reasoning headroom", sentPayload.getInt("max_tokens") >= 1024)
    }

    @Test
    fun askCoach_healthPromptWithMockTelemetry_sendsMetricsAndReturnsAdvice() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = freshPrefs(context)
        prefs.setAiCoachConsent(accepted = true)
        val store = SecureApiKeyStore(FakeAesGcmKeystoreCipher(), InMemoryBlobStorage())
        assertTrue(store.saveKey(testKey("healthtelemetry")).isSuccess)

        val transport = RecordingTransport { _, _, _, _ ->
            HttpTransportResponse(
                200,
                """
                {
                  "id": "gen-health-1",
                  "model": "test/free-model",
                  "choices": [
                    {
                      "finish_reason": "stop",
                      "message": {
                        "role": "assistant",
                        "content": "Nice 7,420 steps and 7h 0m sleep! Pair oats with berries and water for recovery."
                      }
                    }
                  ]
                }
                """.trimIndent()
            )
        }
        val service = OpenRouterCoachService(fakeTelemetryDao(), prefs, store, transport)
        val result = service.askCoach("How is my recovery today?")

        assertTrue(result is AiCoachAskResult.Success)
        val answer = (result as AiCoachAskResult.Success).reply.answer
        assertTrue(answer.contains("7,420"))
        assertNotEquals("null", answer)
        val sentBody = transport.lastBody!!
        assertTrue(sentBody.contains("7420"))
        assertTrue(sentBody.contains("7h 0m"))
        assertTrue(sentBody.contains("58 bpm"))
    }

    @Test
    fun parseChatCompletionResponse_jsonNullContent_neverReturnsLiteralNull() {
        val nullContentBody = """
            {
              "id": "gen-null-1",
              "model": "openrouter/free",
              "choices": [
                {
                  "finish_reason": "stop",
                  "message": {
                    "role": "assistant",
                    "content": null
                  }
                }
              ]
            }
        """.trimIndent()

        val result = OpenRouterCoachService.parseChatCompletionResponse(
            statusCode = 200,
            responseBody = nullContentBody,
            requestedModel = "openrouter/free"
        )
        assertTrue(result is ChatCompletionParseResult.Failure)
        val failure = result as ChatCompletionParseResult.Failure
        assertFalse(failure.userMessage.equals("null", ignoreCase = true))
        assertTrue(failure.retryNextModel)
        assertEquals("empty_content", failure.errorCode)
        assertEquals("gen-null-1", failure.generationId)
    }

    @Test
    fun parseChatCompletionResponse_reasoningOnlyLengthLimit_returnsActionableMessage() {
        val body = """
            {
              "id": "gen-reason-1",
              "model": "reasoning/free-model",
              "choices": [
                {
                  "finish_reason": "length",
                  "message": {
                    "role": "assistant",
                    "content": null,
                    "reasoning": "Thinking through user steps and sleep metrics..."
                  }
                }
              ]
            }
        """.trimIndent()

        val result = OpenRouterCoachService.parseChatCompletionResponse(200, body, "openrouter/free")
        assertTrue(result is ChatCompletionParseResult.Failure)
        val failure = result as ChatCompletionParseResult.Failure
        assertEquals("reasoning_length_limit", failure.errorCode)
        assertTrue(failure.userMessage.contains("reasoning", ignoreCase = true))
        assertTrue(failure.retryNextModel)
    }

    @Test
    fun parseChatCompletionResponse_multipartContentArray_extractsTextParts() {
        val body = """
            {
              "id": "gen-parts-1",
              "model": "test/multipart",
              "choices": [
                {
                  "finish_reason": "stop",
                  "message": {
                    "role": "assistant",
                    "content": [
                      {"type": "text", "text": "Hello "},
                      {"type": "text", "text": "from array!"}
                    ]
                  }
                }
              ]
            }
        """.trimIndent()

        val result = OpenRouterCoachService.parseChatCompletionResponse(200, body, "openrouter/free")
        assertTrue(result is ChatCompletionParseResult.Success)
        assertEquals("Hello from array!", (result as ChatCompletionParseResult.Success).text)
    }

    @Test
    fun parseChatCompletionResponse_handlesTopLevelErrorChoiceErrorToolCallsAndRefusal() {
        val rawKey = "sk-or-v1-secret-echo-check"

        // 1. Top-level error inside HTTP 200
        val topErrBody = """{"id":"gen-err-200","error":{"code":402,"message":"Insufficient credits for $rawKey"}}"""
        val topErr = OpenRouterCoachService.parseChatCompletionResponse(200, topErrBody, "openrouter/free", rawKey)
        assertTrue(topErr is ChatCompletionParseResult.Failure)
        assertFalse((topErr as ChatCompletionParseResult.Failure).retryNextModel)
        assertFalse(topErr.userMessage.contains(rawKey))
        assertTrue(topErr.userMessage.contains("credits", ignoreCase = true))

        // 2. Choice-level error inside HTTP 200
        val choiceErrBody = """
            {
              "id": "gen-choice-err",
              "choices": [
                {
                  "finish_reason": "error",
                  "error": {"code": 503, "message": "Provider overloaded"},
                  "message": {"role": "assistant", "content": null}
                }
              ]
            }
        """.trimIndent()
        val choiceErr = OpenRouterCoachService.parseChatCompletionResponse(200, choiceErrBody, "openrouter/free")
        assertTrue(choiceErr is ChatCompletionParseResult.Failure)
        assertTrue((choiceErr as ChatCompletionParseResult.Failure).retryNextModel)
        assertTrue(choiceErr.userMessage.contains("unavailable", ignoreCase = true))

        // 3. Tool calls with null content
        val toolCallsBody = """
            {
              "id": "gen-tools",
              "choices": [
                {
                  "finish_reason": "tool_calls",
                  "message": {
                    "role": "assistant",
                    "content": null,
                    "tool_calls": [{"id": "call_1", "type": "function"}]
                  }
                }
              ]
            }
        """.trimIndent()
        val toolErr = OpenRouterCoachService.parseChatCompletionResponse(200, toolCallsBody, "openrouter/free")
        assertTrue(toolErr is ChatCompletionParseResult.Failure)
        assertEquals("unsupported_tool_calls", (toolErr as ChatCompletionParseResult.Failure).errorCode)
        assertTrue(toolErr.userMessage.contains("tool calls", ignoreCase = true))

        // 4. Refusal with null content
        val refusalBody = """
            {
              "id": "gen-refusal",
              "choices": [
                {
                  "finish_reason": "stop",
                  "message": {
                    "role": "assistant",
                    "content": null,
                    "refusal": "I cannot answer that request."
                  }
                }
              ]
            }
        """.trimIndent()
        val refusal = OpenRouterCoachService.parseChatCompletionResponse(200, refusalBody, "openrouter/free")
        assertTrue(refusal is ChatCompletionParseResult.Failure)
        assertEquals("refusal", (refusal as ChatCompletionParseResult.Failure).errorCode)
        assertEquals("I cannot answer that request.", refusal.userMessage)
        assertFalse(refusal.retryNextModel)
    }

    @Test
    fun parseChatCompletionResponse_literalNullEmptyStringAndNoChoices_failCleanly() {
        val literalNull = """{"choices":[{"message":{"content":"null"}}]}"""
        assertTrue(OpenRouterCoachService.parseChatCompletionResponse(200, literalNull, "m") is ChatCompletionParseResult.Failure)

        val blankContent = """{"choices":[{"message":{"content":"   "}}]}"""
        assertTrue(OpenRouterCoachService.parseChatCompletionResponse(200, blankContent, "m") is ChatCompletionParseResult.Failure)

        val noChoices = """{"id":"gen-empty","choices":[]}"""
        val noChoiceRes = OpenRouterCoachService.parseChatCompletionResponse(200, noChoices, "m")
        assertTrue(noChoiceRes is ChatCompletionParseResult.Failure)
        assertEquals("no_choices", (noChoiceRes as ChatCompletionParseResult.Failure).errorCode)
    }

    @Test
    fun parseChatCompletionResponse_httpStatusCodes_mapMessagesAndRetryPolicy() {
        val cases = listOf(
            Triple(401, false, "key"),
            Triple(402, false, "credits"),
            Triple(404, true, "unavailable"),
            Triple(429, true, "rate limit"),
            Triple(503, true, "unavailable")
        )
        for ((status, expectRetry, expectedWord) in cases) {
            val res = OpenRouterCoachService.parseChatCompletionResponse(
                statusCode = status,
                responseBody = """{"error":{"message":null}}""",
                requestedModel = "openrouter/free"
            )
            assertTrue("Expected failure for HTTP $status", res is ChatCompletionParseResult.Failure)
            val failure = res as ChatCompletionParseResult.Failure
            assertEquals("Wrong retry policy for HTTP $status", expectRetry, failure.retryNextModel)
            assertTrue(
                "Expected '$expectedWord' in '${failure.userMessage}' for HTTP $status",
                failure.userMessage.contains(expectedWord, ignoreCase = true)
            )
            assertFalse(failure.userMessage.contains("null", ignoreCase = true))
        }
    }

    @Test
    fun askCoach_fallsBackWhenFirstModelReturnsNullContent_andFailsFastOnAuthAndNetworkErrors() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = freshPrefs(context)
        prefs.setAiCoachConsent(accepted = true)
        val store = SecureApiKeyStore(FakeAesGcmKeystoreCipher(), InMemoryBlobStorage())
        assertTrue(store.saveKey(testKey("fallbackcheck1")).isSuccess)

        // 1. First model returns content: null -> second model returns real reply
        var attempt = 0
        val fallbackTransport = RecordingTransport { _, _, _, _ ->
            attempt++
            if (attempt == 1) {
                HttpTransportResponse(200, """{"choices":[{"finish_reason":"stop","message":{"content":null}}]}""")
            } else {
                HttpTransportResponse(200, """{"choices":[{"finish_reason":"stop","message":{"content":"Recovered reply"}}]}""")
            }
        }
        val fallbackRes = OpenRouterCoachService(fakeEmptyDao(), prefs, store, fallbackTransport)
            .askCoach("Hlo")
        assertTrue(fallbackRes is AiCoachAskResult.Success)
        assertEquals("Recovered reply", (fallbackRes as AiCoachAskResult.Success).reply.answer)
        assertEquals(2, fallbackTransport.callCount)

        // 2. All models return content: null -> error, never literal "null"
        val allNullTransport = RecordingTransport { _, _, _, _ ->
            HttpTransportResponse(200, """{"choices":[{"finish_reason":"stop","message":{"content":null}}]}""")
        }
        val allNullRes = OpenRouterCoachService(fakeEmptyDao(), prefs, store, allNullTransport)
            .askCoach("Hlo")
        assertTrue(allNullRes is AiCoachAskResult.Error)
        assertFalse((allNullRes as AiCoachAskResult.Error).message.equals("null", ignoreCase = true))

        // 3. HTTP 401 fails fast on first attempt (no wasted retries)
        val authFailTransport = RecordingTransport { _, _, _, _ ->
            HttpTransportResponse(401, """{"error":{"message":"Bad key"}}""")
        }
        val authFailRes = OpenRouterCoachService(fakeEmptyDao(), prefs, store, authFailTransport)
            .askCoach("Hlo")
        assertTrue(authFailRes is AiCoachAskResult.Error)
        assertEquals(1, authFailTransport.callCount)

        // 4. SocketTimeoutException fails fast with friendly message
        val timeoutTransport = RecordingTransport { _, _, _, _ ->
            throw SocketTimeoutException("read timed out")
        }
        val timeoutRes = OpenRouterCoachService(fakeEmptyDao(), prefs, store, timeoutTransport)
            .askCoach("Hlo")
        assertTrue(timeoutRes is AiCoachAskResult.Error)
        assertEquals(1, timeoutTransport.callCount)
        assertTrue((timeoutRes as AiCoachAskResult.Error).message.contains("timed out", ignoreCase = true))
    }

    @Test
    fun askCoach_skipsCorruptNullAssistantHistoryWhenSendingToOpenRouter() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = freshPrefs(context)
        prefs.setAiCoachConsent(accepted = true)
        val store = SecureApiKeyStore(FakeAesGcmKeystoreCipher(), InMemoryBlobStorage())
        assertTrue(store.saveKey(testKey("historyfilter1")).isSuccess)

        val transport = RecordingTransport { _, _, _, _ ->
            HttpTransportResponse(200, """{"choices":[{"finish_reason":"stop","message":{"content":"Hi there!"}}]}""")
        }
        val corruptHistory = listOf(
            AiCoachChatMessage(id = "u1", isUser = true, text = "Hlo"),
            AiCoachChatMessage(id = "a1", isUser = false, text = "null"),
            AiCoachChatMessage(id = "a2", isUser = false, text = "   ")
        )
        val result = OpenRouterCoachService(fakeEmptyDao(), prefs, store, transport)
            .askCoach("How are you?", conversationHistory = corruptHistory)

        assertTrue(result is AiCoachAskResult.Success)
        val sentMessages = JSONObject(transport.lastBody!!).getJSONArray("messages")
        for (i in 0 until sentMessages.length()) {
            val m = sentMessages.getJSONObject(i)
            if (m.getString("role") == "assistant") {
                throw AssertionError("Corrupt null/blank assistant history should not be sent back to OpenRouter")
            }
        }
    }

    @Test
    fun historyRepository_refusesToPersistEmptyOrLiteralNullAssistantReply() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = AiCoachHistoryRepository(context)
        repo.clearAll()

        for (bad in listOf("", "   ", "null", "NULL", " null ")) {
            val threw = runCatching {
                repo.appendExchange(
                    sessionId = null,
                    userText = "Hlo",
                    promptLabel = null,
                    assistantText = bad
                )
            }.isFailure
            assertTrue("Expected appendExchange to reject '$bad'", threw)
        }
        assertTrue(repo.sessions.value.isEmpty())
    }
}
