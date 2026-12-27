package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.ai.AiCoachAskResult
import com.example.data.ai.AiCoachCopy
import com.example.data.ai.AiCoachGenerationResult
import com.example.data.ai.AiCoachHistoryRepository
import com.example.data.ai.ApiKeyCipher
import com.example.data.ai.ApiKeyDecryptionException
import com.example.data.ai.ApiKeyReadResult
import com.example.data.ai.ApiKeyStorageStatus
import com.example.data.ai.ApiKeyValidationResult
import com.example.data.ai.EncryptedKeyBlobStorage
import com.example.data.ai.EncryptedPayload
import com.example.data.ai.HttpTransportResponse
import com.example.data.ai.NoBackupFileBlobStorage
import com.example.data.ai.OpenRouterCoachService
import com.example.data.ai.OpenRouterTransport
import com.example.data.ai.SecretSanitizer
import com.example.data.ai.SecureApiKeyStore
import com.example.data.db.QoreDao
import com.example.data.prefs.UserPreferencesRepository
import kotlinx.coroutines.test.runTest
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
import java.net.UnknownHostException
import java.security.SecureRandom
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
            when (method.returnType) {
                List::class.java -> emptyList<Any>()
                else -> null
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
}
