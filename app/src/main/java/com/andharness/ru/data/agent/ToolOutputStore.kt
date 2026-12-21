package com.andharness.ru.data.agent

import java.io.File

/**
 * Keeps the FULL text of an oversized tool output on disk under the tool storage root, so the
 * truncated copy fed to the model can honestly point at where the rest lives. The model can then
 * read arbitrary slices with `files_read` (byte offset + limit) or search with `files_grep`
 * instead of guessing offsets by re-running the original tool.
 *
 * Pure `java.io.File` logic (no Android APIs) so it is unit-testable on the JVM. Bounded: the store
 * keeps at most [MAX_FILES] newest dumps and never writes more than [MAX_CHARS] characters of one
 * output (a pathological dump is itself truncated with an honest marker).
 */
object ToolOutputStore {

    /** Folder under the tool storage root that holds the saved outputs. */
    const val DIR_NAME = "tool_outputs"

    /** Max characters saved from one output (the rest is dropped with a marker). */
    const val MAX_CHARS = 4_000_000

    /** How many saved outputs to keep; older files are pruned best-effort. */
    const val MAX_FILES = 30

    /**
     * Saves [output] under `<rootDir>/tool_outputs/` and returns the absolute path, or `null`
     * when the file could not be written (the caller then keeps the plain truncation marker).
     */
    fun save(rootDir: File, toolName: String, output: String, nowMs: Long): String? = try {
        val dir = File(rootDir, DIR_NAME)
        if (!dir.isDirectory && !dir.mkdirs()) {
            null
        } else {
            val safeName = toolName.lowercase().filter { it.isLetterOrDigit() || it == '_' }
                .take(40).ifBlank { "tool" }
            val file = File(dir, "out_${nowMs}_${safeName}.txt")
            val body = if (output.length > MAX_CHARS) {
                output.substring(0, MAX_CHARS) + "\n[сохранённый вывод тоже обрезан: $MAX_CHARS символов]"
            } else {
                output
            }
            file.writeText(body, Charsets.UTF_8)
            prune(dir)
            file.absolutePath
        }
    } catch (_: Exception) {
        null
    }

    /** Keeps only the newest [MAX_FILES] dumps; best-effort, never throws. */
    private fun prune(dir: File) {
        val files = dir.listFiles()?.filter { it.isFile && it.name.startsWith("out_") }
            ?.sortedByDescending { it.name } ?: return
        files.drop(MAX_FILES).forEach { runCatching { it.delete() } }
    }
}
