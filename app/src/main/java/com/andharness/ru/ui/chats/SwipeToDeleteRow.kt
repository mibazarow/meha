package com.andharness.ru.ui.chats

import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.andharness.ru.ui.components.AppDurationFastMillis
import com.andharness.ru.ui.components.AppDurationMediumMillis
import com.andharness.ru.ui.components.AppEasingOut
import com.andharness.ru.ui.components.rememberMotionDurationScale

private val SwipeMax = 160.dp
private val SwipeThreshold = 84.dp

/**
 * Swipe-left-to-delete wrapper for one chat row.
 *
 * Dragging left shifts the row content by 1:1 finger movement (clamped to [SwipeMax]) and reveals
 * an `error`-coloured panel with a trash glyph on the right; the content receives the normalised
 * [content] `swipeProgress` (0..1, reaching 1 at [SwipeThreshold]) so the row can cross out its
 * title and preview while being dragged. Releasing past the threshold (or with a quick left fling)
 * snaps the row back and calls [onDeleteRequest], which opens the existing delete confirmation
 * dialog; a shorter drag animates smoothly back into place. Vertical scrolling is untouched because
 * the gesture is horizontal-only. With system animations disabled the snap-back is instant.
 */
@Composable
internal fun SwipeToDeleteRow(
    onDeleteRequest: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable (swipeProgress: Float) -> Unit
) {
    val density = LocalDensity.current
    val maxSwipePx = with(density) { SwipeMax.toPx() }
    val thresholdPx = with(density) { SwipeThreshold.toPx() }
    val motionScale = rememberMotionDurationScale()
    val snapBackMs = if (motionScale <= 0f) 0 else AppDurationMediumMillis

    var offsetX by remember { mutableFloatStateOf(0f) }
    val draggableState = rememberDraggableState { delta ->
        offsetX = (offsetX + delta).coerceIn(-maxSwipePx, 0f)
    }
    val swipeProgress = (-offsetX / thresholdPx).coerceIn(0f, 1f)

    val errorColor = MaterialTheme.colorScheme.error
    val onErrorColor = MaterialTheme.colorScheme.onError

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clipToBounds()
            .draggable(
                state = draggableState,
                orientation = Orientation.Horizontal,
                onDragStopped = { velocity ->
                    val triggered = -offsetX >= thresholdPx || velocity < -FLING_VELOCITY_PX_PER_SEC
                    val start = offsetX
                    if (triggered) {
                        offsetX = 0f
                        onDeleteRequest()
                    } else if (start != 0f) {
                        if (snapBackMs == 0) {
                            offsetX = 0f
                        } else {
                            animate(
                                initialValue = start,
                                targetValue = 0f,
                                animationSpec = tween(
                                    durationMillis = AppDurationFastMillis + 60,
                                    easing = AppEasingOut
                                )
                            ) { value, _ -> offsetX = value }
                        }
                    }
                }
            )
            .drawBehind {
                val reveal = -offsetX
                if (reveal > 0f) {
                    drawRect(
                        color = errorColor,
                        topLeft = Offset(size.width - reveal, 0f),
                        size = Size(reveal, size.height)
                    )
                }
            }
    ) {
        Box(
            modifier = Modifier.graphicsLayer { translationX = offsetX }
        ) {
            content(swipeProgress)
        }
        if (swipeProgress > 0f) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 14.dp)
                    .size(40.dp)
                    .graphicsLayer {
                        alpha = swipeProgress
                        val s = 0.7f + 0.3f * swipeProgress
                        scaleX = s
                        scaleY = s
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.Delete,
                    contentDescription = null,
                    tint = onErrorColor,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}

private const val FLING_VELOCITY_PX_PER_SEC = 900f
