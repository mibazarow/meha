package com.andharness.ru.domain.ui

import org.junit.Assert.assertTrue
import org.junit.Test

/** Pure before/after screen verdict used by ui_tap/ui_swipe/ui_scroll/ui_type. */
class UiActionVerifierTest {

    @Test
    fun unchangedScreenIsReportedHonestly() {
        val s = UiActionVerifier.Snapshot("com.app", setOf("A", "B"))
        val text = UiActionVerifier.describeChange(s, s)
        assertTrue(text.contains("не изменился"))
    }

    @Test
    fun changedLabelsAndPackageAreDescribed() {
        val before = UiActionVerifier.Snapshot("com.app", setOf("A", "B"))
        val after = UiActionVerifier.Snapshot("com.other", setOf("B", "C"))
        val text = UiActionVerifier.describeChange(before, after)
        assertTrue(text.contains("com.other"))
        assertTrue(text.contains("+1 / -1"))
        assertTrue(text.contains("C"))
        assertTrue(text.contains("A"))
    }
}
