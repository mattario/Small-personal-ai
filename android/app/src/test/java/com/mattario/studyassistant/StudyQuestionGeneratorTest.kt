package com.mattario.studyassistant

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StudyQuestionGeneratorTest {
    @Test
    fun generatesAQuestionWithASourceAnswer() {
        val chunk = DocumentChunk(
            id = "chunk",
            documentId = "document",
            documentName = "Economics.pdf",
            pageStart = 4,
            pageEnd = 4,
            content = "Elasticity measures how demand responds to price changes.",
        )

        val questions = StudyQuestionGenerator.generate("elasticity", listOf(chunk), 4)

        assertEquals(1, questions.size)
        assertTrue(questions[0].prompt.contains("________"))
        assertFalse(questions[0].answer.isBlank())
        assertEquals(4, questions[0].pageStart)
    }

    @Test
    fun avoidsCreatingAQuestionWithoutAUsableCandidate() {
        val chunk = DocumentChunk(
            id = "chunk",
            documentId = "document",
            documentName = "Notes.txt",
            pageStart = 1,
            pageEnd = 1,
            content = "This is a short sentence.",
        )

        assertTrue(StudyQuestionGenerator.generate("", listOf(chunk), 4).isEmpty())
    }
}
