package com.andharness.ru.data.tools.documents

import com.andharness.ru.domain.agent.ToolResult
import com.andharness.ru.domain.documents.MarkdownPdfParser
import com.andharness.ru.domain.documents.PdfTextLayout
import com.andharness.ru.domain.documents.TemplateRenderer
import com.andharness.ru.domain.tools.ToolHandler
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/**
 * Shared implementation of `pdf_from_template` and `pdf_from_template_file`: renders a document
 * FROM A TEMPLATE by substituting `{{key}}` placeholders with the caller's values, then lays the
 * result out as an A4 PDF through the same [MarkdownPdfParser] + [PdfWriter] path
 * `pdf_from_markdown` uses (so Markdown headings/lists/bold and Cyrillic are supported).
 *
 * The template is either the inline `template` string ([fromFile] = false) or the UTF-8 text of an
 * existing local `template_path` file ([fromFile] = true). Values come from the `values` JSON object;
 * numbers/booleans/arrays/objects are stringified by [TemplateRenderer].
 *
 * Honest behaviour: a placeholder whose key has no value is **left verbatim** and listed in the
 * success message as "no value" — it is never silently blanked. The written file is re-opened and
 * checked (exists, non-empty, `%PDF-` signature, page count) before success is reported, with the
 * usual atomic write and `.bak` restore (shared with `pdf_create` via [PdfTextOutput]).
 *
 * References:
 * - PdfBox-Android (`PDDocument`/`PDPage`/`PDPageContentStream`/`PDType0Font`) —
 *   https://github.com/TomRoush/PdfBox-Android
 * - `java.io.File` — https://developer.android.com/reference/java/io/File
 */
internal class PdfFromTemplateToolHandler(
    private val toolName: String,
    private val fromFile: Boolean,
    private val io: DocumentToolIo,
    writer: PdfWriter,
) : ToolHandler {
    private val output = PdfTextOutput(io, writer)

    override val name = toolName

    override suspend fun execute(arguments: JsonObject): ToolResult {
        val template = if (fromFile) {
            val rawPath = io.stringArgument(arguments, "template_path")
                ?: return ToolResult(false, "Не указан путь к файлу шаблона (template_path).")
            val templateFile = try {
                io.resolve(rawPath)
            } catch (e: IllegalArgumentException) {
                return ToolResult(false, e.message ?: "Некорректный путь: «$rawPath».")
            }
            if (!templateFile.isFile) {
                return ToolResult(false, "Файл шаблона не найден: ${templateFile.absolutePath}")
            }
            DocumentSupport.readFileText(templateFile)
                ?: return ToolResult(false, "Не удалось прочитать шаблон как текст: ${templateFile.absolutePath}")
        } else {
            (arguments["template"] as? JsonPrimitive)?.content
                ?: return ToolResult(false, "Не указан шаблон (template).")
        }
        if (template.isBlank()) {
            return ToolResult(false, "Шаблон пуст.")
        }

        val valuesJson = (arguments["values"] as? JsonPrimitive)?.content
            ?: return ToolResult(false, "Не указаны значения (values) — JSON-объект ключ→значение.")
        val values = try {
            TemplateRenderer.parseValues(valuesJson)
        } catch (e: IllegalArgumentException) {
            return ToolResult(false, "values: ${e.message}")
        }

        val rendered = TemplateRenderer.render(template, values)
        if (rendered.text.isBlank()) {
            return ToolResult(false, "После подстановки текст пуст: нечего записывать в PDF.")
        }

        val lines = MarkdownPdfParser.parse(rendered.text)
        PdfTextLayout.blankError(lines)?.let { return ToolResult(false, it) }

        val title = io.stringArgument(arguments, "title")
        return output.write(
            arguments = arguments,
            lines = lines,
            title = title,
            errorPrefix = "Ошибка при создании PDF из шаблона",
            successMessage = { file, expectedPages, backupNote ->
                val warnings = if (rendered.missing.isEmpty()) {
                    ""
                } else {
                    "\nБез значения (оставлены как есть): " +
                        rendered.missing.joinToString(", ") { "{{$it}}" }
                }
                "Создан PDF из шаблона: ${file.absolutePath}\n" +
                    "Страниц: $expectedPages\n" +
                    "Подставлено значений: ${rendered.applied.size}" +
                    warnings +
                    "\nРазмер: ${DocumentSupport.formatBytes(file.length())}" +
                    if (backupNote != null) "\n$backupNote" else ""
            }
        )
    }
}
