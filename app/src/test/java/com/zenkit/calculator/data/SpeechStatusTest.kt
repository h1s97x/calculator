package com.zenkit.calculator.data

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SpeechStatusTest {

    @Test
    fun `only ready and initializing are treated as available`() {
        assertFalse(SpeechStatus.READY.isUnavailable)
        assertFalse(SpeechStatus.INITIALIZING.isUnavailable)
        assertTrue(SpeechStatus.ENGINE_MISSING.isUnavailable)
        assertTrue(SpeechStatus.LANGUAGE_MISSING.isUnavailable)
        assertTrue(SpeechStatus.FAILED.isUnavailable)
    }
}
