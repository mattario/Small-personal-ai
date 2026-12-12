package com.mattario.studyassistant

internal data class EvidenceMatch(
    val documentName: String,
    val pageStart: Int,
    val pageEnd: Int,
    val sharedTerms: List<String>,
    val excerpt: String,
)

internal data class ClaimEvidence(
    val claim: String,
    val matches: List<EvidenceMatch>,
)

internal data class AnswerEvidenceAudit(
    val status: String,
    val claims: List<ClaimEvidence>,
)

internal object AnswerEvidenceAuditor {
    private val ignoredTerms = setOf(
        "about", "after", "also", "and", "are", "because", "been", "before",
        "being", "between", "both", "could", "does", "each", "from", "have",
        "into", "more", "most", "other", "over", "such", "than", "that",
        "their", "there", "these", "they", "this", "those", "through", "under",
        "using", "very", "what", "when", "where", "which", "while", "with",
        "would", "your",
    )

    fun audit(answer: String, evidence: List<DocumentChunk>): AnswerEvidenceAudit {
        if (evidence.isEmpty()) return AnswerEvidenceAudit("no_evidence", emptyList())
        val claims = answer
            .replace(Regex("\\[[0-9]+]"), "")
            .split(Regex("(?<=[.!?])\\s+|\\n+"))
            .map(String::trim)
            .filter { it.length >= 20 && terms(it).size >= 3 }
            .take(20)
            .map { claim ->
                val claimTerms = terms(claim).toSet()
                val candidates = evidence.mapNotNull { source ->
                    val shared = claimTerms.intersect(terms(source.content).toSet()).sorted()
                    val ratio = shared.size.toDouble() / claimTerms.size
                    if (shared.size < 2 || ratio < 0.2) {
                        null
                    } else {
                        EvidenceMatch(
                            documentName = source.documentName,
                            pageStart = source.pageStart,
                            pageEnd = source.pageEnd,
                            sharedTerms = shared,
                            excerpt = source.content.take(600),
                        )
                    }
                }.sortedByDescending { it.sharedTerms.size }
                    .take(2)
                ClaimEvidence(claim, candidates)
            }

        val assessable = claims.filter { it.matches.isNotEmpty() }.size
        val status = when {
            claims.isEmpty() -> "no_assessable_claims"
            assessable == 0 -> "no_lexical_matches"
            assessable == claims.size -> "lexical_matches_found"
            else -> "partial_lexical_matches"
        }
        return AnswerEvidenceAudit(status, claims)
    }

    private fun terms(text: String): List<String> =
        text.lowercase()
            .split(Regex("[^\\p{L}\\p{N}]+"))
            .filter { it.length >= 3 && it !in ignoredTerms }
            .distinct()
}
