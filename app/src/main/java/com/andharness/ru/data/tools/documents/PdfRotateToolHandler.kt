package com.andharness.ru.data.tools.documents

import com.andharness.ru.domain.agent.ToolResult
import com.andharness.ru.domain.documents.PdfToolOptions
import com.andharness.ru.domain.tools.ToolHandler
import kotlinx.serialization.json.JsonObject

/**
 * `pdf_rotate`: rotates pages by 90/180/270 degrees, writing a NEW PDF. All pages are rotated
 * unless a 1-based `pages` range (`3` or `1-3`) is given. Rotation is added to each page's existing
 * `/Rotate` value and normalised into `0/90/180/270` (PDF `/Rotate` is clockwise). The source is
 * only read; the result is written to a temp file, re-opened to prove the page count is unchanged,
 * and only then swapped in (shared safe-rewrite pipeline: [PdfPageRewrite]).
 *
 * References:
 * - PdfBox-Android `PDDocument` / `PDPage.getRotation` / `setRotation` —
 *   https://github.com/TomRoush/PdfBox-Android
 * - Apache PDFBox `PDPage` — https://pdfbox.apache.org/docs/2.0.27/javadocs/org/apache/pdfbox/pdmodel/PDPage.html
 */
internal class PdfRotateToolHandler(
    private val io: DocumentToolIo,
) : ToolHandler {
    override val name = "pdf_rotate"

    override suspend fun execute(arguments: JsonObject): ToolResult {
        return try {
            val rawSource = io.stringArgument(arguments, "source")
                ?: return ToolResult(false, "Не указан исходный PDF (source).")
            val rawDestination = io.stringArgument(arguments, "destination")
                ?: return ToolResult(false, "Путь к создаваемому файлу не указан (destination).")
            val rawAngle = io.stringArgument(arguments, "angle")
            val angle = PdfToolOptions.rotationDegrees(rawAngle)
                ?: return ToolResult(
                    false,
                    "Некорректный угол поворота «${rawAngle ?: ""}»: допускаются 90, 180, 270 " +
                        "(или 0)."
                )
            val overwrite = io.booleanArgument(arguments, "overwrite")

            PdfPageRewrite.run(
                io = io,
                rawSource = rawSource,
                rawDestination = rawDestination,
                overwrite = overwrite,
                rawPages = io.stringArgument(arguments, "pages"),
                transformErrorPrefix = "Не удалось повернуть страницы",
                transform = { document, range, _ ->
                    for (pageNumber in range) {
                        val page = document.getPage(pageNumber - 1)
                        val rotated = ((page.rotation + angle) % 360 + 360) % 360
                        page.rotation = rotated
                    }
                },
                successMessage = { file, range, source, backupNote ->
                    "Повёрнут PDF: ${file.absolutePath}\n" +
                        "Поворот: +${angle}°\n" +
                        "Страницы: ${range.first}-${range.last} из ${source.pages}\n" +
                        "Размер: ${DocumentSupport.formatBytes(file.length())}" +
                        if (backupNote != null) "\n$backupNote" else ""
                }
            )
        } catch (e: Exception) {
            ToolResult(false, "Ошибка при повороте PDF: ${e.message}")
        }
    }
}
