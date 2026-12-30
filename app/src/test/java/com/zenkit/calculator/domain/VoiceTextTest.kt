package com.zenkit.calculator.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class VoiceTextTest {

    @Test
    fun digitsAndUnmappedKeys() {
        for (d in '0'..'9') {
            assertEquals(d.toString(), VoiceText.keySpeech(d.toString()))
        }
        assertEquals("零零", VoiceText.keySpeech("00"))
        assertEquals("点", VoiceText.keySpeech("."))
        assertNull(VoiceText.keySpeech("="))
        assertNull(VoiceText.keySpeech("?"))
        assertNull(VoiceText.keySpeech(""))
        assertNull(VoiceText.keySpeech("unknown"))
    }

    @Test
    fun operatorsAndMappedKeys() {
        val expected = mapOf(
            "+" to "加",
            "-" to "减",
            "−" to "减",
            "×" to "乘",
            "*" to "乘",
            "÷" to "除",
            "/" to "除",
            "^" to "的次方",
            "%" to "百分号",
            "!" to "阶乘",
            "(" to "左括号",
            ")" to "右括号",
            "π" to "圆周率",
            "pi" to "圆周率",
            "e" to "自然常数",
            "AC" to "清空",
            "⌫" to "退格",
            "Backspace" to "退格",
            "sin(" to "正弦",
            "cos(" to "余弦",
            "tan(" to "正切",
            "asin(" to "反正弦",
            "acos(" to "反余弦",
            "atan(" to "反正切",
            "ln(" to "自然对数",
            "log(" to "常用对数",
            "exp(" to "指数函数",
            "pow10(" to "十的次方",
            "sqrt(" to "根号",
            "sqr(" to "平方",
            "abs(" to "绝对值",
            "mod(" to "取余",
            "RAD" to "弧度",
            "DEG" to "角度",
            "inv" to "反函数",
            "ans" to "上次结果",
            "M+" to "记忆加",
            "M-" to "记忆减",
            "MR" to "读取记忆",
            "MC" to "清除记忆",
        )
        for ((key, speech) in expected) {
            assertEquals(speech, VoiceText.keySpeech(key), "按键 $key")
        }
    }

    @Test
    fun resultAndFixedPhrases() {
        assertEquals("等于 12", VoiceText.resultSpeech("12"))
        assertEquals("等于 200 厘米", VoiceText.resultSpeech("200", "厘米"))
        assertEquals("无法计算", VoiceText.errorSpeech())
        assertEquals("语音播报已开启", VoiceText.voiceEnabledSpeech())
    }

    @Test
    fun radixSpeechSkipsInputBaseAndBlankValues() {
        val values = mapOf(10 to "255", 2 to "11111111", 8 to "377", 16 to "FF")
        assertEquals("二进制 11111111，八进制 377，十六进制 FF", VoiceText.radixSpeech(10, values))
        assertEquals("十进制 255，八进制 377，十六进制 FF", VoiceText.radixSpeech(2, values))
        assertEquals("十进制 255，二进制 11111111，十六进制 FF", VoiceText.radixSpeech(8, values))
        assertEquals("十进制 255，二进制 11111111，八进制 377", VoiceText.radixSpeech(16, values))
        assertNull(VoiceText.radixSpeech(10, mapOf(10 to "255")))
        assertNull(VoiceText.radixSpeech(10, mapOf(2 to "", 8 to "  ", 16 to "")))
        assertNull(VoiceText.radixSpeech(10, emptyMap()))
        assertEquals("八进制 377", VoiceText.radixSpeech(10, mapOf(8 to "377", 2 to "", 16 to " ")))
    }

    @Test
    fun mortgageSpeechFormatsTwoDecimalsWithDot() {
        val result = MortgageCalculator.Result(
            months = 360,
            equalInstallment = MortgageCalculator.EqualInstallment(1234.5, 100.0, 2000.0),
            equalPrincipal = MortgageCalculator.EqualPrincipal(2000.128, 10.0, 50.0, 1000.0),
        )
        assertEquals("等额本息每月 1234.50 元，等额本金首月 2000.13 元", VoiceText.mortgageSpeech(result))
    }
}
