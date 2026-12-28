package com.zenkit.calculator.domain

/**
 * 科学计算键盘的 inv 映射：inv 打开时三角函数 / 对数 / 根号切换为反函数或平方。
 */
object ScientificKeypad {

    /** 返回 (显示标签, 插入表达式片段)。未知 key 原样返回。 */
    fun resolve(key: String, inv: Boolean): Pair<String, String> {
        if (!inv) {
            return when (key) {
                "sin" -> "sin" to "sin("
                "cos" -> "cos" to "cos("
                "tan" -> "tan" to "tan("
                "ln" -> "ln" to "ln("
                "log" -> "log" to "log("
                "sqrt" -> "√" to "sqrt("
                "sqr" -> "x²" to "sqr("
                else -> key to key
            }
        }
        return when (key) {
            "sin" -> "sin⁻¹" to "asin("
            "cos" -> "cos⁻¹" to "acos("
            "tan" -> "tan⁻¹" to "atan("
            "ln" -> "eˣ" to "exp("
            "log" -> "10ˣ" to "pow10("
            "sqrt" -> "x²" to "sqr("
            "sqr" -> "√" to "sqrt("
            else -> key to key
        }
    }
}
