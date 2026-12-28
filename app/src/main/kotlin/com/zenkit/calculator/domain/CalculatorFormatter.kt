package com.zenkit.calculator.domain

import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode

/**
 * 数值格式化（§7）：toPrecision(15) 去尾零；极大 / 极小值走 toExponential(10)。
 * 与 legacy 分支 core/engine.mts 的 format() 行为对齐。
 */
object CalculatorFormatter {

    private val MC_PRECISION15 = MathContext(15, RoundingMode.HALF_UP)
    private val MC_EXP10 = MathContext(11, RoundingMode.HALF_UP)

    fun format(n: Double): String {
        if (!n.isFinite()) return "Error"
        if (n == 0.0) return "0"
        val abs = kotlin.math.abs(n)
        if (abs >= 1e21 || abs < 1e-10) {
            val bd = BigDecimal(n).round(MC_EXP10).stripTrailingZeros()
            return toExponential(bd, MC_EXP10.precision)
        }
        val bd = BigDecimal(n).round(MC_PRECISION15).stripTrailingZeros()
        val exp10 = bd.precision() - bd.scale() - 1
        if (exp10 >= 15 || exp10 < -6) {
            return toExponential(bd, MC_PRECISION15.precision)
        }
        return bd.toPlainString()
    }

    private fun toExponential(bd: BigDecimal, precision: Int): String {
        val significant = if (bd.compareTo(BigDecimal.ZERO) == 0) 1 else bd.precision()
        val exp10 = if (bd.compareTo(BigDecimal.ZERO) == 0) 0 else significant - bd.scale() - 1
        val mantissa = bd.movePointLeft(exp10).stripTrailingZeros().toPlainString()
        val sign = if (exp10 >= 0) "+" else ""
        return "${mantissa}e$sign$exp10"
    }
}
