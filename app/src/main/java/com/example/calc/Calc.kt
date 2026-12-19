package com.example.calc

import java.math.BigDecimal
import java.math.MathContext

const val ERR = "Ошибка"
private const val OPS = "+−×÷"

object Engine {
    fun isOp(c: Char) = c in OPS

    fun hasOperator(e: String) = e.drop(1).any { isOp(it) }

    /** Индекс начала текущего (последнего) числа, включая его унарный минус. */
    private fun numberStart(e: String): Int {
        var s = e.length
        while (s > 0 && (e[s - 1].isDigit() || e[s - 1] == '.')) s--
        if (s > 0 && e[s - 1] == '−' && (s - 1 == 0 || isOp(e[s - 2]))) s--
        return s
    }

    fun digit(e: String, d: Char): String {
        val tok = e.substring(numberStart(e))
        return if (tok == "0" || tok == "−0") e.dropLast(1) + d else e + d
    }

    fun dot(e: String): String {
        val tok = e.substring(numberStart(e))
        return when {
            '.' in tok -> e
            tok.isEmpty() || tok == "−" -> "$e" + "0."
            else -> "$e."
        }
    }

    fun op(e: String, o: Char): String {
        if (e.isEmpty()) return if (o == '−') "−" else e
        val last = e.last()
        return when {
            last == '.' -> e.dropLast(1) + o
            isOp(last) -> when {
                e.length == 1 -> e
                isOp(e[e.length - 2]) -> e.dropLast(2) + o
                else -> e.dropLast(1) + o
            }
            else -> e + o
        }
    }

    fun negate(e: String): String {
        val s = numberStart(e)
        val tok = e.substring(s)
        return when {
            tok.isEmpty() -> e + "−"
            tok == "−" -> e.dropLast(1)
            tok.startsWith("−") -> e.substring(0, s) + tok.drop(1)
            else -> e.substring(0, s) + "−" + tok
        }
    }

    fun percent(e: String): String {
        val s = numberStart(e)
        val tok = e.substring(s)
        if (tok.isEmpty() || tok == "−") return e
        val v = tok.replace('−', '-').toDoubleOrNull() ?: return e
        return e.substring(0, s) + format(v / 100.0)
    }

    fun format(v: Double): String {
        if (v.isNaN() || v.isInfinite()) return ERR
        if (v == 0.0) return "0"
        val bd = BigDecimal(v).round(MathContext(12)).stripTrailingZeros()
        return bd.toPlainString().replace('-', '−')
    }

    fun evaluate(e: String): Double? {
        var s = e
        while (s.isNotEmpty() && (isOp(s.last()) || s.last() == '.')) s = s.dropLast(1)
        if (s.isEmpty()) return null
        return try { Parser(s).parse() } catch (_: Exception) { null }
    }

    private class Parser(val s: String) {
        var i = 0

        fun parse(): Double {
            val v = expr()
            if (i != s.length) error("junk")
            return v
        }

        fun expr(): Double {
            var v = term()
            while (i < s.length && (s[i] == '+' || s[i] == '−')) {
                val o = s[i++]
                val r = term()
                v = if (o == '+') v + r else v - r
            }
            return v
        }

        fun term(): Double {
            var v = unary()
            while (i < s.length && (s[i] == '×' || s[i] == '÷')) {
                val o = s[i++]
                val r = unary()
                v = if (o == '×') v * r else v / r
            }
            return v
        }

        fun unary(): Double {
            if (i < s.length && s[i] == '−') {
                i++
                return -unary()
            }
            val st = i
            while (i < s.length && (s[i].isDigit() || s[i] == '.')) i++
            if (st == i) error("num")
            return s.substring(st, i).toDouble()
        }
    }
}

/** Красивое отображение: пробелы вокруг операторов, запятая вместо точки. */
fun pretty(e: String): String = buildString {
    e.forEachIndexed { i, c ->
        when {
            Engine.isOp(c) && i > 0 && !Engine.isOp(e[i - 1]) -> append(' ').append(c).append(' ')
            c == '.' -> append(',')
            else -> append(c)
        }
    }
}
