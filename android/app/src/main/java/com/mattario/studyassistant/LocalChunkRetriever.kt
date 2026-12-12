package com.mattario.studyassistant

import kotlin.math.ln

internal object LocalChunkRetriever {
    fun search(chunks: List<DocumentChunk>, query: String, limit: Int = 4): List<DocumentChunk> {
        val queryTerms = terms(query).distinct()
        if (queryTerms.isEmpty() || chunks.isEmpty()) return emptyList()

        val indexedChunks = chunks.map { chunk ->
            chunk to terms(chunk.content).groupingBy { it }.eachCount()
        }

        val inverseFrequencies = queryTerms.associateWith { term ->
            ln((indexedChunks.size + 1.0) /
                (indexedChunks.count { term in it.second } + 1.0)) + 1.0
        }

        val totalWeight = inverseFrequencies.values.sum().coerceAtLeast(1e-9)

        return indexedChunks.mapIndexedNotNull { index, (chunk, frequencies) ->
            val matched = queryTerms.filter { it in frequencies }
            if (matched.isEmpty()) {
                null
            } else {
                val score = matched.sumOf { term ->
                    val frequency = frequencies.getValue(term)
                    inverseFrequencies.getValue(term) * (1.0 + ln(frequency.toDouble()))
                } / totalWeight

                Triple(index, chunk, score)
            }
        }.sortedWith(
            compareByDescending<Triple<Int, DocumentChunk, Double>> { it.third }
                .thenBy { it.first },
        ).take(limit.coerceIn(1, 8)).map { it.second }
    }

    internal fun searchTerms(text: String): List<String> = terms(text).distinct()

    private fun terms(text: String): List<String> =
        text.lowercase()
            .replace("²", "2")
            .replace("³", "3")
            .replace("¹", "1")
            .split(Regex("[^\\p{L}\\p{N}]+"))
            .filter { it.isNotBlank() }
}
