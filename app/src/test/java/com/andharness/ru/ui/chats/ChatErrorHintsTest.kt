package com.andharness.ru.ui.chats

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ChatErrorHintsTest {

    @Test
    fun `model not found error offers the provider fix`() {
        val message = """Не получилось. Ошибка API (404): {"error": {"message": "The model """ +
            """'LLM_LOCAL_SERVER' does not exist", "type": "invalid_request_error"}}"""
        assertTrue(ChatErrorHints.shouldOfferProviderFix(message))
    }

    @Test
    fun `unauthorized error offers the provider fix`() {
        assertTrue(
            ChatErrorHints.shouldOfferProviderFix(
                "Не получилось. Ошибка API (401): Unauthorized — проверьте API-ключ."
            )
        )
    }

    @Test
    fun `ordinary answers that mention errors are not flagged`() {
        assertFalse(
            ChatErrorHints.shouldOfferProviderFix(
                "Готово: я проверил API и нашёл в логах ошибку 404, но это была страница сайта."
            )
        )
    }

    @Test
    fun `short non-api answers are not flagged`() {
        assertFalse(ChatErrorHints.shouldOfferProviderFix("Привет! Чем помочь?"))
    }
}
