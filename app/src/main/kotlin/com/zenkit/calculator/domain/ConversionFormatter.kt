package com.zenkit.calculator.domain

import java.math.BigDecimal
import java.math.RoundingMode
import kotlin.math.abs

/**
 * 换算结果显示格式化：优先定点小数并去掉尾零，避免汇率 / 单位换算出现 15 位长尾。
 */
object ConversionFormatter {

    fun format(value: Double, maxDecimals: Int = 6): String {
        if (!value.isFinite()) return "错误"
        if (value == 0.0) return "0"
        val absValue = abs(value)
        if (absValue >= 1e12 || absValue < 1e-6) {
            return CalculatorFormatter.format(value)
        }
        val bd = BigDecimal(value).setScale(maxDecimals, RoundingMode.HALF_UP).stripTrailingZeros()
        if (bd.signum() == 0) return "0"
        return bd.toPlainString()
    }
}
