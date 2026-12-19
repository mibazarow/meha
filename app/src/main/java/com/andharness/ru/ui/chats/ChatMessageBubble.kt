package com.andharness.ru.ui.chats

import android.text.method.LinkMovementMethod
import android.view.Gravity
import android.widget.TextView
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.andharness.ru.R
import com.andharness.ru.data.db.entity.MessageEntity
import com.andharness.ru.domain.chat.AttachmentPolicy
import com.andharness.ru.ui.components.rememberMotionDurationScale
import com.andharness.ru.ui.theme.LocalBubbleColors
import io.noties.markwon.Markwon
import kotlinx.coroutines.delay

/**
 * A bubble may use at most this share of the transcript width, leaving a clear side gutter on the
 * sender's opposite side. Short messages shrink-wrap instead of stretching into a full-width bar.
 */
private const val UserBubbleMaxWidthFraction = 0.80f
private const val AssistantBubbleMaxWidthFraction = 0.88f

/**
 * Bubble geometry: generous 20dp corners with one 6dp "tail" corner on the sender's side
 * (bottom-end for the user, bottom-start for the assistant).
 */
private val BubbleCorner = 20.dp
private val BubbleTailCorner = 6.dp

@Composable
internal fun MessageBubble(
    message: MessageEntity,
    markwon: Markwon,
    onSpeak: (String) -> Unit,
    modifier: Modifier = Modifier,
    /**
     * Text to render instead of [MessageEntity.content]. The streaming overlay passes the smoothly
     * revealed substring here, so the bubble prints progressively while the persisted row already
     * holds the full (throttled) text. Defaults to the message's own content.
     */
    displayedContent: String = message.content,
    /** True while the answer is still being written: shows the trailing cursor, hides «Озвучить». */
    isStreaming: Boolean = false,
    /** Opens the provider screen from an actionable API-error answer; null hides the action. */
    onOpenProvider: (() -> Unit)? = null
) {
    val isUser = message.role == "user"
    val bubbleColors = LocalBubbleColors.current
    val bubbleColor = if (isUser) bubbleColors.userBackground else bubbleColors.assistantBackground
    val borderColor = if (isUser) Color.Transparent else bubbleColors.assistantBorder
    val textColor = if (isUser) bubbleColors.userForeground else bubbleColors.assistantForeground
    val bubbleShape = if (isUser) {
        RoundedCornerShape(
            topStart = BubbleCorner,
            topEnd = BubbleCorner,
            bottomEnd = BubbleTailCorner,
            bottomStart = BubbleCorner
        )
    } else {
        RoundedCornerShape(
            topStart = BubbleCorner,
            topEnd = BubbleCorner,
            bottomEnd = BubbleCorner,
            bottomStart = BubbleTailCorner
        )
    }
    val timeText = remember(message.createdAt) { formatBubbleTime(message.createdAt) }

    val parsedUserMessage = if (isUser) {
        remember(displayedContent) { AttachmentPolicy.parseUserText(displayedContent) }
    } else {
        null
    }
    val bubbleText = parsedUserMessage?.text ?: displayedContent

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top
    ) {
        if (!isUser) {
            com.andharness.ru.ui.components.MehaMark(
                modifier = Modifier.padding(top = 2.dp),
                size = 26.dp
            )
            Spacer(modifier = Modifier.width(6.dp))
        }
        BoxWithConstraints(modifier = Modifier.weight(1f)) {
        val maxBubbleWidth =
            maxWidth * (if (isUser) UserBubbleMaxWidthFraction else AssistantBubbleMaxWidthFraction)
        Box(
            modifier = Modifier
                .align(if (isUser) Alignment.TopEnd else Alignment.TopStart)
                .widthIn(max = maxBubbleWidth)
                .clip(bubbleShape)
                .background(color = bubbleColor, shape = bubbleShape)
                .then(
                    if (isUser) {
                        Modifier
                    } else {
                        Modifier.border(1.dp, borderColor, bubbleShape)
                    }
                )
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(4.dp),
                horizontalAlignment = if (isUser) Alignment.End else Alignment.Start
            ) {
                if (bubbleText.isNotBlank()) {
                    // Re-parsing the whole Markdown on every recomposition (i.e. per streamed
                    // token) is the expensive part, so remember the last rendered source and only
                    // re-render when it actually changed. `AndroidView.update` still runs every
                    // recomposition.
                    val rendered = remember { MarkdownRenderState() }
                    AndroidView(
                        factory = { ctx ->
                            TextView(ctx).apply {
                                setTextColor(textColor.toArgb())
                                setTextSize(16f)
                                // Long-press text selection so the user can highlight part of a
                                // reply and use the system «Копировать» action. `setTextIsSelectable`
                                // installs `ArrowKeyMovementMethod`, which would drop link taps, so
                                // `LinkMovementMethod` is re-applied AFTER it (it only consumes taps
                                // on ClickableSpans, the editor keeps handling the rest).
                                setTextIsSelectable(true)
                                movementMethod = LinkMovementMethod.getInstance()
                                gravity = Gravity.START
                            }
                        },
                        update = { tv ->
                            tv.setTextColor(textColor.toArgb())
                            tv.gravity = Gravity.START
                            if (rendered.content != bubbleText) {
                                rendered.content = bubbleText
                                markwon.setMarkdown(tv, bubbleText)
                            }
                        }
                    )
                }
                if (parsedUserMessage != null && parsedUserMessage.attachments.isNotEmpty()) {
                    UserAttachmentPreviews(
                        attachments = parsedUserMessage.attachments,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
                if (isStreaming) {
                    BlinkingCursor()
                }
                if (!isUser &&
                    !isStreaming &&
                    onOpenProvider != null &&
                    ChatErrorHints.shouldOfferProviderFix(displayedContent)
                ) {
                    androidx.compose.material3.Surface(
                        onClick = onOpenProvider,
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(top = 2.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.chat_error_open_provider),
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold
                            ),
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                        )
                    }
                }
                // Bottom meta row: compact actions + the HH:mm timestamp, pinned to the bubble's
                // end so a short bubble never stretches to make the timestamp fit.
                Row(
                    modifier = Modifier.align(Alignment.End),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (!isUser && !isStreaming && displayedContent.isNotBlank()) {
                        val speakDescription = stringResource(R.string.chat_speak_message_cd)
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .semantics { contentDescription = speakDescription }
                                .clickable { onSpeak(displayedContent) },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_volume_up),
                                contentDescription = null,
                                tint = textColor.copy(alpha = 0.65f),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        CopyReplyAction(
                            text = displayedContent,
                            tint = textColor.copy(alpha = 0.65f)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                    }
                    Text(
                        text = timeText,
                        style = MaterialTheme.typography.labelSmall,
                        color = textColor.copy(alpha = 0.6f)
                    )
                }
            }
        }
        }
    }
}

