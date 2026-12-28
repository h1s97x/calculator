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
    fun invalidInputsReturnNull() {
        assertNull(MortgageCalculator.calculate(0.0, 3.0, 30))
        assertNull(MortgageCalculator.calculate(-100.0, 3.0, 30))
        assertNull(MortgageCalculator.calculate(Double.NaN, 3.0, 30))
        assertNull(MortgageCalculator.calculate(100_000.0, -0.1, 30))
        assertNull(MortgageCalculator.calculate(100_000.0, 101.0, 30))
        assertNull(MortgageCalculator.calculate(100_000.0, 3.0, 0))
        assertNull(MortgageCalculator.calculate(100_000.0, 3.0, 101))
    }
}
