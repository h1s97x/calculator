package com.zenkit.calculator.data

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
}
