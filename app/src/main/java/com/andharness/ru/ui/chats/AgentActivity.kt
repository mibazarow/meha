package com.andharness.ru.ui.chats

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.andharness.ru.R
import com.andharness.ru.domain.agent.ToolActivityState
import com.andharness.ru.domain.agent.ToolLabels
import com.andharness.ru.domain.agent.ToolStep
import com.andharness.ru.ui.components.AppDurationFastMillis
import com.andharness.ru.ui.components.AppDurationMediumMillis
import com.andharness.ru.ui.components.AppEasingOut
import com.andharness.ru.ui.components.rememberMotionDurationScale
import kotlinx.coroutines.delay

/** At most this many steps are rendered; older ones collapse into a muted summary line. */
private const val MAX_VISIBLE_STEPS = 7

/**
 * The live activity surface of an agent turn: every tool the agent ran, with its state, plus the
 * current model status (thinking / compacting / slow provider / typing) when no tool is running.
 *
 * Motion decisions (emil-design-eng / choreograph):
 * - the card enters once per turn with fade + 10dp rise + scale 0.97→1, 240ms strong ease-out;
 * - each new tool row enters with fade + 8dp rise + scale 0.96→1, 220ms strong ease-out, keyed by
 *   its step id, so existing rows never re-animate;
 * - the state glyph crossfades/scales from spinner to check, 160ms ease-out;
 * - with system animations disabled the content appears in its final state immediately.
 *
 * The timeline carries only visible labels (ToolLabels) — never tool arguments or outputs.
 */
@Composable
internal fun AgentActivityTimeline(
    steps: List<ToolStep>,
    contextCompaction: Boolean,
    providerThinking: Boolean,
    providerSlow: Boolean,
    showStreamingStatus: Boolean,
    modifier: Modifier = Modifier
) {
    val hasRunningStep = steps.any { it.state == ToolActivityState.RUNNING }
    val live: LiveStatus? = when {
        contextCompaction -> LiveStatus.COMPACTION
        providerSlow -> LiveStatus.SLOW
        providerThinking -> LiveStatus.THINKING
        showStreamingStatus && !hasRunningStep -> LiveStatus.STREAMING
        else -> null
    }
    if (steps.isEmpty() && live == null) return

    val motionScale = rememberMotionDurationScale()
    val enter = remember { Animatable(if (motionScale <= 0f) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (enter.value < 1f) {
            enter.animateTo(1f, tween(AppDurationMediumMillis + 40, easing = AppEasingOut))
        }
    }
    val shape = RoundedCornerShape(22.dp)
    val scheme = MaterialTheme.colorScheme
    val enterModifier = Modifier.graphicsLayer {
        alpha = enter.value
        translationY = (1f - enter.value) * 10.dp.toPx()
        val s = 0.97f + 0.03f * enter.value
        scaleX = s
        scaleY = s
    }

    // A lone live status without any tool steps reads as a compact pill, not a full-width card.
    if (steps.isEmpty()) {
        val liveStatus = live ?: return
        Surface(
            modifier = modifier
                .padding(horizontal = 6.dp, vertical = 2.dp)
                .then(enterModifier),
            shape = RoundedCornerShape(22.dp),
            color = scheme.surfaceContainerLow,
            contentColor = scheme.onSurface,
            border = BorderStroke(1.dp, scheme.outlineVariant.copy(alpha = 0.7f))
        ) {
            Box(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                LiveStatusRow(live = liveStatus)
            }
        }
        return
    }

    Surface(
        modifier = modifier
            .padding(horizontal = 6.dp, vertical = 2.dp)
            .fillMaxWidth()
            .then(enterModifier),
        shape = shape,
        color = scheme.surfaceContainerLow,
        contentColor = scheme.onSurface,
        border = BorderStroke(1.dp, scheme.outlineVariant.copy(alpha = 0.7f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            val hidden = steps.size - MAX_VISIBLE_STEPS
            if (hidden > 0) {
                Text(
                    text = "Ещё шагов: $hidden",
                    style = MaterialTheme.typography.labelSmall,
                    color = scheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 32.dp, bottom = 2.dp)
                )
            }
            val visibleSteps = if (hidden > 0) steps.takeLast(MAX_VISIBLE_STEPS) else steps
            visibleSteps.forEachIndexed { index, step ->
                key(step.id) {
                    StepRow(
                        step = step,
                        isFirst = index == 0 && hidden == 0,
                        isLast = index == visibleSteps.lastIndex && live == null
                    )
                }
            }
            if (live != null) {
                LiveRow(
                    live = live,
                    // The rail continues from a finished step into the live row; the live row
                    // ends the rail.
                    showRailTop = visibleSteps.isNotEmpty()
                )
            }
        }
    }
}

private enum class LiveStatus { COMPACTION, THINKING, SLOW, STREAMING }

@Composable
private fun StepRow(
    step: ToolStep,
    isFirst: Boolean,
    isLast: Boolean
) {
    val scheme = MaterialTheme.colorScheme
    val motionScale = rememberMotionDurationScale()
    val enter = remember { Animatable(if (motionScale <= 0f) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (enter.value < 1f) {
            enter.animateTo(1f, tween(AppDurationMediumMillis + 20, easing = AppEasingOut))
        }
    }
    val baseLabel = ToolLabels.label(step.tool)
    val label = if (step.dangerous) "⚠ $baseLabel" else baseLabel
    // Honest progress for a possibly long tool: the elapsed seconds appear after 2 s.
    var elapsedSec by remember(step.id, step.state) { mutableIntStateOf(0) }
    LaunchedEffect(step.state) {
        while (step.state == ToolActivityState.RUNNING) {
            delay(1_000)
            elapsedSec++
        }
    }
    val displayLabel = if (step.state == ToolActivityState.RUNNING && elapsedSec >= 2) {
        "$label · $elapsedSec с"
    } else {
        label
    }
    val labelColor by animateColorAsState(
        targetValue = when (step.state) {
            ToolActivityState.FAILED -> scheme.error
            ToolActivityState.RUNNING -> scheme.onSurface
            ToolActivityState.SUCCEEDED -> scheme.onSurface
        },
        animationSpec = tween(AppDurationMediumMillis, easing = AppEasingOut),
        label = "stepLabelColor"
    )
    val chainColor = scheme.outlineVariant.copy(alpha = 0.85f)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .graphicsLayer {
                alpha = enter.value
                translationY = (1f - enter.value) * 8.dp.toPx()
                val s = 0.96f + 0.04f * enter.value
                scaleX = s
                scaleY = s
            },
        verticalAlignment = Alignment.Top
    ) {
        // Icon column with the connecting rail behind it (drawn from/to the next row).
        Box(
            modifier = Modifier
                .width(24.dp)
                .fillMaxHeight()
                .drawBehind {
                    val cx = size.width / 2f
                    val cy = 14.dp.toPx()
                    val stroke = 1.5.dp.toPx()
                    val top = if (isFirst) cy else 0f
                    val bottom = if (isLast) cy else size.height
                    if (bottom > top) {
                        drawLine(
                            color = chainColor,
                            start = Offset(cx, top),
                            end = Offset(cx, bottom),
                            strokeWidth = stroke
                        )
                    }
                },
            contentAlignment = Alignment.TopCenter
        ) {
            Box(
                modifier = Modifier.padding(top = 4.dp),
                contentAlignment = Alignment.Center
            ) {
                StepStateGlyph(state = step.state)
            }
        }
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = displayLabel,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
            color = labelColor,
            modifier = Modifier
                .padding(top = 5.dp, bottom = 6.dp)
                .weight(1f)
        )
    }
}

