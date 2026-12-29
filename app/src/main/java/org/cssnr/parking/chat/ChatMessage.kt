package org.cssnr.parking.chat

import java.util.UUID
import kotlinx.serialization.Serializable

/** A single chat bubble, persisted as-is so reopening the screen can continue the conversation. */
@Serializable
data class ChatMessage(
    val id: String = UUID.randomUUID().toString(),
    val role: Role,
    val text: String = "",
    val reasoning: String = "",
) {
    @Serializable
    enum class Role { USER, ASSISTANT }
}

@Serializable
data class ChatHistory(
    val messages: List<ChatMessage> = emptyList(),
)

/**
 * AI SDK UI Message Stream protocol (v5) request body expected by `/chat`.
 *
 * See https://ai-sdk.dev/docs/ai-sdk-ui/stream-protocol
 */
@Serializable
internal data class ChatRequest(
    val messages: List<UIMessage>,
    val instructions: String? = null,
)

@Serializable
internal data class UIMessage(
    val id: String,
    val role: String,
    val parts: List<UIPart>,
)

@Serializable
internal data class UIPart(
    val type: String = "text",
    val text: String,
)

internal fun List<ChatMessage>.toUIMessages(): List<UIMessage> =
    filter { it.text.isNotEmpty() || it.reasoning.isNotEmpty() }
        .map { message ->
            UIMessage(
                id = message.id,
                role = when (message.role) {
                    ChatMessage.Role.USER -> "user"
                    ChatMessage.Role.ASSISTANT -> "assistant"
                },
                parts = listOf(UIPart(text = message.text)),
            )
        }
