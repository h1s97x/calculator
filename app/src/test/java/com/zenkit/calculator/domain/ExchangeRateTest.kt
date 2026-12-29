package com.zenkit.calculator.domain

import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class ExchangeRateTest {

    private fun assertApprox(actual: Double?, expected: Double, tol: Double = 1e-6) {
        assertNotNull(actual)
        assertTrue(abs(actual - expected) <= tol, "期望 ≈$expected，实际 $actual")
    }

    @Test
    fun defaultConversion() {
        val table = ExchangeRateTable.defaults()
        assertApprox(table.convert(100.0, "CNY", "USD"), 100.0 / 7.15, 1e-9)
        assertApprox(table.convert(100.0, "USD", "CNY"), 715.0, 1e-9)
        assertApprox(table.convert(50.0, "CNY", "CNY"), 50.0, 1e-9)
        assertApprox(table.convert(1.0, "USD", "USD"), 1.0, 1e-9)
        assertEquals(null, table.convert(100.0, "XXX", "CNY"))
        assertEquals(null, table.convert(Double.NaN, "CNY", "USD"))
    }

    @Test
    fun manualRateEditing() {
        val table = ExchangeRateTable.defaults().withRate("USD", 7.0)
        assertApprox(table.convert(100.0, "USD", "CNY"), 700.0)
        // 人民币为基准货币，不可修改
        assertEquals(1.0, table.withRate("CNY", 5.0).rate("CNY"))
        // 非法汇率不生效
        assertEquals(7.0, table.withRate("USD", 0.0).rate("USD"))
        assertEquals(7.0, table.withRate("USD", -1.0).rate("USD"))
        assertEquals(7.0, table.withRate("USD", Double.NaN).rate("USD"))
    }

    @Test
    fun serializeAndParseRoundTrip() {
        val table = ExchangeRateTable.defaults(updatedAt = 123456L).withRate("USD", 7.0123)
        val raw = table.serialize()
        val parsed = ExchangeRateTable.parseOrDefault(raw, 123456L)
        assertEquals(123456L, parsed.updatedAt)
        assertApprox(parsed.rate("USD"), 7.0123, 1e-6)
        assertApprox(parsed.rate("JPY"), 0.0475, 1e-6)
        assertEquals(ExchangeRateTable.DEFAULT_CURRENCIES.size, parsed.cnyPerUnit.size)
    }

    @Test
    fun parseFallbackAndMerge() {
        val defaults = ExchangeRateTable.parseOrDefault(null, 99L)
        assertEquals(99L, defaults.updatedAt)
        assertApprox(defaults.rate("USD"), 7.15)

        val malformed = ExchangeRateTable.parseOrDefault("USD=abc", 5L)
        assertApprox(malformed.rate("USD"), 7.15)

        val partial = ExchangeRateTable.parseOrDefault("USD=7.0\nCNY=5.0", 5L)
        assertApprox(partial.rate("USD"), 7.0)
        assertEquals(1.0, partial.rate("CNY"))
        assertApprox(partial.rate("EUR"), 7.80)
    }

    @Test
    fun refreshSuccessUpdatesTable() {
        val initial = ExchangeRateTable.defaults(updatedAt = 10L)
        val fetcher = ExchangeRateFetcher { mapOf("USD" to 7.0, "EUR" to 7.5) }
        val repo = ExchangeRateRepository(fetcher, initial)
        val outcome = repo.refresh(now = 999L)
        assertTrue(outcome is RefreshOutcome.Success)
        val table = outcome.table
        assertEquals(999L, table.updatedAt)
        assertApprox(table.rate("USD"), 7.0)
        assertApprox(table.rate("EUR"), 7.5)
        // 未返回的币种保留原值
        assertApprox(table.rate("JPY"), initial.rate("JPY")!!)
        assertEquals(table, repo.current)
    }

    @Test
    fun refreshFailureKeepsCachedTable() {
        val initial = ExchangeRateTable.defaults(updatedAt = 10L).withRate("USD", 7.2)
        val fetcher = ExchangeRateFetcher { throw RuntimeException("网络不可用") }
        val repo = ExchangeRateRepository(fetcher, initial)
        val outcome = repo.refresh(now = 999L)
        assertTrue(outcome is RefreshOutcome.Failure)
        assertTrue(outcome.message.contains("网络不可用"))
        assertEquals(initial, outcome.cachedTable)
        assertEquals(initial, repo.current)
        assertEquals(10L, repo.current.updatedAt)
    }

    @Test
    fun refreshWithNoValidRatesFailsAndKeepsCache() {
        val initial = ExchangeRateTable.defaults(updatedAt = 10L)
        val repo = ExchangeRateRepository(fetcher = { mapOf("USD" to 0.0, "EUR" to -1.0) }, initial = initial)
        val outcome = repo.refresh(now = 999L)
        assertTrue(outcome is RefreshOutcome.Failure)
        assertEquals(initial, repo.current)
    }

    @Test
    fun refreshWithoutFetcherFails() {
        val initial = ExchangeRateTable.defaults()
        val repo = ExchangeRateRepository(fetcher = null, initial = initial)
        val outcome = repo.refresh(now = 1L)
        assertTrue(outcome is RefreshOutcome.Failure)
        assertEquals(initial, repo.current)
    }

    @Test
    fun networkErrorsAreDescribedByType() {
        val initial = ExchangeRateTable.defaults(updatedAt = 10L).withRate("USD", 7.2)
        val cases: List<Pair<Exception, String>> = listOf(
            java.net.SocketTimeoutException("timeout") to "连接超时，请检查网络后重试",
            java.net.UnknownHostException("open.er-api.com") to "无法解析服务器地址，请检查网络",
            java.net.ConnectException("refused") to "无法连接服务器，请检查网络",
            java.net.NoRouteToHostException("no route") to "网络不可用，请检查网络连接",
            javax.net.ssl.SSLException("handshake") to "安全连接失败，请稍后重试",
            RuntimeException("") to "网络异常",
        )
        for ((error, expected) in cases) {
            val repo = ExchangeRateRepository(fetcher = { throw error }, initial = initial)
            val outcome = repo.refresh(now = 999L)
            assertTrue(outcome is RefreshOutcome.Failure)
            assertEquals(expected, outcome.message, "异常 " + error.javaClass.simpleName)
            assertEquals(initial, repo.current)
        }
    }

    @Test
    fun httpStatusAndApiErrorTypeAreDescribed() {
        assertEquals("请求过于频繁（HTTP 429），请稍后再试", ExchangeRateErrors.describeHttp(429))
        assertEquals("服务器暂时不可用（HTTP 503），请稍后再试", ExchangeRateErrors.describeHttp(503))
        assertEquals("请求被服务器拒绝（HTTP 404）", ExchangeRateErrors.describeHttp(404))
        assertEquals("服务器返回异常状态（HTTP 302）", ExchangeRateErrors.describeHttp(302))

        assertEquals("今日刷新次数已达上限，请明天再试", ExchangeRateErrors.describeApiError("quota-reached"))
        assertEquals("接口不支持该币种", ExchangeRateErrors.describeApiError("unsupported-code"))
        assertEquals("接口凭据无效", ExchangeRateErrors.describeApiError("invalid-key"))
        assertEquals("请求格式有误", ExchangeRateErrors.describeApiError("malformed-request"))
        assertEquals("接口返回错误", ExchangeRateErrors.describeApiError(""))
        assertEquals("接口返回错误（unknown-type）", ExchangeRateErrors.describeApiError("Unknown-Type"))

        // 接口层抛出的 IOException 携带已翻译的文案，仓库层原样透出
        val repo = ExchangeRateRepository(
            fetcher = { throw java.io.IOException(ExchangeRateErrors.describeHttp(503)) },
            initial = ExchangeRateTable.defaults(),
        )
        val outcome = repo.refresh(now = 5L)
        assertTrue(outcome is RefreshOutcome.Failure)
        assertEquals("服务器暂时不可用（HTTP 503），请稍后再试", outcome.message)
    }
}
