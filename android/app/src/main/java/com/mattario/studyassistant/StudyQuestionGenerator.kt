package com.mattario.studyassistant

import java.util.UUID

internal object StudyQuestionGenerator {
    private val sentenceEnd = Regex("[.!?](?:\\s|$)")
    private val capitalized = Regex("\\b[A-Z][A-Za-z][A-Za-z0-9_-]{2,}\\b")
    private val number = Regex("\\b(?:\\d+(?:\\.\\d+)?(?:%|/\\d+)?)\\b")
    private val stopWords = setOf("The", "This", "That", "These", "Those", "When", "Where", "While")

    fun generate(topic: String, chunks: List<DocumentChunk>, limit: Int = 8): List<StudyQuestion> {
        val topics = topic.lowercase().split(Regex("[^a-z0-9]+"))
            .filter { it.length >= 3 }
            .distinct()
        val candidates = if (topics.isEmpty()) chunks else chunks.filter { chunk ->
            val text = chunk.content.lowercase()
            topics.any(text::contains)
        }
        return candidates
            .asSequence()
            .flatMap { chunk -> chunk.content.split(sentenceEnd).asSequence().map { it.trim() }.filter(::usable) }
            .distinct()
            .take(limit.coerceIn(1, 12))
            .mapNotNull { sentence -> buildQuestion(sentence, candidates) }
            .distinctBy { it.answer.lowercase() }
            .take(limit.coerceIn(1, 12))
            .toList()
    }

    private fun usable(sentence: String): Boolean =
        sentence.length in 30..500 && sentence.split(Regex("\\s+")).size in 5..80

    private fun buildQuestion(sentence: String, chunks: List<DocumentChunk>): StudyQuestion? {
        val candidate = number.find(sentence)?.value
            ?: capitalized.findAll(sentence).map(MatchResult::value)
                .firstOrNull { it !in stopWords }
        if (candidate.isNullOrBlank()) return null
        val prompt = sentence.replaceFirst(candidate, "________")
        val chunk = chunks.firstOrNull { it.content.contains(sentence) } ?: return null
        return StudyQuestion(
            id = UUID.randomUUID().toString(),
            prompt = "Complete the statement from $chunk.documentName: $prompt",
            answer = candidate,
            documentId = chunk.documentId,
            documentName = chunk.documentName,
            pageStart = chunk.pageStart,
            pageEnd = chunk.pageEnd,
            sourceText = sentence,
            correctStreak = 0,
            mastered = false,
            createdAt = System.currentTimeMillis(),
        )
    }
}
