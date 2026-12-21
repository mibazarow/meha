package com.andharness.ru.domain.chat

/**
 * The single always-pinned voice chat of the app. Its title is static: the title generator must
 * never rename it, and the chat list recognises it by this title to pin it first, style it as the
 * voice entry point and route it to the mic-only screen instead of the text composer.
 */
object VoiceChat {
    const val TITLE = "Голосовой режим"

    /** Title used by builds before the rename to [TITLE]; adopted and renamed on first visit. */
    const val LEGACY_TITLE = "Голосовой чат"

    fun isVoiceTitle(title: String): Boolean = title == TITLE || title == LEGACY_TITLE
}