/** State glyph of one step: animated spinner → check / warning. */
@Composable
private fun StepStateGlyph(state: ToolActivityState) {
    val scheme = MaterialTheme.colorScheme
    AnimatedContent(
        targetState = state,
        transitionSpec = {
            (fadeIn(tween(AppDurationFastMillis + 40, easing = AppEasingOut)) +
                scaleIn(tween(AppDurationFastMillis + 40, easing = AppEasingOut), initialScale = 0.8f))
                .togetherWith(fadeOut(tween(AppDurationFastMillis / 2)))
        },
        label = "stepStateGlyph"
    ) { current ->
        when (current) {
            ToolActivityState.RUNNING -> TimelineSpinner(
                color = scheme.primary,
                modifier = Modifier.size(20.dp)
            )
            ToolActivityState.SUCCEEDED -> Box(
                modifier = Modifier
                    .size(20.dp)
                    .background(scheme.primary.copy(alpha = 0.14f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.Check,
                    contentDescription = null,
                    tint = scheme.primary,
                    modifier = Modifier.size(13.dp)
                )
            }
            ToolActivityState.FAILED -> Box(
                modifier = Modifier
                    .size(20.dp)
                    .background(scheme.error.copy(alpha = 0.16f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.Warning,
                    contentDescription = null,
                    tint = scheme.error,
                    modifier = Modifier.size(13.dp)
                )
            }
        }
    }
}

/** Smooth rotating arc; static under reduced motion. */
@Composable
private fun TimelineSpinner(color: Color, modifier: Modifier = Modifier) {
    val motionScale = rememberMotionDurationScale()
    val rotation: Float = if (motionScale <= 0f) {
        90f
    } else {
        val transition = rememberInfiniteTransition(label = "timelineSpinner")
        val angle by transition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 850, easing = LinearEasing)
            ),
            label = "timelineSpinnerAngle"
        )
        angle
    }
    Canvas(modifier = modifier) {
        val stroke = 2.dp.toPx()
        val inset = stroke / 2f
        drawArc(
            color = color.copy(alpha = 0.18f),
            startAngle = 0f,
            sweepAngle = 360f,
            useCenter = false,
            topLeft = Offset(inset, inset),
            size = Size(size.width - stroke, size.height - stroke),
            style = Stroke(width = stroke, cap = StrokeCap.Round)
        )
        drawArc(
            color = color,
            startAngle = rotation,
            sweepAngle = 110f,
            useCenter = false,
            topLeft = Offset(inset, inset),
            size = Size(size.width - stroke, size.height - stroke),
            style = Stroke(width = stroke, cap = StrokeCap.Round)
        )
    }
}

