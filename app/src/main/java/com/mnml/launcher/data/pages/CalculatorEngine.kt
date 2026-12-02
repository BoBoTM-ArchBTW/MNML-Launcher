package com.mnml.launcher.data.pages

import java.math.BigDecimal
import java.math.RoundingMode
import kotlin.math.abs

data class CalcHistoryEntry(
    val expression: String,
    val result: String
)

/**
 * Pure, safe recursive-descent arithmetic evaluator supporting +, -, ×, ÷, %, parentheses,
 * unary negation, and implicit multiplication such as 2(3+4) or (2)(3).
 */
object CalculatorEngine {

    fun evaluate(rawExpression: String): Double? {
        val normalized = rawExpression
            .replace(" ", "")
            .replace('×', '*')
            .replace('÷', '/')
            .replace('−', '-')
            .replace(',', '.')
        if (normalized.isBlank()) return null

        val parser = Parser(normalized)
        val value = runCatching { parser.parseExpression() }.getOrNull() ?: return null
        if (!parser.isAtEnd()) return null
        if (value.isNaN() || value.isInfinite()) return null
        return value
    }

    fun formatNumber(value: Double): String {
        if (value.isNaN() || value.isInfinite()) return "Error"
        val cleanZero = if (abs(value) < 1e-12) 0.0 else value
        if (abs(cleanZero) >= 1e12 || (cleanZero != 0.0 && abs(cleanZero) < 1e-7)) {
            return String.format(java.util.Locale.US, "%.6g", cleanZero)
        }
        return runCatching {
            BigDecimal.valueOf(cleanZero)
                .setScale(8, RoundingMode.HALF_UP)
                .stripTrailingZeros()
                .toPlainString()
        }.getOrElse { cleanZero.toString() }
    }

    fun evaluateFormatted(rawExpression: String): String? {
        val value = evaluate(rawExpression) ?: return null
        return formatNumber(value)
    }

    fun appendToken(current: String, token: String): String {
        if (token.isEmpty()) return current
        val operators = setOf('+', '-', '×', '÷')
        val c = token.first()

        if (c in operators) {
            if (current.isEmpty()) {
                return if (c == '-') "-" else ""
            }
            val last = current.last()
            if (last in operators) {
                return if (current.length == 1 && last == '-') {
                    if (c == '-') "-" else ""
                } else {
                    current.dropLast(1) + c
                }
            }
            if (last == '(' && c != '-') return current
            return current + c
        }

        if (c == '.') {
            val lastNumber = current.takeLastWhile { it.isDigit() || it == '.' }
            if ('.' in lastNumber) return current
            return if (lastNumber.isEmpty()) "${current}0." else "$current."
        }

        if (c == '%') {
            if (current.isEmpty()) return current
            val last = current.last()
            if (last.isDigit() || last == ')') return "$current%"
            return current
        }

        if (c == '(') {
            return "$current("
        }

        if (c == ')') {
            val openCount = current.count { it == '(' }
            val closeCount = current.count { it == ')' }
            if (openCount <= closeCount || current.isEmpty()) return current
            val last = current.last()
            if (last in operators || last == '(') return current
            return "$current)"
        }

        return current + token
    }

    fun nextParenthesis(current: String): String {
        val openCount = current.count { it == '(' }
        val closeCount = current.count { it == ')' }
        val last = current.lastOrNull()
        val canClose = openCount > closeCount && last != null && (last.isDigit() || last == ')' || last == '%')
        return if (canClose) ")" else "("
    }

    private class Parser(private val s: String) {
        private var pos = 0

        fun isAtEnd(): Boolean = pos >= s.length

        private fun peek(): Char? = s.getOrNull(pos)

        private fun consume(): Char = s[pos++]

        fun parseExpression(): Double {
            var left = parseTerm()
            while (true) {
                when (peek()) {
                    '+' -> {
                        consume()
                        left += parseTerm()
                    }
                    '-' -> {
                        consume()
                        left -= parseTerm()
                    }
                    else -> break
                }
            }
            return left
        }

        private fun parseTerm(): Double {
            var left = parseUnary()
            while (true) {
                when (peek()) {
                    '*' -> {
                        consume()
                        left *= parseUnary()
                    }
                    '/' -> {
                        consume()
                        val right = parseUnary()
                        if (abs(right) < 1e-15) throw ArithmeticException("Division by zero")
                        left /= right
                    }
                    '(' -> {
                        // Implicit multiplication: 2(3+4) or (2)(3)
                        left *= parseUnary()
                    }
                    else -> break
                }
            }
            return left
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
            if (peek() == '(') {
                consume()
                val inner = parseExpression()
                if (peek() != ')') throw IllegalArgumentException("Missing closing parenthesis")
                consume()
                return inner
            }
            val start = pos
            var hasDot = false
            while (true) {
                val ch = peek() ?: break
                if (ch.isDigit()) {
                    consume()
                } else if (ch == '.' && !hasDot) {
                    hasDot = true
                    consume()
                } else {
                    break
                }
            }
            if (pos == start) throw IllegalArgumentException("Expected number at $pos")
            return s.substring(start, pos).toDouble()
        }
    }
}
