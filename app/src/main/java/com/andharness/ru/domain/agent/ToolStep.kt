package com.andharness.ru.domain.agent

/**
 * One executed step of the agent inside the current turn, kept for the chat's activity timeline.
 * Carries only the tool name and its state — never arguments or outputs — so the timeline can show
 * «Ищу файлы» → «Читаю файл» as human labels without leaking phones, paths, URLs or message text.
 *
 * Transient: the list is cleared when the turn ends (see `TurnFinalizer`).
 */
data class ToolStep(
    val id: Long,
    val tool: String,
    val state: ToolActivityState,
    /** True when the tool is marked dangerous in the catalog (shown with a warning mark). */
    val dangerous: Boolean = false,
)
