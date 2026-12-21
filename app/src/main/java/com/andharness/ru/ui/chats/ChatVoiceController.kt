package com.andharness.ru.ui.chats

import android.content.Context

/**
 * Owns the chat's text-to-speech: the per-message «Озвучить» action and the voice chat's automatic
 * answer playback read text aloud through the lazily created [TtsController]. The engine is created
 * on first use and released from the owner's `onCleared`, so nothing is leaked.
 *
 * Auto-speak only runs while the screen is in the foreground (`onEnterForeground` /
 * `onLeaveForeground`), so a reply that arrives after the user left the chat never starts talking
 * in the background. The controller also mirrors the engine's speaking state into
 * [ChatUiState.isSpeaking] for the voice panel's status label.
 */
internal class ChatVoiceController(
    private val appContext: Context,
    private val state: ChatStateHolder
) {

    /** Created lazily the first time a reply is spoken; released by [destroy]. */
    private var tts: TtsController? = null

    private var foreground = true

    private val prefs = VoicePrefs(appContext)

    /** True while the current utterance is a short action announcement, not the reply itself. */
    private var announcing = false

    /** Invoked on the main thread when a REPLY (not an announcement) finished speaking aloud. */
    var onReplyFinished: (() -> Unit)? = null

    val speechRate: Float get() = prefs.speechRate
    val continuousDialog: Boolean get() = prefs.continuousDialog
    val announceActions: Boolean get() = prefs.announceActions
    val voiceMode: String get() = prefs.voiceMode

    fun setVoiceMode(mode: String) {
        prefs.voiceMode = mode
        tts?.voiceMode = prefs.voiceMode
    }

    /** Advances the voice preference male → system → female and returns the new value. */
    fun cycleVoiceMode(): String {
        val next = prefs.nextVoiceMode()
        setVoiceMode(next)
        return next
    }

    fun setSpeechRate(rate: Float) {
        prefs.speechRate = rate
        tts?.speechRate = prefs.speechRate
    }

    fun setContinuousDialog(enabled: Boolean) {
        prefs.continuousDialog = enabled
    }

    fun setAnnounceActions(enabled: Boolean) {
        prefs.announceActions = enabled
    }

    /**
     * Speaks a short tool-status announcement («Выполняю: …»). Skipped while a reply is already
     * being spoken so an announcement can never cut the answer off.
     */
    fun announce(text: String) {
        if (!foreground || !prefs.announceActions || state.current.isSpeaking) return
        val clean = text.trim()
        if (clean.isEmpty()) return
        announcing = true
        if (ensureTts().speak(clean) != true) {
            announcing = false
            state.update { it.copy(isSpeaking = false) }
        }
    }

    /**
     * Speaks one assistant message on demand (the per-message «Озвучить» action). A missing or
     * unavailable engine is reported honestly through [ChatUiState.error] — never a crash.
     */
    fun speakMessage(text: String) {
        speak(text)
    }

    /**
     * Speaks a completed assistant reply in the voice chat. Skipped when the screen is not in the
     * foreground (the user has left it), so nothing talks off-screen.
     */
    fun speakAuto(text: String) {
        if (!foreground) return
        speak(text)
    }

    private fun speak(text: String) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        announcing = false
        if (ensureTts().speak(clean) != true) {
            state.update { it.copy(error = TTS_UNAVAILABLE_MESSAGE, isSpeaking = false) }
        }
    }

    /** Stops the current utterance (e.g. the user tapped the mic to dictate a new request). */
    fun stopSpeaking() {
        tts?.stop()
        state.update { it.copy(isSpeaking = false) }
    }

    /** Called when the chat screen becomes visible again. */
    fun onEnterForeground() {
        foreground = true
    }

    /**
     * Called by the screen when it is no longer visible (§21): explicit per-message speech is
     * foreground-only, so never keep talking off-screen. Stopping is safe before the engine is ready.
     */
    fun onLeaveForeground() {
        foreground = false
        tts?.stop()
        state.update { it.copy(isSpeaking = false) }
    }

    /** Releases the TTS engine; called from the owner's `onCleared`. */
    fun destroy() {
        tts?.shutdown()
        tts = null
        state.update { it.copy(isSpeaking = false) }
    }

    /** Returns the shared [TtsController], creating it (and its callbacks) lazily. */
    private fun ensureTts(): TtsController = tts ?: TtsController(appContext).also { controller ->
        controller.speechRate = prefs.speechRate
        controller.voiceMode = prefs.voiceMode
        controller.onUtteranceStart = {
            state.update { it.copy(isSpeaking = true) }
        }
        controller.onUtteranceDone = {
            state.update { it.copy(isSpeaking = false) }
            val wasAnnouncement = announcing
            announcing = false
            if (!wasAnnouncement) onReplyFinished?.invoke()
        }
        controller.onUtteranceError = {
            announcing = false
            state.update { it.copy(isSpeaking = false) }
        }
        controller.onUnavailable = { message ->
            announcing = false
            state.update { it.copy(error = message, isSpeaking = false) }
        }
    }.also { tts = it }

    private companion object {
        /** Honest message when the explicit «speak» action finds no usable synthesis engine. */
        const val TTS_UNAVAILABLE_MESSAGE =
            "Синтез речи недоступен на устройстве — сообщение не будет озвучено."
    }
}
