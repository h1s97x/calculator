package com.zenkit.calculator.domain

import java.util.Locale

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
        if (from <= 0.0 || to <= 0.0) return null
        val result = amount * from / to
        return if (result.isFinite()) result else null
    }

    fun withRate(code: String, cnyPerUnitValue: Double): ExchangeRateTable {
        if (code == BASE_CODE || !cnyPerUnitValue.isFinite() || cnyPerUnitValue <= 0.0) return this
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
            sb.append(c.code).append('=').append(String.format(Locale.US, "%.8f", v))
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
         * 解析缓存文本；格式损坏或缺少有效汇率时返回 null（调用方回退内置默认表）。
         * 缺失的币种用内置默认值补齐。
         */
        fun parseOrDefault(raw: String?, updatedAt: Long): ExchangeRateTable {
            if (raw.isNullOrBlank()) return defaults(updatedAt)
            val parsed = LinkedHashMap<String, Double>()
            var validEntries = 0
            for (line in raw.lines()) {
                val trimmed = line.trim()
                if (trimmed.isEmpty()) continue
                val idx = trimmed.indexOf('=')
                if (idx <= 0 || idx == trimmed.length - 1) return defaults(updatedAt)
                val code = trimmed.substring(0, idx).trim().uppercase()
                val value = trimmed.substring(idx + 1).trim().toDoubleOrNull()
                if (code !in DEFAULT_RATES.keys || value == null || !value.isFinite() || value <= 0.0) {
                    return defaults(updatedAt)
                }
                if (code == BASE_CODE) {
                    parsed[code] = 1.0
                } else {
                    parsed[code] = value
                }
                validEntries += 1
            }
            if (validEntries == 0) return defaults(updatedAt)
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
                val fallback = current.cnyPerUnit[c.code] ?: ExchangeRateTable.DEFAULT_RATES.getValue(c.code)
                if (fresh != null && fresh.isFinite() && fresh > 0.0) {
                    merged[c.code] = fresh
                    freshCount += 1
                } else if (fallback.isFinite() && fallback > 0.0) {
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
            RefreshOutcome.Failure(e.message?.takeIf { it.isNotBlank() } ?: "网络异常", current)
        }
    }
}
