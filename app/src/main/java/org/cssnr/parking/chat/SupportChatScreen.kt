package org.cssnr.parking.chat

import android.app.Application
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AddComment
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.ui.graphics.Color
import com.mikepenz.markdown.m3.Markdown
import com.mikepenz.markdown.m3.markdownColor
import com.mikepenz.markdown.m3.markdownTypography
import com.mikepenz.markdown.model.markdownAnimations
import com.mikepenz.markdown.model.rememberMarkdownState

/**
 * Drop-in entry point for the support chat screen.
 *
 * Copy the whole `chat` package into another app, call `SupportChatRoute` from its navigation
 * graph, and pass a [SupportChatConfig] with that app's chat-server URL and optional auth header.
 * No app-specific resources, theme, or analytics hooks are referenced here.
 */
@Composable
fun SupportChatRoute(
    config: SupportChatConfig,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val viewModel = viewModel<SupportChatViewModel>(
        key = config.storageKey,
        factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T =
                SupportChatViewModel(context.applicationContext as Application, config) as T
        },
    )
    val state by viewModel.state.collectAsStateWithLifecycle()

    SupportChatScreen(
        state = state,
        config = config,
        onBack = onBack,
        onInputChange = viewModel::onInputChange,
        onSend = viewModel::send,
        onStop = viewModel::stop,
        onNewChat = viewModel::startNewChat,
        onDismissError = viewModel::dismissError,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SupportChatScreen(
    state: SupportChatUiState,
    config: SupportChatConfig = SupportChatConfig(endpoint = ""),
    onBack: () -> Unit = {},
    onInputChange: (String) -> Unit = {},
    onSend: (String) -> Unit = {},
    onStop: () -> Unit = {},
    onNewChat: () -> Unit = {},
    onDismissError: () -> Unit = {},
) {
    var showNewChatDialog by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()
    val inputFocusRequester = remember { FocusRequester() }

    // With no history there's nothing to read, so open ready to type.
    // With an existing conversation, keep the keyboard down so the history isn't covered.
    LaunchedEffect(state.isHistoryLoaded, state.messages.isEmpty()) {
        if (state.isHistoryLoaded && state.messages.isEmpty()) {
            inputFocusRequester.requestFocus()
        }
    }

    // reverseLayout=true means index 0 is the newest/bottom message.
    val lastMessage = state.messages.lastOrNull()
    val lastMessageProgress = lastMessage?.let { "${it.id}:${it.text.length}:${it.reasoning.length}" }

    // Jump to the bottom when a message is sent (or a saved chat is restored).
    LaunchedEffect(state.messages.size) {
        if (state.messages.isNotEmpty()) {
            listState.scrollToItem(0)
        }
    }

    // While a response streams in, stay pinned to the bottom unless the user scrolled up to read.
    LaunchedEffect(lastMessageProgress) {
        if (state.messages.isNotEmpty() && listState.firstVisibleItemIndex <= 1) {
            listState.scrollToItem(0)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(config.title) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = { showNewChatDialog = true },
                        enabled = state.messages.isNotEmpty(),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AddComment,
                            contentDescription = "New chat",
                        )
                    }
                },
            )
        },
        containerColor = MaterialTheme.colorScheme.surface,
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding(),
        ) {
            if (state.messages.isEmpty()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = config.greeting,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    state = listState,
                    // Newest message stays pinned at the bottom as tokens stream in.
                    reverseLayout = true,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(state.messages.asReversed(), key = { it.id }) { message ->
                        MessageBubble(message)
                    }
                }
            }

            if (state.isStreaming) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }

            state.error?.let { error ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 4.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(MaterialTheme.colorScheme.errorContainer)
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = error,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = onDismissError) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Dismiss error",
                            tint = MaterialTheme.colorScheme.onErrorContainer,
                        )
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = state.input,
                    onValueChange = onInputChange,
                    placeholder = { Text(config.placeholder) },
                    modifier = Modifier
                        .weight(1f)
                        .focusRequester(inputFocusRequester),
                    maxLines = 4,
                    enabled = !state.isStreaming,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = { onSend(state.input) }),
                )
                FilledIconButton(
                    onClick = { if (state.isStreaming) onStop() else onSend(state.input) },
                    enabled = state.isStreaming || state.input.isNotBlank(),
                ) {
                    Icon(
                        imageVector = if (state.isStreaming) {
                            Icons.Filled.Stop
                        } else {
                            Icons.AutoMirrored.Filled.Send
                        },
                        contentDescription = if (state.isStreaming) "Stop" else "Send",
                    )
                }
            }
        }
    }

    if (showNewChatDialog) {
        AlertDialog(
            onDismissRequest = { showNewChatDialog = false },
            title = { Text("Start a new chat?") },
            text = { Text("This will clear the current conversation on this device.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showNewChatDialog = false
                        onNewChat()
                    },
                ) {
                    Text("New chat")
                }
            },
            dismissButton = {
                TextButton(onClick = { showNewChatDialog = false }) {
                    Text("Cancel")
                }
            },
        )
    }
}

