package com.mattario.studyassistant

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class MathEngineTest {
    @Test
    fun respectsArithmeticPrecedence() {
        assertEquals("14", MathEngine.evaluate("(12 + 8) * 3 / 4 - 1").value)
    }

    @Test
    fun supportsFunctionsAndPowers() {
        assertEquals("17", MathEngine.evaluate("sqrt(81) + 2^3").value)
    }

    @Test
    fun verifiesClaimedAnswerWithoutTheModelMarkingItselfCorrect() {
        assertTrue(MathEngine.matchesAnswer("144 / 12", "12"))
        assertFalse(MathEngine.matchesAnswer("144 / 12", "11"))
    }

    @Test
    fun rejectsUnsupportedAndUndefinedExpressions() {
        assertThrows(IllegalArgumentException::class.java) {
            MathEngine.evaluate("4 / 0")
        }
        assertThrows(IllegalArgumentException::class.java) {
            MathEngine.evaluate("answer + 2")
        }
    }
}
