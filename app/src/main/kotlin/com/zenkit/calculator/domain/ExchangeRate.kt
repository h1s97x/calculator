package com.zenkit.calculator.domain

import java.net.ConnectException
import java.net.NoRouteToHostException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.Locale
import javax.net.ssl.SSLException

data class CurrencyInfo(
    val code: String,
    val name: String,
    val symbol: String,
)

/**
 * 汇率表：`cnyPerUnit[code]` 表示 1 单位该币种可兑换的人民币金额，CNY 固定为 1。
 * 纯 Kotlin，离线可用，支持手动编辑、序列化缓存与可替换的联网来源。
 */
data class ExchangeRateTable(
    val cnyPerUnit: Map<String, Double>,
    val updatedAt: Long = 0L,
) {

    fun rate(code: String): Double? = cnyPerUnit[code]

    fun convert(amount: Double, fromCode: String, toCode: String): Double? {
        if (!amount.isFinite()) return null
        val from = cnyPerUnit[fromCode] ?: return null
        val to = cnyPerUnit[toCode] ?: return null
        if (!from.isFinite() || !to.isFinite() || from <= 0.0 || to <= 0.0) return null
        // 零金额换算结果恒为零，避免极端汇率比（from / to 溢出为无穷）时 0 × ∞ 得到 NaN。
        if (amount == 0.0) return 0.0
        // 先求汇率比再乘金额，避免金额与较大源汇率先相乘时中间溢出。
        val result = amount * (from / to)
        return if (result.isFinite()) result else null
    }

    fun withRate(code: String, cnyPerUnitValue: Double): ExchangeRateTable {
        if (code == BASE_CODE || code !in DEFAULT_RATES || !cnyPerUnitValue.isFinite() || cnyPerUnitValue <= 0.0) {
            return this
        }
        val next = LinkedHashMap(cnyPerUnit)
        next[code] = cnyPerUnitValue
        return copy(cnyPerUnit = next)
    }

    /** 简单文本格式：每行 `CODE=rate`，使用 Locale.US 保证小数点为 `.`。 */
    fun serialize(): String {
        val sb = StringBuilder()
        for (c in DEFAULT_CURRENCIES) {
            val v = cnyPerUnit[c.code] ?: continue
            if (sb.isNotEmpty()) sb.append('\n')
            val fixed = String.format(Locale.US, "%.8f", v)
            // 极小正数按 8 位小数会舍入成 0，重新解析时被当成非法缓存；此时保留可回读的原始数值文本。
            val text = if (fixed.toDoubleOrNull()?.let { it > 0.0 } == true) fixed else v.toString()
            sb.append(c.code).append('=').append(text)
        }
        return sb.toString()
    }

    companion object {
        const val BASE_CODE = "CNY"

        val DEFAULT_CURRENCIES: List<CurrencyInfo> = listOf(
            CurrencyInfo("CNY", "人民币", "¥"),
            CurrencyInfo("USD", "美元", "$"),
            CurrencyInfo("EUR", "欧元", "€"),
            CurrencyInfo("GBP", "英镑", "£"),
            CurrencyInfo("JPY", "日元", "¥"),
            CurrencyInfo("HKD", "港币", "HK$"),
            CurrencyInfo("KRW", "韩元", "₩"),
            CurrencyInfo("AUD", "澳元", "A$"),
            CurrencyInfo("CAD", "加元", "C$"),
            CurrencyInfo("SGD", "新加坡元", "S$"),
            CurrencyInfo("CHF", "瑞士法郎", "Fr"),
            CurrencyInfo("THB", "泰铢", "฿"),
            CurrencyInfo("RUB", "卢布", "₽"),
        )

        /** 内置参考汇率（1 单位外币 = X 人民币），可手动编辑或联网刷新。 */
        val DEFAULT_RATES: Map<String, Double> = linkedMapOf(
            "CNY" to 1.0,
            "USD" to 7.15,
            "EUR" to 7.80,
            "GBP" to 9.25,
            "JPY" to 0.0475,
            "HKD" to 0.92,
            "KRW" to 0.0052,
            "AUD" to 4.67,
            "CAD" to 5.20,
            "SGD" to 5.55,
            "CHF" to 8.10,
            "THB" to 0.21,
            "RUB" to 0.078,
        )

        fun defaults(updatedAt: Long = 0L): ExchangeRateTable =
            ExchangeRateTable(LinkedHashMap(DEFAULT_RATES), updatedAt)

        /**
         * 解析缓存文本；格式损坏或缺少有效汇率时回退内置默认表，并把更新时间清零
         * （内置默认汇率并非联网刷新结果，不能沿用旧的刷新时间）。
         * 缺失的币种用内置默认值补齐。
         */
        fun parseOrDefault(raw: String?, updatedAt: Long): ExchangeRateTable {
            if (raw.isNullOrBlank()) return defaults()
            val parsed = LinkedHashMap<String, Double>()
            var validEntries = 0
            for (line in raw.lines()) {
                val trimmed = line.trim()
                if (trimmed.isEmpty()) continue
                val idx = trimmed.indexOf('=')
                if (idx <= 0 || idx == trimmed.length - 1) return defaults()
                val code = trimmed.substring(0, idx).trim().uppercase()
                val value = trimmed.substring(idx + 1).trim().toDoubleOrNull()
                if (code !in DEFAULT_RATES.keys || value == null || !value.isFinite() || value <= 0.0) {
                    return defaults()
                }
                if (code == BASE_CODE) {
                    parsed[code] = 1.0
                } else {
                    parsed[code] = value
                }
                validEntries += 1
            }
            if (validEntries == 0) return defaults()
            val merged = LinkedHashMap<String, Double>()
            for (c in DEFAULT_CURRENCIES) {
                merged[c.code] = if (c.code == BASE_CODE) 1.0 else parsed[c.code] ?: DEFAULT_RATES.getValue(c.code)
            }
            return ExchangeRateTable(merged, updatedAt)
        }
    }
}

