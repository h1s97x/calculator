package com.zenkit.calculator.domain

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
    )

    fun keySpeech(key: String): String? {
        if (key == "=") return null
        if (key.length == 1 && key[0].isDigit()) return key
        return KEY_MAP[key]
    }

    fun resultSpeech(result: String): String = "等于 $result"

    fun errorSpeech(): String = "无法计算"

    fun voiceEnabledSpeech(): String = "语音播报已开启"
}
