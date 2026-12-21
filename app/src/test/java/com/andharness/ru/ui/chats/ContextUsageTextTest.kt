package com.andharness.ru.ui.chats

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ContextUsageTextTest {

    @Test
    fun contextUsageIndicatorNeedsBothNumbersAndAPositiveBudget() {
        assertEquals("Контекст: использовано 100 / 1000", contextUsageText(100L, 1000L))
        assertNull("no measurement yet → no indicator", contextUsageText(null, 1000L))
        assertNull("no budget → no indicator", contextUsageText(100L, null))
        assertNull(
            "a zero budget must not render a division-by-nothing indicator",
            contextUsageText(100L, 0L)
        )
    }
}
