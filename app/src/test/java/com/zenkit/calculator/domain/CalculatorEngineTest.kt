package com.zenkit.calculator.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * 黄金用例（移植自 legacy 分支 fixtures/golden-cases.json 与 spec/semantics.md）。
 */
class CalculatorEngineTest {

    private fun assertValue(input: String, expected: String, angle: Angle = Angle.DEG) {
        val r = CalculatorEngine.evaluate(input, angle)
        assertTrue(r is EvalResult.Ok, "期望 $input 成功，实际 $r")
        assertEquals(expected, CalculatorFormatter.format(r.value), "输入: $input")
    }

    private fun assertApprox(input: String, expected: Double, tolerance: Double = 1e-12, angle: Angle = Angle.DEG) {
        val r = CalculatorEngine.evaluate(input, angle)
        assertTrue(r is EvalResult.Ok, "期望 $input 成功，实际 $r")
        val v = r.value
        assertTrue(kotlin.math.abs(v - expected) <= tolerance, "输入 $input 期望 ≈$expected，实际 $v")
    }

    private fun assertError(input: String, code: ErrorCode, angle: Angle = Angle.DEG) {
        val r = CalculatorEngine.evaluate(input, angle)
        assertTrue(r is EvalResult.Err, "期望 $input 报错 $code，实际 $r")
        assertEquals(code, r.code, "输入: $input")
    }

    // ---- percent ----

    @Test
    fun percentUsesContextForAdditiveOperands() {
        assertValue("100+20%", "120")
        assertValue("100-20%", "80")
        assertValue("100+10%+10%", "121")
        assertValue("100-10%-10%", "81")
        assertValue("100+(20%)", "120")
        assertValue("(100+20%)", "120")
        assertValue("100+20%-5", "115")
        assertValue("100+-10%", "90")
        assertValue("100+0%", "100")
    }

    @Test
    fun percentDividesBy100OutsideAdditiveContext() {
        assertValue("50%", "0.5")
        assertValue("200×10%", "20")
        assertValue("50×10%", "5")
        assertValue("200÷10%", "2000")
        assertValue("50%+10%", "0.6")
        assertValue("10%+100", "100.1")
        assertValue("100+20%×2", "100.4")
        assertValue("100×(1+10%)", "110")
        assertValue("200×10%+5", "25")
        assertError("100÷0%", ErrorCode.DIV_ZERO)
    }

    // ---- implicit multiplication ----

    @Test
    fun implicitExponentAndConstantE() {
        assertValue("1e21", "1e+21")
        assertValue("2e3", "2000")
        assertApprox("2e", 5.43656365691809)
        assertValue("2e21", "2e+21")
    }

    @Test
    fun implicitMultiplicationRules() {
        assertApprox("2π", 6.283185307179586)
        assertValue("2(3+4)", "14")
        assertValue("2(3+1)", "8")
        assertValue("(1+2)(3+4)", "21")
        assertApprox("π2", 6.283185307179586)
        assertValue("e2", "5.43656365691809")
        assertValue("(1+2)3", "9")
        assertValue("(1+2)0.5", "1.5")
        assertValue("sin(30)2", "1", Angle.DEG)
        assertValue("(1+2)(3+4)2", "42")
        assertApprox("2π^2", 19.739208802178716)
        assertValue("2sin(30)", "1", Angle.DEG)
        assertValue("3sin(30)", "1.5", Angle.DEG)
        assertValue("2sqrt(9)", "6")
        assertValue("2(3)sin(30)", "3", Angle.DEG)
        assertValue("1e3(2)", "2000")
        assertValue("(2+1)2^2", "12")
        assertApprox("pi", 3.141592653589793)
    }

    @Test
    fun implicitMultiplicationKeepsInvalidForms() {
        assertError("2.5.3", ErrorCode.SYNTAX)
        assertError("10%3", ErrorCode.SYNTAX)
        assertError(".5.5", ErrorCode.SYNTAX)
        assertError("πpi", ErrorCode.UNKNOWN)
        assertError("ab", ErrorCode.UNKNOWN)
        assertError("2foo", ErrorCode.UNKNOWN)
        assertError("2sqrt", ErrorCode.SYNTAX)
    }

    // ---- precedence ----

    @Test
    fun precedenceRules() {
        assertValue("2^3^2", "512")
        assertValue("-2^2", "-4")
        assertValue("2^-3", "0.125")
        assertValue("2+3×4", "14")
        assertValue("(2+3)×4", "20")
        assertValue("2+3", "5")
        assertValue("2^10", "1024")
        assertValue("-5+3", "-2")
        assertValue("3×(-2)", "-6")
    }

    // ---- functions ----

    @Test
    fun functions() {
        assertValue("sin(30)", "0.5", Angle.DEG)
        assertValue("sin(π÷2)", "1", Angle.RAD)
        assertValue("asin(0.5)", "30", Angle.DEG)
        assertValue("log(1000)", "3")
        assertValue("ln(e)", "1")
        assertValue("sqrt(81)", "9")
        assertValue("16^0.5", "4")
        assertValue("mod(7,3)", "1")
        assertError("mod(7,3,2)", ErrorCode.SYNTAX)
        assertValue("cos(0)", "1")
        assertValue("abs(-7)", "7")
        assertApprox("sin(200)", 0.0, 1e-12, Angle.GRAD)
        assertValue("mod(-7,3)", "-1")
        assertValue("2×mod(10,3)+1", "3")
        assertValue("mod(10,mod(7,4))", "1")
        assertError("mod(10,0)", ErrorCode.DIV_ZERO)
        assertError("mod(10)", ErrorCode.SYNTAX)
    }

    // ---- errors ----

    @Test
    fun errorCodes() {
        assertError("5÷0", ErrorCode.DIV_ZERO)
        assertError("sqrt(-1)", ErrorCode.DOMAIN)
        assertError("log(0)", ErrorCode.DOMAIN)
        assertError("2+", ErrorCode.SYNTAX)
        assertError("(2+3", ErrorCode.SYNTAX)
        assertError("", ErrorCode.EMPTY)
        assertError("2 # 3", ErrorCode.UNKNOWN)
        assertError("foo(1)", ErrorCode.UNKNOWN)
        assertError("10%3", ErrorCode.SYNTAX)
        assertError("tan(90)", ErrorCode.DOMAIN)
    }

    // ---- formatting ----

    @Test
    fun formattingRules() {
        assertValue("0.1+0.2", "0.3")
        assertValue("-0", "0")
        assertValue("1.5+2.5", "4")
        assertEquals("0.333333333333333", CalculatorFormatter.format(1.0 / 3.0))
        assertEquals("1e-7", CalculatorFormatter.format(1e-7))
        assertEquals("1e+21", CalculatorFormatter.format(1e21))
        assertEquals("2e+21", CalculatorFormatter.format(2e21))
        assertEquals("0", CalculatorFormatter.format(0.0))
        assertEquals("0", CalculatorFormatter.format(-0.0))
        assertEquals("Error", CalculatorFormatter.format(Double.NaN))
    }
}
