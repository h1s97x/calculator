package com.zenkit.calculator.domain

import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ConversionTablesTest {

    private fun assertConvert(category: ConversionCategory, from: String, to: String, value: Double, expected: Double, tol: Double = 1e-9) {
        val result = category.convert(from, to, value)
        assertNotNull(result, "$from -> $to 无结果")
        assertTrue(abs(result - expected) <= tol * maxOf(1.0, abs(expected)), "$from -> $to: 期望 $expected，实际 $result")
    }

    @Test
    fun lengthConversions() {
        val c = ConversionTables.LENGTH
        assertConvert(c, "m", "cm", 1.0, 100.0)
        assertConvert(c, "km", "m", 1.0, 1000.0)
        assertConvert(c, "in", "cm", 1.0, 2.54)
        assertConvert(c, "ft", "m", 1.0, 0.3048)
        assertConvert(c, "mi", "m", 1.0, 1609.344)
        assertConvert(c, "cm", "m", 100.0, 1.0)
        assertConvert(c, "m", "m", 3.0, 3.0)
    }

    @Test
    fun areaConversions() {
        val c = ConversionTables.AREA
        assertConvert(c, "ha", "m2", 1.0, 10000.0)
        assertConvert(c, "mu", "m2", 1.0, 2000.0 / 3.0)
        assertConvert(c, "m2", "ha", 10000.0, 1.0)
        assertConvert(c, "km2", "m2", 1.0, 1e6)
        assertConvert(c, "m2", "ft2", 1.0, 10.7639104167, 1e-6)
    }

    @Test
    fun volumeConversions() {
        val c = ConversionTables.VOLUME
        assertConvert(c, "l", "ml", 1.0, 1000.0)
        assertConvert(c, "m3", "l", 1.0, 1000.0)
        assertConvert(c, "gal", "l", 1.0, 3.785411784)
        assertConvert(c, "cm3", "ml", 5.0, 5.0)
    }

    @Test
    fun weightConversions() {
        val c = ConversionTables.WEIGHT
        assertConvert(c, "kg", "g", 1.0, 1000.0)
        assertConvert(c, "jin", "g", 1.0, 500.0)
        assertConvert(c, "lb", "g", 1.0, 453.59237)
        assertConvert(c, "oz", "g", 1.0, 28.349523125)
        assertConvert(c, "t", "kg", 1.0, 1000.0)
    }

    @Test
    fun temperatureAffineConversions() {
        val c = ConversionTables.TEMPERATURE
        assertConvert(c, "c", "f", 0.0, 32.0)
        assertConvert(c, "c", "f", 100.0, 212.0)
        assertConvert(c, "f", "c", 32.0, 0.0)
        assertConvert(c, "f", "c", 212.0, 100.0)
        assertConvert(c, "c", "k", 0.0, 273.15)
        assertConvert(c, "k", "c", 273.15, 0.0)
        assertConvert(c, "k", "f", 273.15, 32.0)
        assertConvert(c, "c", "f", -40.0, -40.0)
    }

    @Test
    fun speedConversions() {
        val c = ConversionTables.SPEED
        assertConvert(c, "ms", "kmh", 1.0, 3.6)
        assertConvert(c, "kmh", "ms", 36.0, 10.0)
        assertConvert(c, "mph", "kmh", 1.0, 1.609344)
        assertConvert(c, "kn", "kmh", 1.0, 1.852)
        assertConvert(c, "fts", "ms", 1.0, 0.3048)
    }

    @Test
    fun pressureConversions() {
        val c = ConversionTables.PRESSURE
        assertConvert(c, "atm", "pa", 1.0, 101325.0)
        assertConvert(c, "atm", "kpa", 1.0, 101.325)
        assertConvert(c, "mpa", "kpa", 1.0, 1000.0)
        assertConvert(c, "bar", "kpa", 1.0, 100.0)
        assertConvert(c, "psi", "kpa", 1.0, 6.894757293168)
        assertConvert(c, "mmhg", "pa", 760.0, 101325.0144354, 1e-9)
    }

    @Test
    fun powerConversions() {
        val c = ConversionTables.POWER
        assertConvert(c, "kw", "w", 1.0, 1000.0)
        assertConvert(c, "mw", "kw", 1.0, 1000.0)
        assertConvert(c, "hp", "w", 1.0, 735.49875)
        assertConvert(c, "ihp", "w", 1.0, 745.699871582)
    }

    @Test
    fun timeConversions() {
        val c = ConversionTables.TIME
        assertConvert(c, "h", "min", 1.0, 60.0)
        assertConvert(c, "d", "h", 1.0, 24.0)
        assertConvert(c, "wk", "d", 1.0, 7.0)
        assertConvert(c, "s", "ms", 1.0, 1000.0)
        assertConvert(c, "ms", "us", 1.0, 1000.0)
        assertConvert(c, "us", "ns", 1.0, 1000.0)
        assertConvert(c, "min", "s", 1.5, 90.0)
        assertEquals("h", c.defaultFromId)
        assertEquals("min", c.defaultToId)
    }

    @Test
    fun dataConversions() {
        val c = ConversionTables.DATA
        assertConvert(c, "byte", "bit", 1.0, 8.0)
        assertConvert(c, "kb", "byte", 1.0, 1024.0)
        assertConvert(c, "mb", "kb", 1.0, 1024.0)
        assertConvert(c, "gb", "mb", 1.0, 1024.0)
        assertConvert(c, "tb", "gb", 1.0, 1024.0)
        assertConvert(c, "pb", "tb", 1.0, 1024.0)
        assertConvert(c, "gb", "bit", 1.0, 1024.0 * 1024.0 * 1024.0 * 8.0)
        assertEquals("gb", c.defaultFromId)
        assertEquals("mb", c.defaultToId)
    }

    @Test
    fun energyConversions() {
        val c = ConversionTables.ENERGY
        assertConvert(c, "kj", "j", 1.0, 1000.0)
        assertConvert(c, "cal", "j", 1.0, 4.184)
        assertConvert(c, "kcal", "kj", 1.0, 4.184)
        assertConvert(c, "wh", "j", 1.0, 3600.0)
        assertConvert(c, "kwh", "wh", 1.0, 1000.0)
        assertConvert(c, "ev", "j", 1.0, 1.602176634e-19, 1e-12)
        assertEquals("kcal", c.defaultFromId)
        assertEquals("kj", c.defaultToId)
    }

    @Test
    fun angleConversions() {
        val c = ConversionTables.ANGLE
        assertConvert(c, "deg", "rad", 180.0, Math.PI)
        assertConvert(c, "rad", "deg", Math.PI, 180.0)
        assertConvert(c, "turn", "deg", 1.0, 360.0)
        assertConvert(c, "grad", "deg", 100.0, 90.0)
        assertConvert(c, "deg", "arcmin", 1.0, 60.0)
        assertConvert(c, "deg", "arcsec", 1.0, 3600.0)
        assertEquals("deg", c.defaultFromId)
        assertEquals("rad", c.defaultToId)
    }

    @Test
    fun frequencyConversions() {
        val c = ConversionTables.FREQUENCY
        assertConvert(c, "khz", "hz", 1.0, 1000.0)
        assertConvert(c, "mhz", "khz", 1.0, 1000.0)
        assertConvert(c, "ghz", "mhz", 1.0, 1000.0)
        assertConvert(c, "rpm", "hz", 60.0, 1.0)
        assertConvert(c, "hz", "rpm", 1.0, 60.0)
        assertEquals("ghz", c.defaultFromId)
        assertEquals("mhz", c.defaultToId)
    }

    @Test
    fun invalidUnitsAndValues() {
        val c = ConversionTables.LENGTH
        assertNull(c.convert("m", "unknown", 1.0))
        assertNull(c.convert("unknown", "m", 1.0))
        assertNull(c.convert("m", "cm", Double.NaN))
        assertNull(ConversionTables.byId("unknown"))
        assertEquals(13, ConversionTables.all.size)
        assertEquals(ConversionTables.LENGTH, ConversionTables.byId("length"))
    }

    @Test
    fun formatting() {
        assertEquals("100", ConversionFormatter.format(100.0))
        assertEquals("13.986", ConversionFormatter.format(13.986013986014, 4))
        assertEquals("0.0052", ConversionFormatter.format(0.0052, 6))
        assertEquals("0", ConversionFormatter.format(-0.0))
        assertEquals("1e-7", ConversionFormatter.format(1e-7))
        assertEquals("错误", ConversionFormatter.format(Double.NaN))
    }

    @Test
    fun allCategoryDefaultsAndIdsAreValid() {
        assertEquals(13, ConversionTables.all.map { it.id }.toSet().size)
        for (category in ConversionTables.all) {
            assertEquals(category, ConversionTables.byId(category.id))
            assertNotNull(category.unit(category.defaultFromId), "${category.id} 缺少默认源单位")
            assertNotNull(category.unit(category.defaultToId), "${category.id} 缺少默认目标单位")
            val ids = category.units.map { it.id }
            assertEquals(ids.size, ids.toSet().size, "${category.id} 存在重复单位 ID")
            assertNotNull(category.convert(category.defaultFromId, category.defaultToId, 1.0))
        }
    }

    @Test
    fun everyUnitConvertsToItself() {
        for (category in ConversionTables.all) {
            for (unit in category.units) {
                assertConvert(category, unit.id, unit.id, 12.5, 12.5, 1e-9)
            }
        }
    }

    @Test
    fun roundTripsAcrossUnitsWithinTolerance() {
        val pairs = listOf(
            Triple(ConversionTables.LENGTH, "mi" to "km", 1.609344),
            Triple(ConversionTables.WEIGHT, "lb" to "kg", 0.45359237),
            Triple(ConversionTables.VOLUME, "gal" to "l", 3.785411784),
            Triple(ConversionTables.PRESSURE, "atm" to "psi", 14.695948775513449),
            Triple(ConversionTables.POWER, "hp" to "kw", 0.73549875),
            Triple(ConversionTables.TIME, "wk" to "s", 604800.0),
            Triple(ConversionTables.DATA, "tb" to "gb", 1024.0),
            Triple(ConversionTables.ANGLE, "turn" to "rad", 2.0 * Math.PI),
            Triple(ConversionTables.FREQUENCY, "ghz" to "hz", 1e9),
        )
        for ((category, pair, expected) in pairs) {
            val (from, to) = pair
            val forward = category.convert(from, to, 1.0)
            assertNotNull(forward)
            assertTrue(abs(forward - expected) <= 1e-9 * maxOf(1.0, expected), "$from -> $to: $forward")
            val back = category.convert(to, from, forward)
            assertNotNull(back)
            assertTrue(abs(back - 1.0) <= 1e-9, "$to -> $from 回程: $back")
        }
    }

    @Test
    fun temperatureBoundariesAndRoundTrip() {
        assertConvert(ConversionTables.TEMPERATURE, "c", "k", -273.15, 0.0, 1e-12)
        assertConvert(ConversionTables.TEMPERATURE, "k", "f", 0.0, -459.67, 1e-12)
        assertConvert(ConversionTables.TEMPERATURE, "f", "k", -459.67, 0.0, 1e-9)
        for ((from, to) in listOf("c" to "f", "f" to "k", "k" to "c")) {
            val v = ConversionTables.TEMPERATURE.convert(from, to, 37.0)
            assertNotNull(v)
            val back = ConversionTables.TEMPERATURE.convert(to, from, v)
            assertNotNull(back)
            assertTrue(abs(back - 37.0) <= 1e-9, "$from -> $to -> $from 回程: $back")
        }
    }

    @Test
    fun nonFiniteAndOverflowValuesReturnNull() {
        val c = ConversionTables.LENGTH
        assertNull(c.convert("m", "cm", Double.POSITIVE_INFINITY))
        assertNull(c.convert("m", "cm", Double.NEGATIVE_INFINITY))
        assertNull(c.convert("mi", "mm", 1e308))
        assertNull(ConversionTables.TEMPERATURE.convert("c", "f", 1e308))
        assertNull(ConversionTables.TEMPERATURE.convert("c", "f", Double.NaN))
    }

    @Test
    fun linearOverflowOnlyFailsWhenResultOverflows() {
        val c = ConversionTables.LENGTH
        val huge = c.convert("km", "mi", 1e308)
        assertNotNull(huge)
        assertTrue(huge.isFinite())
        val expected = 1e308 * (1000.0 / 1609.344)
        assertTrue(abs(huge - expected) <= 1e-9 * expected, "期望 ≈$expected，实际 $huge")
        assertNull(c.convert("mi", "mm", 1e308))
        assertNull(c.convert("m", "cm", Double.MAX_VALUE))
    }
}
