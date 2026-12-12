package com.mattario.studyassistant

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class FinanceEngineTest {
    @Test
    fun calculatesPresentAndFutureValue() {
        assertEquals(1_102.5, FinanceEngine.futureValue(1_000.0, 0.05, 2), 1e-10)
        assertEquals(1_000.0, FinanceEngine.presentValue(1_102.5, 0.05, 2), 1e-10)
    }

    @Test
    fun handlesZeroRatePaymentsAndDiscountsCashFlowsFromTimeZero() {
        assertEquals(250.0, FinanceEngine.periodicPayment(1_000.0, 0.0, 4), 1e-10)
        assertEquals(4.132231404958667, FinanceEngine.netPresentValue(0.1, listOf(-100.0, 60.0, 60.0)), 1e-10)
        assertEquals(100.0, FinanceEngine.netPresentValue(0.0, listOf(40.0, 60.0)), 1e-10)
    }

    @Test
    fun rejectsInvalidRatesPeriodsCashFlowsAndOverflow() {
        assertThrows(IllegalArgumentException::class.java) {
            FinanceEngine.futureValue(100.0, -1.0, 1)
        }
        assertThrows(IllegalArgumentException::class.java) {
            FinanceEngine.presentValue(100.0, 0.1, 0)
        }
        assertThrows(IllegalArgumentException::class.java) {
            FinanceEngine.netPresentValue(0.05, emptyList())
        }
        assertThrows(IllegalArgumentException::class.java) {
            FinanceEngine.futureValue(Double.MAX_VALUE, 1.0, 10)
        }
    }
}
