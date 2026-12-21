package com.andharness.ru.ui.chats

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.andharness.ru.R
import com.andharness.ru.ui.components.AppDurationFastMillis
import com.andharness.ru.ui.components.AppEasingOut
import com.andharness.ru.ui.components.rememberMotionDurationScale
import com.andharness.ru.ui.theme.BrandGold
import com.andharness.ru.ui.theme.BrandGoldBright
import com.andharness.ru.ui.theme.BrandGoldDeep
import com.andharness.ru.ui.theme.BrandGreen
import com.andharness.ru.ui.theme.BrandGreenBright
import com.andharness.ru.ui.theme.BrandGreenDeep
import com.andharness.ru.ui.theme.OnBrandGold
import com.andharness.ru.ui.theme.OnPrimaryGradient

private val VoiceGoldBrush = Brush.linearGradient(
    0f to BrandGoldBright, 0.55f to BrandGold, 1f to BrandGoldDeep
)
private val VoiceGreenBrush = Brush.linearGradient(
    0f to BrandGreenBright, 0.55f to BrandGreen, 1f to BrandGreenDeep
)

/**
 * Bottom control of the voice chat: a large mic button instead of the text composer.
 *
 * - Idle: tap starts platform dictation (asking RECORD_AUDIO if needed) and stops any reply that is
 *   still being spoken.
 * - Listening: the button turns `error`-coloured with pulsing rings and the label «Слушаю…»; live
 *   partial recognition text appears in a card above the button. Tapping again finishes recognition;
 *   the final text is handed to [ChatViewModel.submitVoiceUtterance], which sends it to the agent.
 * - Agent answering: the button becomes a stop button with «Меха отвечает…»; tapping cancels the run.
 * - Speaking: the label shows «Озвучиваю ответ…» while the automatic TTS plays; tapping the mic
 *   stops speech and begins a new dictation.
 *
 * The dictation session is released on dispose and cancelled when the screen stops, so the
 * microphone is never left open in the background.
 */
