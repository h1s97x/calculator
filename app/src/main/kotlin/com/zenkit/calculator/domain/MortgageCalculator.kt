package com.zenkit.calculator.domain

import kotlin.math.expm1

/**
 * 房贷计算：等额本息与等额本金。
 */
object MortgageCalculator {

    data class EqualInstallment(
        val monthlyPayment: Double,
        val totalInterest: Double,
        val totalPayment: Double,
    )

    data class EqualPrincipal(
        val firstMonthPayment: Double,
        val monthlyDecrease: Double,
        val totalInterest: Double,
        val totalPayment: Double,
    )

    data class Result(
        val months: Int,
        val equalInstallment: EqualInstallment,
        val equalPrincipal: EqualPrincipal,
    )

    /**
     * @param principal 贷款总额（元），必须 > 0
     * @param annualRatePercent 年利率（百分数，如 3.1 表示 3.1%），必须 >= 0
     * @param years 贷款年限，必须为 1..100 的整数
     * @return 参数非法时返回 null
     */
    fun calculate(principal: Double, annualRatePercent: Double, years: Int): Result? {
        if (!principal.isFinite() || principal <= 0.0) return null
        if (!annualRatePercent.isFinite() || annualRatePercent < 0.0 || annualRatePercent > 100.0) return null
        if (years !in 1..100) return null

        val months = years * 12
        val monthlyRate = annualRatePercent / 100.0 / 12.0

        val monthlyPayment = if (monthlyRate == 0.0) {
            principal / months
        } else {
            // expm1(n·log1p(r)) 在极小正利率下仍保持精度，避免 (1+r)^n - 1 相消为 0 或精度丢失。
            val growthMinusOne = expm1(months * Math.log1p(monthlyRate))
            // 先算有界的月利率因子 r·(1+g)/g ≈ r/g + r（不超过 1/months + r），再乘本金，
            // 避免大额本金叠加高利率长年限时 principal·r·(1+g) 中间溢出被误判为超范围。
            val rateFactor = monthlyRate * (1.0 + growthMinusOne) / growthMinusOne
            principal * rateFactor
        }
        val installmentTotal = monthlyPayment * months

        val monthlyPrincipal = principal / months
        val firstMonthPayment = monthlyPrincipal + principal * monthlyRate
        val monthlyDecrease = monthlyPrincipal * monthlyRate
        // 先取 (months + 1) / 2 再乘，避免乘 months + 1 后中间结果溢出。
        val principalInterest = monthlyRate * principal * ((months + 1) / 2.0)

        val result = Result(
            months = months,
            equalInstallment = EqualInstallment(
                monthlyPayment = monthlyPayment,
                totalInterest = installmentTotal - principal,
                totalPayment = installmentTotal,
            ),
            equalPrincipal = EqualPrincipal(
                firstMonthPayment = firstMonthPayment,
                monthlyDecrease = monthlyDecrease,
                totalInterest = principalInterest,
                totalPayment = principal + principalInterest,
            ),
        )
        // 极端大额或极端利率可能让中间结果溢出为 Infinity / NaN，视为输入超出范围。
        val fields = listOf(
            result.equalInstallment.monthlyPayment,
            result.equalInstallment.totalInterest,
            result.equalInstallment.totalPayment,
            result.equalPrincipal.firstMonthPayment,
            result.equalPrincipal.monthlyDecrease,
            result.equalPrincipal.totalInterest,
            result.equalPrincipal.totalPayment,
        )
        if (fields.any { !it.isFinite() }) return null
        return result
    }
}
