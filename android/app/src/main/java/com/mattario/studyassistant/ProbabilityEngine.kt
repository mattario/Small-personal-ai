package com.mattario.studyassistant

import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.ln1p

internal object ProbabilityEngine {
    private const val MAX_TRIALS = 1_000

    fun exactly(trials: Int, successes: Int, probability: Double): Double {
        validate(trials, successes, probability)
        if (probability == 0.0) return if (successes == 0) 1.0 else 0.0
        if (probability == 1.0) return if (successes == trials) 1.0 else 0.0
        return exp(logCombination(trials, successes) +
            successes * ln(probability) + (trials - successes) * ln1p(-probability))
    }

    fun atMost(trials: Int, successes: Int, probability: Double): Double {
        validate(trials, successes, probability)
        var total = 0.0
        for (count in 0..successes) total += exactly(trials, count, probability)
        return total.coerceIn(0.0, 1.0)
    }

    private fun validate(trials: Int, successes: Int, probability: Double) {
        require(trials in 0..MAX_TRIALS) { "Trials must be between 0 and $MAX_TRIALS." }
        require(successes in 0..trials) { "Successes must be between 0 and the number of trials." }
        require(probability.isFinite() && probability in 0.0..1.0) {
            "The success probability must be between 0 and 1."
        }
    }

    private fun logCombination(n: Int, k: Int): Double {
        val selected = minOf(k, n - k)
        var result = 0.0
        for (index in 1..selected) {
            result += ln((n - selected + index).toDouble()) - ln(index.toDouble())
        }
        return result
    }
}
