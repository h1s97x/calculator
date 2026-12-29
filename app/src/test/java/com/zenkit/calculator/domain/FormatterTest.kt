package com.zenkit.calculator.domain

import kotlin.test.Test
import kotlin.test.assertEquals

class FormatterTest {

    @Test
    fun calculatorFormatterNonFiniteReturnsError() {
        assertEquals("Error", CalculatorFormatter.format(Double.NaN))
        assertEquals("Error", CalculatorFormatter.format(Double.POSITIVE_INFINITY))
        assertEquals("Error", CalculatorFormatter.format(Double.NEGATIVE_INFINITY))
    }

    @Test
    fun calculatorFormatterZeroAndNegativeZero() {
        assertEquals("0", CalculatorFormatter.format(0.0))
        assertEquals("0", CalculatorFormatter.format(-0.0))
    }

    @Test
    fun calculatorFormatterFixedAndScientificThresholds() {
        assertEquals("0.000001", CalculatorFormatter.format(1e-6))
        assertEquals("0.0000015", CalculatorFormatter.format(1.5e-6))
        assertEquals("1e-7", CalculatorFormatter.format(1e-7))
        assertEquals("-1e-7", CalculatorFormatter.format(-1e-7))
        assertEquals("1e-10", CalculatorFormatter.format(1e-10))
        assertEquals("9.999999999e-11", CalculatorFormatter.format(9.999999999e-11))
        assertEquals("999999999999999", CalculatorFormatter.format(999999999999999.0))
        assertEquals("1e+15", CalculatorFormatter.format(1e15))
        assertEquals("1e+20", CalculatorFormatter.format(1e20))
        assertEquals("1e+21", CalculatorFormatter.format(1e21))
    }

    @Test
    fun calculatorFormatterRoundsToFifteenSignificantDigits() {
        assertEquals("0.333333333333333", CalculatorFormatter.format(1.0 / 3.0))
        assertEquals("0.666666666666667", CalculatorFormatter.format(2.0 / 3.0))
        assertEquals("0.142857142857143", CalculatorFormatter.format(1.0 / 7.0))
        assertEquals("3.14159265358979", CalculatorFormatter.format(Math.PI))
        assertEquals("2.71828182845905", CalculatorFormatter.format(Math.E))
    }

    @Test
    fun calculatorFormatterExtremeDoubleValues() {
        assertEquals("4.9406564584e-324", CalculatorFormatter.format(Double.MIN_VALUE))
        assertEquals("1.7976931349e+308", CalculatorFormatter.format(Double.MAX_VALUE))
        assertEquals("-4.9406564584e-324", CalculatorFormatter.format(-Double.MIN_VALUE))
    }

    @Test
    fun conversionFormatterNonFiniteReturnsError() {
        assertEquals("错误", ConversionFormatter.format(Double.NaN))
        assertEquals("错误", ConversionFormatter.format(Double.POSITIVE_INFINITY))
        assertEquals("错误", ConversionFormatter.format(Double.NEGATIVE_INFINITY))
    }

    @Test
    fun conversionFormatterZeroAndTrailingZeros() {
        assertEquals("0", ConversionFormatter.format(0.0))
        assertEquals("0", ConversionFormatter.format(-0.0))
        assertEquals("12.34", ConversionFormatter.format(12.340000, 6))
        assertEquals("100", ConversionFormatter.format(100.0))
        assertEquals("0", ConversionFormatter.format(0.000004, 4))
        assertEquals("0", ConversionFormatter.format(-0.000004, 4))
    }

    @Test
    fun conversionFormatterRoundsHalfUpToMaxDecimals() {
        assertEquals("0.3333", ConversionFormatter.format(1.0 / 3.0, 4))
        assertEquals("0.6667", ConversionFormatter.format(2.0 / 3.0, 4))
        assertEquals("1.2346", ConversionFormatter.format(1.23455, 4))
        assertEquals("-1.2346", ConversionFormatter.format(-1.23455, 4))
        assertEquals("3", ConversionFormatter.format(2.5, 0))
        assertEquals("-3", ConversionFormatter.format(-2.5, 0))
        assertEquals("123.46", ConversionFormatter.format(123.456, 2))
    }

    @Test
    fun conversionFormatterSwitchesToScientificAtThresholds() {
        assertEquals("0.000001", ConversionFormatter.format(1e-6))
        assertEquals("1e-7", ConversionFormatter.format(1e-7))
        assertEquals("-1e-7", ConversionFormatter.format(-1e-7))
        assertEquals("999999999999", ConversionFormatter.format(999999999999.0))
        assertEquals("1000000000000", ConversionFormatter.format(1e12))
        assertEquals("1e+15", ConversionFormatter.format(1e15))
    }
}
