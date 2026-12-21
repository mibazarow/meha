package com.andharness.ru.domain.ui

/**
 * Pure comparison of two compact screen snapshots taken right before and after a UI action.
 *
 * A gesture succeeding only means the system dispatched it — not that the app reacted (the target
 * may be disabled, covered, or the tap may have missed). Reporting whether the foreground package
 * or the visible labels actually changed lets the model notice a no-op immediately instead of
 * assuming success and building on it.
 */
object UiActionVerifier {

    /** Compact fingerprint of what is on screen: foreground package + visible labels. */
    data class Snapshot(val packageName: String, val labels: Set<String>)

    /**
     * Human-readable verdict: which package is now in front and how many visible labels appeared
     * or disappeared, or an explicit "screen did not change" warning when nothing moved.
     */
    fun describeChange(before: Snapshot, after: Snapshot): String {
        val added = after.labels - before.labels
        val removed = before.labels - after.labels
        val packageChanged = before.packageName != after.packageName
        if (!packageChanged && added.isEmpty() && removed.isEmpty()) {
            return "Экран не изменился — возможно, промах, элемент неактивен или изменение ещё не отрисовано. " +
                "Сними ui_tree/скриншот, прежде чем продолжать."
        }
        val parts = ArrayList<String>()
        if (packageChanged) parts += "активное окно: ${after.packageName.ifBlank { "неизвестно" }}"
        if (added.isNotEmpty() || removed.isNotEmpty()) {
            val addedText = added.take(3).joinToString(", ") { "«${it.take(40)}»" }
            val removedText = removed.take(3).joinToString(", ") { "«${it.take(40)}»" }
            parts += buildString {
                append("экран изменился: +${added.size} / -${removed.size} элементов")
                if (added.isNotEmpty()) append("; появилось: $addedText")
                if (removed.isNotEmpty()) append("; исчезло: $removedText")
            }
        }
        return "После действия: " + parts.joinToString("; ") + "."
    }
}
