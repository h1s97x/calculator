package com.zenkit.calculator.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ScientificExtraTest {

    private fun assertValue(input: String, expected: String, angle: Angle = Angle.DEG) {
        val r = CalculatorEngine.evaluate(input, angle)
        assertTrue(r is EvalResult.Ok, "期望 $input 成功，实际 $r")
        assertEquals(expected, CalculatorFormatter.format(r.value), "输入: $input")
    }

    private fun assertError(input: String, code: ErrorCode, angle: Angle = Angle.DEG) {
        val r = CalculatorEngine.evaluate(input, angle)
        assertTrue(r is EvalResult.Err, "期望 $input 报错 $code，实际 $r")
        assertEquals(code, r.code, "输入: $input")
    }

    private fun assertApprox(input: String, expected: Double, tolerance: Double = 1e-12, angle: Angle = Angle.DEG) {
        val r = CalculatorEngine.evaluate(input, angle)
        assertTrue(r is EvalResult.Ok, "期望 $input 成功，实际 $r")
        val v = r.value
        assertTrue(kotlin.math.abs(v - expected) <= tolerance, "输入 $input 期望 ≈$expected，实际 $v")
    }

    @Test
    fun factorialBasic() {
        assertValue("0!", "1")
        assertValue("1!", "1")
        assertValue("5!", "120")
        assertValue("10!", "3628800")
        assertValue("20!", "2.43290200817664e+18")
    }

    @Test
    fun factorialPrecedence() {
        assertValue("3!+2", "8")
        assertValue("2+3!", "8")
        assertValue("(2+3)!", "120")
        assertValue("3!×2", "12")
        assertValue("5!÷2", "60")
        assertValue("2^3!", "64")
        assertValue("-3!", "-6")
    }

    @Test
    fun factorialDomainErrors() {
        assertError("(-1)!", ErrorCode.DOMAIN)
        assertError("2.5!", ErrorCode.DOMAIN)
        assertError("171!", ErrorCode.DOMAIN)
        assertError("!", ErrorCode.SYNTAX)
    }

    @Test
    fun factorialUpperBoundaryAndOverflow() {
        val r = CalculatorEngine.evaluate("170!")
        assertTrue(r is EvalResult.Ok, "170! 应可求值，实际 $r")
        val expected = 7.257415615307999e306
        val rel = kotlin.math.abs(r.value - expected) / expected
        assertTrue(rel < 1e-12, "170! 期望 ≈$expected，实际 ${r.value}")
        assertError("1e308+1e308", ErrorCode.DOMAIN)
        assertError("1e308×10", ErrorCode.DOMAIN)
        assertError("(-1)^0.5", ErrorCode.DOMAIN)
        assertError("pow10(400)", ErrorCode.DOMAIN)
    }

    @Test
    fun trigonometryGradAndInverseDomainEdges() {
        assertApprox("cos(90)", 0.0, 1e-12, Angle.DEG)
        assertApprox("tan(50)", 1.0, 1e-12, Angle.GRAD)
        assertError("tan(100)", ErrorCode.DOMAIN, Angle.GRAD)
        assertError("asin(1.5)", ErrorCode.DOMAIN)
        assertError("acos(-2)", ErrorCode.DOMAIN)
        assertError("ln(0)", ErrorCode.DOMAIN)
    }

    @Test
    fun unaryAndPostfixPrecedenceEdges() {
        assertValue("--2", "2")
        assertValue("-+2", "-2")
        assertValue("2×-3", "-6")
        assertValue("2^-3^2", "0.001953125")
        assertValue("0^0", "1")
        assertValue("50%^2", "0.25")
        assertValue("3!!", "720")
        assertValue("mod(5,-3)", "2")
    }

    @Test
    fun inverseFunctions() {
        assertValue("exp(0)", "1")
        assertValue("pow10(3)", "1000")
        assertValue("sqr(4)", "16")
        assertValue("sqr(-3)", "9")
        assertValue("sqrt(sqr(3))", "3")
        assertValue("ln(exp(2))", "2")
        assertValue("log(pow10(2))", "2")
        assertError("exp(1000)", ErrorCode.DOMAIN)
    }

    @Test
    fun inverseSessionBackspaceRemovesWholeFragment() {
        val s = CalculatorSession()
        s.press("pow10(")
        s.press("⌫")
        assertEquals("", s.expression)
        s.press("exp(")
        s.press("⌫")
        assertEquals("", s.expression)
        s.press("sqr(")
        s.press("⌫")
        assertEquals("", s.expression)
        s.press("sqrt(")
        s.press("⌫")
        assertEquals("", s.expression)
    }

    @Test
    fun scientificKeypadInvMapping() {
        assertEquals("sin" to "sin(", ScientificKeypad.resolve("sin", false))
        assertEquals("sin⁻¹" to "asin(", ScientificKeypad.resolve("sin", true))
        assertEquals("cos⁻¹" to "acos(", ScientificKeypad.resolve("cos", true))
        assertEquals("tan⁻¹" to "atan(", ScientificKeypad.resolve("tan", true))
        assertEquals("ln" to "ln(", ScientificKeypad.resolve("ln", false))
        assertEquals("eˣ" to "exp(", ScientificKeypad.resolve("ln", true))
        assertEquals("log" to "log(", ScientificKeypad.resolve("log", false))
        assertEquals("10ˣ" to "pow10(", ScientificKeypad.resolve("log", true))
        assertEquals("√" to "sqrt(", ScientificKeypad.resolve("sqrt", false))
        assertEquals("x²" to "sqr(", ScientificKeypad.resolve("sqrt", true))
        assertEquals("x²" to "sqr(", ScientificKeypad.resolve("sqr", false))
        assertEquals("√" to "sqrt(", ScientificKeypad.resolve("sqr", true))
        assertEquals("AC" to "AC", ScientificKeypad.resolve("AC", true))
    }

    @Test
    fun voiceTextMapping() {
        assertEquals("7", VoiceText.keySpeech("7"))
        assertEquals("加", VoiceText.keySpeech("+"))
        assertEquals("乘", VoiceText.keySpeech("×"))
        assertEquals("圆周率", VoiceText.keySpeech("π"))
        assertEquals("正弦", VoiceText.keySpeech("sin("))
        assertEquals("阶乘", VoiceText.keySpeech("!"))
        assertEquals("弧度", VoiceText.keySpeech("RAD"))
        assertEquals("角度", VoiceText.keySpeech("DEG"))
        assertEquals("反函数", VoiceText.keySpeech("inv"))
        assertNull(VoiceText.keySpeech("="))
        assertEquals("等于 12", VoiceText.resultSpeech("12"))
        assertEquals("无法计算", VoiceText.errorSpeech())
        assertEquals("语音播报已开启", VoiceText.voiceEnabledSpeech())
    }

    @Test
    fun ansTokenUsesProvidedValueWithImplicitMultiplication() {
        fun value(input: String, ans: Double?): String {
            val r = CalculatorEngine.evaluate(input, Angle.DEG, ans)
            assertTrue(r is EvalResult.Ok, "期望 $input 成功，实际 $r")
            return CalculatorFormatter.format(r.value)
        }
        assertEquals("5", value("ans+1", 4.0))
        assertEquals("6", value("2ans", 3.0))
        assertEquals("6", value("ans2", 3.0))
        assertEquals("6", value("ans+2ans", 2.0))
        assertEquals("0.5", value("sin(ans)", 30.0))
        assertEquals("120", value("100+ans%", 20.0))
        val missing = CalculatorEngine.evaluate("ans+1")
        assertTrue(missing is EvalResult.Err)
        assertEquals(ErrorCode.UNKNOWN, missing.code)
    }
}
