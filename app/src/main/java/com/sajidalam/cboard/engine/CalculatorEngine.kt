package com.sajidalam.cboard.engine

import java.math.BigDecimal
import java.math.RoundingMode
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.sqrt

/**
 * Pure, safe recursive-descent mathematical expression engine for CBoard.
 * Uses NO scripting engines or eval(). Handles +, -, *, /, ^, %, √, (), π, e, unary +/-.
 * Also powers the inline suggestion-bar calculator chip when users type math in any app.
 */
object CalculatorEngine {

    sealed class CalcResult {
        data class Success(val value: Double, val formatted: String) : CalcResult()
        data class Error(val message: String) : CalcResult()
    }

    private val INLINE_MATH_REGEX = Regex("""([0-9]+(?:\.[0-9]+)?(?:\s*[\+\-\*\/×÷\^]\s*[0-9]+(?:\.[0-9]+)?%?)+)\s*=?$""")
    private val PERCENT_OF_REGEX = Regex("""(\d+(?:\.\d+)?)\s*%\s*of\s*(\d+(?:\.\d+)?)""", RegexOption.IGNORE_CASE)

    fun evaluate(rawInput: String): CalcResult {
        val cleaned = normalize(rawInput)
        if (cleaned.isEmpty()) return CalcResult.Error("Enter expression")

        return try {
            val parser = Parser(cleaned)
            val result = parser.parseExpression()
            if (parser.hasRemaining()) {
                return CalcResult.Error("Invalid syntax")
            }
            if (result.isNaN()) return CalcResult.Error("Undefined")
            if (result.isInfinite()) return CalcResult.Error("Cannot divide by 0")
            CalcResult.Success(result, formatNumber(result))
        } catch (e: ArithmeticException) {
            CalcResult.Error(e.message ?: "Math error")
        } catch (_: Exception) {
            CalcResult.Error("Invalid expression")
        }
    }

    /**
     * Detects a trailing math expression inside text typed into any app
     * (for example: "Total is 250*18" or "15% of 400") and returns Pair(matchedExpr, formattedResult).
     */
    fun detectInlineExpression(textBeforeCursor: String): Pair<String, String>? {
        val tail = textBeforeCursor.takeLast(64)

        val percentMatch = PERCENT_OF_REGEX.find(tail)
        if (percentMatch != null && percentMatch.range.last >= tail.trimEnd().lastIndex) {
            val p = percentMatch.groupValues[1].toDoubleOrNull() ?: return null
            val base = percentMatch.groupValues[2].toDoubleOrNull() ?: return null
            val valResult = (p / 100.0) * base
            return percentMatch.value to formatNumber(valResult)
        }

        val match = INLINE_MATH_REGEX.find(tail.trimEnd()) ?: return null
        val expr = match.groupValues[1].trim()
        val res = evaluate(expr)
        return if (res is CalcResult.Success) {
            match.value to res.formatted
        } else {
            null
        }
    }

    fun normalize(raw: String): String {
        return raw
            .replace("×", "*")
            .replace("÷", "/")
            .replace("−", "-")
            .replace("–", "-")
            .replace("π", Math.PI.toString())
            .replace("√(", "sqrt(")
            .replace("√", "sqrt")
            .replace(",", "")
            .replace(" ", "")
            .trim()
            .removeSuffix("=")
    }

    fun formatNumber(value: Double): String {
        if (value == 0.0) return "0"
        val clean = if (abs(value) < 1e-12) 0.0 else value
        if (abs(clean) >= 1e12 || (abs(clean) < 1e-6 && clean != 0.0)) {
            return String.format(java.util.Locale.US, "%.6g", clean)
        }
        return try {
            BigDecimal.valueOf(clean)
                .setScale(8, RoundingMode.HALF_UP)
                .stripTrailingZeros()
                .toPlainString()
        } catch (_: Exception) {
            clean.toString()
        }
    }

    private class Parser(private val input: String) {
        private var pos = 0

        fun hasRemaining(): Boolean = pos < input.length

        private fun peek(): Char? = if (pos < input.length) input[pos] else null

        private fun consume(): Char = input[pos++]

        fun parseExpression(): Double {
            var left = parseTerm()
            while (true) {
                when (peek()) {
                    '+' -> {
                        consume()
                        val startPos = pos
                        val right = parseTermWithPercentBase(left)
                        if (pos == startPos) throw IllegalArgumentException("Expected operand")
                        left += right
                    }
                    '-' -> {
                        consume()
                        val startPos = pos
                        val right = parseTermWithPercentBase(left)
                        if (pos == startPos) throw IllegalArgumentException("Expected operand")
                        left -= right
                    }
                    else -> return left
                }
            }
        }

        private fun parseTermWithPercentBase(base: Double): Double {
            val saved = pos
            val term = parseTerm()
            // Check if the user wrote e.g. 200+10% -> 200 + (200 * 0.10)
            if (pos > saved && input[pos - 1] == '%' && !hasOperatorBetween(saved, pos - 1)) {
                return base * term
            }
            return term
        }

        private fun hasOperatorBetween(start: Int, endExclusive: Int): Boolean {
            for (i in start until endExclusive) {
                val c = input[i]
                if (c == '*' || c == '/' || c == '^' || c == '(') return true
            }
            return false
        }

        private fun parseTerm(): Double {
            var left = parsePower()
            while (true) {
                when (peek()) {
                    '*' -> {
                        consume()
                        left *= parsePower()
                    }
                    '/' -> {
                        consume()
                        val divisor = parsePower()
                        if (divisor == 0.0) throw ArithmeticException("Cannot divide by 0")
                        left /= divisor
                    }
                    '(' -> {
                        // Implicit multiplication: 2(3+4)
                        left *= parsePower()
                    }
                    else -> return left
                }
            }
        }

        private fun parsePower(): Double {
            val base = parseUnary()
            return if (peek() == '^') {
                consume()
                base.pow(parsePower())
            } else {
                base
            }
        }

        private fun parseUnary(): Double {
            return when (peek()) {
                '+' -> {
                    consume()
                    parseUnary()
                }
                '-' -> {
                    consume()
                    -parseUnary()
                }
                else -> parsePostfix()
            }
        }

        private fun parsePostfix(): Double {
            var value = parsePrimary()
            while (peek() == '%') {
                consume()
                value /= 100.0
            }
            return value
        }

        private fun parsePrimary(): Double {
            val ch = peek() ?: throw IllegalArgumentException("Unexpected end")
            if (ch == '(') {
                consume()
                val inner = parseExpression()
                if (peek() != ')') throw IllegalArgumentException("Missing closing parenthesis")
                consume()
                return inner
            }
            if (input.startsWith("sqrt", pos)) {
                pos += 4
                val operand = if (peek() == '(') parsePrimary() else parseUnary()
                if (operand < 0.0) throw ArithmeticException("Negative sqrt")
                return sqrt(operand)
            }
            if (ch == 'e' && (pos + 1 >= input.length || !input[pos + 1].isLetter())) {
                consume()
                return Math.E
            }
            return parseNumber()
        }

        private fun parseNumber(): Double {
            val start = pos
            var seenDot = false
            while (pos < input.length) {
                val c = input[pos]
                if (c.isDigit()) {
                    pos++
                } else if (c == '.' && !seenDot) {
                    seenDot = true
                    pos++
                } else {
                    break
                }
            }
            if (start == pos) throw IllegalArgumentException("Expected number")
            return input.substring(start, pos).toDouble()
        }
    }
}
