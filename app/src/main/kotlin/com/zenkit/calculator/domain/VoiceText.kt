package com.zenkit.calculator.domain

import java.util.Locale

/**
 * 语音播报文案：把按键与计算结果翻译为中文口语文本。
 */
object VoiceText {

    private val KEY_MAP: Map<String, String> = mapOf(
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
        "." to "点",
        "00" to "零零",
        "RAD" to "弧度",
        "DEG" to "角度",
        "inv" to "反函数",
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
        "ans" to "上次结果",
        "M+" to "记忆加",
        "M-" to "记忆减",
        "MR" to "读取记忆",
        "MC" to "清除记忆",
    )

    fun keySpeech(key: String): String? {
        if (key == "=") return null
        if (key.length == 1 && key[0].isDigit()) return key
        return KEY_MAP[key]
    }

    fun resultSpeech(result: String): String = "等于 $result"

    /** 换算结果：例如「等于 200 厘米」「等于 13.986 美元」。 */
    fun resultSpeech(result: String, unitName: String): String = "等于 $result $unitName"

    /** 进制换算：朗读除输入进制外其余三种进制的对应值。 */
    fun radixSpeech(inputBase: Int, values: Map<Int, String>): String? {
        val parts = BaseConverter.BASES.filter { it != inputBase }.mapNotNull { base ->
            val value = values[base]?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            "${BaseConverter.baseName(base)}进制 $value"
        }
        return if (parts.isEmpty()) null else parts.joinToString("，")
    }

    /** 房贷结果：等额本息月供与等额本金首月月供。 */
    fun mortgageSpeech(result: MortgageCalculator.Result): String {
        val monthly = String.format(Locale.US, "%.2f", result.equalInstallment.monthlyPayment)
        val firstMonth = String.format(Locale.US, "%.2f", result.equalPrincipal.firstMonthPayment)
        return "等额本息每月 $monthly 元，等额本金首月 $firstMonth 元"
    }

    fun errorSpeech(): String = "无法计算"

    fun voiceEnabledSpeech(): String = "语音播报已开启"
}
