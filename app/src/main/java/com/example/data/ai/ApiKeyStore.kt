package com.example.data.ai

import java.util.Arrays

/**
 * Raw encrypted payload stored in app-private no-backup storage.
 * Contains only the fresh GCM IV and ciphertext — never plaintext key bytes.
 */
data class EncryptedPayload(
    val iv: ByteArray,
    val ciphertext: ByteArray
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is EncryptedPayload) return false
        return iv.contentEquals(other.iv) && ciphertext.contentEquals(other.ciphertext)
    }

    override fun hashCode(): Int {
        var result = iv.contentHashCode()
        result = 31 * result + ciphertext.contentHashCode()
        return result
    }
}

/**
 * Exception raised when encrypted API key material cannot be decrypted or the
 * backing Android Keystore key is missing, invalidated, or unavailable.
 */
class ApiKeyDecryptionException(
    message: String,
    val isKeyInvalidated: Boolean = false,
    cause: Throwable? = null
) : Exception(message, cause)

enum class ApiKeyStorageStatus {
    NOT_CONFIGURED,
    CONFIGURED,
    CORRUPTED
}

enum class AiCoachConnectionStatus(val label: String) {
    NOT_CONFIGURED("Not configured"),
    UNTESTED("Key saved · Untested"),
    TESTING("Testing connection"),
    CONNECTED("Connected"),
    INVALID_API_KEY("Invalid API key"),
    NETWORK_UNAVAILABLE("Network unavailable"),
    CONFIGURATION_ERROR("Configuration error")
}

sealed interface ApiKeyReadResult {
    class Available(private val chars: CharArray) : ApiKeyReadResult {
        /**
         * Grants temporary access to the decrypted key characters and zeroes the backing
         * array immediately after [block] finishes (normally or via exception).
         */
        fun <T> useAndClear(block: (CharArray) -> T): T {
            return try {
                block(chars)
            } finally {
                clear()
            }
        }

        fun clear() {
            Arrays.fill(chars, '\u0000')
        }
    }

    data object Missing : ApiKeyReadResult
    data class Corrupted(val reason: String, val isKeyInvalidated: Boolean = false) : ApiKeyReadResult
}

sealed interface ApiKeyValidationResult {
    data class Connected(val summary: String = "Connection verified with OpenRouter.") : ApiKeyValidationResult
    data class InvalidApiKey(val message: String) : ApiKeyValidationResult
    data class InsufficientCreditsOrLimit(val message: String) : ApiKeyValidationResult
    data class NetworkUnavailable(val message: String) : ApiKeyValidationResult
    data class ServiceUnavailable(val message: String) : ApiKeyValidationResult
    data class ConfigurationError(val message: String) : ApiKeyValidationResult
}

/**
 * Abstracts AES-256-GCM encryption backed by Android Keystore in production.
 */
interface ApiKeyCipher {
    fun encrypt(plaintext: ByteArray): EncryptedPayload
    fun decrypt(payload: EncryptedPayload): ByteArray
    fun deleteKeyIfPresent()
}

/**
 * Abstracts persistence of encrypted IV + ciphertext in app-private storage.
 */
interface EncryptedKeyBlobStorage {
    fun read(): EncryptedPayload?
    fun write(payload: EncryptedPayload)
    fun clear()
    fun hasBlob(): Boolean
}

/**
 * Secure BYOK API key provider used by AI Coach and Settings.
 * Implementations must never persist or log plaintext key material.
 */
interface ApiKeyProvider {
    fun getStorageStatus(): ApiKeyStorageStatus
    fun isKeyConfigured(): Boolean = getStorageStatus() == ApiKeyStorageStatus.CONFIGURED
    fun readKey(): ApiKeyReadResult
    fun saveKey(rawKey: CharArray): Result<Unit>
    fun removeKey(): Result<Unit>
}

/**
 * Sanitizes error messages and logs so API keys or bearer credentials can never leak.
 */
object SecretSanitizer {
    private val BEARER_REGEX = Regex("(?i)bearer\\s+[A-Za-z0-9._~+/=-]+")
    private val OPENROUTER_KEY_REGEX = Regex("sk-or-[A-Za-z0-9._-]+")
    private val GENERIC_SK_REGEX = Regex("\\bsk-[A-Za-z0-9_-]{12,}")

    const val REDACTED = "[REDACTED]"

    fun sanitize(message: String?, secretChars: CharArray? = null): String {
        if (message.isNullOrBlank()) return ""
        var cleaned = message
        if (secretChars != null && secretChars.isNotEmpty()) {
            val secretStr = String(secretChars).trim()
            if (secretStr.isNotEmpty()) {
                cleaned = cleaned.replace(secretStr, REDACTED)
            }
        }
        cleaned = BEARER_REGEX.replace(cleaned, "Bearer $REDACTED")
        cleaned = OPENROUTER_KEY_REGEX.replace(cleaned, REDACTED)
        cleaned = GENERIC_SK_REGEX.replace(cleaned, REDACTED)
        return cleaned
    }

    fun sanitize(message: String?, secretString: String?): String {
        if (message.isNullOrBlank()) return ""
        var cleaned = message
        if (!secretString.isNullOrBlank()) {
            cleaned = cleaned.replace(secretString.trim(), REDACTED)
        }
        cleaned = BEARER_REGEX.replace(cleaned, "Bearer $REDACTED")
        cleaned = OPENROUTER_KEY_REGEX.replace(cleaned, REDACTED)
        cleaned = GENERIC_SK_REGEX.replace(cleaned, REDACTED)
        return cleaned
    }

    fun validateKeyInput(rawKey: CharArray): Result<CharArray> {
        // Trim leading/trailing whitespace without creating unnecessary persistent Strings
        var start = 0
        var end = rawKey.size
        while (start < end && rawKey[start].isWhitespace()) start++
        while (end > start && rawKey[end - 1].isWhitespace()) end--
        val length = end - start
        if (length == 0) {
            return Result.failure(IllegalArgumentException("Please enter your OpenRouter API key."))
        }
        val trimmed = rawKey.copyOfRange(start, end)
        val hasControlOrSpace = trimmed.any { it.isISOControl() || it.isWhitespace() }
        if (hasControlOrSpace) {
            Arrays.fill(trimmed, '\u0000')
            return Result.failure(IllegalArgumentException("API key cannot contain spaces or line breaks."))
        }
        if (trimmed.size < 12) {
            Arrays.fill(trimmed, '\u0000')
            return Result.failure(IllegalArgumentException("API key looks too short. Copy the full key from openrouter.ai/keys."))
        }
        val lowerCheck = String(trimmed)
        if (lowerCheck.equals(LEGACY_PLACEHOLDER, ignoreCase = true) ||
            lowerCheck.equals("your_openrouter_api_key_here", ignoreCase = true)
        ) {
            Arrays.fill(trimmed, '\u0000')
            return Result.failure(IllegalArgumentException("Please enter a real OpenRouter API key, not a placeholder."))
        }
        return Result.success(trimmed)
    }

    const val LEGACY_PLACEHOLDER = "OPENROUTER_API_KEY_DEFAULT_VALUE"
}
