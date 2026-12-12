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

    @Test
    fun supportsShortAcademicTermsAndSuperscriptNotation() {
        val chunk = chunk(
            "academic",
            "AI supports GDP analysis. Variables x and y are used in R²."
        )

        assertEquals("academic", LocalChunkRetriever.search(listOf(chunk), "GDP").single().id)
        assertEquals("academic", LocalChunkRetriever.search(listOf(chunk), "x").single().id)
        assertEquals("academic", LocalChunkRetriever.search(listOf(chunk), "R²").single().id)
    }

    @Test
    fun repeatedQueryTermsAreNotRequiredButRepeatedChunkTermsAffectRanking() {
        val repeated = chunk("repeated", "price price price price")
        val single = chunk("single", "price")

        val results = LocalChunkRetriever.search(
            listOf(single, repeated),
            "price",
            2,
        )

        assertEquals("repeated", results.first().id)
    }


    @Test
    fun expandsEconomicsAbbreviationsToTheirFullTerms() {
        val notes = chunk(
            "economics",
            "Price elasticity of demand measures responsiveness. " +
                "Marginal revenue is the additional revenue. " +
                "Gross domestic product measures output."
        )

        assertEquals("economics", LocalChunkRetriever.search(listOf(notes), "PED").single().id)
        assertEquals("economics", LocalChunkRetriever.search(listOf(notes), "MR").single().id)
        assertEquals("economics", LocalChunkRetriever.search(listOf(notes), "GDP").single().id)
    }

    @Test
    fun recognizesGreekLettersAndMathematicalNotation() {
        val notes = chunk(
            "math",
            "The change in quantity is ΔQ. Alpha is written as α. " +
                "The expression x² ≤ 9 has a square root."
        )

        assertEquals("math", LocalChunkRetriever.search(listOf(notes), "ΔQ").single().id)
        assertEquals("math", LocalChunkRetriever.search(listOf(notes), "alpha").single().id)
        assertEquals("math", LocalChunkRetriever.search(listOf(notes), "x²").single().id)
        assertEquals("math", LocalChunkRetriever.search(listOf(notes), "≤").single().id)
    }

    @Test
    fun routesMathematicalSymbolsToLexicalSearch() {
        assertTrue(LocalChunkRetriever.requiresLexicalSearch("P=MC"))
        assertTrue(LocalChunkRetriever.requiresLexicalSearch("ΔQ"))
        assertTrue(LocalChunkRetriever.requiresLexicalSearch("x²"))
        assertTrue(!LocalChunkRetriever.requiresLexicalSearch("price elasticity"))
    }
}
