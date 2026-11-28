package com.core.selfmastery.feature.ai

import androidx.compose.animation.core.animateFloat
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.core.selfmastery.core.ai.AiAgent
import com.core.selfmastery.core.ai.AiExecutor
import com.core.selfmastery.core.database.entity.AiActionEntity
import com.core.selfmastery.core.design.components.PillChip
import com.core.selfmastery.core.design.components.ScreenHeader
import com.core.selfmastery.core.util.TimeUtils
import com.core.selfmastery.core.util.VM
import com.core.selfmastery.di.AppContainer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

// ---------------------------------------------------------------------------
// ViewModel
// ---------------------------------------------------------------------------

data class ChatMessage(
    val fromUser: Boolean,
    val text: String,
    val actionSummary: String? = null,
    val success: Boolean = true,
)

class AiConsoleViewModel(container: AppContainer) : ViewModel() {
    private val executor = AiExecutor(container)

    private val _messages = MutableStateFlow(
        listOf(
            ChatMessage(
                fromUser = false,
                text = "I'm CORE AI — an on-device, rule-based assistant. Fully offline: " +
                    "nothing you say leaves this phone, and I only claim actions I actually " +
                    "executed and verified.\n\nTry \"plan my day\", or type \"help\" for " +
                    "everything I can really do.",
            )
        )
    )
    val messages: StateFlow<List<ChatMessage>> = _messages

    private val _thinking = MutableStateFlow(false)
    val thinking: StateFlow<Boolean> = _thinking

    /** History of actions the AI really executed (from the database). */
    val actionHistory: StateFlow<List<AiActionEntity>> =
        container.database.aiActionDao().observeRecent()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun send(text: String, agent: AiAgent, onNavigate: (String) -> Unit) {
        val input = text.trim()
        if (input.isEmpty() || _thinking.value) return
        _messages.value = _messages.value + ChatMessage(fromUser = true, text = input)
        _thinking.value = true
        viewModelScope.launch {
            val reply = executor.handle(input, agent)
            _messages.value = _messages.value + ChatMessage(
                fromUser = false,
                text = reply.text,
                actionSummary = reply.actionSummary,
                success = reply.success,
            )
            _thinking.value = false
            reply.navigateTo?.let { route -> onNavigate(route) }
        }
    }

    companion object {
        val Factory = VM.factory { AiConsoleViewModel(it) }
    }
}

// ---------------------------------------------------------------------------
// Screen
// ---------------------------------------------------------------------------

private val QUICK_PROMPTS = listOf(
    "Plan my day",
    "How am I doing?",
    "Add task 20 minutes of reading",
    "Log 500 ml water",
    "Start a 45 minute focus session",
    "I need motivation",
)

