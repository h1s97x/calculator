package com.zenkit.calculator.domain

import java.math.BigDecimal
import java.math.RoundingMode

/**
 * 人民币大写金额转换：结果保留两位小数（四舍五入），支持负数。
 * 支持范围：绝对值不超过 999,999,999,999.99（约一万亿元）。
 */
object RmbAmountFormatter {

    private val DIGITS = charArrayOf('零', '壹', '贰', '叁', '肆', '伍', '陆', '柒', '捌', '玖')
    private val INT_UNITS = arrayOf("", "拾", "佰", "仟")
    private val SECTION_UNITS = arrayOf("", "万", "亿", "万亿")
    private val MAX = BigDecimal("999999999999.99")

    fun format(amount: Double): String {
        if (!amount.isFinite()) return "无法转换"
        return format(BigDecimal(amount))
    }

    fun format(amount: BigDecimal): String {
        if (amount.abs() > MAX) return "金额超出范围"
        val negative = amount.signum() < 0
        val scaled = amount.abs().setScale(2, RoundingMode.HALF_UP)
        val yuan = scaled.toBigInteger().toLong()
        val cents = scaled.remainder(BigDecimal.ONE).movePointRight(2).toInt()
        val jiao = cents / 10
        val fen = cents % 10

        val sb = StringBuilder()
        if (negative && scaled.signum() != 0) sb.append('负')

        if (yuan > 0L) {
            sb.append(convertInteger(yuan)).append('元')
        }

        if (jiao == 0 && fen == 0) {
            if (yuan == 0L) sb.append("零元")
            sb.append('整')
            return sb.toString()
        }

        if (yuan > 0L && jiao == 0) {
            sb.append('零')
        }
        if (jiao > 0) {
            sb.append(DIGITS[jiao]).append('角')
        }
        if (fen > 0) {
            sb.append(DIGITS[fen]).append('分')
        }
        return sb.toString()
    }

    private fun convertInteger(n: Long): String {
        if (n == 0L) return "零"
        val sections = mutableListOf<Int>()
        var x = n
        while (x > 0) {
            sections.add((x % 10000L).toInt())
            x /= 10000L
        }
        val sb = StringBuilder()
        var pendingZero = false
        for (i in sections.indices.reversed()) {
            val sec = sections[i]
            if (sec == 0) {
                if (sb.isNotEmpty()) pendingZero = true
                continue
            }
            if (sb.isNotEmpty() && (pendingZero || sec < 1000)) {
                if (sb.last() != '零') sb.append('零')
            }
            pendingZero = false
            sb.append(convertSection(sec)).append(SECTION_UNITS[i])
        }
        return sb.toString()
    }

    private fun convertSection(sec: Int): String {
        val sb = StringBuilder()
        var started = false
        for (pos in 3 downTo 0) {
            val unit = intPow10(pos)
            val d = (sec / unit) % 10
            if (d == 0) {
                if (started && sb.last() != '零') sb.append('零')
            } else {
                sb.append(DIGITS[d]).append(INT_UNITS[pos])
                started = true
            }
        }
        return sb.toString().trimEnd('零')
    }

    private fun intPow10(exp: Int): Int {
        var r = 1
        repeat(exp) { r *= 10 }
        return r
    }
}
