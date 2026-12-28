package com.zenkit.calculator.data

import com.zenkit.calculator.domain.ExchangeRateTable
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class InMemorySettingsStoreTest {

    @Test
    fun voiceAndExchangeTablePersist() {
        val store = InMemorySettingsStore()
        assertEquals(false, store.isVoiceEnabled())
        store.setVoiceEnabled(true)
        assertEquals(true, store.isVoiceEnabled())

        val table = ExchangeRateTable.defaults(updatedAt = 42L).withRate("USD", 7.0)
        store.saveExchangeTable(table)
        assertEquals(table, store.loadExchangeTable())
    }

    @Test
    fun converterSelectionsPersist() {
        val store = InMemorySettingsStore()
        assertNull(store.loadUnitSelection("length"))
        store.saveUnitSelection("length", "km", "mi")
        assertEquals("km" to "mi", store.loadUnitSelection("length"))
        assertEquals("km" to "mi", store.loadUnitSelection("length"))
        assertNull(store.loadUnitSelection("weight"))

        assertNull(store.loadMortgageInputs())
        store.saveMortgageInputs("120", "3.5", "20")
        assertEquals(Triple("120", "3.5", "20"), store.loadMortgageInputs())

        assertNull(store.loadFxPair())
        store.saveFxPair("USD", "JPY")
        assertEquals("USD" to "JPY", store.loadFxPair())
    }
}
