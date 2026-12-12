package com.mattario.studyassistant

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class ProbabilityEngineTest {
    @Test
    fun calculatesExactAndCumulativeBinomialProbabilities() {
        assertEquals(0.375, ProbabilityEngine.exactly(4, 2, 0.5), 1e-12)
        assertEquals(0.6875, ProbabilityEngine.atMost(4, 2, 0.5), 1e-12)
    }

    @Test
    fun handlesCertainAndImpossibleSuccesses() {
        assertEquals(1.0, ProbabilityEngine.exactly(5, 0, 0.0), 0.0)
        assertEquals(0.0, ProbabilityEngine.exactly(5, 1, 0.0), 0.0)
        assertEquals(1.0, ProbabilityEngine.exactly(5, 5, 1.0), 0.0)
    }

    @Test
    fun rejectsInvalidProbabilityInputs() {
        assertThrows(IllegalArgumentException::class.java) {
            ProbabilityEngine.exactly(5, 6, 0.5)
        }
        assertThrows(IllegalArgumentException::class.java) {
            ProbabilityEngine.atMost(5, 2, 1.1)
        }
        assertThrows(IllegalArgumentException::class.java) {
            ProbabilityEngine.exactly(1_001, 2, 0.5)
        }
    }
}
