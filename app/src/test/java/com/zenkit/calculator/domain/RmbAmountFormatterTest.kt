package com.zenkit.calculator.domain

import java.math.BigDecimal
import kotlin.test.Test
import kotlin.test.assertEquals

class RmbAmountFormatterTest {

    private fun fmt(amount: String) = RmbAmountFormatter.format(BigDecimal(amount))

    @Test
    fun `zero and whole amounts`() {
        assertEquals("零元整", fmt("0"))
        assertEquals("壹元整", fmt("1"))
        assertEquals("壹佰零伍元整", fmt("105"))
        assertEquals("壹仟零壹元整", fmt("1001"))
        assertEquals("壹万元整", fmt("10000"))
        assertEquals("壹拾万元整", fmt("100000"))
        assertEquals("壹佰万元整", fmt("1000000"))
        assertEquals("壹亿元整", fmt("100000000"))
        assertEquals("壹亿零壹元整", fmt("100000001"))
    }

    @Test
    fun `jiao and fen`() {
        assertEquals("壹仟贰佰叁拾肆元伍角陆分", fmt("1234.56"))
        assertEquals("壹佰元伍角", fmt("100.5"))
        assertEquals("壹佰元零伍分", fmt("100.05"))
        assertEquals("壹拾元零伍分", fmt("10.05"))
        assertEquals("伍角", fmt("0.5"))
        assertEquals("伍分", fmt("0.05"))
        assertEquals("伍角陆分", fmt("0.56"))
    }

    @Test
    fun `rounding and negatives`() {
        assertEquals("壹元贰角叁分", fmt("1.234"))
        assertEquals("壹元贰角肆分", fmt("1.235"))
        assertEquals("负壹拾贰元叁角", fmt("-12.3"))
        assertEquals("零元整", fmt("-0"))
    }

    @Test
    fun `overflow and invalid input`() {
        assertEquals("金额超出范围", fmt("1000000000000"))
        assertEquals("无法转换", RmbAmountFormatter.format(Double.NaN))
    }
}
