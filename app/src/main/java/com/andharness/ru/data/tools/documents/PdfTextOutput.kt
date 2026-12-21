package com.andharness.ru.data.tools.documents

import com.andharness.ru.domain.agent.ToolResult
import com.andharness.ru.domain.documents.PdfLogicalLine
import com.andharness.ru.domain.documents.PdfOutputNames
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import java.io.File

/** Default directory (relative to the tool root) for PDFs created from lines/templates. */
internal const val DEFAULT_PDF_DIR = "Documents/Meha"

/**
 * Shared tail of `pdf_create`, `pdf_from_markdown` and `pdf_from_template[_file]`:
 * resolves the output path from `path` / `file_name` (or derives a default name), refuses to
 * overwrite an existing file unless `overwrite=true`, renders the lines through [PdfWriter],
 * writes atomically, verifies the written PDF and rolls back to the `.bak` on a failed check.
 *
 * The handlers differ only in how they obtain [lines] / [title] and in their success/error copy,
 * passed in as [successMessage] and [errorPrefix]; the order of checks and every failure message
 * is identical to the previous per-handler implementations.
 */
internal class PdfTextOutput(
    private val io: DocumentToolIo,
    private val writer: PdfWriter,
) {

    fun write(
        arguments: JsonObject,
        lines: List<PdfLogicalLine>,
        title: String?,
        errorPrefix: String,
        successMessage: (file: File, expectedPages: Int, backupNote: String?) -> String,
    ): ToolResult {
        var createdFile: File? = null
        var backupOwned = false
        return try {
            val overwrite = (arguments["overwrite"] as? JsonPrimitive)
                ?.content?.toBooleanStrictOrNull() ?: false
            val rawPath = io.stringArgument(arguments, "path")
            val rawName = io.stringArgument(arguments, "file_name")
            val target = if (rawPath != null) {
                PdfOutputNames.withPdfExtension(rawPath)
            } else {
                val derived = rawName
                    ?.let { PdfOutputNames.slug(it) }
                    ?.takeIf { it.isNotEmpty() }
                    ?.let { PdfOutputNames.withPdfExtension(it) }
                    ?: PdfOutputNames.defaultFileName(
                        title = title,
                        firstLine = lines.firstOrNull { !it.isBlank }?.plainText,
                        nowMillis = System.currentTimeMillis(),
                    )
                "$DEFAULT_PDF_DIR/$derived"
            }
            val file = try {
                io.resolve(target)
            } catch (e: IllegalArgumentException) {
                return ToolResult(false, e.message ?: "Некорректный путь: «$target».")
            }
            createdFile = file
            if (file.isDirectory) {
                return ToolResult(false, "Путь указывает на каталог: ${file.absolutePath}")
            }
            // Same no-clobber rule as doc_create: an existing target is refused unless asked.
            if (file.exists() && !overwrite) {
                return ToolResult(
                    false,
                    "Файл уже существует: «${file.absolutePath}». Перезапись отключена " +
                        "(overwrite=false)."
                )
            }

            val (bytes, expectedPages) = try {
                writer.buildPdfFromLines(lines, title)
            } catch (e: Exception) {
                return ToolResult(false, "Не удалось сформировать PDF: ${e.message}")
            }
            if (bytes.isEmpty()) {
                return ToolResult(false, "Сформированный PDF пуст.")
            }

            val writeError = io.atomicWrite(file, bytes)
            if (writeError != null) {
                return ToolResult(false, writeError)
            }
            // [atomicWrite] clears any pre-existing backup before renaming, so a `.bak` seen
            // here is the one this call just made and is ours to clean up.
            backupOwned = io.backupFile(file).isFile

            // Post-verify: the file must exist, be non-empty, carry the PDF signature and have
            // exactly the page count the layout produced. On mismatch the previous version is
            // restored (or the new file removed) instead of reporting a false success.
            val verifyError = writer.verifyPdfFile(file, expectedPages)
            if (verifyError != null) {
                val restored = io.restoreBackup(file)
                if (!restored) runCatching { file.delete() }
                backupOwned = false
                val suffix = if (restored) {
                    " Исходный файл восстановлен из резервной копии."
                } else {
                    ""
                }
                return ToolResult(false, "Проверка после записи не пройдена: $verifyError$suffix")
            }

            val backupNote = io.cleanupBackup(file)
            backupOwned = false
            ToolResult(true, successMessage(file, expectedPages, backupNote))
        } catch (e: Exception) {
            val restored = if (backupOwned && createdFile != null) {
                io.restoreBackup(createdFile)
            } else {
                false
            }
            val suffix = if (restored) " Исходный файл восстановлен из резервной копии." else ""
            ToolResult(false, "$errorPrefix: ${e.message}$suffix")
        }
    }
}
