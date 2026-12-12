package com.mattario.studyassistant

import android.content.Context
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipInputStream

internal data class ExtractedPage(
    val pageNumber: Int,
    val text: String,
)

internal object DocumentExtractor {
    fun extractPdf(context: Context, bytes: ByteArray): List<ExtractedPage> {
        PDFBoxResourceLoader.init(context.applicationContext)
        return PDDocument.load(ByteArrayInputStream(bytes)).use { document ->
            val pages = mutableListOf<ExtractedPage>()
            for (pageNumber in 1..document.numberOfPages) {
                val stripper = PDFTextStripper().apply {
                    startPage = pageNumber
                    endPage = pageNumber
                }
                val text = stripper.getText(document).trim()
                if (text.isNotEmpty()) pages += ExtractedPage(pageNumber, normalize(text))
            }
            pages
        }
    }

    fun extractDocx(bytes: ByteArray): List<ExtractedPage> {
        val xml = ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
            generateSequence { zip.nextEntry }.firstOrNull { it.name == "word/document.xml" }
                ?: throw IllegalArgumentException("The DOCX archive has no word/document.xml part.")
            val output = ByteArrayOutputStream()
            val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
            var totalBytes = 0
            while (true) {
                val count = zip.read(buffer)
                if (count < 0) break
                totalBytes += count
                require(totalBytes <= MAX_DOCX_XML_BYTES) {
                    "The DOCX document contains too much uncompressed text."
                }
                output.write(buffer, 0, count)
            }
            output.toByteArray().toString(Charsets.UTF_8)
        }
        val text = xml
            .replace(Regex("</w:p>"), "\n")
            .replace(Regex("</w:t>|<w:tab[^>]*/>|<w:br[^>]*/>"), " ")
            .replace(Regex("<[^>]+>"), "")
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
        val normalized = normalize(text)
        return if (normalized.isBlank()) emptyList() else listOf(ExtractedPage(1, normalized))
    }

    fun extractText(bytes: ByteArray): List<ExtractedPage> {
        val text = normalize(bytes.toString(Charsets.UTF_8))
        return if (text.isBlank()) emptyList() else listOf(ExtractedPage(1, text))
    }

    fun chunkPages(pages: List<ExtractedPage>, documentId: String): List<DocumentChunk> {
        val chunks = mutableListOf<DocumentChunk>()
        pages.forEach { page ->
            val words = page.text.split(Regex("\\s+")).filter(String::isNotEmpty)
            var start = 0
            while (start < words.size) {
                val end = (start + 180).coerceAtMost(words.size)
                val content = words.subList(start, end).joinToString(" ").trim()
                if (content.isNotEmpty()) {
                    chunks += DocumentChunk(
                        id = java.util.UUID.randomUUID().toString(),
                        documentId = documentId,
                        documentName = "",
                        pageStart = page.pageNumber,
                        pageEnd = page.pageNumber,
                        content = content,
                    )
                }
                if (end == words.size) break
                start = end - 30
            }
        }
        return chunks
    }

    private fun normalize(text: String): String =
        text.replace(Regex("[\\u0000-\\u0008\\u000B\\u000C\\u000E-\\u001F]"), "")
            .replace(Regex("[ \\t]+"), " ")
            .replace(Regex("\\n{3,}"), "\n\n")
            .trim()

    private const val MAX_DOCX_XML_BYTES = 30 * 1024 * 1024
}
