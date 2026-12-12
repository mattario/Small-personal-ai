package com.mattario.studyassistant

import kotlin.math.pow

internal object FinanceEngine {
    private const val MAX_PERIODS = 10_000

    fun futureValue(presentValue: Double, periodicRate: Double, periods: Int): Double {
        validateAmount(presentValue)
        validateRate(periodicRate)
        validatePeriods(periods)
        return checkedResult(presentValue * (1.0 + periodicRate).pow(periods))
    }

    fun presentValue(futureValue: Double, periodicRate: Double, periods: Int): Double {
        validateAmount(futureValue)
        validateRate(periodicRate)
        validatePeriods(periods)
        return checkedResult(futureValue / (1.0 + periodicRate).pow(periods))
    }

    fun periodicPayment(principal: Double, periodicRate: Double, periods: Int): Double {
        validateAmount(principal)
        validateRate(periodicRate)
        validatePeriods(periods)
        if (periodicRate == 0.0) return principal / periods
        val discountFactor = (1.0 + periodicRate).pow(-periods)
        return checkedResult(principal * periodicRate / (1.0 - discountFactor))
    }

    fun netPresentValue(periodicRate: Double, cashFlows: List<Double>): Double {
        validateRate(periodicRate)
        require(cashFlows.isNotEmpty() && cashFlows.size <= MAX_PERIODS + 1) {
            "Enter between 1 and ${MAX_PERIODS + 1} cash flows."
        }
        require(cashFlows.all { it.isFinite() }) { "Cash flows must be finite numbers." }
        val result = cashFlows.withIndex().sumOf { (period, cashFlow) ->
            cashFlow / (1.0 + periodicRate).pow(period)
        }
        return checkedResult(result)
    }

    private fun validateAmount(amount: Double) {
        require(amount.isFinite()) { "The amount must be a finite number." }
    }

    private fun validateRate(rate: Double) {
        require(rate.isFinite() && rate > -1.0) {
            "The periodic rate must be finite and greater than -100%."
        }
    }

    private fun validatePeriods(periods: Int) {
        require(periods in 1..MAX_PERIODS) { "Periods must be between 1 and $MAX_PERIODS." }
    }

    private fun checkedResult(result: Double): Double {
        require(result.isFinite()) { "The result is outside the supported numeric range." }
        return result
    }
}
