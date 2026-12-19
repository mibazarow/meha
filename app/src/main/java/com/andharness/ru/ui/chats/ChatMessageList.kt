package com.andharness.ru.ui.chats

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.andharness.ru.R
import com.andharness.ru.data.db.entity.MessageEntity
import com.andharness.ru.ui.components.AppDurationFastMillis
import com.andharness.ru.ui.components.AppDurationMediumMillis
import com.andharness.ru.ui.components.AppEasingOut
import com.andharness.ru.ui.components.EnterAnimationTracker
import com.andharness.ru.ui.components.enterAnimation
import io.noties.markwon.Markwon
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.launch
import java.time.ZoneId
import java.util.Locale

/**
 * The chat transcript: the live activity surface (tool timeline + model status), the streaming
 * bubble and the message bubbles, newest first (`reverseLayout = true`). Day separators group the
 * history, a floating "jump to latest" button appears after scrolling up, and new bubbles enter
 * with the shared fade + rise motion.
 */
@Composable
internal fun ChatMessageList(
    state: ChatUiState,
    highlightMessageId: Long?,
    searchScrollMessageId: Long?,
    onSearchScrollConsumed: () -> Unit,
    markwon: Markwon,
    onSpeak: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val visibleMessages = ChatTranscriptVisibility.visible(state.messages, state.streamingMessageId)
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()

    val messageTracker = remember { EnterAnimationTracker() }
    val streamingTracker = remember { EnterAnimationTracker() }

    val reveal = rememberStreamingReveal(state.streamingText)
    val streamingTarget = state.streamingText.orEmpty()
    val showStreamingBubble = state.streamingMessageId != null && streamingTarget.isNotEmpty()
    val showStreamingStatus = state.isStreaming && !showStreamingBubble
    val liveStatusVisible = state.contextCompaction || state.providerSlow ||
        state.providerThinking || showStreamingStatus
    val activityVisible = state.toolSteps.isNotEmpty() || liveStatusVisible

    // Day separators: labels are computed against the moment the screen was opened.
    val zone = remember { ZoneId.systemDefault() }
    val now = remember { System.currentTimeMillis() }
    @Suppress("DEPRECATION")
    val locale: Locale = LocalConfiguration.current.locales[0]
    val todayLabel = stringResource(R.string.chat_day_today)
    val yesterdayLabel = stringResource(R.string.chat_day_yesterday)
    val reversedMessages = remember(visibleMessages) { visibleMessages.reversed() }

    // Auto-scroll to the newest content (bottom), but stop if the user scrolls up to read earlier
    // messages.
    LaunchedEffect(
        state.messages.size,
        state.isStreaming,
        activityVisible,
        state.toolSteps.size,
        searchScrollMessageId
    ) {
        if (searchScrollMessageId != null) return@LaunchedEffect
        snapshotFlow { reveal.value.toInt() to activityVisible }
            .conflate()
            .collect {
                if (listState.firstVisibleItemIndex <= 1) {
                    listState.animateScrollToItem(0)
                }
            }
    }

    // §20: deep-link highlight scroll.
    LaunchedEffect(highlightMessageId, visibleMessages.size) {
        val target = highlightMessageId ?: return@LaunchedEffect
        val index = visibleMessages.indexOfFirst { it.id == target }
        if (index < 0) return@LaunchedEffect
        val statusOffset = if (activityVisible) 1 else 0
        listState.animateScrollToItem(visibleMessages.size - 1 - index + statusOffset)
    }

    // In-chat search result scroll.
    LaunchedEffect(searchScrollMessageId, visibleMessages.size) {
        val target = searchScrollMessageId ?: return@LaunchedEffect
        val index = visibleMessages.indexOfFirst { it.id == target }
        if (index < 0) return@LaunchedEffect
        val statusOffset = if (activityVisible) 1 else 0
        listState.animateScrollToItem(visibleMessages.size - 1 - index + statusOffset)
        onSearchScrollConsumed()
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .enterAnimation()
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            reverseLayout = true
        ) {
            if (activityVisible) {
                item(key = "activity") {
                    AgentActivityTimeline(
                        steps = state.toolSteps,
                        contextCompaction = state.contextCompaction,
                        providerThinking = state.providerThinking,
                        providerSlow = state.providerSlow,
                        showStreamingStatus = showStreamingStatus,
                        modifier = Modifier
                            .fillMaxWidth()
                            .animateItem()
                    )
                }
            }
            if (showStreamingBubble) {
                item(key = "streaming-${state.streamingMessageId}") {
                    val revealedChars by remember(reveal) { derivedStateOf { reveal.value.toInt() } }
                    val shownText = remember(streamingTarget, revealedChars) {
                        streamingTarget.substring(0, revealedChars.coerceIn(0, streamingTarget.length))
                    }
                    val streamingEntity = remember(state.streamingMessageId, streamingTarget) {
                        val persisted = state.messages.firstOrNull { it.id == state.streamingMessageId }
                        MessageEntity(
                            id = state.streamingMessageId ?: -1L,
                            chatId = persisted?.chatId ?: 0L,
                            role = ChatTranscriptVisibility.ROLE_ASSISTANT,
                            content = streamingTarget,
                            createdAt = persisted?.createdAt ?: System.currentTimeMillis()
                        )
                    }
                    MessageBubble(
                        message = streamingEntity,
                        markwon = markwon,
                        onSpeak = onSpeak,
                        modifier = Modifier
                            .fillMaxWidth()
                            .animateItem()
                            .enterAnimation(
                                enabled = true,
                                tracker = streamingTracker,
                                itemKey = state.streamingMessageId
                            ),
                        displayedContent = shownText,
                        isStreaming = true
                    )
                }
            }
            itemsIndexed(
                items = reversedMessages,
                key = { _, message -> message.id }
            ) { index, message ->
                val older = reversedMessages.getOrNull(index + 1)
                val showDay = older == null ||
                    !ChatDayLabels.sameDay(message.createdAt, older.createdAt, zone)
                val enterModifier = Modifier.enterAnimation(
                    enabled = index == 0,
                    tracker = messageTracker,
                    itemKey = message.id
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .animateItem(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    if (showDay) {
                        DaySeparator(
                            label = ChatDayLabels.label(
                                timestamp = message.createdAt,
                                now = now,
                                zone = zone,
                                locale = locale,
                                todayLabel = todayLabel,
                                yesterdayLabel = yesterdayLabel
                            )
                        )
                    }
                    if (message.role == ChatTranscriptVisibility.ROLE_TOOL) {
                        DeviceSearchPreviewBubble(
                            payload = message.payload,
                            modifier = enterModifier
                        )
                    } else {
                        MessageBubble(
                            message = message,
                            markwon = markwon,
                            onSpeak = onSpeak,
                            modifier = enterModifier
                        )
                    }
                }
            }
        }

        // Jump-to-latest control: appears only after the user scrolls away from the newest content.
        val showJump by remember {
            derivedStateOf {
                listState.firstVisibleItemIndex > 2 || listState.firstVisibleItemScrollOffset > 160
            }
        }
        AnimatedVisibility(
            visible = showJump,
            enter = fadeIn(tween(AppDurationMediumMillis - 40, easing = AppEasingOut)) +
                scaleIn(
                    animationSpec = tween(AppDurationMediumMillis - 40, easing = AppEasingOut),
                    initialScale = 0.85f
                ),
            exit = fadeOut(tween(AppDurationFastMillis)) +
                scaleOut(
                    animationSpec = tween(AppDurationFastMillis),
                    targetScale = 0.9f
                ),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 10.dp, bottom = 10.dp)
        ) {
            val jumpDescription = stringResource(R.string.chat_scroll_to_bottom_cd)
            SmallFloatingActionButton(
                onClick = { scope.launch { listState.animateScrollToItem(0) } },
                shape = CircleShape,
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                contentColor = MaterialTheme.colorScheme.onSurface,
                elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 4.dp),
                modifier = Modifier.semantics { contentDescription = jumpDescription }
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_arrow_down),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(0.dp)
                )
            }
        }
    }
}

@Composable
private fun DaySeparator(label: String) {
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
        modifier = Modifier.padding(top = 6.dp, bottom = 4.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
        )
    }
}

