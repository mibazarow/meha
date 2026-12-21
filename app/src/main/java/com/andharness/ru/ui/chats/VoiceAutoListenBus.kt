package com.andharness.ru.ui.chats

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * One-shot signal that the voice chat should start dictation as soon as it is on screen.
 *
 * Used by system entry points that already mean "listen now": the assistant gesture
 * (VoiceInteractionSession) and the «Голос» Quick Settings tile. MainActivity sets the request
 * while navigating to the voice chat; VoiceChatPanel consumes it (resetting the token to 0) right
 * after starting the recognizer, so a recomposition or rotation never starts a second session.
 */
object VoiceAutoListenBus {
    private val _requests = MutableStateFlow(0L)

    /** Monotonic token; 0 means "no pending request". */
    val requests: StateFlow<Long> = _requests.asStateFlow()

    fun requestAutoListen() {
        _requests.value = System.currentTimeMillis().coerceAtLeast(1L)
    }

    /** Marks the current request as handled (only when [token] is still the active one). */
    fun consume(token: Long) {
        _requests.compareAndSet(token, 0L)
    }
}
