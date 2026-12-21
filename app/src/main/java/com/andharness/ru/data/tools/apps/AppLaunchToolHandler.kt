package com.andharness.ru.data.tools.apps

import android.content.Context
import android.content.Intent
import com.andharness.ru.domain.agent.ToolResult
import com.andharness.ru.domain.tools.ToolHandler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/**
 * `app_launch`: launches an application's front-door activity by package name OR by the name the
 * user sees on the launcher. A fuzzy name ("ютуб", "telegram") resolves against launchable apps;
 * an ambiguous result returns the candidates instead of guessing and launching the wrong app.
 */
internal class AppLaunchToolHandler(
    private val context: Context,
) : ToolHandler {

    override val name = "app_launch"

    /** One launchable app: package + user-visible label. */
    private data class Launchable(val pkg: String, val label: String)

    override suspend fun execute(arguments: JsonObject): ToolResult = withContext(Dispatchers.IO) {
        try {
            val pkgArg = (arguments["package"] as? JsonPrimitive)?.content?.trim().orEmpty()
            val nameArg = (arguments["name"] as? JsonPrimitive)?.content?.trim().orEmpty()
            if (pkgArg.isEmpty() && nameArg.isEmpty()) {
                return@withContext ToolResult(false, "Укажите package или name приложения.")
            }
            val pkg = if (pkgArg.isNotEmpty()) {
                pkgArg
            } else {
                when (val resolved = resolveByName(nameArg)) {
                    is NameResolution.Found -> resolved.pkg
                    is NameResolution.Ambiguous -> return@withContext ToolResult(
                        false,
                        "Название «$nameArg» подходит нескольким приложениям: " +
                            resolved.candidates.joinToString(", ") { "${it.label} (${it.pkg})" } +
                            ". Уточни name или укажи package — ничего не запущено."
                    )
                    is NameResolution.NotFound -> return@withContext ToolResult(
                        false,
                        "Приложение «$nameArg» не найдено среди запускаемых. " +
                            "Список установленных — app_list; можно передать package напрямую."
                    )
                }
            }
            val intent = context.packageManager.getLaunchIntentForPackage(pkg)
            if (intent == null) {
                return@withContext ToolResult(false, "Не найден запускаемый компонент для $pkg")
            }
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            ToolResult(true, "Запущено: $pkg")
        } catch (e: Exception) {
            ToolResult(false, "Ошибка: ${e.message}")
        }
    }

    private sealed interface NameResolution {
        data class Found(val pkg: String) : NameResolution
        data class Ambiguous(val candidates: List<Launchable>) : NameResolution
        data object NotFound : NameResolution
    }

    /** Resolves a user-visible app name: exact label wins, otherwise a case-insensitive substring. */
    private fun resolveByName(raw: String): NameResolution {
        val query = raw.trim().lowercase().replace('ё', 'е')
        if (query.isEmpty()) return NameResolution.NotFound
        val pm = context.packageManager
        // Direct package typed into `name` is accepted too.
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val launchable = runCatching {
            pm.queryIntentActivities(intent, 0)
                .mapNotNull { info ->
                    val pkg = info.activityInfo?.packageName ?: return@mapNotNull null
                    val label = runCatching { info.loadLabel(pm).toString() }.getOrDefault(pkg)
                    Launchable(pkg, label)
                }
                .distinctBy { it.pkg }
        }.getOrDefault(emptyList())
        if (launchable.isEmpty() && pm.getLaunchIntentForPackage(raw.trim()) != null) {
            return NameResolution.Found(raw.trim())
        }
        fun norm(value: String) = value.lowercase().replace('ё', 'е')
        val exact = launchable.filter { norm(it.label) == query }
        val candidates = when {
            exact.isNotEmpty() -> exact
            else -> launchable.filter { norm(it.label).contains(query) }
        }
        return when (candidates.size) {
            0 -> NameResolution.NotFound
            1 -> NameResolution.Found(candidates.first().pkg)
            else -> NameResolution.Ambiguous(candidates.take(8))
        }
    }
}
