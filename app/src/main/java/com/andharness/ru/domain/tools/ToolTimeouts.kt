package com.andharness.ru.domain.tools

/**
 * Per-tool hard timeouts for ONE tool call.
 *
 * A single flat 4-minute cap (the old `TOOL_EXEC_TIMEOUT_MS`) was both too generous for trivial
 * reads (a hung `files_read` kept the chat busy for 4 minutes) and too short for legitimately long
 * media/document work (video compression, audio transcription, cloud OCR, long SSH commands).
 * The timeout is now chosen by tool family:
 * - quick reads get a short cap so a lost callback fails fast and the model can retry;
 * - the default stays at 4 minutes;
 * - long media/document/network jobs get 10 minutes.
 *
 * Long tools also announce their own progress inside the handler; the cap only protects the turn
 * from a genuinely stuck call. The run watchdog and the permission gate are independent bounds.
 */
object ToolTimeouts {

    /** Default cap for any tool without a specific entry. */
    const val DEFAULT_MS: Long = 240_000L

    /** Fast local reads: fail quickly instead of holding the turn for minutes. */
    const val FAST_READ_MS: Long = 60_000L

    /** Legitimately long jobs: media transcode, OCR, archives, remote SSH/repo commands. */
    const val LONG_JOB_MS: Long = 600_000L

    private val FAST_READS: Set<String> = setOf(
        "files_read", "files_list", "files_stat", "files_mime", "files_hash",
        "device_info", "memory_search", "memory_list", "settings_system_get",
        "settings_secure_get", "settings_global_get", "settings_known_keys",
        "brightness_get", "volume_get", "network_info", "wifi_info", "sensor_list",
        "app_list", "app_is_installed", "app_package_info", "call_log", "note_list",
        "todo_list", "schedule_list", "chat_list", "chat_search",
    )

    private val LONG_PREFIXES: List<String> = listOf(
        "video_", "audio_", "recordings_", "recording_", "pdf_", "image_", "doc_", "docx_",
        "xlsx_", "pptx_", "odp_", "office_", "files_7z_", "files_rar_", "files_zip",
        "files_unzip", "files_tar_", "files_gzip", "files_gunzip", "files_split", "files_join",
        "ssh_exec", "ssh_sftp_", "repo_", "download_file", "web_download", "ocr_image",
    )

    /** Specific long jobs that do not share a prefix with the families above. */
    private val LONG_TOOLS: Set<String> = setOf(
        "files_copy", "files_move", "files_duplicates", "files_dir_size",
        "speech_to_text", "video_compress", "media_scan", "rag_index",
    )

    /** Timeout for one call of [toolName] in milliseconds. */
    fun timeoutMs(toolName: String): Long = when {
        toolName in FAST_READS -> FAST_READ_MS
        toolName in LONG_TOOLS -> LONG_JOB_MS
        LONG_PREFIXES.any { toolName.startsWith(it) } -> LONG_JOB_MS
        else -> DEFAULT_MS
    }

    /** Human-readable seconds for an honest timeout message. */
    fun timeoutSeconds(toolName: String): Long = timeoutMs(toolName) / 1000L
}
