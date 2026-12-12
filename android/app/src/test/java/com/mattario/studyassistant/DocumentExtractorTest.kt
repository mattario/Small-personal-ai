package com.mattario.studyassistant

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class DocumentExtractorTest {
    @Test
    fun textExtractionProducesNamedPageChunk() {
        val pages = DocumentExtractor.extractText(
            "  Demand equals supply.\n\nThis  is a test.  ".toByteArray(),
        )

        assertEquals(1, pages.size)
        assertEquals(1, pages[0].pageNumber)
        val chunks = DocumentExtractor.chunkPages(pages, "document-id")

        assertEquals(1, chunks.size)
        assertTrue(chunks[0].content.contains("Demand equals supply"))
        assertEquals("document-id", chunks[0].documentId)
    }

    @Test
    fun emptyTextProducesNoIndexedPages() {
        val pages = DocumentExtractor.extractText(" \n\t ".toByteArray())
        assertTrue(pages.isEmpty())
    }

    @Test
    fun docxWithoutDocumentXmlIsRejected() {
        assertThrows(IllegalArgumentException::class.java) {
            DocumentExtractor.extractDocx(byteArrayOf(0x50, 0x4B, 0x03, 0x04))
        }
    }
}
