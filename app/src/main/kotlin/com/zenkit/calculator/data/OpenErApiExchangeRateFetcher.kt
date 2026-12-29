package com.zenkit.calculator.data

import com.zenkit.calculator.domain.ExchangeRateErrors
import com.zenkit.calculator.domain.ExchangeRateFetcher
import com.zenkit.calculator.domain.ExchangeRateTable
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/**
 * 公开免 Key 汇率接口：open.er-api.com（以 CNY 为基准，返回 1 CNY 可兑换的外币数量）。
 * 接口地址可通过构造参数替换；不硬编码任何密钥。
 * 仅在用户手动点击「联网刷新」时调用，不做自动请求。
 */
class OpenErApiExchangeRateFetcher(
    private val endpoint: String = DEFAULT_ENDPOINT,
) : ExchangeRateFetcher {

    override fun fetch(): Map<String, Double> {
        val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            setRequestProperty("Accept", "application/json")
            setRequestProperty("User-Agent", "ZenKitCalculator/2.0")
        }
        try {
            val code = conn.responseCode
            if (code !in 200..299) throw IOException(ExchangeRateErrors.describeHttp(code))
            val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            return parseRates(body)
        } finally {
            conn.disconnect()
        }
    }

    companion object {
        const val DEFAULT_ENDPOINT = "https://open.er-api.com/v6/latest/CNY"
        private const val CONNECT_TIMEOUT_MS = 8_000
        private const val READ_TIMEOUT_MS = 8_000

        /**
         * 解析形如 `{"result":"success","rates":{"USD":0.14,...}}` 的响应，
         * 并换算为 `1 单位外币 = X 人民币`（cnyPerUnit）。
         */
        fun parseRates(body: String): Map<String, Double> {
            val json = try {
                JSONObject(body)
            } catch (e: JSONException) {
                throw IOException("返回数据解析失败", e)
            }
            if (json.optString("result") == "error") {
                throw IOException(ExchangeRateErrors.describeApiError(json.optString("error-type", "")))
            }
            val rates = json.optJSONObject("rates") ?: throw IOException("返回数据缺少 rates 字段")
            val out = LinkedHashMap<String, Double>()
            out[ExchangeRateTable.BASE_CODE] = 1.0
            for (c in ExchangeRateTable.DEFAULT_CURRENCIES) {
                if (c.code == ExchangeRateTable.BASE_CODE) continue
                val perCny = rates.optDouble(c.code, Double.NaN)
                if (perCny.isFinite() && perCny > 0.0) {
                    val cnyPerUnit = 1.0 / perCny
                    if (cnyPerUnit.isFinite() && cnyPerUnit > 0.0) out[c.code] = cnyPerUnit
                }
            }
            if (out.size <= 1) throw IOException("未获取到有效汇率")
            return out
        }
    }
}
