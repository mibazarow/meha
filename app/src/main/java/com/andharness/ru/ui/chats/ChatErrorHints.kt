package com.andharness.ru.ui.chats

/**
 * Decides whether an assistant answer is a provider/API failure that the user can fix on the
 * provider screen (bad model name, wrong/expired key, unauthorized or not-found response). Only the
 * beginning of the message is inspected, so a normal answer that merely mentions error codes later
 * on does not grow a misleading action button.
 *
 * The app reports provider failures as honest assistant messages ("Не получилось. Ошибка API (404):
 * ... model_not_found ..."), so no extra state is involved — the detection is a pure function and
 * is unit-tested.
 */
internal object ChatErrorHints {

    private const val ScanLength = 160

    fun shouldOfferProviderFix(content: String): Boolean {
        val head = content.take(ScanLength).lowercase()
        val isApiFailure = head.contains("ошибка api") ||
            head.contains("api error") ||
            head.startsWith("не получилось") ||
            head.contains("http 401") ||
            head.contains("http 403") ||
            head.contains("http 404")
        if (!isApiFailure) return false
        return head.contains("model") ||
            head.contains("модел") ||
            head.contains("api key") ||
            head.contains("api-ключ") ||
            head.contains("unauthorized") ||
            head.contains("401") ||
            head.contains("403") ||
            head.contains("404") ||
            head.contains("balance") ||
            head.contains("баланс") ||
            head.contains("limit") ||
            head.contains("лимит")
    }
}
