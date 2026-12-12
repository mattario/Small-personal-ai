package com.mattario.studyassistant

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LocalChunkRetrieverTest {
    private fun chunk(id: String, text: String) = DocumentChunk(
        id = id,
        documentId = "document",
        documentName = "Notes.txt",
        pageStart = 1,
        pageEnd = 1,
        content = text,
    )

    @Test
    fun ranksChunksByDistinctQueryTermCoverage() {
        val complete = chunk("complete", "Price elasticity measures price responsiveness.")
        val partial = chunk("partial", "Price changes influence demand.")

        val results = LocalChunkRetriever.search(listOf(partial, complete), "price elasticity", 2)

        assertEquals("complete", results.first().id)
        assertTrue(results.contains(partial))
    }

    @Test
    fun matchesWholeTermsAndReturnsNoResultForEmptyQueries() {
        val chart = chunk("chart", "A chart shows the data.")

        assertTrue(LocalChunkRetriever.search(listOf(chart), "art").isEmpty())
        assertTrue(LocalChunkRetriever.search(listOf(chart), "!!!").isEmpty())
    }
}
