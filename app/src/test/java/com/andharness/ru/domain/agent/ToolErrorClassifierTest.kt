package com.andharness.ru.domain.agent

import com.andharness.ru.data.agent.ToolOutputLimiter
import com.andharness.ru.data.agent.WorkingHistoryCompactor
import com.andharness.ru.domain.tools.ToolConcurrency
import com.andharness.ru.domain.tools.ToolTimeouts
import com.andharness.ru.data.agent.ToolOutputStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

/** Typed errors, concurrency/timeout policy and in-loop context folding — all pure JVM. */
class ToolErrorClassifierTest {

    @Test
    fun classifiesPermissionTimeoutArgsAndNetwork() {
        assertEquals(
            ToolErrorClassifier.KIND_PERMISSION,
            ToolErrorClassifier.classify("files_read", "PERMISSION_REQUIRED:android.permission.READ_SMS").kind
        )
        val timeout = ToolErrorClassifier.classify("video_compress", "Инструмент «x» не завершился за 600 секунд")
        assertEquals(ToolErrorClassifier.KIND_TIMEOUT, timeout.kind)
        assertFalse(timeout.retryable)
        val args = ToolErrorClassifier.classify("files_write", "Ошибка аргументов: не хватает обязательного параметра «path».")
        assertEquals(ToolErrorClassifier.KIND_INVALID_ARGS, args.kind)
        val network = ToolErrorClassifier.classify("web_fetch", "Не удалось подключиться к серверу")
        assertEquals(ToolErrorClassifier.KIND_NETWORK, network.kind)
        assertTrue(network.retryable)
        val unsupported = ToolErrorClassifier.classify("ussd_request", "USSD не поддерживается устройством")
        assertEquals(ToolErrorClassifier.KIND_UNSUPPORTED, unsupported.kind)
        val notFound = ToolErrorClassifier.classify("files_read", "Файл не найден")
        assertEquals(ToolErrorClassifier.KIND_NOT_FOUND, notFound.kind)
        assertFalse(notFound.retryable)
    }

    @Test
    fun networkToolFamilyFallsBackToRetryableNetworkKind() {
        val issue = ToolErrorClassifier.classify("web_search", "Неожиданный сбой")
        assertEquals(ToolErrorClassifier.KIND_NETWORK, issue.kind)
        assertTrue(issue.retryable)
    }

    @Test
    fun detailedEnvelopeKeepsExitCodeParseableAndPlainWrapUnchanged() {
        val issue = ToolErrorClassifier.Issue(ToolErrorClassifier.KIND_NETWORK, retryable = true)
        val detailed = ToolResultEnvelope.wrapDetailed(false, "нет связи", issue)
        assertTrue(detailed.startsWith("exit 1 kind=network retryable=yes\n"))
        val (code, body) = ToolResultEnvelope.splitExit(detailed)
        assertEquals(1, code)
        assertEquals("нет связи", body)
        assertEquals("exit 0\nок", ToolResultEnvelope.wrapDetailed(true, "ок", issue))
        val longFailure = ToolResultEnvelope.wrapDetailed(false, "ошибка\n" + "x".repeat(40_000), issue)
        assertTrue(ToolOutputLimiter.limit(longFailure, "/tmp/full.txt").contains("/tmp/full.txt"))
    }

    @Test
    fun concurrencyAllowlistIsStrictAndFilesNeedPermission() {
        assertTrue(ToolConcurrency.canRunBatchInParallel(listOf("memory_search", "device_info")))
        assertFalse(ToolConcurrency.canRunBatchInParallel(listOf("memory_search")))
        assertFalse(ToolConcurrency.canRunBatchInParallel(listOf("memory_search", "sms_send")))
        assertFalse(ToolConcurrency.isReadOnly("files_read", filesAllowed = false))
        assertTrue(ToolConcurrency.isReadOnly("files_read", filesAllowed = true))
    }

    @Test
    fun timeoutsDifferByToolFamily() {
        assertEquals(ToolTimeouts.DEFAULT_MS, ToolTimeouts.timeoutMs("sms_send"))
        assertEquals(ToolTimeouts.FAST_READ_MS, ToolTimeouts.timeoutMs("files_read"))
        assertEquals(ToolTimeouts.LONG_JOB_MS, ToolTimeouts.timeoutMs("video_compress"))
        assertEquals(ToolTimeouts.LONG_JOB_MS, ToolTimeouts.timeoutMs("ssh_exec"))
    }

    @Test
    fun compactorFoldsOldToolResultsButKeepsEnvelopeAndTail() {
        val big = "x".repeat(4000)
        val messages = listOf(
            LlmMessage("system", "sys"),
            LlmMessage("user", "найди файл"),
            LlmMessage("assistant", content = null, toolCalls = listOf(LlmToolCall("id1", "files_read", "{}"))),
            LlmMessage("tool", ToolResultEnvelope.wrap(true, big), toolCallId = "id1"),
            LlmMessage("user", "дальше"),
            LlmMessage("assistant", "последний ответ")
        )
        val result = WorkingHistoryCompactor.compact(messages, budgetTokens = 400, keepRecent = 2)
        assertTrue(result.compacted)
        val folded = result.messages[3].content.orEmpty()
        assertTrue("envelope must survive folding", folded.startsWith("exit 0\n"))
        assertTrue("folded result must be short", folded.length < 400)
        assertEquals("tail must stay verbatim", "последний ответ", result.messages.last().content)
        assertEquals("tool-call link must survive", "id1", result.messages[3].toolCallId)
        assertTrue(result.afterTokens < result.beforeTokens)
    }

    @Test
    fun compactorLeavesSmallHistoryUntouched() {
        val messages = listOf(LlmMessage("system", "sys"), LlmMessage("user", "привет"))
        val result = WorkingHistoryCompactor.compact(messages, budgetTokens = 10_000)
        assertFalse(result.compacted)
        assertEquals(messages, result.messages)
    }

    @Test
    fun outputStoreWritesFullTextAndPrunesOldFiles() {
        val root = Files.createTempDirectory("meha_out_store").toFile()
        try {
            var last: String? = null
            for (i in 0 until ToolOutputStore.MAX_FILES + 3) {
                last = ToolOutputStore.save(root, "files_read", "line $i\n".repeat(10), nowMs = 1000L + i)
                assertNotNull(last)
            }
            val saved = File(last!!)
            assertTrue(saved.isFile)
            assertTrue(saved.readText().contains("line ${ToolOutputStore.MAX_FILES + 2}"))
            val files = File(root, ToolOutputStore.DIR_NAME).listFiles()?.size ?: 0
            assertTrue("old dumps must be pruned", files <= ToolOutputStore.MAX_FILES)
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun outputStoreReturnsNullOnUnwritableRoot() {
        val file = File(Files.createTempFile("meha_not_dir", ".txt").toUri())
        try {
            assertNull(ToolOutputStore.save(file, "x", "data", nowMs = 1L))
        } finally {
            file.delete()
        }
    }
}
