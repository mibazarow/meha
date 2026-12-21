package com.andharness.ru.data.tools.system

import com.andharness.ru.data.shizuku.ShizukuBridge
import com.andharness.ru.data.tools.str
import com.andharness.ru.domain.agent.ToolResult
import com.andharness.ru.domain.tools.ToolHandler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonObject

/**
 * Builds the handlers for the optional Shizuku bridge: [shizuku_status] (read-only status) and
 * [shizuku_shell] (ADB-shell command). Permission is checked inside the shell handler so a missing
 * Shizuku installation is reported as a plain honest error, while a running Shizuku without a grant
 * returns the `PERMISSION_REQUIRED:special:shizuku` marker and the chat requests access via the
 * Shizuku dialog.
 */
internal class ShizukuToolsHandler {

    fun handlers(): List<ToolHandler> = listOf(
        object : ToolHandler {
            override val name = "shizuku_status"
            override suspend fun execute(arguments: JsonObject): ToolResult = withContext(Dispatchers.IO) {
                val alive = ShizukuBridge.isBinderAlive()
                val granted = ShizukuBridge.isGranted()
                val version = ShizukuBridge.version()
                val text = buildString {
                    appendLine("Shizuku: служба ${if (alive) "запущена" else "не запущена"}" +
                        (version?.let { " (версия $it)" } ?: "") + ".")
                    append("Разрешение Мехе: ${if (granted) "выдано" else "не выдано"}.")
                    if (!alive) {
                        append("\nЧтобы включить мост: установи приложение Shizuku, запусти службу через ADB/беспроводную отладку и вернись сюда.")
                    } else if (!granted) {
                        append("\nПри первом вызове shizuku_shell появится диалог Shizuku — нажми «Разрешить».")
                    }
                }
                ToolResult(true, text)
            }
        },
        object : ToolHandler {
            override val name = "shizuku_shell"
            override suspend fun execute(arguments: JsonObject): ToolResult = withContext(Dispatchers.IO) {
                val command = arguments.str("command")?.trim()
                if (command.isNullOrEmpty()) return@withContext ToolResult(false, "Укажите command — shell-команду.")
                val timeoutSec = arguments.str("timeout_sec")?.trim()?.toLongOrNull()?.coerceIn(1L, 600L) ?: 60L
                val result = ShizukuBridge.runShell(command, timeoutSec * 1000L)
                if (result.error != null && result.exitCode == null && !result.timedOut) {
                    return@withContext ToolResult(false, result.error)
                }
                if (result.error != null && result.error.startsWith("PERMISSION_REQUIRED:")) {
                    return@withContext ToolResult(false, result.error)
                }
                val out = buildString {
                    if (result.timedOut) appendLine("Команда прервана по таймауту.")
                    else appendLine("exit ${result.exitCode ?: "?"}")
                    if (result.stdout.isNotBlank()) {
                        appendLine("stdout:")
                        appendLine(result.stdout.trimEnd())
                    }
                    if (result.stderr.isNotBlank()) {
                        appendLine("stderr:")
                        appendLine(result.stderr.trimEnd())
                    }
                    if (result.stdout.isBlank() && result.stderr.isBlank()) append("(пустой вывод)")
                }
                // A non-zero exit code is a real outcome the model must see as a failure, while the
                // output (stdout/stderr) is still valuable context.
                ToolResult(result.exitCode == 0 && !result.timedOut, out.trim())
            }
        },
    )
}
