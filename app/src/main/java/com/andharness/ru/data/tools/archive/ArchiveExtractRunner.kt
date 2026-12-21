package com.andharness.ru.data.tools.archive

import com.andharness.ru.domain.agent.ToolResult
import kotlinx.serialization.json.JsonObject
import java.io.File

/** Files extracted and entries skipped by a format-specific extraction loop. */
internal data class ArchiveExtractCounts(val count: Int, val skipped: Int)

/**
 * Shared execution shell of the archive extractors (`files_7z_extract`, `files_rar_extract`):
 * validates the source/destination arguments, lets the caller's [extract] loop unpack into the
 * destination while collecting the files/dirs it created, rolls back exactly those on any failure
 * (including a missing runtime dependency), and formats the same honest result/error messages.
 *
 * [formatLabel] is the user-facing format name ("7z", "RAR") repeated in the error copy.
 */
internal object ArchiveExtractRunner {

    fun run(
        support: ArchiveSupport,
        arguments: JsonObject,
        formatLabel: String,
        extract: (
            source: File,
            destDir: File,
            destCanon: String,
            destPrefix: String,
            createdFiles: MutableList<File>,
            createdDirs: MutableList<File>
        ) -> ArchiveExtractCounts,
    ): ToolResult {
        // Files/dirs this call actually created, so a breach or I/O error can roll back
        // only our own output and never a pre-existing tree.
        val createdFiles = mutableListOf<File>()
        val createdDirs = mutableListOf<File>()
        return try {
            val source = File(support.path(arguments, "source"))
            if (!source.isFile) return ToolResult(false, "Не файл: ${source.name}.")
            val destDir = File(support.path(arguments, "destination"))
            destDir.mkdirs()
            if (!destDir.isDirectory) {
                return ToolResult(
                    false,
                    "Не удалось создать каталог назначения: ${destDir.absolutePath}."
                )
            }
            val destCanon = destDir.canonicalPath
            val destPrefix = destCanon + File.separator

            val counts = extract(source, destDir, destCanon, destPrefix, createdFiles, createdDirs)
            if (counts.count == 0) {
                support.cleanupPartial(createdFiles, createdDirs)
                ToolResult(false, "Архив пуст или не содержит файлов.")
            } else {
                val skippedNote =
                    if (counts.skipped > 0) " Пропущено небезопасных записей: ${counts.skipped}." else ""
                ToolResult(true, "Распаковано ${counts.count} файлов в ${destDir.absolutePath}.$skippedNote")
            }
        } catch (e: Exception) {
            support.cleanupPartial(createdFiles, createdDirs)
            ToolResult(
                false,
                "Ошибка распаковки $formatLabel: ${e.message ?: e::class.simpleName}. " +
                    "Частично распакованные файлы удалены."
            )
        } catch (e: LinkageError) {
            support.cleanupPartial(createdFiles, createdDirs)
            ToolResult(
                false,
                "Ошибка распаковки $formatLabel: отсутствует зависимость среды выполнения " +
                    "(${e.message ?: e::class.simpleName}). Частично распакованные файлы удалены."
            )
        }
    }
}
