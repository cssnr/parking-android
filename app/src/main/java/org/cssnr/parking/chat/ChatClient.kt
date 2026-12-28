package org.cssnr.parking.chat

import java.io.BufferedReader
import java.io.IOException
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.job
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** Events emitted while streaming a response from chat-server's UI Message Stream endpoint. */
internal sealed interface ChatEvent {
    data class TextDelta(val delta: String) : ChatEvent
    data class ReasoningDelta(val delta: String) : ChatEvent
    data class Error(val message: String) : ChatEvent
    data object Done : ChatEvent
}

/**
 * Minimal client for the AI SDK UI Message Stream protocol (`POST /chat`, SSE `data:` frames).
 *
 * Uses only `HttpURLConnection` so the whole chat folder drops into any Android app with no extra
 * networking dependency. See https://ai-sdk.dev/docs/ai-sdk-ui/stream-protocol
 */
internal object ChatClient {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true; explicitNulls = false }

    private const val CONNECT_TIMEOUT_MS = 15_000
    // Free-tier hosts can take a while to wake up before the first token arrives.
    private const val READ_TIMEOUT_MS = 180_000

    fun stream(config: SupportChatConfig, request: ChatRequest): Flow<ChatEvent> = flow {
        val activeConnection = AtomicReference<HttpURLConnection?>(null)
        // readLine() blocks and won't observe coroutine cancellation, so disconnect the socket
        // when the job is cancelled to make Stop immediate.
        currentCoroutineContext().job.invokeOnCompletion { cause ->
            if (cause is CancellationException) {
                activeConnection.get()?.disconnect()
            }
        }
        try {
            val active = openConnection(config, request)
            activeConnection.set(active)
            BufferedReader(
                InputStreamReader(active.inputStream, Charsets.UTF_8),
            ).use { reader ->
                while (currentCoroutineContext().isActive) {
                    val raw = reader.readLine() ?: break
                    if (!raw.startsWith("data:")) continue
                    val payload = raw.removePrefix("data:").trim()
                    if (payload == "[DONE]") break
                    if (payload.isEmpty()) continue
                    val frame = runCatching {
                        json.parseToJsonElement(payload).jsonObject
                    }.getOrNull() ?: continue
                    when (frame.string("type")) {
                        "text-delta" -> frame.string("delta")
                            ?.let { emit(ChatEvent.TextDelta(it)) }
                        "reasoning-delta" -> frame.string("delta")
                            ?.let { emit(ChatEvent.ReasoningDelta(it)) }
                        "error" -> {
                            val message = frame.string("errorText")
                                ?: frame.string("message")
                                ?: "Unknown error"
                            emit(ChatEvent.Error(message))
                        }
                    }
                }
            }
            if (currentCoroutineContext().isActive) {
                emit(ChatEvent.Done)
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            // A user-initiated stop disconnects the socket, which surfaces as an I/O error;
            // don't report it as a chat error.
            if (currentCoroutineContext().isActive) {
                emit(ChatEvent.Error(e.message ?: "Connection error"))
            }
        } finally {
            activeConnection.getAndSet(null)?.disconnect()
        }
    }.flowOn(Dispatchers.IO)

    private fun openConnection(
        config: SupportChatConfig,
        request: ChatRequest,
    ): HttpURLConnection {
        val connection = URL(config.endpoint).openConnection() as HttpURLConnection
        connection.requestMethod = "POST"
        connection.connectTimeout = CONNECT_TIMEOUT_MS
        connection.readTimeout = READ_TIMEOUT_MS
        connection.setRequestProperty("Content-Type", "application/json")
        connection.setRequestProperty("Accept", "text/event-stream")
        // chat-server validates the Origin header against CORS_ORIGINS to restrict which
        // domains/clients may use the endpoint. Set a stable origin and whitelist it server-side.
        connection.setRequestProperty("Origin", config.origin)
        if (!config.authorization.isNullOrBlank()) {
            connection.setRequestProperty("Authorization", config.authorization.trim())
        }
        connection.doOutput = true
        connection.outputStream.use { it.write(json.encodeToString(request).toByteArray(Charsets.UTF_8)) }

        val code = connection.responseCode
        if (code >= 400) {
            val body = runCatching {
                connection.errorStream?.bufferedReader()?.use { it.readText() }.orEmpty()
            }.getOrDefault("")
            connection.disconnect()
            throw IOException("Server error ($code): ${body.take(300)}")
        }
        return connection
    }

    private fun JsonObject.string(key: String): String? =
        this[key]?.takeIf { it !is JsonNull }?.jsonPrimitive?.content
}
