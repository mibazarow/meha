package com.andharness.ru.data.tools.documents

import com.andharness.ru.domain.agent.ToolResult
import com.tom_roush.pdfbox.pdmodel.PDDocument
import java.io.File

/**
 * Shared safe-rewrite pipeline of the PDF page-transforming tools (`pdf_rotate`, `pdf_watermark`):
 * resolves the source PDF, parses the optional 1-based page range, resolves the destination
 * (refusing a same-file target and an existing file unless `overwrite=true`), lets the caller
 * transform the loaded [PDDocument], saves to a temp file, re-opens it to prove the page count is
 * unchanged, commits atomically and cleans the `.bak` backup.
 *
 * Every failure message and its order match the previous per-handler copies; the handlers pass
 * only their transform-specific error prefix, success copy and the document mutation itself.
 */
internal object PdfPageRewrite {

    fun run(
        io: DocumentToolIo,
        rawSource: String,
        rawDestination: String,
        overwrite: Boolean,
        rawPages: String?,
        transformErrorPrefix: String,
        transform: (PDDocument, IntRange, PdfSource.Ok) -> Unit,
        successMessage: (
            file: File,
            range: IntRange,
            source: PdfSource.Ok,
            backupNote: String?
        ) -> String,
    ): ToolResult {
        val source = when (val resolved = io.resolvePdfSource(rawSource)) {
            is PdfSource.Failure -> return ToolResult(false, resolved.message)
            is PdfSource.Ok -> resolved
        }
        val range = if (rawPages == null) {
            1..source.pages
        } else {
            io.parsePageRange(rawPages, source.pages)
                ?: return ToolResult(
                    false,
                    "Некорректный диапазон страниц «$rawPages»: в документе ${source.pages} стр."
                )
        }

        val file = when (val resolved = io.resolveDestination(rawDestination, overwrite)) {
            is Destination.Failure -> return ToolResult(false, resolved.message)
            is Destination.Ok -> resolved.file
        }
        if (source.file.canonicalFile == file.canonicalFile) {
            return ToolResult(false, "Файл назначения совпадает с исходным PDF: ${file.absolutePath}")
        }

        file.parentFile?.mkdirs()
        val temp = File(file.parentFile, "${file.name}.tmp-${System.nanoTime()}")
        try {
            PDDocument.load(source.file).use { document ->
                transform(document, range, source)
                document.save(temp)
            }
        } catch (e: Exception) {
            temp.delete()
            return ToolResult(false, "$transformErrorPrefix: ${e.message}")
        }

        val actualPages = try {
            PDDocument.load(temp).use { it.numberOfPages }
        } catch (e: Exception) {
            temp.delete()
            return ToolResult(false, "Не удалось открыть созданный PDF для проверки: ${e.message}")
        }
        if (actualPages != source.pages) {
            temp.delete()
            return ToolResult(
                false,
                "Проверка после записи не пройдена: страниц $actualPages, ожидалось " +
                    "${source.pages}. Файл не создан, исходный PDF не изменён."
            )
        }

        val commitError = io.commitTemp(temp, file)
        if (commitError != null) return ToolResult(false, commitError)
        val backupNote = io.cleanupBackup(file)
        return ToolResult(true, successMessage(file, range, source, backupNote))
    }
}
