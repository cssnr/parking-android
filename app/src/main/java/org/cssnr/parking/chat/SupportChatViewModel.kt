package org.cssnr.parking.chat

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class SupportChatUiState(
    val messages: List<ChatMessage> = emptyList(),
    val input: String = "",
    val isStreaming: Boolean = false,
    val error: String? = null,
    val isHistoryLoaded: Boolean = false,
)

/**
 * Owns the active conversation, its local persistence, and the streaming request.
 *
 * On creation the saved conversation is loaded so the screen resumes where it left off;
 * [startNewChat] clears both memory and disk.
 */
class SupportChatViewModel(
    application: Application,
    private val config: SupportChatConfig,
) : AndroidViewModel(application) {

    private val store = SupportChatStore(application, config.storageKey)
    private var streamJob: Job? = null
    private var generation = 0
    private var baseInstructions: String? = null
    private var baseInstructionsLoaded = false

    private val _state = MutableStateFlow(SupportChatUiState())
    val state: StateFlow<SupportChatUiState> = _state.asStateFlow()

    init {
        val myGeneration = generation
        viewModelScope.launch(Dispatchers.IO) {
            val messages = store.load().messages.filter { it.text.isNotEmpty() }
            _state.update { state ->
                if (generation == myGeneration && !state.isHistoryLoaded) {
                    state.copy(messages = messages, isHistoryLoaded = true)
                } else {
                    state
                }
            }
        }
    }

    fun onInputChange(value: String) {
        _state.update { it.copy(input = value) }
    }

    fun dismissError() {
        _state.update { it.copy(error = null) }
    }

    fun send(text: String) {
        val trimmed = text.trim()
        if (trimmed.isEmpty() || _state.value.isStreaming) return

        val userMessage = ChatMessage(role = ChatMessage.Role.USER, text = trimmed)
        val assistantMessage = ChatMessage(role = ChatMessage.Role.ASSISTANT)
        val messages = _state.value.messages + userMessage + assistantMessage
        val myGeneration = generation
        persist(messages)
        _state.update {
            it.copy(messages = messages, input = "", error = null, isStreaming = true)
        }

        streamJob = viewModelScope.launch {
            val instructions = resolveInstructions()
            val request = ChatRequest(
                messages = messages.dropLast(1).toUIMessages(),
                instructions = instructions,
            )
            var streamError: String? = null
            try {
                ChatClient.stream(config, request).collect { event ->
                    when (event) {
                        is ChatEvent.TextDelta ->
                            updateAssistant { it.copy(text = it.text + event.delta) }
                        is ChatEvent.ReasoningDelta ->
                            updateAssistant { it.copy(reasoning = it.reasoning + event.delta) }
                        is ChatEvent.Error -> streamError = event.message
                        ChatEvent.Done -> Unit
                    }
                }
            } catch (e: CancellationException) {
                // Stopped by the user or a new chat: keep whatever text already streamed.
                throw e
            } finally {
                if (generation == myGeneration) {
                    val finalMessages = _state.value.messages.filterNot {
                        it.role == ChatMessage.Role.ASSISTANT && it.text.isEmpty()
                    }
                    _state.update {
                        it.copy(
                            messages = finalMessages,
                            isStreaming = false,
                            error = streamError ?: it.error,
                        )
                    }
                    persist(finalMessages)
                }
            }
        }
    }

    /** Aborts the in-flight stream while keeping the conversation so far. */
    fun stop() {
        streamJob?.cancel()
        streamJob = null
    }

    fun startNewChat() {
        generation++
        streamJob?.cancel()
        streamJob = null
        _state.value = SupportChatUiState(isHistoryLoaded = true)
        persist(emptyList())
    }

    private fun updateAssistant(transform: (ChatMessage) -> ChatMessage) {
        _state.update { state ->
            val lastIndex = state.messages.lastIndex
            if (lastIndex < 0 || state.messages[lastIndex].role != ChatMessage.Role.ASSISTANT) {
                state
            } else {
                state.copy(
                    messages = state.messages.toMutableList().also {
                        it[lastIndex] = transform(it[lastIndex])
                    },
                )
            }
        }
    }

    private fun persist(messages: List<ChatMessage>) {
        viewModelScope.launch(Dispatchers.IO) {
            store.save(ChatHistory(messages))
        }
    }

    /**
     * Loads the bundled instructions file once and appends fresh context from
     * [SupportChatConfig.contextProvider] on each request so permissions, settings,
     * and device state reflect the moment the message was sent.
     */
    private suspend fun resolveInstructions(): String? {
        val app = getApplication<Application>()
        if (!baseInstructionsLoaded) {
            baseInstructions = withContext(Dispatchers.IO) {
                runCatching {
                    app.assets.open("INSTRUCTIONS.md").bufferedReader().use { it.readText() }.trim()
                }.getOrNull()?.takeIf { it.isNotEmpty() }
            }
            baseInstructionsLoaded = true
        }
        val contextSection = config.contextProvider?.let { provider ->
            try {
                provider(app).orEmpty().trim().takeIf { it.isNotEmpty() }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                null
            }
        }
        return listOfNotNull(baseInstructions, contextSection)
            .joinToString("\n\n")
            .ifBlank { null }
    }
}