@Composable
fun AiConsoleScreen(onNavigate: (String) -> Unit) {
    val vm: AiConsoleViewModel = viewModel(factory = AiConsoleViewModel.Factory)
    val messages by vm.messages.collectAsStateWithLifecycle()
    val thinking by vm.thinking.collectAsStateWithLifecycle()
    val actionHistory by vm.actionHistory.collectAsStateWithLifecycle()

    var input by rememberSaveable { mutableStateOf("") }
    var agent by rememberSaveable { mutableStateOf("GENERAL") }
    var showHistory by rememberSaveable { mutableStateOf(false) }
    var showVoice by rememberSaveable { mutableStateOf(false) }
    val selectedAgent = AiAgent.entries.firstOrNull { it.name == agent } ?: AiAgent.GENERAL

    val listState = rememberLazyListState()
    LaunchedEffect(messages.size, thinking) {
        val last = listState.layoutInfo.totalItemsCount - 1
        if (last >= 0) listState.animateScrollToItem(last)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .imePadding(),
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .weight(1f),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item {
                ScreenHeader(
                    eyebrow = "CORE AI",
                    title = "Ask. Log. Plan.",
                    subtitle = "On-device • rule-based • private. No cloud, no pretense.",
                    onBack = { onNavigate(com.core.selfmastery.navigation.Destinations.BACK) },
                    trailing = {
                        Row {
                            IconButton(onClick = { showVoice = true }) {
                                Icon(Icons.Outlined.Mic, contentDescription = "Voice conversation")
                            }
                            IconButton(onClick = { showHistory = !showHistory }) {
                                Icon(Icons.Outlined.History, contentDescription = "Action history")
                            }
                        }
                    },
                )
            }

            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    AiAgent.entries.forEach { a ->
                        PillChip(
                            text = a.displayName,
                            selected = a == selectedAgent,
                            onClick = { agent = a.name },
                        )
                    }
                }
            }

            items(messages) { message ->
                MessageBubble(message)
            }

            if (thinking) {
                item {
                    com.core.selfmastery.core.design.theme.LocalCoreMotion.current.let { motion ->
                        if (motion.enabled) TypingBubble() else StaticThinkingBubble()
                    }
                }
            }

            if (showHistory) {
                item {
                    Text(
                        "Executed actions (verified, from history)",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
                if (actionHistory.isEmpty()) {
                    item {
                        Text(
                            "Nothing yet. Actions I execute land here with their result.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                } else {
                    items(actionHistory, key = { it.id }) { action ->
                        ActionHistoryRow(action)
                    }
                }
            }

            item {
                Text(
                    "Quick prompts",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
            items(QUICK_PROMPTS) { prompt ->
                Surface(
                    onClick = { vm.send(prompt, selectedAgent, onNavigate) },
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                ) {
                    Text(
                        prompt,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    )
                }
            }
            item { Spacer(Modifier.size(8.dp)) }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                placeholder = { Text("Ask, command, or log…") },
                maxLines = 4,
                modifier = Modifier.weight(1f),
            )
            val canSend = input.isNotBlank() && !thinking
            Surface(
                onClick = {
                    if (canSend) {
                        vm.send(input, selectedAgent, onNavigate)
                        input = ""
                    }
                },
                enabled = canSend,
                shape = CircleShape,
                color = if (canSend) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.size(48.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        Icons.AutoMirrored.Outlined.Send,
                        contentDescription = "Send",
                        tint = if (canSend) MaterialTheme.colorScheme.onPrimary
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }

    if (showVoice) {
        VoiceConversationDialog(
            messages = messages,
            thinking = thinking,
            agent = selectedAgent,
            onSend = { text -> vm.send(text, selectedAgent, onNavigate) },
            onDismiss = { showVoice = false },
        )
    }
}

@Composable
private fun MessageBubble(message: ChatMessage) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (message.fromUser) Arrangement.End else Arrangement.Start,
    ) {
        if (!message.fromUser) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Outlined.Bolt,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp),
                )
            }
            Spacer(Modifier.width(8.dp))
        }
        Column(horizontalAlignment = if (message.fromUser) Alignment.End else Alignment.Start) {
            Surface(
                color = if (message.fromUser) MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                else MaterialTheme.colorScheme.surfaceContainer,
                shape = RoundedCornerShape(
                    topStart = 18.dp,
                    topEnd = 18.dp,
                    bottomStart = if (message.fromUser) 18.dp else 4.dp,
                    bottomEnd = if (message.fromUser) 4.dp else 18.dp,
                ),
                modifier = Modifier.widthIn(max = 300.dp),
            ) {
                Text(
                    message.text,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                )
            }
            if (message.actionSummary != null) {
                Text(
                    (if (message.success) "✓ " else "✗ ") + message.actionSummary,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (message.success) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.error,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                )
            }
        }
    }
}

/**
 * Three dots that pulse while the engine is working. Only used for the brief
 * moment between send and reply; it stops entirely when the reply arrives.
 */
@Composable
private fun TypingBubble() {
    val transition = androidx.compose.animation.core.rememberInfiniteTransition(label = "typing")
    val alphas = List(3) { index ->
        transition.animateFloat(
            initialValue = 0.25f,
            targetValue = 1f,
            animationSpec = androidx.compose.animation.core.infiniteRepeatable(
                animation = androidx.compose.animation.core.tween(
                    durationMillis = 520,
                    delayMillis = index * 140,
                ),
                repeatMode = androidx.compose.animation.core.RepeatMode.Reverse,
            ),
            label = "dot$index",
        )
    }
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(18.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            alphas.forEach { alpha ->
                Box(
                    Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = alpha.value)),
                )
            }
        }
    }
}

@Composable
private fun StaticThinkingBubble() {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(18.dp),
    ) {
        Text(
            "working…",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
        )
    }
}

@Composable
private fun ActionHistoryRow(action: AiActionEntity) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
            Text(
                (if (action.success) "✓ " else "✗ ") + action.summary,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                TimeUtils.formatTime(action.timestamp) + " • " + TimeUtils.formatDay(action.timestamp),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
