package com.andharness.ru.ui.chats

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.Locale

class ChatDayLabelsTest {

    private val zone: ZoneId = ZoneId.of("UTC")
    private val ru = Locale("ru")

    private fun ts(year: Int, month: Int, day: Int, hour: Int = 12): Long =
        LocalDateTime.of(year, month, day, hour, 0)
            .atZone(zone)
            .toInstant()
            .toEpochMilli()

    @Test
    fun `today and yesterday use the provided labels`() {
        val now = ts(2026, 12, 19, 18)
        assertEquals("Сегодня", ChatDayLabels.label(ts(2026, 12, 19, 8), now, zone, ru, "Сегодня", "Вчера"))
        assertEquals("Вчера", ChatDayLabels.label(ts(2026, 12, 18, 23), now, zone, ru, "Сегодня", "Вчера"))
    }

    @Test
    fun `older date uses a localized day and month without trailing dot`() {
        val now = ts(2026, 12, 19)
        val label = ChatDayLabels.label(ts(2026, 12, 13), now, zone, ru, "Сегодня", "Вчера")
        assertEquals("13 декабря", label)
    }

    @Test
    fun `previous year includes the year`() {
        val now = ts(2026, 1, 5)
        val label = ChatDayLabels.label(ts(2025, 12, 31), now, zone, ru, "Сегодня", "Вчера")
        assertTrue(label.contains("2025"))
    }

    @Test
    fun `sameDay compares calendar days, not the whole timestamp`() {
        assertTrue(ChatDayLabels.sameDay(ts(2026, 12, 19, 0), ts(2026, 12, 19, 23), zone))
        assertFalse(ChatDayLabels.sameDay(ts(2026, 12, 18, 23), ts(2026, 12, 19, 0), zone))
    }
}