@Composable
internal fun VoiceChatPanel(
    state: ChatUiState,
    viewModel: ChatViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val dictation = remember { SpeechDictation(context) }
    var listening by remember { mutableStateOf(false) }
    var partialText by remember { mutableStateOf("") }
    var notice by remember { mutableStateOf<String?>(null) }
    var startAfterPermission by remember { mutableStateOf(false) }

    DisposableEffect(dictation) {
        onDispose { dictation.destroy() }
    }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
        dictation.cancel()
        listening = false
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            startAfterPermission = true
        } else {
            notice = context.getString(R.string.chat_dictation_permission)
        }
    }

    val startListening: () -> Unit = {
        viewModel.stopSpeaking()
        partialText = ""
        notice = null
        val granted = context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
        if (granted) {
            dictation.start()
        } else {
            permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    // System entry points (assistant gesture, «Голос» tile) ask for an immediate listening session.
    val latestState by rememberUpdatedState(state)
    val latestStartListening by rememberUpdatedState(startListening)
    LaunchedEffect(Unit) {
        VoiceAutoListenBus.requests.collect { token ->
            if (token > 0L && latestState.isVoiceChat) {
                VoiceAutoListenBus.consume(token)
                if (!latestState.isStreaming && !listening) latestStartListening()
            }
        }
    }

    // «Непрерывный диалог»: after a reply finished speaking, ChatViewModel bumps voiceListenToken
    // and the microphone re-opens automatically (only while this chat is on screen and idle).
    var handledListenToken by remember { mutableStateOf(state.voiceListenToken) }
    val latestIsStreaming by rememberUpdatedState(state.isStreaming)
    LaunchedEffect(state.voiceListenToken) {
        val token = state.voiceListenToken
        if (token > handledListenToken) {
            handledListenToken = token
            if (!latestIsStreaming && !listening) latestStartListening()
        }
    }

    dictation.onListeningChanged = { listening = it }
    dictation.onPartialResult = { text ->
        if (text.isNotBlank()) partialText = text
    }
    dictation.onResult = { text ->
        partialText = ""
        notice = null
        viewModel.submitVoiceUtterance(text)
    }
    dictation.onError = { message ->
        partialText = ""
        notice = message
    }

    LaunchedEffect(startAfterPermission) {
        if (startAfterPermission) {
            startAfterPermission = false
            partialText = ""
            notice = null
            dictation.start()
        }
    }

    val scheme = MaterialTheme.colorScheme
    val darkTheme = scheme.surface.luminance() < 0.5f
    val idleBrush = if (darkTheme) VoiceGreenBrush else VoiceGoldBrush
    val idleInk = if (darkTheme) OnPrimaryGradient else OnBrandGold
    val listeningOrStreaming = listening || state.isStreaming

    val motionScale = rememberMotionDurationScale()
    val pulse = if (listening && motionScale > 0f) {
        val transition = rememberInfiniteTransition(label = "voiceMicPulse")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1300, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "voiceMicPulseProgress"
        )
    } else {
        null
    }

    val pressSource = remember { MutableInteractionSource() }
    val pressed by pressSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (pressed) 0.94f else 1f,
        animationSpec = tween(AppDurationFastMillis, easing = AppEasingOut),
        label = "voiceMicPressScale"
    )

    val onMicClick: () -> Unit = {
        when {
            state.isStreaming -> {
                viewModel.stopGeneration()
                viewModel.stopSpeaking()
            }
            listening -> dictation.stop()
            else -> startListening()
        }
    }

    val statusText = stringResource(
        when {
            listening -> R.string.voice_listening
            state.isStreaming -> R.string.voice_answering
            state.isSpeaking -> R.string.voice_speaking
            else -> R.string.voice_mic_idle
        }
    )
    val hintText = stringResource(
        when {
            listening -> R.string.voice_listening_hint
            state.isStreaming -> R.string.voice_answering_hint
            else -> R.string.voice_mic_idle
        }
    )
    val micDescription = stringResource(
        when {
            state.isStreaming -> R.string.voice_stop_cd
            listening -> R.string.voice_listening_cd
            else -> R.string.voice_mic_cd
        }
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (listening || partialText.isNotBlank()) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = scheme.surfaceContainerHigh,
                border = BorderStroke(1.dp, scheme.outlineVariant.copy(alpha = 0.7f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = stringResource(R.string.voice_you_saying),
                        style = MaterialTheme.typography.labelSmall,
                        color = scheme.primary
                    )
                    Text(
                        text = partialText.ifBlank { stringResource(R.string.voice_listening) },
                        style = MaterialTheme.typography.bodyLarge,
                        color = scheme.onSurface,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }

        (notice ?: state.error)?.let { message ->
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = scheme.error,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 8.dp)
            )
        }

        Box(
            modifier = Modifier.size(124.dp),
            contentAlignment = Alignment.Center
        ) {
            // Pulsing rings around the mic while dictation is active.
            if (listening) {
                repeat(2) { index ->
                    Box(
                        modifier = Modifier
                            .size(96.dp)
                            .graphicsLayer {
                                val progress = if (pulse != null && motionScale > 0f) {
                                    (pulse.value + index * 0.5f) % 1f
                                } else {
                                    index * 0.5f
                                }
                                val scale = 1f + progress * 0.32f
                                scaleX = scale
                                scaleY = scale
                                alpha = (1f - progress) * 0.45f
                            }
                            .background(scheme.error, CircleShape)
                    )
                }
            }
            Box(
                modifier = Modifier
                    .size(96.dp)
                    .graphicsLayer {
                        scaleX = pressScale
                        scaleY = pressScale
                    }
                    .clip(CircleShape)
                    .background(
                        brush = if (listeningOrStreaming) {
                            SolidColor(scheme.error)
                        } else {
                            idleBrush
                        },
                        shape = CircleShape
                    )
                    .clickable(
                        interactionSource = pressSource,
                        indication = null,
                        onClick = onMicClick
                    )
                    .semantics { contentDescription = micDescription }
                    .testTag("voice_mic_button"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(
                        if (state.isStreaming) R.drawable.ic_stop else R.drawable.ic_mic
                    ),
                    contentDescription = null,
                    tint = if (listeningOrStreaming) scheme.onError else idleInk,
                    modifier = Modifier.size(if (state.isStreaming) 34.dp else 40.dp)
                )
            }
        }

        Text(
            text = statusText,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
            color = if (listening) scheme.error else scheme.onSurface,
            textAlign = TextAlign.Center
        )
        if (listening || state.isStreaming) {
            Text(
                text = hintText,
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
        // Voice settings: TTS rate (tap cycles the presets), continuous dialogue, spoken actions.
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            VoiceControlChip(
                text = stringResource(R.string.voice_rate_chip, state.voiceSpeechRate),
                selected = false,
                onClick = {
                    val steps = VoicePrefs.RATE_STEPS
                    val current = steps.indexOfFirst { kotlin.math.abs(it - state.voiceSpeechRate) < 0.01f }
                    viewModel.setVoiceSpeechRate(steps[(current + 1) % steps.size])
                }
            )
            VoiceControlChip(
                text = stringResource(
                    when (state.voiceMode) {
                        com.andharness.ru.domain.speech.TtsVoiceSelector.MODE_SYSTEM ->
                            R.string.voice_mode_system
                        com.andharness.ru.domain.speech.TtsVoiceSelector.MODE_FEMALE ->
                            R.string.voice_mode_female
                        else -> R.string.voice_mode_male
                    }
                ),
                selected = false,
                onClick = { viewModel.cycleVoiceMode() }
            )
            VoiceControlChip(
                text = stringResource(R.string.voice_continuous_chip),
                selected = state.voiceContinuousDialog,
                onClick = { viewModel.setVoiceContinuousDialog(!state.voiceContinuousDialog) }
            )
            VoiceControlChip(
                text = stringResource(R.string.voice_actions_chip),
                selected = state.voiceAnnounceActions,
                onClick = { viewModel.setVoiceAnnounceActions(!state.voiceAnnounceActions) }
            )
        }
    }
}

/** Small pill toggle used by the voice panel's settings row (rate / dialogue / spoken actions). */
@Composable
private fun VoiceControlChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        color = if (selected) scheme.onPrimaryContainer else scheme.onSurfaceVariant,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(if (selected) scheme.primaryContainer else scheme.surfaceContainerHigh)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp)
    )
}
