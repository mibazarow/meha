package com.andharness.ru.domain.speech

/**
 * Pure voice-picking policy for the system TextToSpeech engine.
 *
 * Android does not expose a voice's gender, only its name/locale/flags, so the "male" preference is
 * best-effort:
 * 1. a curated map of known voices wins (Google TTS Russian: ruf = low male ~124 Hz, rud = male
 *    ~158 Hz, dfc/ruc/rue = female);
 * 2. otherwise a conservative name heuristic (contains "male" but not "female", or "муж"/"masc");
 * 3. only OFFLINE, INSTALLED voices of the requested language are considered;
 * 4. if nothing matches, `null` is returned — the caller keeps the engine's default voice, so the
 *    agent always speaks something instead of going silent.
 *
 * Kept free of Android imports so every rule is unit-testable on the JVM.
 */
object TtsVoiceSelector {

    const val MODE_MALE = "male"
    const val MODE_FEMALE = "female"
    const val MODE_SYSTEM = "system"

    /** UI cycle order for the voice-mode chip. */
    val MODES: List<String> = listOf(MODE_MALE, MODE_SYSTEM, MODE_FEMALE)

    /** One engine voice reduced to the properties the selector needs. */
    data class Candidate(
        val name: String,
        val languageTag: String,
        val requiresNetwork: Boolean,
        val installed: Boolean,
        val quality: Int = 0,
    )

    /**
     * Known Google TTS Russian voice genders, in preference order for each mode. Lower-pitched
     * male `ruf` comes first so the default "male" preference lands on the ~124 Hz voice when the
     * full Russian pack is installed.
     */
    private val KNOWN_RU_MALE = listOf(
        "ru-ru-x-ruf-local", "ru-ru-x-ruf-network",
        "ru-ru-x-rud-local", "ru-ru-x-rud-network",
    )
    private val KNOWN_RU_FEMALE = listOf(
        "ru-ru-x-dfc-local", "ru-ru-x-dfc-network",
        "ru-ru-x-ruc-local", "ru-ru-x-ruc-network",
        "ru-ru-x-rue-local", "ru-ru-x-rue-network",
    )

    /**
     * Picks a voice name for [language] (ISO 639-1, e.g. "ru") under [mode], or `null` to keep the
     * system default. Unknown modes behave like [MODE_SYSTEM].
     */
    fun select(candidates: List<Candidate>, language: String, mode: String): String? {
        if (mode != MODE_MALE && mode != MODE_FEMALE) return null
        val lang = language.trim().lowercase()
        if (lang.isEmpty()) return null
        val usable = candidates.filter { candidate ->
            candidate.installed &&
                !candidate.requiresNetwork &&
                languageOf(candidate.languageTag) == lang
        }
        if (usable.isEmpty()) return null
        val byName = usable.associateBy { it.name.lowercase() }
        // 1. Curated known voices (Russian Google TTS pack).
        val knownOrder = when {
            lang == "ru" && mode == MODE_MALE -> KNOWN_RU_MALE
            lang == "ru" && mode == MODE_FEMALE -> KNOWN_RU_FEMALE
            else -> emptyList()
        }
        knownOrder.firstOrNull { it in byName }?.let { return byName.getValue(it).name }
        // 2. Generic name heuristic for other engines/languages (same preference order).
        val heuristic = usable.filter { matchesHeuristic(it.name, mode) }
            .sortedWith(compareByDescending<Candidate> { it.quality }.thenBy { it.name })
        return heuristic.firstOrNull()?.name
    }

    /**
     * Conservative name heuristic: explicit "male"/"муж"/"masc" (not "female"/"жен") for male,
     * and the reverse for female. Deliberately narrow so ambiguous names are never mislabeled.
     */
    private fun matchesHeuristic(name: String, mode: String): Boolean {
        val n = name.lowercase()
        val saysFemale = n.contains("female") || n.contains("жен")
        val saysMale = !saysFemale && (
            n.contains("male") || n.contains("муж") || n.contains("masc") ||
                n.contains("_man") || n.contains("-man") || n.startsWith("man_")
            )
        return if (mode == MODE_MALE) saysMale else saysFemale
    }

    /** Extracts the ISO 639-1 language from a BCP-47-ish tag ("ru-RU" → "ru"). */
    private fun languageOf(tag: String): String =
        tag.trim().lowercase().substringBefore('-').substringBefore('_')
}
