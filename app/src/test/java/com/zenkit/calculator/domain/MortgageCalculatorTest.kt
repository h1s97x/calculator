package com.zenkit.calculator.domain

import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class MortgageCalculatorTest {

    private fun assertApprox(actual: Double, expected: Double, tol: Double = 1e-4) {
        assertTrue(abs(actual - expected) <= tol, "期望 ≈$expected，实际 $actual")
    }

    @Test
    fun equalInstallmentKnownCase() {
        val r = MortgageCalculator.calculate(1_000_000.0, 4.9, 30)
        assertNotNull(r)
        assertEquals(360, r.months)
        assertApprox(r.equalInstallment.monthlyPayment, 5307.267206, 1e-4)
        assertApprox(r.equalInstallment.totalInterest, 910616.194242, 1e-2)
        assertApprox(r.equalInstallment.totalPayment, 1_910_616.194242, 1e-2)
    }

    @Test
    fun equalInstallmentZeroRate() {
        val r = MortgageCalculator.calculate(120_000.0, 0.0, 10)
        assertNotNull(r)
        assertApprox(r.equalInstallment.monthlyPayment, 1000.0)
        assertApprox(r.equalInstallment.totalInterest, 0.0)
        assertApprox(r.equalInstallment.totalPayment, 120_000.0)
    }

    @Test
    fun equalPrincipalKnownCase() {
        val r = MortgageCalculator.calculate(120_000.0, 12.0, 10)
        assertNotNull(r)
        assertEquals(120, r.months)
        assertApprox(r.equalPrincipal.firstMonthPayment, 2200.0)
        assertApprox(r.equalPrincipal.monthlyDecrease, 10.0)
        assertApprox(r.equalPrincipal.totalInterest, 72_600.0)
        assertApprox(r.equalPrincipal.totalPayment, 192_600.0)
    }

    @Test
    fun equalPrincipalZeroRate() {
        val r = MortgageCalculator.calculate(120_000.0, 0.0, 10)
        assertNotNull(r)
        assertApprox(r.equalPrincipal.firstMonthPayment, 1000.0)
        assertApprox(r.equalPrincipal.monthlyDecrease, 0.0)
        assertApprox(r.equalPrincipal.totalInterest, 0.0)
    }

    @Test
    fun boundaryRatesAndTermsAreAccepted() {
        val minTerm = MortgageCalculator.calculate(100_000.0, 3.0, 1)
        assertNotNull(minTerm)
        assertEquals(12, minTerm.months)
        val maxRate = MortgageCalculator.calculate(100_000.0, 100.0, 1)
        assertNotNull(maxRate)
        assertTrue(maxRate.equalInstallment.monthlyPayment.isFinite())
        val maxTerm = MortgageCalculator.calculate(100_000.0, 3.0, 100)
        assertNotNull(maxTerm)
        assertEquals(1200, maxTerm.months)
    }

    @Test
    fun nonFiniteInputsAndOverflowResultsReturnNull() {
        assertNull(MortgageCalculator.calculate(100_000.0, Double.NaN, 30))
        assertNull(MortgageCalculator.calculate(100_000.0, Double.POSITIVE_INFINITY, 30))
        assertNull(MortgageCalculator.calculate(Double.POSITIVE_INFINITY, 3.0, 30))
        // 本金与总额超过 Double 上限时，中间结果溢出应视为非法而不是返回 Infinity。
        assertNull(MortgageCalculator.calculate(Double.MAX_VALUE, 100.0, 100))
        assertNull(MortgageCalculator.calculate(1e308, 12.0, 30))
    }

    @Test
    fun invalidInputsReturnNull() {
        assertNull(MortgageCalculator.calculate(0.0, 3.0, 30))
        assertNull(MortgageCalculator.calculate(-100.0, 3.0, 30))
        assertNull(MortgageCalculator.calculate(Double.NaN, 3.0, 30))
        assertNull(MortgageCalculator.calculate(100_000.0, -0.1, 30))
        assertNull(MortgageCalculator.calculate(100_000.0, 101.0, 30))
        assertNull(MortgageCalculator.calculate(100_000.0, 3.0, 0))
        assertNull(MortgageCalculator.calculate(100_000.0, 3.0, 101))
    }

    @Test
    fun tinyPositiveRatesApproximateZeroRatePayment() {
        val expected = 1_000_000.0 / 360.0
        for (rate in listOf(1e-10, 1e-12, 1e-14)) {
            val r = MortgageCalculator.calculate(1_000_000.0, rate, 30)
            assertNotNull(r, "利率 $rate 不应被判为溢出")
            assertApprox(r.equalInstallment.monthlyPayment, expected, 1e-3)
            assertApprox(r.equalInstallment.totalInterest, 0.0, 1e-3)
            assertTrue(r.equalPrincipal.totalPayment.isFinite())
        }
    }
}
