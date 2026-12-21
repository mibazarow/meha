package com.andharness.ru.domain.speech

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Pure voice-preference policy: male by default, curated Russian map, safe fallback. */
class TtsVoiceSelectorTest {

    private fun v(name: String, tag: String = "ru-RU", net: Boolean = false, installed: Boolean = true, q: Int = 400) =
        TtsVoiceSelector.Candidate(name, tag, net, installed, q)

    private val russian = listOf(
        v("ru-RU-language"),
        v("ru-ru-x-dfc-local"), v("ru-ru-x-dfc-network", net = true),
        v("ru-ru-x-ruc-local"), v("ru-ru-x-ruc-network", net = true),
        v("ru-ru-x-rud-local"), v("ru-ru-x-rud-network", net = true),
        v("ru-ru-x-rue-local"), v("ru-ru-x-rue-network", net = true),
        v("ru-ru-x-ruf-local"), v("ru-ru-x-ruf-network", net = true),
    )

    @Test
    fun malePrefersLowPitchedRufLocal() {
        assertEquals("ru-ru-x-ruf-local", TtsVoiceSelector.select(russian, "ru", TtsVoiceSelector.MODE_MALE))
    }

    @Test
    fun maleFallsBackToRudWhenRufIsMissing() {
        val withoutRuf = russian.filterNot { it.name.startsWith("ru-ru-x-ruf") }
        assertEquals("ru-ru-x-rud-local", TtsVoiceSelector.select(withoutRuf, "ru", TtsVoiceSelector.MODE_MALE))
    }

    @Test
    fun noMaleVoiceReturnsNullSoSystemDefaultStays() {
        val femaleOnly = russian.filterNot { it.name.contains("rud") || it.name.contains("ruf") }
        assertNull(TtsVoiceSelector.select(femaleOnly, "ru", TtsVoiceSelector.MODE_MALE))
    }

    @Test
    fun networkAndNotInstalledVoicesAreNeverChosen() {
        val onlyNetworkMale = listOf(v("ru-ru-x-ruf-network", net = true))
        assertNull(TtsVoiceSelector.select(onlyNetworkMale, "ru", TtsVoiceSelector.MODE_MALE))
        val notInstalled = listOf(v("ru-ru-x-ruf-local", installed = false))
        assertNull(TtsVoiceSelector.select(notInstalled, "ru", TtsVoiceSelector.MODE_MALE))
    }

    @Test
    fun systemModeNeverOverridesTheEngine() {
        assertNull(TtsVoiceSelector.select(russian, "ru", TtsVoiceSelector.MODE_SYSTEM))
    }

    @Test
    fun femaleModePicksKnownFemaleVoice() {
        assertEquals("ru-ru-x-dfc-local", TtsVoiceSelector.select(russian, "ru", TtsVoiceSelector.MODE_FEMALE))
    }

    @Test
    fun genericHeuristicWorksForOtherEngines() {
        val voices = listOf(
            v("ivona-en-gb-female", "en-GB"),
            v("ivona-en-gb-male", "en-GB"),
        )
        assertEquals("ivona-en-gb-male", TtsVoiceSelector.select(voices, "en", TtsVoiceSelector.MODE_MALE))
        assertEquals("ivona-en-gb-female", TtsVoiceSelector.select(voices, "en", TtsVoiceSelector.MODE_FEMALE))
    }

    @Test
    fun differentLanguageIsNotUsedAsFallbackForMale() {
        val englishOnly = listOf(v("en-us-male", "en-US"))
        assertNull(TtsVoiceSelector.select(englishOnly, "ru", TtsVoiceSelector.MODE_MALE))
    }
}