@Composable
private fun LiveRow(
    live: LiveStatus,
    showRailTop: Boolean
) {
    val scheme = MaterialTheme.colorScheme
    val chainColor = scheme.outlineVariant.copy(alpha = 0.85f)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min),
        verticalAlignment = Alignment.Top
    ) {
        Box(
            modifier = Modifier
                .width(24.dp)
                .fillMaxHeight()
                .drawBehind {
                    if (showRailTop) {
                        val cx = size.width / 2f
                        drawLine(
                            color = chainColor,
                            start = Offset(cx, 0f),
                            end = Offset(cx, 14.dp.toPx()),
                            strokeWidth = 1.5.dp.toPx()
                        )
                    }
                },
            contentAlignment = Alignment.TopCenter
        ) {
            Box(modifier = Modifier.padding(top = 4.dp)) {
                LiveStatusRow(live = live)
            }
        }
    }
}

/**
 * The current model status line: "Меха думает…" with animated dots, compacting with hourglass,
 * typing (streaming before any text) or the honest slow-provider hint.
 */
@Composable
private fun LiveStatusRow(live: LiveStatus) {
    val scheme = MaterialTheme.colorScheme
    when (live) {
        LiveStatus.THINKING -> {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TypingDots(color = scheme.primary)
                Text(
                    text = "Меха думает",
                    style = MaterialTheme.typography.bodyMedium,
                    color = scheme.onSurfaceVariant
                )
            }
        }
        LiveStatus.STREAMING -> {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TypingDots(color = scheme.primary)
                Text(
                    text = "Меха печатает",
                    style = MaterialTheme.typography.bodyMedium,
                    color = scheme.onSurfaceVariant
                )
            }
        }
        LiveStatus.COMPACTION -> {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_hourglass),
                    contentDescription = null,
                    tint = scheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "Сжимаю контекст",
                    style = MaterialTheme.typography.bodyMedium,
                    color = scheme.onSurfaceVariant
                )
            }
        }
        LiveStatus.SLOW -> {
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Warning,
                    contentDescription = null,
                    tint = scheme.error,
                    modifier = Modifier
                        .padding(top = 1.dp)
                        .size(18.dp)
                )
                Text(
                    text = "Провайдер долго не отвечает. Проверьте баланс, лимиты и срок действия " +
                        "API-ключа или выберите другого провайдера, либо подождите.",
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.error
                )
            }
        }
    }
}

/** Three softly pulsing dots; static under reduced motion. */
@Composable
private fun TypingDots(color: Color) {
    val motionScale = rememberMotionDurationScale()
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        modifier = Modifier.semantics { }
    ) {
        if (motionScale <= 0f) {
            repeat(3) {
                Box(
                    modifier = Modifier
                        .size(5.dp)
                        .background(color.copy(alpha = 0.5f), CircleShape)
                )
            }
            return@Row
        }
        val transition = rememberInfiniteTransition(label = "typingDots")
        repeat(3) { index ->
            val alpha by transition.animateFloat(
                initialValue = 0.25f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = keyframes {
                        durationMillis = 1000
                        0.25f at 0
                        1f at 300 + index * 140
                        0.25f at 600 + index * 140
                    },
                    repeatMode = RepeatMode.Restart
                ),
                label = "typingDotAlpha$index"
            )
            val scale by transition.animateFloat(
                initialValue = 0.8f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = keyframes {
                        durationMillis = 1000
                        0.8f at 0
                        1f at 300 + index * 140
                        0.8f at 600 + index * 140
                    },
                    repeatMode = RepeatMode.Restart
                ),
                label = "typingDotScale$index"
            )
            Box(
                modifier = Modifier
                    .size(5.dp)
                    .graphicsLayer {
                        this.alpha = alpha
                        scaleX = scale
                        scaleY = scale
                    }
                    .background(color, CircleShape)
            )
        }
    }
}