/** Softly blinking typewriter caret shown at the end of the streaming answer. */
@Composable
private fun BlinkingCursor() {
    val motionScale = rememberMotionDurationScale()
    val alpha: Float = if (motionScale <= 0f) {
        1f
    } else {
        val transition = rememberInfiniteTransition(label = "streamingCursor")
        val value by transition.animateFloat(
            initialValue = 1f,
            targetValue = 0.2f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 520),
                repeatMode = RepeatMode.Reverse
            ),
            label = "streamingCursorAlpha"
        )
        value
    }
    Text(
        text = StreamingReveal.CURSOR,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.graphicsLayer { this.alpha = alpha }
    )
}

/**
 * Tiny non-observable holder for the last Markdown source rendered into a bubble's [TextView]; it
 * must not trigger recomposition, so it is a plain class rather than `mutableStateOf`.
 */
private class MarkdownRenderState {
    var content: String? = null
}

/**
 * Assistant-only «Скопировать ответ» control: a small copy glyph followed by a visible label, styled
 * with the same 16dp glyph family as the neighbouring «Озвучить» action, so the two read as one
 * meta-control row inside the bubble.
 */
@Composable
private fun CopyReplyAction(
    text: String,
    tint: Color,
    modifier: Modifier = Modifier
) {
    val clipboard = LocalClipboardManager.current
    var copied by remember { mutableStateOf(false) }

    LaunchedEffect(copied) {
        if (copied) {
            delay(1500)
            copied = false
        }
    }

    val label = stringResource(
        if (copied) R.string.chat_copy_reply_copied else R.string.chat_copy_reply
    )
    Row(
        modifier = modifier
            .semantics(mergeDescendants = true) { contentDescription = label }
            .clickable {
                clipboard.setText(AnnotatedString(text))
                copied = true
            },
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (copied) {
            Icon(
                imageVector = Icons.Filled.Check,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(16.dp)
            )
        } else {
            Icon(
                painter = painterResource(R.drawable.ic_content_copy),
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(16.dp)
            )
        }
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = tint
        )
    }
}
