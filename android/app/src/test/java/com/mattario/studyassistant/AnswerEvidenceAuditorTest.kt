package com.mattario.studyassistant

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AnswerEvidenceAuditorTest {
    private val source = DocumentChunk(
        id = "chunk",
        documentId = "document",
        documentName = "Economics.pdf",
        pageStart = 12,
        pageEnd = 12,
        content = "Price elasticity measures how demand responds to changes in price.",
    )

    @Test
    fun reportsPossibleLexicalMatchesWithPageReference() {
        val result = AnswerEvidenceAuditor.audit(
            "Price elasticity measures how demand responds to changes in price [1].",
            listOf(source),
        )

        assertEquals("lexical_matches_found", result.status)
        assertEquals("Economics.pdf", result.claims.single().matches.single().documentName)
        assertEquals(12, result.claims.single().matches.single().pageStart)
        assertTrue(result.claims.single().matches.single().sharedTerms.contains("elasticity"))
        assertTrue(result.claims.single().matches.single().excerpt.contains("Price elasticity"))
    }

    @Test
    fun doesNotClaimSupportWhenNoTermsOverlap() {
        val result = AnswerEvidenceAuditor.audit(
            "Photosynthesis converts sunlight into chemical energy in green plants.",
            listOf(source),
        )

        assertEquals("no_lexical_matches", result.status)
        assertTrue(result.claims.single().matches.isEmpty())
    }

    @Test
    fun distinguishesNoRetrievedEvidenceFromNoOverlap() {
        val result = AnswerEvidenceAuditor.audit(
            "A complete answer contains several factual words.",
            emptyList(),
        )

        assertEquals("no_evidence", result.status)
        assertTrue(result.claims.isEmpty())
    }

    @Test
    fun reportsWhenAnswerHasNoAssessableClaims() {
        val result = AnswerEvidenceAuditor.audit("I don't know.", listOf(source))

        assertEquals("no_assessable_claims", result.status)
    }
}
