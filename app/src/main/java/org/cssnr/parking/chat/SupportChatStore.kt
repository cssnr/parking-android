package org.cssnr.parking.chat

import android.content.Context
import java.io.File
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * Stores the active conversation in app-private storage so reopening the chat resumes it.
 *
 * Writing goes through a temp file and rename so a killed process cannot leave a half-written
 * conversation behind. No server-side storage or endpoint is required.
 */
internal class SupportChatStore(context: Context, storageKey: String) {
    private val json = Json { ignoreUnknownKeys = true }
    private val safeKey = storageKey.filter { it.isLetterOrDigit() || it == '-' || it == '_' }
    private val file = File(context.filesDir, "support_chat_$safeKey.json")

    @Synchronized
    fun load(): ChatHistory {
        val text = runCatching { file.readText() }.getOrNull() ?: return ChatHistory()
        return runCatching { json.decodeFromString<ChatHistory>(text) }
            .getOrDefault(ChatHistory())
    }

    @Synchronized
    fun save(history: ChatHistory) {
        val temp = File(file.parentFile, "${file.name}.tmp")
        runCatching {
            temp.writeText(json.encodeToString(history))
            if (!temp.renameTo(file)) {
                temp.delete()
            }
        }.onFailure { temp.delete() }
    }

    // @Synchronized
    // fun clear() {
    //     file.delete()
    // }
}
