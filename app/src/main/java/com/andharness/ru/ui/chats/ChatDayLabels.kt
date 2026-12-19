package com.andharness.ru.ui.chats

import java.text.SimpleDateFormat
import java.time.Instant
import java.time.ZoneId
import java.util.Date
import java.util.Locale

/**
 * Day separator labels for the chat transcript: "Сегодня" / "Вчера" for the two nearest days and a
 * localized "d MMMM" (plus the year when it differs from the current one) for older days.
 * Pure and side-effect free so it is unit-tested on the JVM; the caller passes the localized
 * today/yesterday strings and the active app locale.
 */
internal object ChatDayLabels {

    fun label(
        timestamp: Long,
        now: Long,
        zone: ZoneId,
        locale: Locale,
        todayLabel: String,
        yesterdayLabel: String
    ): String {
        val date = Instant.ofEpochMilli(timestamp).atZone(zone).toLocalDate()
        val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        return when (date) {
            today -> todayLabel
            today.minusDays(1) -> yesterdayLabel
            else -> {
                val pattern = if (date.year == today.year) "d MMMM" else "d MMMM yyyy"
                SimpleDateFormat(pattern, locale)
                    .format(Date.from(Instant.ofEpochMilli(timestamp)))
                    .trimEnd('.')
            }
        }
    }

    /** True when both timestamps fall on the same calendar day in [zone]. */
    fun sameDay(first: Long, second: Long, zone: ZoneId): Boolean =
        Instant.ofEpochMilli(first).atZone(zone).toLocalDate() ==
            Instant.ofEpochMilli(second).atZone(zone).toLocalDate()
}
