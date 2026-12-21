package com.andharness.ru.data.tools.archive

import com.andharness.ru.domain.agent.ToolResult
import com.andharness.ru.domain.tools.ToolHandler
import com.github.junrar.Archive
import kotlinx.serialization.json.JsonObject
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream

/**
 * `files_rar_extract`: extracts a RAR archive into a destination directory (read-only format),
 * guarding against zip/tar-slip, oversized "archive bombs", and rolling back exactly the files/dirs
 * it created on failure (shared shell: [ArchiveExtractRunner]).
 *
 * junrar reference (artifactId com.github.junrar:junrar, read-only RAR extraction):
 * - Archive — https://github.com/junrar/junrar (v7.5.5: Archive(File), getFileHeaders(),
 *   extractFile(FileHeader, OutputStream)); the library can only READ RAR archives, there is no
 *   RAR writer, hence no files_rar_create tool.
 * - FileHeader — https://github.com/junrar/junrar/blob/v7.5.5/src/main/java/com/github/junrar/rarfile/FileHeader.java
 *   (isDirectory / isFileHeader / getFileName() — since 7.2.0 getFileName() already returns the
 *   Unicode name when present, so the deprecated getFileNameW() is intentionally not used; the
 *   getFullUnpackSize() value is the declared uncompressed size).
 */
internal class FilesRarExtractToolHandler(
    private val support: ArchiveSupport,
) : ToolHandler {

    override val name = "files_rar_extract"

    override suspend fun execute(arguments: JsonObject): ToolResult =
        ArchiveExtractRunner.run(support, arguments, formatLabel = "RAR") { source, destDir, destCanon, destPrefix, createdFiles, createdDirs ->
            var count = 0
            var skipped = 0
            var processed = 0
            var declaredBytes = 0L
            // junrar is READ-ONLY: open Archive(File), iterate fileHeaders and stream each
            // file into its destination via extractFile(header, outputStream).
            Archive(source).use { archive ->
                for (header in archive.fileHeaders) {
                    if (processed >= ArchiveLimits.MAX_RAR_ENTRIES) {
                        throw IllegalStateException(
                            "Архив содержит больше ${ArchiveLimits.MAX_RAR_ENTRIES} записей — распаковка прервана."
                        )
                    }
                    processed++
                    // Only real files are extracted; directory and non-file headers are
                    // skipped (never treated as a file to write).
                    if (header.isDirectory || !header.isFileHeader) continue
                    val safeName = support.sanitizeEntryName(header.fileName ?: "")
                    if (safeName == null) {
                        skipped++
                        continue
                    }
                    // Separator-aware containment (zip/tar-slip guard).
                    val out = File(destDir, safeName)
                    require(
                        out.canonicalPath == destCanon ||
                            out.canonicalPath.startsWith(destPrefix)
                    ) { "Недопустимый путь в архиве: ${header.fileName}." }
                    val declared = header.fullUnpackSize
                    if (declared > 0) {
                        declaredBytes += declared
                        if (declaredBytes > ArchiveLimits.MAX_RAR_UNCOMPRESSED_BYTES) {
                            throw IllegalStateException(
                                "Распакованный архив превышает лимит " +
                                    "${ArchiveLimits.MAX_RAR_UNCOMPRESSED_BYTES / (1024 * 1024)} МиБ — распаковка прервана."
                            )
                        }
                    }
                    out.parentFile?.let { support.mkdirsTracked(it, createdDirs) }
                    val existedBefore = out.exists()
                    BufferedOutputStream(
                        FileOutputStream(out),
                        ArchiveLimits.COPY_BUFFER_SIZE
                    ).use { os ->
                        archive.extractFile(header, os)
                    }
                    if (!existedBefore) createdFiles.add(out)
                    count++
                }
            }
            ArchiveExtractCounts(count = count, skipped = skipped)
        }
}
