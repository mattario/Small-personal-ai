package com.mattario.studyassistant

import kotlin.math.ln

internal object LocalChunkRetriever {
    private val economicsAliases = mapOf(
        "ped" to listOf("price", "elasticity", "demand"),
        "yed" to listOf("income", "elasticity", "demand"),
        "xed" to listOf("cross", "elasticity", "demand"),
        "mr" to listOf("marginal", "revenue"),
        "mc" to listOf("marginal", "cost"),
        "tr" to listOf("total", "revenue"),
        "tc" to listOf("total", "cost"),
        "ar" to listOf("average", "revenue"),
        "ac" to listOf("average", "cost"),
        "avc" to listOf("average", "variable", "cost"),
        "atc" to listOf("average", "total", "cost"),
        "afc" to listOf("average", "fixed", "cost"),
        "gdp" to listOf("gross", "domestic", "product"),
        "cpi" to listOf("consumer", "price", "index"),
        "ppf" to listOf("production", "possibility", "frontier"),
    )

    private val mathTerms = setOf(
        "alpha", "beta", "gamma", "delta", "theta", "lambda",
        "mu", "pi", "rho", "sigma", "phi", "omega",
        "sqrt", "sum", "integral", "partial",
        "lessequal", "greaterequal", "notequal",
        "approximately", "proportional", "multiply", "divide",
    )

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
            if (matched.isEmpty()) null
            else {
                val score = matched.sumOf { term ->
                    inverseFrequencies.getValue(term) *
                        (1.0 + ln(frequencies.getValue(term).toDouble()))
                } / totalWeight
                Triple(index, chunk, score)
            }
        }.sortedWith(
            compareByDescending<Triple<Int, DocumentChunk, Double>> { it.third }
                .thenBy { it.first },
        ).take(limit.coerceIn(1, 8)).map { it.second }
    }

    internal fun searchTerms(text: String): List<String> = terms(text).distinct()

    internal fun requiresLexicalSearch(query: String): Boolean {
        val queryTerms = terms(query)
        val hasSpecialNotation = query.any {
            it in "²³¹⁰⁴⁵⁶⁷⁸⁹≤≥≠≈∝∑∫∂√×÷Δδ"
        } || query.any { it.code in 0x0370..0x03FF }

        return hasSpecialNotation ||
            queryTerms.any { it.length < 3 || it in mathTerms }
    }

    private fun terms(text: String): List<String> {
        var normalized = text
            .replace("Δ", " delta ")
            .lowercase()
            .replace("²", "2")
            .replace("³", "3")
            .replace("¹", "1")
            .replace("⁰", "0")
            .replace("⁴", "4")
            .replace("⁵", "5")
            .replace("⁶", "6")
            .replace("⁷", "7")
            .replace("⁸", "8")
            .replace("⁹", "9")

        val symbols = listOf(
            "α" to " alpha ",
            "β" to " beta ",
            "γ" to " gamma ",
            "δ" to " delta ",
            "θ" to " theta ",
            "λ" to " lambda ",
            "μ" to " mu ",
            "π" to " pi ",
            "ρ" to " rho ",
            "σ" to " sigma ",
            "φ" to " phi ",
            "ω" to " omega ",
            "≤" to " lessequal ",
            "≥" to " greaterequal ",
            "≠" to " notequal ",
            "≈" to " approximately ",
            "∝" to " proportional ",
            "∑" to " sum ",
            "∫" to " integral ",
            "∂" to " partial ",
            "√" to " sqrt ",
            "×" to " multiply ",
            "÷" to " divide ",
        )
        symbols.forEach { (symbol, replacement) ->
            normalized = normalized.replace(symbol, replacement)
        }

        val baseTerms = normalized
            .split(Regex("[^\\p{L}\\p{N}]+"))
            .filter { it.isNotBlank() }

        return baseTerms.flatMap { token ->
            listOf(token) + economicsAliases[token].orEmpty()
        }
    }
}
