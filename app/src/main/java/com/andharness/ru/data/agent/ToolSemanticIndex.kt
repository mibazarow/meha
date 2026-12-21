package com.andharness.ru.data.agent

import com.andharness.ru.data.embedding.ChatTextEmbedder
import com.andharness.ru.domain.agent.LlmTool
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.sqrt

/**
 * Semantic (embedding) companion to the lexical BM25 tool retriever.
 *
 * BM25 over tool names/descriptions handles exact and synonym vocabulary well, but colloquial
 * requests ("сфоткай", "поставь будильник на утро") may share no token with the catalog wording.
 * The app already ships an offline ONNX embedder (`ChatTextEmbedder`, rubert-tiny-turbo) used for
 * semantic memory/chat search; this index reuses the SAME model (no new assets, no network) to
 * score the tool catalog by cosine similarity and add the best semantic matches to the BM25 set.
 *
 * Bounded and failure-safe:
 * - tool vectors are computed once per (tool name + description hash) and cached in memory;
 * - every embed call is wrapped in a short timeout (a cold model must not stall the first turn);
 * - a missing/failed embedder simply returns an empty list — selection degrades to BM25 only.
 */
@Singleton
class ToolSemanticIndex @Inject constructor(
    private val embedder: ChatTextEmbedder,
) {

    private data class Vector(val signature: Int, val values: FloatArray)

    private val vectors = ConcurrentHashMap<String, Vector>()
    private val mutex = Mutex()

    /**
     * Returns up to [limit] tool names semantically closest to [query], best first. Only tools
     * whose cosine similarity is at least [MIN_SIMILARITY] are returned. Never throws.
     */
    suspend fun rank(tools: List<LlmTool>, query: String, limit: Int): List<String> {
        if (tools.isEmpty() || query.isBlank() || limit <= 0) return emptyList()
        return runCatching {
            withTimeoutOrNull(TOTAL_TIMEOUT_MS) {
                val queryVector = embedder.embed(listOf(query)).getOrNull()?.firstOrNull()
                    ?: return@withTimeoutOrNull emptyList()
                val indexed = ensureToolVectors(tools)
                val scored = ArrayList<Pair<String, Float>>()
                for ((name, vector) in indexed) {
                    val similarity = cosine(queryVector, vector)
                    if (similarity >= MIN_SIMILARITY) scored += name to similarity
                }
                scored.sortedByDescending { it.second }.take(limit).map { it.first }
            } ?: emptyList()
        }.getOrDefault(emptyList())
    }

    /** Embeds all tools whose cached vector is missing or stale; keeps existing vectors on failure. */
    private suspend fun ensureToolVectors(tools: List<LlmTool>): List<Pair<String, FloatArray>> =
        mutex.withLock {
            val missing = tools.filter { tool ->
                val cached = vectors[tool.name]
                cached == null || cached.signature != signature(tool)
            }
            if (missing.isNotEmpty()) {
                val embedded = runCatching {
                    embedder.embed(missing.map(::embeddingText))
                }.getOrNull()
                if (embedded != null) {
                    embedded.getOrNull()?.forEachIndexed { index, vector ->
                        val tool = missing[index]
                        if (vector.isNotEmpty()) {
                            vectors[tool.name] = Vector(signature(tool), vector)
                        }
                    }
                }
            }
            tools.mapNotNull { tool -> vectors[tool.name]?.values?.let { tool.name to it } }
        }

    private fun embeddingText(tool: LlmTool): String =
        tool.name.replace('_', ' ') + ": " + tool.description.take(320)

    private fun signature(tool: LlmTool): Int =
        31 * tool.name.hashCode() + tool.description.hashCode()

    private fun cosine(a: FloatArray, b: FloatArray): Float {
        if (a.size != b.size) return 0f
        var dot = 0f
        var na = 0f
        var nb = 0f
        for (i in a.indices) {
            dot += a[i] * b[i]
            na += a[i] * a[i]
            nb += b[i] * b[i]
        }
        val denom = sqrt(na) * sqrt(nb)
        return if (denom <= 1e-6f) 0f else dot / denom
    }

    private companion object {
        const val TOTAL_TIMEOUT_MS = 2_500L
        const val MIN_SIMILARITY = 0.45f
    }
}
