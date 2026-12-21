package com.andharness.ru.ui.chats

/**
 * Optional «использовано X / N» indicator for the last compiled request: [used] estimated tokens
 * against the configured compression [budget]. Null when no run has produced a measurement yet.
 */
internal fun contextUsageText(used: Long?, budget: Long?): String? {
    if (used == null || budget == null || budget <= 0L) return null
    return "Контекст: использовано $used / $budget"
}
