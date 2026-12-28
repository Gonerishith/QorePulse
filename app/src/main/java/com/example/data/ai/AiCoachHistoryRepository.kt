package com.example.data.ai

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.io.File
import java.util.UUID

/**
 * Persists AI Coach conversations, search prompts, and feedback locally in app-private storage.
 */
class AiCoachHistoryRepository(context: Context) {

    private val historyFile = File(context.filesDir, "ai_coach_history.json")
    private val fileMutex = Mutex()
    private val _sessions = MutableStateFlow<List<AiCoachChatSession>>(emptyList())
    val sessions: StateFlow<List<AiCoachChatSession>> = _sessions.asStateFlow()

    suspend fun load(): List<AiCoachChatSession> = fileMutex.withLock {
        withContext(Dispatchers.IO) {
            val loaded = readFromDisk()
            _sessions.value = loaded
            loaded
        }
    }

    suspend fun appendExchange(
        sessionId: String?,
        userText: String,
        promptLabel: String?,
        assistantText: String,
        timestampMillis: Long = System.currentTimeMillis()
    ): AiCoachChatSession = fileMutex.withLock {
        withContext(Dispatchers.IO) {
            val cleanAssistant = assistantText.trim()
            require(!isInvalidAssistantText(cleanAssistant)) {
                "Refusing to persist an empty or invalid assistant response."
            }
            val current = _sessions.value.ifEmpty { readFromDisk() }.toMutableList()
            val userMsg = AiCoachChatMessage(
                id = UUID.randomUUID().toString(),
                isUser = true,
                text = userText.trim(),
                promptLabel = promptLabel,
                timestampMillis = timestampMillis
            )
            val botMsg = AiCoachChatMessage(
                id = UUID.randomUUID().toString(),
                isUser = false,
                text = cleanAssistant,
                timestampMillis = timestampMillis + 1L
            )
            val existingIdx = if (!sessionId.isNullOrBlank()) {
                current.indexOfFirst { it.id == sessionId }
            } else {
                -1
            }
            val updatedSession = if (existingIdx >= 0) {
                val existing = current.removeAt(existingIdx)
                existing.copy(
                    updatedAtMillis = timestampMillis,
                    messages = existing.messages + listOf(userMsg, botMsg)
                )
            } else {
                val title = (promptLabel?.takeIf { it.isNotBlank() } ?: userText.trim())
                    .replace('\n', ' ')
                    .take(48)
                    .ifBlank { "Coach chat" }
                AiCoachChatSession(
                    id = sessionId?.takeIf { it.isNotBlank() } ?: UUID.randomUUID().toString(),
                    title = title,
                    createdAtMillis = timestampMillis,
                    updatedAtMillis = timestampMillis,
                    messages = listOf(userMsg, botMsg)
                )
            }
            current.add(0, updatedSession)
            val trimmed = current.take(MAX_SAVED_SESSIONS)
            writeToDisk(trimmed)
            _sessions.value = trimmed
            updatedSession
        }
    }

    suspend fun setMessageFeedback(
        sessionId: String,
        messageId: String,
        feedback: AiCoachFeedback?
    ): AiCoachChatSession? = fileMutex.withLock {
        withContext(Dispatchers.IO) {
            val current = _sessions.value.ifEmpty { readFromDisk() }.toMutableList()
            val idx = current.indexOfFirst { it.id == sessionId }
            if (idx < 0) return@withContext null
            val existing = current[idx]
            val updatedMessages = existing.messages.map { msg ->
                if (msg.id == messageId) msg.copy(feedback = feedback) else msg
            }
            val updated = existing.copy(messages = updatedMessages)
            current[idx] = updated
            writeToDisk(current)
            _sessions.value = current
            updated
        }
    }

    suspend fun deleteSession(sessionId: String) = fileMutex.withLock {
        withContext(Dispatchers.IO) {
            val current = _sessions.value.ifEmpty { readFromDisk() }
            val next = current.filterNot { it.id == sessionId }
            writeToDisk(next)
            _sessions.value = next
        }
    }

    suspend fun clearAll() = fileMutex.withLock {
        withContext(Dispatchers.IO) {
            writeToDisk(emptyList())
            _sessions.value = emptyList()
        }
    }

    private fun readFromDisk(): List<AiCoachChatSession> {
        if (!historyFile.exists()) return emptyList()
        return runCatching {
            val raw = historyFile.readText(Charsets.UTF_8)
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    AiCoachChatSession.fromJsonObject(obj)?.let { add(it) }
                }
            }.sortedByDescending { it.updatedAtMillis }
        }.getOrDefault(emptyList())
    }

    private fun writeToDisk(sessions: List<AiCoachChatSession>) {
        runCatching {
            val arr = JSONArray().apply {
                sessions.forEach { put(it.toJsonObject()) }
            }
            val tmp = File(historyFile.parentFile, "${historyFile.name}.tmp")
            tmp.writeText(arr.toString(), Charsets.UTF_8)
            if (!tmp.renameTo(historyFile)) {
                historyFile.writeText(arr.toString(), Charsets.UTF_8)
                tmp.delete()
            }
        }
    }

    companion object {
        private const val MAX_SAVED_SESSIONS = 40
    }
}
