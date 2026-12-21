package com.andharness.ru.domain.agent

/**
 * Typed classification of a failed tool result, derived purely from the tool name and the
 * human-readable output (no Android dependencies, unit-testable on the JVM).
 *
 * The envelope already tells the model THAT a call failed (`exit 1`); this adds WHY in a compact
 * machine-readable form (`kind=network retryable=yes`) so the model can choose the right recovery
 * instead of guessing from prose, and the orchestrator can retry transient failures of read-only
 * tools on its own.
 */
object ToolErrorClassifier {

    const val KIND_PERMISSION = "permission"
    const val KIND_NOT_FOUND = "not_found"
    const val KIND_NETWORK = "network"
    const val KIND_TIMEOUT = "timeout"
    const val KIND_INVALID_ARGS = "invalid_args"
    const val KIND_UNSUPPORTED = "unsupported"
    const val KIND_UNKNOWN = "unknown"

    /** One classified failure. [retryable] means "a later identical attempt may succeed". */
    data class Issue(val kind: String, val retryable: Boolean)

    /**
     * Classifies a FAILED call. The order is deliberate: a timeout is checked before the generic
     * network bucket, a permission refusal before "not found" ("приложение не найдено" is often a
     * permission/package-visibility issue), and argument errors before everything else because
     * "Укажите X" is an instruction to the model, not a transient fault.
     */
    fun classify(toolName: String, output: String): Issue {
        val e = output.lowercase()
        return when {
            e.startsWith("permission_required:") || looksLikePermission(e) ->
                Issue(KIND_PERMISSION, retryable = false)
            looksLikeTimeout(e) -> Issue(KIND_TIMEOUT, retryable = false)
            looksLikeInvalidArgs(e) -> Issue(KIND_INVALID_ARGS, retryable = false)
            looksLikeUnsupported(e) -> Issue(KIND_UNSUPPORTED, retryable = false)
            looksLikeNetwork(e) -> Issue(KIND_NETWORK, retryable = true)
            looksLikeNotFound(e) -> Issue(KIND_NOT_FOUND, retryable = false)
            isNetworkTool(toolName) -> Issue(KIND_NETWORK, retryable = true)
            else -> Issue(KIND_UNKNOWN, retryable = false)
        }
    }

    /** Tool families whose leftover failure (not matched above) is most plausibly transport-level. */
    private fun isNetworkTool(toolName: String): Boolean =
        toolName.startsWith("web_") || toolName.startsWith("ssh_") || toolName == "http_request" ||
            toolName == "ping" || toolName == "dns_lookup" || toolName == "download_file" ||
            toolName.endsWith("_search") && toolName.startsWith("web")

    private fun looksLikePermission(e: String): Boolean =
        e.contains("разрешени") && (e.contains("не выдан") || e.contains("нужно") ||
            e.contains("требуется") || e.contains("нет ") || e.contains("отказано")) ||
            e.contains("permission denied") || e.contains("не предоставлен") ||
            e.contains("нет доступа") && e.contains("разреш")

    private fun looksLikeTimeout(e: String): Boolean =
        e.contains("не завершился за") || e.contains("таймаут") || e.contains("timed out") ||
            e.contains("timeout") || e.contains("истекло время")

    private fun looksLikeInvalidArgs(e: String): Boolean =
        e.contains("неверные аргументы") || e.contains("ошибка аргументов") ||
            e.contains("не хватает") || e.contains("обязательн") && e.contains("параметр") ||
            e.contains("не удалось разобрать") || e.contains("укажите ") ||
            e.contains("укажи ") || e.contains("укажите,") || e.contains("не указан")

    private fun looksLikeUnsupported(e: String): Boolean =
        e.contains("не поддерживается") || e.contains("не поддерживает") ||
            e.contains("not supported") || e.contains("ещё не реализован")

    private fun looksLikeNetwork(e: String): Boolean =
        e.contains("нет сети") || e.contains("сеть недоступна") || e.contains("network") ||
            e.contains("unknownhost") || e.contains("failed to connect") ||
            e.contains("connection refused") || e.contains("connection reset") ||
            e.contains("не удалось подключ") || e.contains("ошибка соединения") ||
            e.contains("socket") || e.contains("dns")

    private fun looksLikeNotFound(e: String): Boolean =
        e.contains("не найден") || e.contains("не найдено") || e.contains("not found") ||
            e.contains("не существует")
}
