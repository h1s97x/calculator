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

    private fun assertError(input: String, code: ErrorCode) {
        val r = CalculatorEngine.evaluate(input, Angle.DEG)
        assertTrue(r is EvalResult.Err, "期望 $input 报错 $code，实际 $r")
        assertEquals(code, r.code, "输入: $input")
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
}
