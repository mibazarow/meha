package com.andharness.ru.domain.tools

/**
 * Which tools may run CONCURRENTLY inside one model batch.
 *
 * A batch of several `tool_calls` from the model used to execute strictly one by one. Independent
 * read-only lookups (file/stat/memory/settings/network reads) do not touch the UI and do not race
 * each other, so they can run in parallel and the turn becomes noticeably faster. Everything that
 * touches the screen, mutates state, changes system settings, or may prompt for a permission stays
 * strictly sequential — those must observe each other's effects in order.
 *
 * The set is a curated ALLOWLIST: a tool is only parallelized when it is known to be a pure read
 * that can never return a `PERMISSION_REQUIRED` prompt (a user prompt inside a parallel batch would
 * be ambiguous). File tools additionally require all-files access to be held — see
 * [canRunBatchInParallel].
 */
object ToolConcurrency {

    /** Hard cap on how many calls of one batch run at the same time. */
    const val MAX_PARALLEL = 4

    /** Pure read-only tools that never prompt for a permission and never mutate state. */
    val READ_ONLY: Set<String> = setOf(
        // Device / system reads (no runtime permission, no special access).
        "device_info", "battery_detail", "battery_optimization_status", "network_info",
        "wifi_info", "storage_volumes", "thermal_status", "power_guard_status",
        "power_saver_get", "device_idle_get", "sensor_list", "health_sensors_list",
        "settings_system_get", "settings_secure_get", "settings_global_get",
        "settings_known_keys", "brightness_get", "volume_get", "dnd_status",
        "usb_list", "usb_info", "esim_status",
        // App / memory / personal base reads (local DB or package-manager lookups).
        "app_list", "app_is_installed", "app_package_info", "app_permissions", "app_activities",
        "app_services", "app_receivers", "app_details", "app_usage", "app_data_usage",
        "memory_search", "memory_list", "device_facts_get", "device_facts_list",
        "person_find", "person_get", "person_brief", "chat_list", "chat_search",
        "schedule_list", "note_list", "todo_list", "objective_list", "objective_get",
        "recordings_list", "transcript_search", "transcript_get", "message_search",
        // Network reads (classified read-only inside their own handlers).
        "web_fetch", "web_search", "ping", "dns_lookup",
        // RAG / memory recall.
        "rag_query", "device_search",
    )

    /** File reads: parallelizable only while all-files access is actually granted. */
    val FILE_READS: Set<String> = setOf(
        "files_read", "files_list", "files_search", "files_stat", "files_grep",
        "files_dir_size", "files_duplicates", "files_hash", "files_compare", "files_mime",
        "files_zip_list", "files_trash_list",
    )

    /** True when [name] is a pure read-only tool (file reads only with [filesAllowed]). */
    fun isReadOnly(name: String, filesAllowed: Boolean = false): Boolean =
        name in READ_ONLY || (filesAllowed && name in FILE_READS)

    /**
     * True when a whole batch may take the parallel path: at least two calls and every call is a
     * pure read-only tool that cannot trigger a permission prompt. A single call (or a mixed batch)
     * keeps the sequential semantics.
     */
    fun canRunBatchInParallel(names: List<String>, filesAllowed: Boolean = false): Boolean =
        names.size >= 2 && names.all { isReadOnly(it, filesAllowed) }
}