@Composable
private fun MessageBubble(message: ChatMessage) {
    val isUser = message.role == ChatMessage.Role.USER
    var showReasoning by remember { mutableStateOf(false) }
    val bubbleColor = if (isUser) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val textColor = if (isUser) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSurface
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (isUser) Alignment.End else Alignment.Start,
    ) {
        Box(
            modifier = Modifier
                .widthIn(max = 320.dp)
                .clip(
                    RoundedCornerShape(
                        topStart = 16.dp,
                        topEnd = 16.dp,
                        bottomStart = if (isUser) 16.dp else 4.dp,
                        bottomEnd = if (isUser) 4.dp else 16.dp,
                    ),
                )
                .background(bubbleColor)
                .padding(horizontal = 12.dp, vertical = 8.dp),
        ) {
            Column {
                if (message.reasoning.isNotBlank()) {
                    Text(
                        text = if (showReasoning) "Hide reasoning" else "Show reasoning",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .clickable { showReasoning = !showReasoning }
                            .padding(bottom = 4.dp),
                    )
                    if (showReasoning) {
                        SelectionContainer {
                            Text(
                                text = message.reasoning,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                if (message.text.isNotEmpty()) {
                    SelectionContainer {
                        if (isUser) {
                            Text(
                                text = message.text,
                                style = MaterialTheme.typography.bodyLarge,
                                color = textColor,
                            )
                        } else {
                            AssistantMarkdown(message.text, textColor)
                        }
                    }
                } else if (!isUser && message.reasoning.isBlank()) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                    )
                }
            }
        }
    }
}

@Composable
private fun AssistantMarkdown(text: String, textColor: Color) {
    // retainState avoids collapsing to an empty loading box on every streamed token.
    val markdownState = rememberMarkdownState(content = text, retainState = true)
    Markdown(
        markdownState = markdownState,
        colors = markdownColor(
            text = textColor,
            codeBackground = MaterialTheme.colorScheme.surfaceContainerHighest,
            inlineCodeBackground = MaterialTheme.colorScheme.surfaceContainerHighest,
            dividerColor = MaterialTheme.colorScheme.outlineVariant,
        ),
        typography = markdownTypography(
            text = MaterialTheme.typography.bodyLarge,
            paragraph = MaterialTheme.typography.bodyLarge,
            ordered = MaterialTheme.typography.bodyLarge,
            bullet = MaterialTheme.typography.bodyLarge,
            list = MaterialTheme.typography.bodyLarge,
            code = MaterialTheme.typography.bodyMedium,
        ),
        // animateContentSize on every token fights with keeping the list pinned to the bottom.
        animations = markdownAnimations(animateTextSize = { this }),
    )
}

@Preview(showBackground = true)
@Composable
private fun SupportChatScreenPreview() {
    SupportChatScreen(
        state = SupportChatUiState(
            messages = listOf(
                ChatMessage(role = ChatMessage.Role.USER, text = "How does automatic parking work?"),
                ChatMessage(role = ChatMessage.Role.ASSISTANT, text = "Select your car's Bluetooth device under Automatic."),
            ),
        ),
    )
}
