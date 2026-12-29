package com.zenkit.calculator.ui

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** 系统返回键动作的优先级：设置页 > 换算详情页 > 历史面板。 */
class BackActionTest {

    @Test
    fun `settings has the highest priority over converter detail and history`() {
        assertEquals(
            BackAction.CLOSE_SETTINGS,
            backActionFor(AppPage.SETTINGS, ConverterPage.EXCHANGE, showHistory = false),
        )
        assertEquals(
            BackAction.CLOSE_SETTINGS,
            backActionFor(AppPage.SETTINGS, ConverterPage.EXCHANGE, showHistory = true),
        )
        assertEquals(
            BackAction.CLOSE_SETTINGS,
            backActionFor(AppPage.SETTINGS, null, showHistory = true),
        )
    }

    @Test
    fun `converter detail closes before history when on converter page`() {
        assertEquals(
            BackAction.CLOSE_CONVERTER_DETAIL,
            backActionFor(AppPage.CONVERTER, ConverterPage.MORTGAGE, showHistory = false),
        )
        assertEquals(
            BackAction.CLOSE_CONVERTER_DETAIL,
            backActionFor(AppPage.CONVERTER, ConverterPage.MORTGAGE, showHistory = true),
        )
        assertNull(backActionFor(AppPage.CONVERTER, null, showHistory = false))
    }

    @Test
    fun `history closes on calculator pages and nothing to close returns null`() {
        assertEquals(BackAction.CLOSE_HISTORY, backActionFor(AppPage.BASIC, null, showHistory = true))
        assertEquals(BackAction.CLOSE_HISTORY, backActionFor(AppPage.SCIENTIFIC, null, showHistory = true))
        assertNull(backActionFor(AppPage.BASIC, null, showHistory = false))
        assertNull(backActionFor(AppPage.SCIENTIFIC, null, showHistory = false))
    }
}
