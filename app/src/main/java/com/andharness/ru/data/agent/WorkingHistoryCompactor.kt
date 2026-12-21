package com.andharness.ru.data.agent

import com.andharness.ru.domain.agent.LlmContentPart
import com.andharness.ru.domain.agent.LlmMessage
import com.andharness.ru.domain.agent.ToolResultEnvelope

/**
 * Keeps the working history of ONE agent turn inside the model's context budget as the loop runs.
 *
 * Before this, context compaction ran only once, before the first model call; inside the loop the
 * working list only grew (every tool result is appended, up to 16k chars each), so a long task on a
 * small-window local model silently overran the budget and the request was sent "as is". This
 * helper runs before EVERY model call of the loop and folds the OLDEST oversized entries first:
 * - old `tool` results keep their machine-readable first line (`exit N ...`) and a short stub;
 * - old inline images become a one-line text marker (the image payload is never needed back);
 * - old long user/assistant text is shortened with an honest marker;
 * - the first system message and the newest [keepRecent] messages are never touched.
 *
 * Message roles and `toolCallId` links are preserved (messages are replaced in place, never
 * removed), so the OpenAI tool-call/tool-result pairing stays valid.
 */
internal object WorkingHistoryCompactor {

    /** Newest messages that always stay verbatim (current user turn + recent tool exchange). */
    const val DEFAULT_KEEP_RECENT = 8

    /** Stub size for one folded tool result (including the envelope line and marker). */
    private const val TOOL_STUB_CHARS = 220

    /** Folded user/assistant text caps. */
    private const val USER_TEXT_CAP = 600
    private const val ASSISTANT_TEXT_CAP = 300

    data class Result(
        val messages: List<LlmMessage>,
        val compacted: Boolean,
        val beforeTokens: Long,
        val afterTokens: Long,
    )

    fun compact(
        messages: List<LlmMessage>,
        budgetTokens: Long,
        toolsTokens: Long = 0L,
        keepRecent: Int = DEFAULT_KEEP_RECENT,
    ): Result {
        val before = LlmTokenEstimator.estimate(messages) + toolsTokens
        if (before <= budgetTokens || messages.isEmpty()) {
            return Result(messages, compacted = false, beforeTokens = before, afterTokens = before)
        }
        val target = (budgetTokens * 0.85).toLong().coerceAtLeast(1L)
        val out = messages.toMutableList()
        var total = before
        val protectedStart = if (out.first().role == "system") 1 else 0
        val protectedEnd = (out.size - keepRecent).coerceAtLeast(protectedStart)

        var i = protectedStart
        while (i < protectedEnd && total > target) {
            val old = out[i]
            val folded = fold(old)
            if (folded != null) {
                val delta = LlmTokenEstimator.estimate(listOf(old)) - LlmTokenEstimator.estimate(listOf(folded))
                out[i] = folded
                total -= delta.coerceAtLeast(0L)
            }
            i++
        }
        // If folding the middle was not enough, also shorten the OLDEST of the protected tail
        // (never the very last message — that is the live request/last tool result).
        var j = protectedEnd
        while (j < out.lastIndex && total > target) {
            val old = out[j]
            val folded = fold(old)
            if (folded != null) {
                val delta = LlmTokenEstimator.estimate(listOf(old)) - LlmTokenEstimator.estimate(listOf(folded))
                out[j] = folded
                total -= delta.coerceAtLeast(0L)
            }
            j++
        }
        val after = LlmTokenEstimator.estimate(out) + toolsTokens
        return Result(out, compacted = after < before, beforeTokens = before, afterTokens = after)
    }

    /** Returns a folded copy of [message], or `null` when it is already small enough. */
    private fun fold(message: LlmMessage): LlmMessage? {
        var changed = false
        var content = message.content
        var parts = message.contentParts
        if (parts != null && parts.any { it is LlmContentPart.ImageUrl }) {
            parts = listOf(LlmContentPart.Text("[старое изображение опущено для экономии контекста]"))
            changed = true
        }
        when (message.role) {
            "tool" -> {
                val text = content.orEmpty()
                if (text.length > TOOL_STUB_CHARS) {
                    content = foldToolText(text)
                    changed = true
                }
            }
            "user" -> if (content != null && content.length > USER_TEXT_CAP) {
                content = content.take(USER_TEXT_CAP) + "\n[…старое сообщение сокращено]"
                changed = true
            }
            "assistant" -> if (content != null && content.length > ASSISTANT_TEXT_CAP) {
                content = content.take(ASSISTANT_TEXT_CAP) + "\n[…старый ответ сокращён]"
                changed = true
            }
        }
        return if (changed) message.copy(content = content, contentParts = parts) else null
    }

    /** Keeps the envelope first line (`exit N …`) and a bounded head of the body plus a marker. */
    private fun foldToolText(text: String): String {
        val (code, body) = ToolResultEnvelope.splitExit(text)
        val head = body.replace('\n', ' ').trim().take(120)
        val marker = "\n[…старый результат свёрнут для экономии контекста; при необходимости вызови инструмент снова]"
        val plain = "[$head]$marker"
        return if (code == null) plain else "exit $code\n$plain"
    }
}
