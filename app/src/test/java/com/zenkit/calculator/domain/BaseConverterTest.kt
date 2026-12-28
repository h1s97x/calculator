package com.zenkit.calculator.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class BaseConverterTest {

    private fun ok(input: String, base: Int): Map<Int, String> {
        val r = BaseConverter.convert(input, base)
        assertTrue(r is BaseConverter.Result.Ok, "期望 $input 成功，实际 $r")
        return (r as BaseConverter.Result.Ok).values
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
}
