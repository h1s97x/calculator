package com.zenkit.calculator.domain

import java.math.BigInteger
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class BaseConverterTest {

    private fun ok(input: String, base: Int): Map<Int, String> {
        val r = BaseConverter.convert(input, base)
        assertTrue(r is BaseConverter.Result.Ok, "期望 $input 成功，实际 $r")
        return r.values
    }

    private fun err(input: String, base: Int): String {
        val r = BaseConverter.convert(input, base)
        assertTrue(r is BaseConverter.Result.Err, "期望 $input 失败，实际 $r")
        return r.message
    }

    @Test
    fun decimalToOthers() {
        val v = ok("10", 10)
        assertEquals("10", v[10])
        assertEquals("1010", v[2])
        assertEquals("12", v[8])
        assertEquals("A", v[16])
    }

    @Test
    fun hexToOthers() {
        val v = ok("FF", 16)
        assertEquals("255", v[10])
        assertEquals("377", v[8])
        assertEquals("11111111", v[2])
        assertEquals("FF", v[16])
        assertEquals("FF", ok("ff", 16)[16])
    }

    @Test
    fun binaryAndOctalToOthers() {
        val b = ok("1010", 2)
        assertEquals("10", b[10])
        assertEquals("12", b[8])
        assertEquals("A", b[16])
        val o = ok("777", 8)
        assertEquals("511", o[10])
        assertEquals("111111111", o[2])
        assertEquals("1FF", o[16])
    }

    @Test
    fun negativeNumbers() {
        val v = ok("-10", 10)
        assertEquals("-1010", v[2])
        assertEquals("-12", v[8])
        assertEquals("-A", v[16])
        assertEquals("-10", ok("-1010", 2)[10])
    }

    @Test
    fun bigIntegers() {
        val bin = "11111111111111111111111111111111"
        val v = ok(bin, 2)
        assertEquals("4294967295", v[10])
        assertEquals("37777777777", v[8])
        assertEquals("FFFFFFFF", v[16])
    }

    @Test
    fun emptyAndInvalidInputs() {
        assertEquals(BaseConverter.Result.Empty, BaseConverter.convert("", 10))
        assertEquals(BaseConverter.Result.Empty, BaseConverter.convert("   ", 2))
        assertTrue(BaseConverter.convert("2", 2) is BaseConverter.Result.Err)
        assertTrue(BaseConverter.convert("8", 8) is BaseConverter.Result.Err)
        assertTrue(BaseConverter.convert("G", 16) is BaseConverter.Result.Err)
        assertTrue(BaseConverter.convert("12a", 10) is BaseConverter.Result.Err)
        assertTrue(BaseConverter.convert("1.5", 10) is BaseConverter.Result.Err)
    }

    @Test
    fun trimsWhitespaceAndHandlesLeadingZerosAndNegativeZero() {
        val v = ok("  0010  ", 2)
        assertEquals("2", v[10])
        assertEquals("10", v[2])
        assertEquals("2", v[8])
        assertEquals("2", v[16])

        val negZero = ok("-0", 10)
        assertEquals("0", negZero[10])
        assertEquals("0", negZero[2])
        assertEquals("0", negZero[8])
        assertEquals("0", negZero[16])
    }

    @Test
    fun errorMessagesAreBaseSpecific() {
        assertEquals("输入不合法：二进制只能输入 0 和 1", err("2", 2))
        assertEquals("输入不合法：八进制只能输入 0-7", err("8", 8))
        assertEquals("输入不合法：十进制只能输入 0-9 和负号", err("-", 10))
        assertEquals("输入不合法：十六进制只能输入 0-9 与 A-F", err("G", 16))
    }

    @Test
    fun rejectsMalformedSignsDotsAndInternalSpaces() {
        assertTrue(BaseConverter.convert("-", 2) is BaseConverter.Result.Err)
        assertTrue(BaseConverter.convert("--1", 10) is BaseConverter.Result.Err)
        assertTrue(BaseConverter.convert("1 0", 10) is BaseConverter.Result.Err)
        assertTrue(BaseConverter.convert(".", 16) is BaseConverter.Result.Err)
        assertTrue(BaseConverter.convert("F.0", 16) is BaseConverter.Result.Err)
    }

    @Test
    fun arbitraryPrecisionRoundTripsHugeIntegers() {
        val hex = "FFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFF"
        val v = ok(hex, 16)
        assertEquals(
            "115792089237316195423570985008687907853269984665640564039457584007913129639935",
            v[10],
        )
        assertEquals(hex, v[16])
        val back = ok(v[10]!!, 10)
        assertEquals(hex, back[16])
    }

    @Test
    fun rejectsLeadingPlusAndNonAsciiDigits() {
        for (base in BaseConverter.BASES) {
            assertTrue(
                BaseConverter.convert("+10", base) is BaseConverter.Result.Err,
                "base=$base 不应接受前导加号",
            )
        }
        assertEquals("输入不合法：十进制只能输入 0-9 和负号", err("+10", 10))
        assertTrue(BaseConverter.convert("＋10", 10) is BaseConverter.Result.Err)
        assertTrue(BaseConverter.convert("－10", 10) is BaseConverter.Result.Err)
        assertTrue(BaseConverter.convert("１２", 10) is BaseConverter.Result.Err)
        assertTrue(BaseConverter.convert("١٢", 10) is BaseConverter.Result.Err)
    }

    @Test
    fun negativeLowercaseHex() {
        val v = ok("-ff", 16)
        assertEquals("-255", v[10])
        assertEquals("-11111111", v[2])
        assertEquals("-377", v[8])
        assertEquals("-FF", v[16])
    }

    @Test
    fun formatAndBaseNames() {
        assertEquals("-FF", BaseConverter.format(BigInteger.valueOf(-255), 16))
        assertEquals("377", BaseConverter.format(BigInteger.valueOf(255), 8))
        assertEquals("二", BaseConverter.baseName(2))
        assertEquals("八", BaseConverter.baseName(8))
        assertEquals("十", BaseConverter.baseName(10))
        assertEquals("十六", BaseConverter.baseName(16))
        assertEquals("36 ", BaseConverter.baseName(36))
    }
}
