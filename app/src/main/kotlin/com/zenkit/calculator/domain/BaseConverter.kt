package com.zenkit.calculator.domain

import java.math.BigInteger

/**
 * 进制互转：十进制 / 二进制 / 八进制 / 十六进制（整数，支持负数与任意长度）。
 */
object BaseConverter {

    val BASES: List<Int> = listOf(10, 2, 8, 16)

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
        val allowed = if (fromBase == 10) "输入不合法（仅支持 0-9 和负号）" else
            "输入不合法（仅支持 ${baseName(fromBase)} 进制字符）"
        val normalized = text.uppercase()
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

    fun format(value: BigInteger, base: Int): String = value.toString(base).uppercase()

    fun baseName(base: Int): String = when (base) {
        2 -> "二"
        8 -> "八"
        10 -> "十"
        16 -> "十六"
        else -> "$base "
    }
}
