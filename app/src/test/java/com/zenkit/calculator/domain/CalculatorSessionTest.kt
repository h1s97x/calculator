package com.zenkit.calculator.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** 状态机与历史用例（移植自 legacy fixtures/golden-cases.json 的 sequence / replay 分组）。 */
class CalculatorSessionTest {

    private fun sessionWith(steps: List<String>): CalculatorSession {
        val s = CalculatorSession(clock = { 1000L })
        steps.forEach { s.press(it) }
        return s
    }

    @Test
    fun `continue after equals reuses result`() {
        val s = sessionWith(listOf("2", "+", "3", "=", "×", "4", "="))
        assertEquals("20", s.value)
        assertEquals("5×4", s.expression)
        assertEquals(2, s.history.size)
    }

    @Test
    fun `digit after equals starts new expression`() {
        val s = sessionWith(listOf("2", "+", "3", "=", "7"))
        assertEquals("7", s.value)
        assertEquals("7", s.expression)
    }

    @Test
    fun `preview does not write history`() {
        val s = sessionWith(listOf("2", "+", "3"))
        assertEquals("5", s.preview)
        assertEquals(0, s.history.size)
        assertTrue(!s.evaluated)
    }

    @Test
    fun `equals writes history and keeps full expression`() {
        val s = sessionWith(listOf("2", "+", "3", "="))
        assertEquals("5", s.value)
        assertEquals(1, s.history.size)
        assertEquals("2+3", s.history.first().expression)
        assertEquals("5", s.history.first().value)
    }

    @Test
    fun `backspace after equals edits result`() {
        val s = sessionWith(listOf("9", "×", "9", "=", "⌫"))
        assertEquals("8", s.expression)
        assertEquals("8", s.value)
        assertTrue(!s.evaluated)
    }

    @Test
    fun `backspace removes whole function fragment`() {
        val s = sessionWith(listOf("sqrt(", "9"))
        s.press("⌫")
        s.press("⌫")
        assertEquals("", s.expression)
    }

    @Test
    fun `AC clears expression but keeps history and mode`() {
        val s = sessionWith(listOf("2", "+", "3", "="))
        s.changeMode(Mode.SCIENTIFIC)
        s.changeAngle(Angle.RAD)
        s.press("AC")
        assertEquals("", s.expression)
        assertEquals("0", s.value)
        assertEquals(null, s.error)
        assertEquals(1, s.history.size)
        assertEquals(Mode.SCIENTIFIC, s.mode)
        assertEquals(Angle.RAD, s.angle)
    }

    @Test
    fun `error recovery ignores next error on new input`() {
        val s = sessionWith(listOf("5", "÷", "0", "="))
        assertEquals(ErrorCode.DIV_ZERO, s.error)
        s.press("7")
        assertEquals(null, s.error)
        assertEquals("7", s.expression)
    }

    @Test
    fun `backspace clears error before editing expression`() {
        val s = sessionWith(listOf("5", "÷", "0", "="))
        assertEquals(ErrorCode.DIV_ZERO, s.error)
        s.press("⌫")
        assertEquals(null, s.error)
        assertEquals("5÷", s.expression)
        assertTrue(!s.evaluated)
        // 再输入 0 并求值应重新报除数不能为零。
        s.press("0")
        s.press("=")
        assertEquals(ErrorCode.DIV_ZERO, s.error)
    }

    @Test
    fun `mode switch does not clear expression`() {
        val s = sessionWith(listOf("2", "+", "3"))
        s.changeMode(Mode.SCIENTIFIC)
        assertEquals("2+3", s.expression)
        assertEquals("5", s.preview)
    }

    @Test
    fun `replay restores angle and mode`() {
        val record = HistoryRecord(
            expression = "sin(30)",
            value = "0.5",
            mode = Mode.SCIENTIFIC,
            angle = Angle.DEG,
            timestamp = 1L,
        )
        val s = CalculatorSession(angle = Angle.RAD, mode = Mode.STANDARD, clock = { 1000L })
        s.replay(record)
        assertEquals("0.5", s.value)
        assertEquals(Angle.DEG, s.angle)
        assertEquals(Mode.SCIENTIFIC, s.mode)
        // 回填不写历史
        assertEquals(0, s.history.size)
    }

    @Test
    fun `history is capped at 200 items keeping newest first`() {
        val s = CalculatorSession(clock = { 1000L })
        repeat(200) { i ->
            s.addRecord(HistoryRecord("0+$i", "$i", Mode.STANDARD, Angle.DEG, i.toLong() + 1))
        }
        assertEquals(200, s.history.size)

        s.addRecord(HistoryRecord("1+1", "2", Mode.STANDARD, Angle.DEG, 9999L))
        assertEquals(200, s.history.size)
        assertEquals("1+1", s.history.first().expression)
        assertEquals("1", s.history.last().expression.removePrefix("0+"))
        assertNotNull(s.history.firstOrNull())
    }
}