/** 可替换的汇率来源：返回 `cnyPerUnit` 表；失败时抛异常。 */
fun interface ExchangeRateFetcher {
    fun fetch(): Map<String, Double>
}

/**
 * 汇率刷新失败原因翻译：把网络异常、HTTP 状态码与接口 error-type 转为面向用户的中文提示。
 * 纯 Kotlin，便于在 JVM 单测中直接覆盖。
 */
object ExchangeRateErrors {

    fun describe(error: Throwable): String = when (error) {
        is SocketTimeoutException -> "连接超时，请检查网络后重试"
        is UnknownHostException -> "无法解析服务器地址，请检查网络"
        is NoRouteToHostException -> "网络不可用，请检查网络连接"
        is ConnectException -> "无法连接服务器，请检查网络"
        is SSLException -> "安全连接失败，请稍后重试"
        else -> error.message?.takeIf { it.isNotBlank() } ?: "网络异常"
    }

    fun describeHttp(code: Int): String = when {
        code == 429 -> "请求过于频繁（HTTP 429），请稍后再试"
        code in 500..599 -> "服务器暂时不可用（HTTP $code），请稍后再试"
        code in 400..499 -> "请求被服务器拒绝（HTTP $code）"
        else -> "服务器返回异常状态（HTTP $code）"
    }

    fun describeApiError(type: String): String = when (val key = type.trim().lowercase()) {
        "quota-reached" -> "今日刷新次数已达上限，请明天再试"
        "unsupported-code" -> "接口不支持该币种"
        "invalid-key", "inactive-account" -> "接口凭据无效"
        "malformed-request" -> "请求格式有误"
        "" -> "接口返回错误"
        else -> "接口返回错误（$key）"
    }
}

sealed interface RefreshOutcome {
    data class Success(val table: ExchangeRateTable) : RefreshOutcome
    data class Failure(val message: String, val cachedTable: ExchangeRateTable) : RefreshOutcome
}

/**
 * 汇率仓库：管理当前表与刷新回退逻辑。刷新失败时保留本地缓存表。
 */
class ExchangeRateRepository(
    private val fetcher: ExchangeRateFetcher?,
    initial: ExchangeRateTable,
) {
    var current: ExchangeRateTable = initial
        private set

    fun updateManual(table: ExchangeRateTable) {
        current = table
    }

    fun refresh(now: Long): RefreshOutcome {
        if (fetcher == null) {
            return RefreshOutcome.Failure("未配置汇率接口", current)
        }
        return try {
            val fetched = fetcher.fetch()
            val merged = LinkedHashMap<String, Double>()
            merged[ExchangeRateTable.BASE_CODE] = 1.0
            var freshCount = 0
            for (c in ExchangeRateTable.DEFAULT_CURRENCIES) {
                if (c.code == ExchangeRateTable.BASE_CODE) continue
                val fresh = fetched[c.code]
                // 当前表缺失或值非法时退回内置默认值，保证刷新后仍包含全部币种。
                val fallback = current.cnyPerUnit[c.code]?.takeIf { it.isFinite() && it > 0.0 }
                    ?: ExchangeRateTable.DEFAULT_RATES.getValue(c.code)
                if (fresh != null && fresh.isFinite() && fresh > 0.0) {
                    merged[c.code] = fresh
                    freshCount += 1
                } else {
                    merged[c.code] = fallback
                }
            }
            if (freshCount == 0) {
                RefreshOutcome.Failure("未获取到有效汇率", current)
            } else {
                val next = ExchangeRateTable(merged, now)
                current = next
                RefreshOutcome.Success(next)
            }
        } catch (e: Exception) {
            RefreshOutcome.Failure(ExchangeRateErrors.describe(e), current)
        }
    }
}
