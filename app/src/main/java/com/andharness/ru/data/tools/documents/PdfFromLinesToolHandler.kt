package com.andharness.ru.data.tools.documents

import com.andharness.ru.domain.agent.ToolResult
import com.andharness.ru.domain.documents.MarkdownPdfParser
import com.andharness.ru.domain.documents.PdfTextLayout
import com.andharness.ru.domain.tools.ToolHandler
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/** Shared implementation of `pdf_create` and `pdf_from_markdown`. */
internal class PdfFromLinesToolHandler(
    private val toolName: String,
    private val markdown: Boolean,
    private val io: DocumentToolIo,
    writer: PdfWriter,
) : ToolHandler {
    private val output = PdfTextOutput(io, writer)

    override val name = toolName

    override suspend fun execute(arguments: JsonObject): ToolResult {
        val text = (arguments["text"] as? JsonPrimitive)?.content
        if (text.isNullOrBlank()) {
            return ToolResult(false, "Текст не указан или пуст (text).")
        }
        val title = io.stringArgument(arguments, "title")
        val lines = if (markdown) {
            MarkdownPdfParser.parse(text)
        } else {
            PdfTextLayout.plainLines(text)
        }
        PdfTextLayout.blankError(lines)?.let { return ToolResult(false, it) }

        return output.write(
            arguments = arguments,
            lines = lines,
            title = title,
            errorPrefix = "Ошибка при создании PDF",
            successMessage = { file, expectedPages, backupNote ->
                "Создан PDF: ${file.absolutePath}\n" +
                    "Страниц: $expectedPages\n" +
                    "Размер: ${DocumentSupport.formatBytes(file.length())}" +
                    if (backupNote != null) "\n$backupNote" else ""
            }
        )
    }
}
