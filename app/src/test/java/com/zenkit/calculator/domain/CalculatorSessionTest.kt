package com.zenkit.calculator.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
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
    fun `snapshot round trip restores expression result and settings`() {
        val s = sessionWith(listOf("2", "+", "3", "=", "+", "4"))
        s.changeAngle(Angle.RAD)
        val snapshot = s.snapshot()
        assertEquals("5+4", snapshot.expression)
        assertTrue(!snapshot.evaluated)
        assertEquals("5", snapshot.lastResult)
        assertEquals("2+3", snapshot.lastExpr)
        assertEquals(Angle.RAD, snapshot.angle)

        val restored = CalculatorSession(clock = { 1000L })
        restored.restore(snapshot)
        assertEquals("5+4", restored.expression)
        assertEquals("9", restored.value)
        assertTrue(!restored.evaluated)
        assertEquals(Angle.RAD, restored.angle)
        assertEquals(Mode.STANDARD, restored.mode)
        assertEquals(0, restored.history.size)

        val evaluated = sessionWith(listOf("6", "×", "7", "="))
        val restoredEvaluated = CalculatorSession()
        restoredEvaluated.restore(evaluated.snapshot())
        assertEquals("42", restoredEvaluated.value)
        assertTrue(restoredEvaluated.evaluated)
        assertEquals("6×7", restoredEvaluated.lastExpr)
    }

    @Test
    fun `snapshot restores error state and evaluated without result falls back to preview`() {
        val errorSession = sessionWith(listOf("5", "÷", "0", "="))
        val restoredError = CalculatorSession()
        restoredError.restore(errorSession.snapshot())
        assertEquals(ErrorCode.DIV_ZERO, restoredError.error)
        assertEquals("无法计算", restoredError.value)

        val previewSession = sessionWith(listOf("1", "+", "2"))
        val corrupted = previewSession.snapshot().copy(evaluated = true, lastResult = null)
        val restored = CalculatorSession()
        restored.restore(corrupted)
        assertTrue(!restored.evaluated)
        assertNull(restored.lastResult)
        assertEquals("3", restored.value)
        assertEquals("1+2", restored.expression)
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

    @Test
    fun `empty session shows zero and blank preview`() {
        val s = CalculatorSession()
        assertEquals("", s.preview)
        assertEquals("0", s.value)
        s.press("AC")
        assertEquals("0", s.value)
        assertEquals(0, s.history.size)
    }

    @Test
    fun `backspace on single digit result clears expression`() {
        val s = sessionWith(listOf("5", "=", "⌫"))
        assertEquals("", s.expression)
        assertEquals("0", s.value)
        assertTrue(!s.evaluated)
        assertNull(s.lastResult)
    }

    @Test
    fun `digit or constant start after equals clears previous result`() {
        val s = sessionWith(listOf("2", "+", "3", "=", "(", "1", "+", "1", ")"))
        assertEquals("(1+1)", s.expression)
        assertEquals("2", s.value)
        assertTrue(!s.evaluated)
        assertNull(s.lastResult)

        val p = sessionWith(listOf("2", "+", "3", "=", "π"))
        assertEquals("π", p.expression)
        assertTrue(!p.evaluated)
        assertNull(p.lastResult)
    }

    @Test
    fun `operator after equals continues from result for all operators`() {
        for (op in listOf("+", "-", "×", "÷", "^", "%")) {
            val s = sessionWith(listOf("8", "=", op))
            assertEquals("8$op", s.expression)
            assertTrue(!s.evaluated, "运算符 $op 后应回到编辑态")
        }
    }

    @Test
    fun `replay invalid record shows error without writing history`() {
        val s = CalculatorSession(clock = { 1000L })
        for (key in listOf("2", "+", "3", "=")) s.press(key)
        assertEquals(1, s.history.size)

        s.replay(HistoryRecord("5÷0", "5", Mode.SCIENTIFIC, Angle.RAD, 2L))
        assertEquals(ErrorCode.DIV_ZERO, s.error)
        assertEquals("无法计算", s.value)
        assertEquals("5÷0", s.expression)
        assertEquals(Mode.SCIENTIFIC, s.mode)
        assertEquals(Angle.RAD, s.angle)
        assertEquals(1, s.history.size)
        assertTrue(!s.evaluated)
    }

    @Test
    fun `backspace removes every function fragment`() {
        val fragments = listOf(
            "sin(", "cos(", "tan(", "asin(", "acos(", "atan(",
            "ln(", "log(", "exp(", "pow10(", "sqrt(", "sqr(", "mod(", "abs(",
        )
        for (f in fragments) {
            val s = CalculatorSession()
            s.press(f)
            s.press("⌫")
            assertEquals("", s.expression, "片段 $f 应整体删除")
        }
        val mixed = sessionWith(listOf("1", "+", "cos("))
        mixed.press("⌫")
        assertEquals("1+", mixed.expression)
    }

    @Test
    fun `replaceExpression clears previous result and error`() {
        val s = sessionWith(listOf("5", "÷", "0", "="))
        s.replaceExpression("sqrt(9)")
        assertEquals("sqrt(9)", s.expression)
        assertNull(s.error)
        assertNull(s.lastResult)
        assertNull(s.lastExpr)
        assertEquals("3", s.value)
        assertTrue(!s.evaluated)
    }

    @Test
    fun `angle change keeps expression and preview`() {
        val s = sessionWith(listOf("2", "+", "3"))
        s.changeAngle(Angle.RAD)
        assertEquals("2+3", s.expression)
        assertEquals("5", s.preview)
        s.changeAngle(Angle.GRAD)
        assertEquals("5", s.preview)
        assertTrue(!s.evaluated)
    }

    @Test
    fun `double zero and euler constant start new expression after equals`() {
        val s = sessionWith(listOf("2", "+", "3", "=", "00", "5"))
        assertEquals("005", s.expression)
        assertEquals("5", s.value)
        assertTrue(!s.evaluated)
        assertNull(s.lastResult)

        val zero = sessionWith(listOf("2", "+", "3", "=", "00"))
        assertEquals("00", zero.expression)
        assertEquals("0", zero.value)

        val euler = sessionWith(listOf("2", "+", "3", "=", "e"))
        assertEquals("e", euler.expression)
        assertTrue(!euler.evaluated)
        assertNull(euler.lastResult)
    }

    @Test
    fun `factorial after equals continues from result`() {
        val s = sessionWith(listOf("5", "=", "!"))
        assertEquals("5!", s.expression)
        assertTrue(!s.evaluated)
        s.press("=")
        assertEquals("120", s.value)
        assertTrue(s.evaluated)
    }

    @Test
    fun `replay invalid record clears stale result and expression`() {
        val s = sessionWith(listOf("2", "+", "3", "="))
        assertTrue(s.evaluated)
        assertEquals("5", s.lastResult)
        s.replay(HistoryRecord("5÷0", "5", Mode.STANDARD, Angle.DEG, 2L))
        assertEquals(ErrorCode.DIV_ZERO, s.error)
        assertNull(s.lastResult)
        assertNull(s.lastExpr)
    }

    @Test
    fun `re-evaluation error resets stale result so backspace edits expression`() {
        val s = CalculatorSession(angle = Angle.RAD, clock = { 1000L })
        for (key in listOf("tan(", "90", ")", "=")) s.press(key)
        assertTrue(s.evaluated)
        assertNotNull(s.lastResult)

        s.changeAngle(Angle.DEG)
        s.press("=")
        assertEquals(ErrorCode.DOMAIN, s.error)
        assertTrue(!s.evaluated)
        assertNull(s.lastResult)
        assertNull(s.lastExpr)

        s.press("⌫")
        assertNull(s.error)
        assertEquals("tan(90", s.expression)
        assertTrue(!s.evaluated)
    }

    @Test
    fun `non operator keys after equals start a fresh expression`() {
        val closing = sessionWith(listOf("2", "+", "3", "="))
        closing.press(")")
        assertEquals(")", closing.expression)
        assertTrue(!closing.evaluated)
        assertNull(closing.lastResult)

        val function = sessionWith(listOf("6", "×", "7", "="))
        function.press("sin(")
        assertEquals("sin(", function.expression)
        assertTrue(!function.evaluated)
        assertNull(function.lastResult)
    }

    @Test
    fun `starting new input or backspace after equals clears stale last expression`() {
        val fresh = sessionWith(listOf("2", "+", "3", "=", "7"))
        assertNull(fresh.lastResult)
        assertNull(fresh.lastExpr)
        assertNull(fresh.snapshot().lastExpr)

        val edited = sessionWith(listOf("9", "×", "9", "=", "⌫"))
        assertNull(edited.lastResult)
        assertNull(edited.lastExpr)
        assertNull(edited.snapshot().lastExpr)

        // 损坏存档里只有 lastExpr 没有 lastResult 时，恢复后也应丢弃。
        val corrupted = sessionWith(listOf("1", "+", "2", "="))
            .snapshot()
            .copy(evaluated = false, lastResult = null, lastExpr = "1+2")
        val restored = CalculatorSession()
        restored.restore(corrupted)
        assertNull(restored.lastExpr)
        assertEquals("3", restored.value)
        assertEquals("1+2", restored.expression)
    }

    @Test
    fun `equals repeats last binary operation on current result`() {
        val s = sessionWith(listOf("2", "+", "3", "="))
        assertEquals("5", s.value)
        s.press("=")
        assertEquals("8", s.value)
        assertEquals("5+3", s.expression)
        assertEquals("5+3", s.lastExpr)
        s.press("=")
        assertEquals("11", s.value)
        assertEquals("8+3", s.expression)
        assertEquals(3, s.history.size)
        assertEquals("8+3", s.history.first().expression)
        assertEquals("11", s.history.first().value)
    }

    @Test
    fun `repeat equals uses rightmost top level operator and operand`() {
        val precedence = sessionWith(listOf("2", "+", "3", "×", "4", "="))
        assertEquals("14", precedence.value)
        precedence.press("=")
        assertEquals("56", precedence.value)
        assertEquals("14×4", precedence.expression)
        precedence.press("=")
        assertEquals("224", precedence.value)

        val grouped = sessionWith(listOf("2", "+", "(", "3", "×", "4", ")", "="))
        assertEquals("14", grouped.value)
        grouped.press("=")
        assertEquals("26", grouped.value)
        assertEquals("14+(3×4)", grouped.expression)

        val function = sessionWith(listOf("sin(", "30", ")", "+", "1", "="))
        assertEquals("1.5", function.value)
        function.press("=")
        assertEquals("2.5", function.value)
        assertEquals("1.5+1", function.expression)
    }

    @Test
    fun `repeat equals handles unary exponent percent and scientific notation`() {
        val power = sessionWith(listOf("2", "^", "-", "3", "="))
        assertEquals("0.125", power.value)
        power.press("=")
        assertEquals("512", power.value)
        assertEquals("0.125^-3", power.expression)

        val percent = sessionWith(listOf("100", "+", "20", "%", "="))
        assertEquals("120", percent.value)
        percent.press("=")
        assertEquals("144", percent.value)
        assertEquals("120+20%", percent.expression)

        val sci = sessionWith(listOf("2", "e", "-", "3"))
        assertEquals("2e-3", sci.expression)
        sci.press("=")
        assertEquals("0.002", sci.value)
        sci.press("=")
        assertEquals("0.002", sci.value)
        assertEquals("2e-3", sci.expression)
    }

    @Test
    fun `repeat state clears on new input backspace angle change and replay`() {
        val fresh = sessionWith(listOf("2", "+", "3", "=", "7", "="))
        assertEquals("7", fresh.value)
        assertEquals("7", fresh.expression)

        val edited = sessionWith(listOf("9", "×", "9", "=", "⌫", "="))
        assertEquals("8", edited.value)
        assertEquals("8", edited.expression)

        val angle = sessionWith(listOf("2", "+", "3", "="))
        angle.changeAngle(Angle.RAD)
        angle.press("=")
        assertEquals("5", angle.value)
        assertEquals("2+3", angle.expression)

        val replay = CalculatorSession(clock = { 1000L })
        replay.replay(HistoryRecord("6×7", "42", Mode.STANDARD, Angle.DEG, 1L))
        replay.press("=")
        assertEquals("294", replay.value)
        assertEquals("42×7", replay.expression)
    }

    @Test
    fun `snapshot round trip keeps repeat equals and drops stale repeat context`() {
        val s = sessionWith(listOf("2", "+", "3", "="))
        val restored = CalculatorSession()
        restored.restore(s.snapshot())
        restored.press("=")
        assertEquals("8", restored.value)
        assertEquals("5+3", restored.expression)

        val corrupted = s.snapshot().copy(evaluated = false, lastResult = null)
        val fallback = CalculatorSession()
        fallback.restore(corrupted)
        fallback.press("=")
        assertEquals("5", fallback.value)
        assertEquals("2+3", fallback.expression)
    }

    @Test
    fun `edit loads expression editable without evaluating or writing history`() {
        val s = sessionWith(listOf("2", "+", "3", "="))
        assertEquals(1, s.history.size)

        s.edit(HistoryRecord("sin(30)", "0.5", Mode.SCIENTIFIC, Angle.DEG, 2L))
        assertEquals("sin(30)", s.expression)
        assertEquals(Mode.SCIENTIFIC, s.mode)
        assertEquals(Angle.DEG, s.angle)
        assertTrue(!s.evaluated)
        assertNull(s.error)
        assertNull(s.lastResult)
        assertNull(s.lastExpr)
        assertEquals(1, s.history.size)

        s.press("+")
        s.press("1")
        assertEquals("sin(30)+1", s.expression)
        assertEquals("1.5", s.preview)
        assertTrue(!s.evaluated)
    }

    @Test
    fun `ans tracks last successful result and survives failure clear and snapshot`() {
        val s = sessionWith(listOf("2", "+", "3", "="))
        assertEquals(5.0, s.ans)
        s.press("AC")
        assertEquals(5.0, s.ans)
        s.press("5")
        s.press("÷")
        s.press("0")
        s.press("=")
        assertEquals(ErrorCode.DIV_ZERO, s.error)
        assertEquals(5.0, s.ans)

        s.press("AC")
        for (key in listOf("ans", "+", "1", "=")) s.press(key)
        assertEquals("6", s.value)
        assertEquals(6.0, s.ans)

        val restored = CalculatorSession()
        restored.restore(s.snapshot())
        assertEquals(6.0, restored.ans)
        restored.press("ans")
        restored.press("=")
        assertEquals("6", restored.value)
    }

    @Test
    fun `memory add subtract recall and clear use current value`() {
        val s = sessionWith(listOf("2", "+", "3"))
        s.memoryAdd()
        assertEquals(5.0, s.memory)
        // 未求值时使用当前预览值累加。
        s.press("AC")
        for (key in listOf("1", "0", "=")) s.press(key)
        s.memoryAdd()
        assertEquals(15.0, s.memory)

        s.memorySubtract()
        assertEquals(5.0, s.memory)
        assertEquals("5", s.memoryText)

        val restored = CalculatorSession()
        restored.restore(s.snapshot())
        assertEquals(5.0, restored.memory)

        restored.memoryClear()
        assertNull(restored.memory)
        assertNull(restored.memoryText)
        // 空表达式不会写入记忆。
        restored.clearAll()
        restored.memoryAdd()
        assertNull(restored.memory)
    }

    @Test
    fun `memory ignores error state and keeps previous value on overflow`() {
        val s = sessionWith(listOf("5", "÷", "0", "="))
        s.memoryAdd()
        assertNull(s.memory)

        val big = sessionWith(listOf("1", "e", "3", "0", "8", "="))
        big.memoryAdd()
        assertEquals(big.ans, big.memory)
        big.memoryAdd()
        assertEquals(big.ans, big.memory)
    }

    @Test
    fun `insertAt and deleteAt edit middle and remove whole function fragment`() {
        val s = CalculatorSession()
        s.insertAt(0, "123")
        assertEquals("123", s.expression)
        assertEquals(3, s.cursor)
        s.insertAt(1, "9")
        assertEquals("1923", s.expression)
        assertEquals(2, s.cursor)

        s.deleteAt(2)
        assertEquals("123", s.expression)
        assertEquals(1, s.cursor)

        s.insertAt(3, "sin(")
        assertEquals("123sin(", s.expression)
        s.deleteAt(7)
        assertEquals("123", s.expression)
        assertEquals(3, s.cursor)

        // 位置越界会被夹回表达式范围；位置 0 删除无效果。
        s.deleteAt(-5)
        assertEquals("123", s.expression)
        assertEquals(0, s.cursor)
        s.insertAt(99, "4")
        assertEquals("1234", s.expression)
        assertEquals(4, s.cursor)
    }

    @Test
    fun `press and backspace edit at moved cursor`() {
        val s = sessionWith(listOf("1", "2", "3"))
        s.moveCursor(1)
        s.press("+")
        assertEquals("1+23", s.expression)
        assertEquals(2, s.cursor)
        s.press("4")
        assertEquals("1+423", s.expression)
        assertEquals(3, s.cursor)
        assertEquals("424", s.preview)

        s.press("⌫")
        assertEquals("1+23", s.expression)
        assertEquals(2, s.cursor)
        s.moveCursor(0)
        s.press("⌫")
        assertEquals("1+23", s.expression)
        assertEquals(0, s.cursor)
    }

    @Test
    fun `backspace before function fragment deletes fragment at cursor`() {
        val s = sessionWith(listOf("2", "+", "sin(", "3", ")"))
        assertEquals("2+sin(3)", s.expression)
        s.moveCursor(6)
        s.press("⌫")
        assertEquals("2+3)", s.expression)
        assertEquals(2, s.cursor)
    }

    @Test
    fun `snapshot keeps cursor and clamps invalid restored position`() {
        val s = sessionWith(listOf("1", "2", "3"))
        s.moveCursor(1)
        val restored = CalculatorSession()
        restored.restore(s.snapshot())
        assertEquals(1, restored.cursor)
        restored.press("+")
        assertEquals("1+23", restored.expression)
        assertEquals(2, restored.cursor)

        val outOfRange = CalculatorSession()
        outOfRange.restore(s.snapshot().copy(cursor = 99))
        assertEquals(3, outOfRange.cursor)

        val negative = CalculatorSession()
        negative.restore(s.snapshot().copy(cursor = -5))
        assertEquals(0, negative.cursor)
    }
}
