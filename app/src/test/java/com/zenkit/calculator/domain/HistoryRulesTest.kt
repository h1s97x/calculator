package com.zenkit.calculator.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class HistoryRulesTest {

    private fun record(i: Int) = HistoryRecord("1+$i", "${1 + i}", Mode.STANDARD, Angle.DEG, i.toLong() + 1)

    @Test
    fun `insert puts new record first and trims to limit`() {
        val current = (0 until 200).map { record(it) }
        val next = HistoryRules.insertTrimmed(current, HistoryRecord("9+9", "18", Mode.STANDARD, Angle.DEG, 999L))
        assertEquals(200, next.size)
        assertEquals("9+9", next.first().expression)
        assertEquals("1+198", next.last().expression)
    }

    @Test
    fun `duplicate expressions are kept`() {
        val a = HistoryRecord("1+1", "2", Mode.STANDARD, Angle.DEG, 1L)
        val b = HistoryRecord("1+1", "2", Mode.STANDARD, Angle.DEG, 2L)
        val next = HistoryRules.insertTrimmed(HistoryRules.insertTrimmed(emptyList(), a), b)
        assertEquals(2, next.size)
        assertEquals(2L, next.first().timestamp)
    }

    @Test
    fun `sanitize drops corrupted and missing fields`() {
        val raw = listOf(
            HistoryRules.RawHistory("1+1", "2", "standard", "deg", 10L),
            HistoryRules.RawHistory("1+1", "2", "bogus", "deg", 10L),
            HistoryRules.RawHistory("1+1", "2", "standard", "turn", 10L),
            HistoryRules.RawHistory("", "2", "standard", "deg", 10L),
            HistoryRules.RawHistory("1+1", "", "standard", "deg", 10L),
            HistoryRules.RawHistory("1+1", "2", "standard", "deg", 0L),
            HistoryRules.RawHistory(null, "2", "standard", "deg", 10L),
        )
        val cleaned = HistoryRules.sanitize(raw)
        assertEquals(1, cleaned.size)
        assertEquals("1+1", cleaned.first().expression)
        assertEquals(Mode.STANDARD, cleaned.first().mode)
        assertEquals(Angle.DEG, cleaned.first().angle)
    }

    @Test
    fun `non positive limit yields empty result without throwing`() {
        val a = record(0)
        assertTrue(HistoryRules.insertTrimmed(emptyList(), a, limit = 0).isEmpty())
        assertTrue(HistoryRules.insertTrimmed(listOf(a), a, limit = -5).isEmpty())
    }

    @Test
    fun `mode and angle keys round trip`() {
        for (m in Mode.entries) {
            assertEquals(m, HistoryRules.normalizeMode(HistoryRules.modeKey(m)))
        }
        for (a in Angle.entries) {
            assertEquals(a, HistoryRules.normalizeAngle(HistoryRules.angleKey(a)))
        }
        assertNull(HistoryRules.normalizeMode("other"))
        assertNull(HistoryRules.normalizeAngle("other"))
    }
}
