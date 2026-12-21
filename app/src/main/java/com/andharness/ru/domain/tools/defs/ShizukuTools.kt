package com.andharness.ru.domain.tools.defs

import com.andharness.ru.domain.tools.Tool
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject

// ---- optional Shizuku bridge (ADB shell through the Shizuku app) ----
internal object ShizukuTools {
    fun defs(): List<Tool> = listOf(
        Tool(
            name = "shizuku_status",
            description = "Показать честный статус моста Shizuku: запущена ли служба Shizuku, выдано ли " +
                "Мехе разрешение и какая версия Shizuku. Ничего не меняет и не требует разрешений.",
            parameters = buildJsonObject { put("type", "object") },
        ),
        Tool(
            name = "shizuku_shell",
            description = "Выполнить shell-команду с правами ADB (shell) через необязательный мост Shizuku " +
                "(если установлен Shizuku и выдано разрешение). Открывает то, что обычным приложениям " +
                "недоступно: авиарежим, мобильные данные, точка доступа, force-stop, выдача разрешений, " +
                "запись secure/global настроек. Возвращает код выхода, stdout и stderr. Без Shizuku честно " +
                "объясняет, что установить и запустить. Требует разрешения Shizuku (запрашивается диалогом).",
            dangerous = true,
            parameters = buildJsonObject {
                put("type", "object")
                putJsonObject("properties") {
                    putJsonObject("command") {
                        put("type", "string")
                        put("description", "Shell-команда, например «settings get global airplane_mode_on» или «pm list packages -3»")
                    }
                    putJsonObject("timeout_sec") {
                        put("type", "string")
                        put("description", "Таймаут в секундах (1–600, по умолчанию 60)")
                    }
                }
                putJsonArray("required") { add(JsonPrimitive("command")) }
            },
        ),
    )
}
