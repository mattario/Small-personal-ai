package com.mattario.studyassistant

import kotlin.math.ln

internal object LocalChunkRetriever {
    fun search(chunks: List<DocumentChunk>, query: String, limit: Int = 4): List<DocumentChunk> {
        val queryTerms = terms(query)
        if (queryTerms.isEmpty()) return emptyList()

        val indexedChunks = chunks.map { it to terms(it.content).toSet() }
        val inverseFrequencies = queryTerms.associateWith { term ->
            ln((indexedChunks.size + 1.0) / (indexedChunks.count { term in it.second } + 1.0)) + 1.0
        }
        val totalWeight = inverseFrequencies.values.sum()
        return indexedChunks.mapIndexedNotNull { index, (chunk, chunkTerms) ->
            val matched = queryTerms.filter { it in chunkTerms }
            if (matched.isEmpty()) null
            else {
                val score = matched.sumOf { inverseFrequencies.getValue(it) } / totalWeight
                Triple(index, chunk, score)
            }
        }.sortedWith(
            compareByDescending<Triple<Int, DocumentChunk, Double>> { it.third }
                .thenBy { it.first },
        ).take(limit.coerceIn(1, 8)).map { it.second }
    }

    private fun terms(text: String): List<String> =
        text.lowercase()
            .split(Regex("[^\\p{L}\\p{N}]+"))
            .filter { it.length >= 3 }
            .distinct()
}
