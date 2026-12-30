package com.zenkit.calculator.data

import com.zenkit.calculator.domain.Angle
import com.zenkit.calculator.domain.HistoryRecord
import com.zenkit.calculator.domain.Mode
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class HistoryEntityMappingTest {

    @Test
    fun `entity mapping keeps id and filters corrupted rows`() {
        val entity = HistoryEntity(
            id = 7,
            expression = "1+2",
            value = "3",
            mode = "standard",
            angle = "deg",
            timestamp = 10L,
        )
        val record = entity.toDomainOrNull()
        assertEquals(7L, record?.id)
        assertEquals(entity, record?.toEntity())
        assertNull(
            HistoryEntity(
                id = 8,
                expression = " ",
                value = "3",
                mode = "standard",
                angle = "deg",
                timestamp = 10L,
            ).toDomainOrNull(),
        )
    }

    @Test
    fun `in memory history restore keeps id timestamp and original position`() = runBlocking {
        val store = InMemoryHistoryStore()
        val old = HistoryRecord("1+1", "2", Mode.STANDARD, Angle.DEG, 10L)
        val middle = HistoryRecord("2+2", "4", Mode.STANDARD, Angle.DEG, 20L)
        val newest = HistoryRecord("3+3", "6", Mode.STANDARD, Angle.DEG, 30L)
        store.add(old)
        store.add(middle)
        store.add(newest)
        val before = store.snapshot
        assertEquals(listOf(newest.expression, middle.expression, old.expression), before.map { it.expression })

        val target = store.snapshot[1]
        store.remove(target)
        assertEquals(listOf(newest.expression, old.expression), store.snapshot.map { it.expression })

        // 即便重建时新旧记录 id 不同，也按时间戳 + id 回到原排序位置并保留原 id。
        store.restore(target)
        assertEquals(before, store.snapshot)
        assertEquals(target.id, store.snapshot[1].id)
    }
}
