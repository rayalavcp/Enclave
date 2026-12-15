package io.github.rayalavcp.enclave.search

import java.math.BigDecimal
import java.math.MathContext
import kotlin.math.pow

/**
 * A small, safe calculator for the search box: + − × ÷ ^ %, brackets and decimals.
 * It only parses numbers and operators — it never runs code.
 */
object Calculator {
    private const val MAX_LENGTH = 100

    /** The result, or null if [input] isn't a sum (plain numbers and app names aren't). */
    fun evaluate(input: String): Double? {
        val expr = input.trim()
            .replace('×', '*').replace('x', '*').replace('X', '*').replace('÷', '/').replace('−', '-').replace(',', '.')
        if (expr.isEmpty() || expr.length > MAX_LENGTH) return null
        if (expr.any { it !in "0123456789.+-*/^%() " }) return null
        if (expr.none { it in "+-*/^%" } ) return null // a lone number isn't a calculation
        if (expr.none { it.isDigit() }) return null
        return runCatching {
            val p = Parser(expr.filterNot { it == ' ' })
            val v = p.expression()
            if (!p.done()) null else v.takeIf { it.isFinite() }
        }.getOrNull()
    }

    /** "42", "3.5", "0.333333333333" — no trailing zeros, up to 12 significant digits. */
    fun format(v: Double): String {
        if (v == 0.0) return "0"
        val bd = BigDecimal(v).round(MathContext(12)).stripTrailingZeros()
        return if (bd.scale() <= 0) bd.toBigInteger().toString() else bd.toPlainString()
    }

    private class Parser(private val s: String) {
        private var i = 0
        private var depth = 0
        fun done() = i == s.length

        // expression := term (('+'|'-') term)*
        fun expression(): Double {
            var v = term()
            while (i < s.length && (s[i] == '+' || s[i] == '-')) {
                val op = s[i++]
                val r = term()
                v = if (op == '+') v + r else v - r
            }
            return v
        }

        // term := factor (('*'|'/') factor)*
        private fun term(): Double {
            var v = factor()
            while (i < s.length && (s[i] == '*' || s[i] == '/')) {
                val op = s[i++]
                val r = factor()
                v = if (op == '*') v * r else v / r
            }
            return v
        }

        // factor := unary ('^' factor)?   (right-associative)
        private fun factor(): Double {
            val base = unary()
            if (i < s.length && s[i] == '^') { i++; return base.pow(factor()) }
            return base
        }

        // unary := ('-'|'+') unary | postfix
        private fun unary(): Double {
            if (i < s.length && (s[i] == '-' || s[i] == '+')) { val neg = s[i++] == '-'; val v = unary(); return if (neg) -v else v }
            return postfix()
        }

        // postfix := primary '%'*
        private fun postfix(): Double {
            var v = primary()
            while (i < s.length && s[i] == '%') { i++; v /= 100 }
            return v
        }

        private fun primary(): Double {
            require(i < s.length) { "unexpected end" }
            if (s[i] == '(') {
                require(++depth <= 20) { "too deep" }
                i++
                val v = expression()
                require(i < s.length && s[i] == ')') { "missing )" }
                i++; depth--
                return v
            }
            val start = i
            while (i < s.length && (s[i].isDigit() || s[i] == '.')) i++
            require(i > start) { "number expected" }
            return s.substring(start, i).toDouble()
        }
    }
}
