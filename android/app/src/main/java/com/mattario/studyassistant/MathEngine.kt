package com.mattario.studyassistant

import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode
import kotlin.math.pow

internal data class MathResult(
    val expression: String,
    val value: String,
)

internal object MathEngine {
    private const val PRECISION = 28
    private val context = MathContext(PRECISION, RoundingMode.HALF_UP)

    fun evaluate(expression: String): MathResult {
        val normalized = expression
            .replace(Regex("\\s+"), "")
            .replace("×", "*")
            .replace("÷", "/")
            .replace("−", "-")
        if (normalized.isEmpty() || normalized.length > 500) {
            throw IllegalArgumentException("Enter a math expression of at least one character.")
        }
        val parser = Parser(normalized, context)
        val value = parser.parse().stripTrailingZeros()
        if (!parser.atEnd()) throw IllegalArgumentException("Unexpected character at position ${parser.position}.")
        if (value.scale() < 0) {
            return MathResult(expression, value.setScale(0).toPlainString())
        }
        val plain = value.toPlainString()
        return MathResult(expression, plain)
    }

    fun matchesAnswer(expression: String, claimedAnswer: String?): Boolean {
        if (claimedAnswer.isNullOrBlank()) return false
        val actual = evaluate(expression).value
        val claimed = try {
            claimedAnswer.replace(",", "").trim().toBigDecimal().stripTrailingZeros()
        } catch (_: NumberFormatException) {
            return false
        }
        val actualDecimal = actual.toBigDecimal().stripTrailingZeros()
        val tolerance = BigDecimal("0.000000001")
        return actualDecimal.subtract(claimed).abs().compareTo(tolerance) <= 0
    }

    private class Parser(private val input: String, private val context: MathContext) {
        var position = 0

        fun parse(): BigDecimal = parseAddSubtract().also {
            if (!atEnd()) throw IllegalArgumentException("Unexpected character at position $position.")
        }

        fun atEnd(): Boolean = position >= input.length

        private fun parseAddSubtract(): BigDecimal {
            var value = parseMultiplyDivide()
            while (!atEnd()) {
                value = when (input[position]) {
                    '+' -> { position++; value.add(parseMultiplyDivide(), context) }
                    '-' -> { position++; value.subtract(parseMultiplyDivide(), context) }
                    else -> return value
                }
            }
            return value
        }

        private fun parseMultiplyDivide(): BigDecimal {
            var value = parsePower()
            while (!atEnd()) {
                value = when (input[position]) {
                    '*' -> { position++; value.multiply(parsePower(), context) }
                    '/' -> {
                        position++
                        val divisor = parsePower()
                        if (divisor.compareTo(BigDecimal.ZERO) == 0) throw IllegalArgumentException("Division by zero.")
                        value.divide(divisor, context)
                    }
                    '%' -> { position++; value.divide(BigDecimal("100"), context) }
                    else -> return value
                }
            }
            return value
        }

        private fun parsePower(): BigDecimal {
            var value = parseUnary()
            if (!atEnd() && input[position] == '^') {
                position++
                val exponent = parseUnary()
                val result = value.toDouble().pow(exponent.toDouble())
                if (!result.isFinite()) throw IllegalArgumentException("The result is not finite.")
                value = BigDecimal.valueOf(result).setScale(PRECISION, RoundingMode.HALF_UP)
            }
            return value
        }

        private fun parseUnary(): BigDecimal {
            if (!atEnd() && input[position] == '-') {
                position++
                return parseUnary().negate()
            }
            if (!atEnd() && input[position] == '+') {
                position++
                return parseUnary()
            }
            return parsePrimary()
        }

        private fun parsePrimary(): BigDecimal {
            if (!atEnd() && input[position] == '(') {
                position++
                val value = parseAddSubtract()
                if (atEnd() || input[position] != ')') throw IllegalArgumentException("Missing closing parenthesis.")
                position++
                return value
            }
            if (position < input.length && input[position].isDigit()) return parseNumber()
            val start = position
            while (position < input.length && input[position].isLetter()) position++
            val name = input.substring(start, position).lowercase()
            if (name == "pi") return BigDecimal.valueOf(kotlin.math.PI)
            if (name == "e") return BigDecimal.valueOf(kotlin.math.E)
            if (position < input.length && input[position] == '(') {
                position++
                val argument = parseAddSubtract()
                if (atEnd() || input[position] != ')') throw IllegalArgumentException("Missing closing parenthesis.")
                position++
                return applyFunction(name, argument)
            }
            throw IllegalArgumentException("Unsupported symbol '$name'.")
        }

        private fun parseNumber(): BigDecimal {
            val start = position
            while (position < input.length && (input[position].isDigit() || input[position] == '.')) position++
            return try {
                input.substring(start, position).toBigDecimal()
            } catch (_: NumberFormatException) {
                throw IllegalArgumentException("Invalid number.")
            }
        }

        private fun applyFunction(name: String, argument: BigDecimal): BigDecimal {
            val value = argument.toDouble()
            val result = when (name) {
                "sqrt" -> if (value < 0) throw IllegalArgumentException("Square root of a negative number.")
                else kotlin.math.sqrt(value)
                "abs" -> kotlin.math.abs(value)
                "ln" -> if (value <= 0) throw IllegalArgumentException("Natural log requires a positive number.")
                else kotlin.math.ln(value)
                "log" -> if (value <= 0) throw IllegalArgumentException("Log requires a positive number.")
                else kotlin.math.log10(value)
                "sin" -> kotlin.math.sin(value)
                "cos" -> kotlin.math.cos(value)
                "tan" -> kotlin.math.tan(value)
                "exp" -> kotlin.math.exp(value)
                else -> throw IllegalArgumentException("Unsupported function '$name'.")
            }
            if (!result.isFinite()) throw IllegalArgumentException("The result is not finite.")
            return BigDecimal.valueOf(result).setScale(PRECISION, RoundingMode.HALF_UP)
        }
    }
}
