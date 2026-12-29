package com.zenkit.calculator.domain

import java.math.BigInteger

/**
 * 进制互转：十进制 / 二进制 / 八进制 / 十六进制（整数，支持负数与任意长度）。
 */
object BaseConverter {

    val BASES: List<Int> = listOf(10, 2, 8, 16)

    private const val STRICT_DIGITS = "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZ"

    sealed interface Result {
        data object Empty : Result
        data class Ok(val values: Map<Int, String>) : Result
        data class Err(val message: String) : Result
    }

    /**
     * 把 [fromBase] 进制的输入转换为其它三种进制的字符串（十六进制大写）。
     */
    fun convert(input: String, fromBase: Int): Result {
        val text = input.trim()
        if (text.isEmpty()) return Result.Empty
        val allowed = when (fromBase) {
            2 -> "输入不合法：二进制只能输入 0 和 1"
            8 -> "输入不合法：八进制只能输入 0-7"
            10 -> "输入不合法：十进制只能输入 0-9 和负号"
            16 -> "输入不合法：十六进制只能输入 0-9 与 A-F"
            else -> "输入不合法：含有 ${baseName(fromBase)} 进制不支持的字符"
        }
        val normalized = text.uppercase()
        if (!isStrictNumber(normalized, fromBase)) return Result.Err(allowed)
        val n = try {
            BigInteger(normalized, fromBase)
        } catch (e: NumberFormatException) {
            return Result.Err(allowed)
        }
        val values = linkedMapOf<Int, String>()
        for (base in BASES) {
            values[base] = format(n, base)
        }
        return Result.Ok(values)
    }

    /**
     * 仅接受「可选单个负号 + 至少一位该进制允许的 ASCII 数字」：
     * 拒绝前导加号、全角符号与其它 Unicode 数字（`BigInteger` 本身会宽容接受它们，与输入提示不符）。
     */
    private fun isStrictNumber(normalized: String, base: Int): Boolean {
        if (base !in 2..36) return false
        val body = if (normalized.startsWith('-')) normalized.substring(1) else normalized
        if (body.isEmpty()) return false
        val valid = STRICT_DIGITS.substring(0, base)
        return body.all { it in valid }
    }

    fun format(value: BigInteger, base: Int): String = value.toString(base).uppercase()

    fun baseName(base: Int): String = when (base) {
        2 -> "二"
        8 -> "八"
        10 -> "十"
        16 -> "十六"
        else -> "$base "
    }
}
