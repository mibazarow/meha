package com.andharness.ru.ui.chats

import android.content.Context

/**
 * Small plain SharedPreferences store for the voice chat's user preferences:
 * - speech rate multiplier for TTS (0.5×–2.0×);
 * - «непрерывный диалог»: after a reply finishes speaking, start listening again automatically;
 * - «озвучивать действия»: announce the agent's tool steps (labels only, never arguments) aloud.
 *
 * Non-secret UI preferences only, read/written on the main thread.
 */
internal class VoicePrefs(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences(PREFS_FILE, Context.MODE_PRIVATE)

    var speechRate: Float
        get() = prefs.getFloat(KEY_RATE, DEFAULT_RATE).coerceIn(MIN_RATE, MAX_RATE)
        set(value) {
            prefs.edit().putFloat(KEY_RATE, value.coerceIn(MIN_RATE, MAX_RATE)).apply()
        }

    var continuousDialog: Boolean
        get() = prefs.getBoolean(KEY_CONTINUOUS, false)
        set(value) {
            prefs.edit().putBoolean(KEY_CONTINUOUS, value).apply()
        }

    var announceActions: Boolean
        get() = prefs.getBoolean(KEY_ANNOUNCE, false)
        set(value) {
            prefs.edit().putBoolean(KEY_ANNOUNCE, value).apply()
        }

    companion object {
        private const val PREFS_FILE = "meha_voice_prefs"
        private const val KEY_RATE = "speech_rate"
        private const val KEY_CONTINUOUS = "continuous_dialog"
        private const val KEY_ANNOUNCE = "announce_actions"
        const val DEFAULT_RATE = 1.0f
        const val MIN_RATE = 0.5f
        const val MAX_RATE = 2.0f
        /** Preset multipliers cycled by the rate button in the voice panel. */
        val RATE_STEPS = listOf(0.75f, 1.0f, 1.25f, 1.5f)
    }
}
