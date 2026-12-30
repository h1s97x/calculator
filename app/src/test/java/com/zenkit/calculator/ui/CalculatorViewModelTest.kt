package com.zenkit.calculator.ui

import androidx.lifecycle.SavedStateHandle
import com.zenkit.calculator.data.InMemoryHistoryStore
import com.zenkit.calculator.data.InMemorySettingsStore
import com.zenkit.calculator.data.SpeechAnnouncer
import com.zenkit.calculator.data.SpeechStatus
import com.zenkit.calculator.data.TextClipboard
import com.zenkit.calculator.domain.Angle
import com.zenkit.calculator.domain.ErrorCode
import com.zenkit.calculator.domain.ExchangeRateFetcher
import com.zenkit.calculator.domain.HistoryRecord
import com.zenkit.calculator.domain.Mode
import com.zenkit.calculator.domain.VoiceText
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** ViewModel 状态流转、持久化与语音播报用例（注入单线程作用域，全部同步执行）。 */
class CalculatorViewModelTest {

    private class RecordingSpeech(
        initialStatus: SpeechStatus = SpeechStatus.READY,
    ) : SpeechAnnouncer {
        val spoken = mutableListOf<String>()
        var stopCount = 0
        var refreshCount = 0
        override val status = MutableStateFlow(initialStatus)

        override fun speak(text: String) {
            spoken += text
        }

        override fun stop() {
            stopCount += 1
        }

        override fun refresh() {
            refreshCount += 1
        }

        override fun shutdown() = Unit
    }

    private class RecordingClipboard(private val succeed: Boolean = true) : TextClipboard {
        val copied = mutableListOf<String>()

        override fun copy(text: String): Boolean {
            if (succeed) copied += text
            return succeed
        }
    }

    private val scopes = mutableListOf<CoroutineScope>()

    @AfterTest
    fun tearDown() {
        scopes.forEach { it.cancel() }
        scopes.clear()
    }

    private fun createVm(
        store: InMemoryHistoryStore = InMemoryHistoryStore(),
        settings: InMemorySettingsStore = InMemorySettingsStore(),
        fetcher: ExchangeRateFetcher? = null,
        speech: SpeechAnnouncer = RecordingSpeech(),
        clipboard: TextClipboard = RecordingClipboard(),
        clock: () -> Long = { 1_000L },
        savedStateHandle: SavedStateHandle = SavedStateHandle(),
    ): CalculatorViewModel {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        scopes += scope
        return CalculatorViewModel(
            store = store,
            settingsStore = settings,
            rateFetcher = fetcher,
            speech = speech,
            clipboard = clipboard,
            clock = clock,
            coroutineScope = scope,
            ioDispatcher = Dispatchers.Unconfined,
            savedStateHandle = savedStateHandle,
        )
    }

    /** 模拟进程被系统回收后重建：复制 SavedStateHandle 中的键值到新的句柄。 */
    private fun copySavedState(handle: SavedStateHandle): SavedStateHandle {
        val map = mutableMapOf<String, Any?>()
        handle.keys().forEach { key -> map[key] = handle.get<Any?>(key) }
        return SavedStateHandle(map)
    }

    // ---- 计算器与状态 ----

    @Test
    fun `equals evaluates saves history and clear removes it`() {
        val store = InMemoryHistoryStore()
        val vm = createVm(store = store)
        vm.press("2")
        vm.press("+")
        vm.press("3")
        vm.press("=")

        val st = vm.state.value
        assertEquals("5", st.display)
        assertEquals("2+3 =", st.expressionLine)
        assertEquals(1, st.history.size)
        assertEquals(1, store.snapshot.size)
        assertEquals("2+3", store.snapshot.first().expression)

        vm.clearHistory()
        assertTrue(vm.state.value.history.isEmpty())
        assertTrue(store.snapshot.isEmpty())
    }

    @Test
    fun `error tick only advances on equals and backspace clears error`() {
        val vm = createVm()
        vm.press("5")
        vm.press("÷")
        vm.press("0")
        vm.press("=")
        assertEquals(ErrorCode.DIV_ZERO, vm.state.value.error)
        assertEquals(1, vm.state.value.errorTick)

        // 切换角度不应再次触发错误震动。
        vm.press("ANGLE")
        assertEquals(Angle.RAD, vm.state.value.angle)
        assertEquals(1, vm.state.value.errorTick)
        assertEquals(ErrorCode.DIV_ZERO, vm.state.value.error)

        // 退格清除错误并删除一个字符。
        vm.press("⌫")
        assertNull(vm.state.value.error)
        assertEquals("5÷", vm.state.value.expression)
        assertEquals(1, vm.state.value.errorTick)

        // 再次按等号报错时 tick 继续递增。
        vm.press("0")
        vm.press("=")
        assertEquals(ErrorCode.DIV_ZERO, vm.state.value.error)
        assertEquals(2, vm.state.value.errorTick)
    }

    @Test
    fun `angle toggles between degree and radian`() {
        val vm = createVm()
        assertEquals(Angle.DEG, vm.state.value.angle)
        vm.press("ANGLE")
        assertEquals(Angle.RAD, vm.state.value.angle)
        vm.press("ANGLE")
        assertEquals(Angle.DEG, vm.state.value.angle)
    }

    @Test
    fun `rad and deg keys set angle directly`() {
        val vm = createVm()
        vm.press("RAD")
        assertEquals(Angle.RAD, vm.state.value.angle)
        vm.press("DEG")
        assertEquals(Angle.DEG, vm.state.value.angle)
    }

    @Test
    fun `voice announces angle and inverse control keys only when enabled`() {
        val speech = RecordingSpeech()
        val vm = createVm(speech = speech)
        vm.press("RAD")
        vm.press("DEG")
        vm.press("inv")
        assertTrue(speech.spoken.isEmpty())

        vm.setVoiceEnabled(true)
        speech.spoken.clear()
        vm.press("RAD")
        assertEquals("弧度", speech.spoken.last())
        vm.press("ANGLE")
        assertEquals("角度", speech.spoken.last())
        vm.press("ANGLE")
        assertEquals("弧度", speech.spoken.last())
        vm.press("DEG")
        assertEquals("角度", speech.spoken.last())
        vm.press("inv")
        assertEquals("反函数", speech.spoken.last())
    }

    @Test
    fun `recent history shelf toggles`() {
        val vm = createVm()
        assertTrue(vm.state.value.recentHistoryExpanded)
        vm.toggleRecentHistory()
        assertFalse(vm.state.value.recentHistoryExpanded)
        vm.toggleRecentHistory()
        assertTrue(vm.state.value.recentHistoryExpanded)
    }

    @Test
    fun `replay restores mode angle page and closes history`() {
        val vm = createVm()
        vm.toggleHistory()
        assertTrue(vm.state.value.showHistory)

        vm.replay(HistoryRecord("sin(30)", "0.5", Mode.SCIENTIFIC, Angle.DEG, 1L))
        val st = vm.state.value
        assertFalse(st.showHistory)
        assertEquals(AppPage.SCIENTIFIC, st.page)
        assertEquals(Mode.SCIENTIFIC, st.mode)
        assertEquals("0.5", st.display)
        assertEquals("sin(30) =", st.expressionLine)
    }

    @Test
    fun `replay of invalid record reports error and bumps tick`() {
        val vm = createVm()
        vm.replay(HistoryRecord("5÷0", "0", Mode.STANDARD, Angle.DEG, 1L))
        assertEquals(ErrorCode.DIV_ZERO, vm.state.value.error)
        assertEquals(1, vm.state.value.errorTick)
        assertEquals(AppPage.BASIC, vm.state.value.page)
    }

    // ---- 页面导航与返回 ----

    @Test
    fun `selecting converter resets open detail and back action matches state`() {
        val vm = createVm()
        vm.selectPage(AppPage.CONVERTER)
        vm.openConverterPage(ConverterPage.RADIX)
        assertEquals(ConverterPage.RADIX, vm.state.value.converterPage)
        assertEquals(
            BackAction.CLOSE_CONVERTER_DETAIL,
            backActionFor(vm.state.value.page, vm.state.value.converterPage, vm.state.value.showHistory),
        )

        vm.selectPage(AppPage.CONVERTER)
        assertNull(vm.state.value.converterPage)
        assertNull(backActionFor(vm.state.value.page, vm.state.value.converterPage, vm.state.value.showHistory))
    }

    @Test
    fun `settings returns to converter detail without losing it`() {
        val vm = createVm()
        vm.selectPage(AppPage.CONVERTER)
        vm.openConverterPage(ConverterPage.EXCHANGE)
        vm.openSettings()
        assertEquals(AppPage.SETTINGS, vm.state.value.page)
        assertEquals(ConverterPage.EXCHANGE, vm.state.value.converterPage)
        assertEquals(
            BackAction.CLOSE_SETTINGS,
            backActionFor(vm.state.value.page, vm.state.value.converterPage, vm.state.value.showHistory),
        )

        vm.closeSettings()
        assertEquals(AppPage.CONVERTER, vm.state.value.page)
        assertEquals(ConverterPage.EXCHANGE, vm.state.value.converterPage)
    }

    @Test
    fun `settings remembers scientific origin and repeated open keeps it`() {
        val vm = createVm()
        vm.selectPage(AppPage.SCIENTIFIC)
        vm.openSettings()
        vm.openSettings()
        vm.closeSettings()
        assertEquals(AppPage.SCIENTIFIC, vm.state.value.page)
        assertEquals(Mode.SCIENTIFIC, vm.state.value.mode)
    }

    // ---- 语音播报 ----

    @Test
    fun `voice toggle persists speaks confirmation and stops on disable`() {
        val speech = RecordingSpeech()
        val settings = InMemorySettingsStore()
        val vm = createVm(settings = settings, speech = speech)

        vm.setVoiceEnabled(true)
        assertTrue(vm.state.value.voiceEnabled)
        assertTrue(settings.isVoiceEnabled())
        assertEquals(listOf(VoiceText.voiceEnabledSpeech()), speech.spoken)

        vm.press("1")
        vm.press("+")
        vm.press("2")
        vm.press("=")
        assertEquals("等于 3", speech.spoken.last())
        assertEquals("加", speech.spoken[2])

        vm.press("5")
        vm.press("÷")
        vm.press("0")
        vm.press("=")
        assertEquals(VoiceText.errorSpeech(), speech.spoken.last())

        vm.setVoiceEnabled(false)
        assertFalse(vm.state.value.voiceEnabled)
        assertFalse(settings.isVoiceEnabled())
        assertEquals(1, speech.stopCount)
        val spokenBefore = speech.spoken.size
        vm.press("7")
        assertEquals(spokenBefore, speech.spoken.size)
    }

    @Test
    fun `voice enable is blocked with download prompt while tts engine is missing`() {
        val settings = InMemorySettingsStore()
        val speech = RecordingSpeech(initialStatus = SpeechStatus.ENGINE_MISSING)
        val vm = createVm(settings = settings, speech = speech)
        assertEquals(SpeechStatus.ENGINE_MISSING, vm.state.value.speechStatus)
        vm.setVoiceEnabled(true)
        assertFalse(vm.state.value.voiceEnabled)
        assertFalse(settings.isVoiceEnabled())
        assertTrue(vm.state.value.showSpeechUnavailableDialog)
        assertTrue(speech.spoken.isEmpty())
        vm.dismissSpeechUnavailableDialog()
        assertFalse(vm.state.value.showSpeechUnavailableDialog)
    }

    @Test
    fun `missing chinese language data blocks voice enable`() {
        val settings = InMemorySettingsStore()
        val speech = RecordingSpeech(initialStatus = SpeechStatus.LANGUAGE_MISSING)
        val vm = createVm(settings = settings, speech = speech)
        vm.setVoiceEnabled(true)
        assertFalse(vm.state.value.voiceEnabled)
        assertFalse(settings.isVoiceEnabled())
        assertTrue(vm.state.value.showSpeechUnavailableDialog)
        assertTrue(speech.spoken.isEmpty())
    }

    @Test
    fun `speech becoming unavailable disables voice and prompts download`() {
        val settings = InMemorySettingsStore()
        val speech = RecordingSpeech()
        val vm = createVm(settings = settings, speech = speech)
        vm.setVoiceEnabled(true)
        assertTrue(vm.state.value.voiceEnabled)
        speech.status.value = SpeechStatus.LANGUAGE_MISSING
        assertFalse(vm.state.value.voiceEnabled)
        assertFalse(settings.isVoiceEnabled())
        assertEquals(SpeechStatus.LANGUAGE_MISSING, vm.state.value.speechStatus)
        assertTrue(vm.state.value.showSpeechUnavailableDialog)
        assertEquals(1, speech.stopCount)
    }

    @Test
    fun `speech failure blocks voice enable and disables active voice`() {
        val settings = InMemorySettingsStore()
        val speech = RecordingSpeech(initialStatus = SpeechStatus.FAILED)
        val vm = createVm(settings = settings, speech = speech)
        assertEquals(SpeechStatus.FAILED, vm.state.value.speechStatus)
        vm.setVoiceEnabled(true)
        assertFalse(vm.state.value.voiceEnabled)
        assertFalse(settings.isVoiceEnabled())
        assertTrue(vm.state.value.showSpeechUnavailableDialog)
        assertTrue(speech.spoken.isEmpty())

        vm.dismissSpeechUnavailableDialog()
        speech.status.value = SpeechStatus.READY
        vm.setVoiceEnabled(true)
        assertTrue(vm.state.value.voiceEnabled)
        speech.status.value = SpeechStatus.FAILED
        assertFalse(vm.state.value.voiceEnabled)
        assertFalse(settings.isVoiceEnabled())
        assertEquals(SpeechStatus.FAILED, vm.state.value.speechStatus)
        assertTrue(vm.state.value.showSpeechUnavailableDialog)
        assertEquals(1, speech.stopCount)
    }

    @Test
    fun `refresh speech status delegates to announcer`() {
        val speech = RecordingSpeech()
        val vm = createVm(speech = speech)
        vm.refreshSpeechStatus()
        assertEquals(1, speech.refreshCount)
    }

    @Test
    fun `backspace speech is throttled while held`() {
        var now = 10_000L
        val speech = RecordingSpeech()
        val vm = createVm(speech = speech, clock = { now })
        vm.setVoiceEnabled(true)
        speech.spoken.clear()

        vm.press("⌫")
        assertEquals(listOf("退格"), speech.spoken)

        now += 500
        vm.press("⌫")
        assertEquals(1, speech.spoken.size)

        now += 400
        vm.press("⌫")
        assertEquals(listOf("退格", "退格"), speech.spoken)
    }

    // ---- 单位换算 ----

    @Test
    fun `incomplete unit input waits silently and invalid text reports error`() {
        val vm = createVm()
        vm.openConverterPage(ConverterPage.LENGTH)
        assertEquals("100", vm.state.value.unitToText)

        vm.onUnitFromTextChange("-")
        assertNull(vm.state.value.unitError)
        assertEquals("", vm.state.value.unitToText)

        vm.onUnitFromTextChange("-5")
        assertNull(vm.state.value.unitError)
        assertEquals("-500", vm.state.value.unitToText)

        for (partial in listOf("1e", "1e+", "-2.5E-")) {
            vm.onUnitFromTextChange(partial)
            assertNull(vm.state.value.unitError, partial)
            assertEquals("", vm.state.value.unitToText, partial)
        }
        vm.onUnitFromTextChange("e")
        assertEquals("请输入有效数字", vm.state.value.unitError)
        vm.onUnitFromTextChange("1e3")
        assertNull(vm.state.value.unitError)
        assertEquals("100000", vm.state.value.unitToText)
        vm.onUnitToTextChange("2e")
        assertNull(vm.state.value.unitError)
        assertEquals("", vm.state.value.unitFromText)

        vm.onUnitFromTextChange("abc")
        assertEquals("请输入有效数字", vm.state.value.unitError)
        assertEquals("", vm.state.value.unitToText)

        vm.onUnitFromTextChange("")
        assertNull(vm.state.value.unitError)

        vm.onUnitToTextChange(".")
        assertNull(vm.state.value.unitError)
        assertEquals("", vm.state.value.unitFromText)
    }

    @Test
    fun `unit selection and swap persist and restore`() {
        val settings = InMemorySettingsStore()
        val vm = createVm(settings = settings)
        vm.openConverterPage(ConverterPage.LENGTH)
        assertEquals("m", vm.state.value.unitFromId)
        assertEquals("cm", vm.state.value.unitToId)

        vm.selectUnitTo("km")
        assertEquals("0.001", vm.state.value.unitToText)
        assertEquals("m" to "km", settings.loadUnitSelection("length"))

        vm.swapUnits()
        assertEquals("km", vm.state.value.unitFromId)
        assertEquals("m", vm.state.value.unitToId)
        assertEquals("1", vm.state.value.unitToText)
        assertEquals("km" to "m", settings.loadUnitSelection("length"))

        val restored = createVm(settings = settings)
        restored.openConverterPage(ConverterPage.LENGTH)
        assertEquals("km", restored.state.value.unitFromId)
        assertEquals("m", restored.state.value.unitToId)
    }

    @Test
    fun `new conversion categories open with defaults and convert values`() {
        val vm = createVm()
        vm.openConverterPage(ConverterPage.TIME)
        assertEquals("time", vm.state.value.unitCategoryId)
        assertEquals("h", vm.state.value.unitFromId)
        assertEquals("min", vm.state.value.unitToId)
        assertEquals("60", vm.state.value.unitToText)
        vm.onUnitFromTextChange("2")
        assertEquals("120", vm.state.value.unitToText)

        vm.openConverterPage(ConverterPage.DATA)
        assertEquals("1024", vm.state.value.unitToText)
        vm.openConverterPage(ConverterPage.ENERGY)
        assertEquals("4.184", vm.state.value.unitToText)
        vm.openConverterPage(ConverterPage.ANGLE)
        assertEquals("0.017453", vm.state.value.unitToText)
        vm.openConverterPage(ConverterPage.FREQUENCY)
        assertEquals("1000", vm.state.value.unitToText)
    }

    // ---- 进制换算 ----

    @Test
    fun `radix conversion handles valid and invalid drafts`() {
        val vm = createVm()
        vm.openConverterPage(ConverterPage.RADIX)

        vm.onRadixInputChange(10, "255")
        assertEquals("11111111", vm.state.value.radixValues[2])
        assertEquals("377", vm.state.value.radixValues[8])
        assertEquals("FF", vm.state.value.radixValues[16])
        assertNull(vm.state.value.radixError)

        vm.onRadixInputChange(2, "102")
        assertEquals("102", vm.state.value.radixValues[2])
        assertEquals("输入不合法：二进制只能输入 0 和 1", vm.state.value.radixError)

        vm.onRadixInputChange(16, "G")
        assertEquals("输入不合法：十六进制只能输入 0-9 与 A-F", vm.state.value.radixError)

        vm.onRadixInputChange(10, "")
        assertEquals("", vm.state.value.radixValues[10])
        assertEquals("", vm.state.value.radixValues[16])
        assertNull(vm.state.value.radixError)
    }

    @Test
    fun `radix lone minus sign waits silently and clears stale outputs`() {
        val speech = RecordingSpeech()
        val vm = createVm(speech = speech)
        vm.openConverterPage(ConverterPage.RADIX)
        vm.setVoiceEnabled(true)
        vm.onRadixInputChange(10, "255")
        assertEquals("二进制 11111111，八进制 377，十六进制 FF", speech.spoken.last())
        speech.spoken.clear()

        vm.onRadixInputChange(10, "-")
        val waiting = vm.state.value
        assertNull(waiting.radixError)
        assertEquals("-", waiting.radixValues[10])
        assertEquals("", waiting.radixValues[2])
        assertEquals("", waiting.radixValues[8])
        assertEquals("", waiting.radixValues[16])
        assertTrue(speech.spoken.isEmpty())

        vm.onRadixInputChange(10, "-10")
        assertNull(vm.state.value.radixError)
        assertEquals("-1010", vm.state.value.radixValues[2])
        assertEquals("二进制 -1010，八进制 -12，十六进制 -A", speech.spoken.last())
    }

    // ---- 房贷 ----

    @Test
    fun `mortgage validates inputs persists only valid values and restores`() {
        val settings = InMemorySettingsStore()
        val vm = createVm(settings = settings)
        vm.openConverterPage(ConverterPage.MORTGAGE)
        assertNotNull(vm.state.value.mortgageResult)
        assertNull(vm.state.value.mortgageError)

        vm.onMortgageAmountChange("120")
        vm.onMortgageRateChange("3.5")
        vm.onMortgageYearsChange("20")
        assertNull(vm.state.value.mortgageError)
        assertNotNull(vm.state.value.mortgageResult)
        assertEquals(Triple("120", "3.5", "20"), settings.loadMortgageInputs())

        vm.onMortgageYearsChange("0")
        assertEquals("请输入有效数值（年限为 1-100 的整数）", vm.state.value.mortgageError)
        assertNull(vm.state.value.mortgageResult)
        assertEquals(Triple("120", "3.5", "20"), settings.loadMortgageInputs())

        vm.onMortgageYearsChange("20")
        vm.onMortgageAmountChange("abc")
        assertEquals("请输入有效的贷款金额、年利率和年限", vm.state.value.mortgageError)
        assertEquals(Triple("120", "3.5", "20"), settings.loadMortgageInputs())

        vm.onMortgageAmountChange("120")
        vm.onMortgageRateChange("NaN")
        assertEquals("请输入有效的贷款金额、年利率和年限", vm.state.value.mortgageError)
        assertNull(vm.state.value.mortgageResult)
        vm.onMortgageRateChange("Infinity")
        assertEquals("请输入有效的贷款金额、年利率和年限", vm.state.value.mortgageError)
        vm.onMortgageRateChange("3.5")
        vm.onMortgageAmountChange("1e305")
        assertEquals("输入超出范围", vm.state.value.mortgageError)
        assertNull(vm.state.value.mortgageResult)
        assertEquals(Triple("120", "3.5", "20"), settings.loadMortgageInputs())
        vm.onMortgageAmountChange("120")
        assertNull(vm.state.value.mortgageError)
        assertNotNull(vm.state.value.mortgageResult)

        val restored = createVm(settings = settings)
        assertEquals("120", restored.state.value.mortgageAmountText)
        assertEquals("3.5", restored.state.value.mortgageRateText)
        assertEquals("20", restored.state.value.mortgageYearsText)
        assertNotNull(restored.state.value.mortgageResult)
    }

    // ---- 汇率 ----

    @Test
    fun `exchange page computes cross rate and resets drafts on reopen`() {
        val vm = createVm()
        vm.openConverterPage(ConverterPage.EXCHANGE)
        val opened = vm.state.value
        assertEquals("13.986", opened.fxToText)
        assertEquals("7.15", opened.fxRateDrafts["USD"])
        assertEquals("1", opened.fxRateDrafts["CNY"])

        vm.onFxRateDraftChange("USD", "abc")
        assertEquals("abc", vm.state.value.fxRateDrafts["USD"])
        assertEquals(7.15, vm.state.value.fxTable.rate("USD"))
        assertNull(vm.state.value.fxMessage)
        assertEquals("13.986", vm.state.value.fxToText)

        vm.closeConverterPage()
        vm.openConverterPage(ConverterPage.EXCHANGE)
        assertEquals("7.15", vm.state.value.fxRateDrafts["USD"])
    }

    @Test
    fun `invalid rate draft keeps table unchanged and clears previous message`() {
        val settings = InMemorySettingsStore()
        val vm = createVm(settings = settings)
        vm.openConverterPage(ConverterPage.EXCHANGE)
        vm.refreshExchangeRates()
        assertEquals("刷新失败：未配置汇率接口（已使用本地缓存）", vm.state.value.fxMessage)

        for (bad in listOf("", "0", "-1", "abc", "NaN")) {
            vm.onFxRateDraftChange("EUR", bad)
            val st = vm.state.value
            assertEquals(bad, st.fxRateDrafts["EUR"])
            assertNull(st.fxMessage)
            assertEquals(7.8, st.fxTable.rate("EUR"))
            assertNull(settings.loadExchangeTable())
        }
    }

    @Test
    fun `rate draft ignores base and unsupported currency codes`() {
        val settings = InMemorySettingsStore()
        val vm = createVm(settings = settings, clock = { 9_000L })
        vm.openConverterPage(ConverterPage.EXCHANGE)
        vm.refreshExchangeRates()
        val messageBefore = vm.state.value.fxMessage

        vm.onFxRateDraftChange("XXX", "2")
        vm.onFxRateDraftChange("CNY", "2")

        val st = vm.state.value
        assertFalse(st.fxRateDrafts.containsKey("XXX"))
        assertEquals("1", st.fxRateDrafts["CNY"])
        assertEquals(0L, st.fxTable.updatedAt)
        assertEquals(1.0, st.fxTable.rate("CNY"))
        assertEquals(messageBefore, st.fxMessage)
        assertNull(settings.loadExchangeTable())
    }

    @Test
    fun `valid rate draft updates table recomputes and persists`() {
        val settings = InMemorySettingsStore()
        val vm = createVm(settings = settings, clock = { 9_000L })
        vm.openConverterPage(ConverterPage.EXCHANGE)

        vm.onFxRateDraftChange("USD", "7.0")
        val st = vm.state.value
        assertEquals(7.0, st.fxTable.rate("USD"))
        assertEquals(9_000L, st.fxTable.updatedAt)
        assertEquals("14.2857", st.fxToText)
        assertNull(st.fxMessage)
        assertEquals(7.0, settings.loadExchangeTable()?.rate("USD"))
    }

    @Test
    fun `editing either amount converts both directions`() {
        val vm = createVm()
        vm.openConverterPage(ConverterPage.EXCHANGE)
        vm.onFxFromTextChange("200")
        assertEquals("27.972", vm.state.value.fxToText)
        vm.onFxToTextChange("100")
        assertEquals("715", vm.state.value.fxFromText)
    }

    @Test
    fun `currency selection swap and restore persist the pair`() {
        val settings = InMemorySettingsStore()
        val vm = createVm(settings = settings)
        vm.openConverterPage(ConverterPage.EXCHANGE)

        vm.selectFxTo("EUR")
        assertEquals("EUR", vm.state.value.fxToCode)
        assertEquals("12.8205", vm.state.value.fxToText)
        assertEquals("CNY" to "EUR", settings.loadFxPair())

        vm.selectFxFrom("EUR")
        assertEquals("EUR", vm.state.value.fxFromCode)
        assertEquals("CNY", vm.state.value.fxToCode)
        assertEquals("780", vm.state.value.fxToText)
        assertEquals("EUR" to "CNY", settings.loadFxPair())

        vm.swapFxCurrencies()
        assertEquals("CNY", vm.state.value.fxFromCode)
        assertEquals("EUR", vm.state.value.fxToCode)
        assertEquals("100", vm.state.value.fxToText)
        assertEquals("CNY" to "EUR", settings.loadFxPair())

        val restored = createVm(settings = settings)
        assertEquals("CNY", restored.state.value.fxFromCode)
        assertEquals("EUR", restored.state.value.fxToCode)
    }

    @Test
    fun `restored currency pair ignores unsupported or duplicate codes`() {
        val settings = InMemorySettingsStore()
        settings.saveFxPair("CNY", "CNY")
        val duplicate = createVm(settings = settings)
        assertEquals("CNY", duplicate.state.value.fxFromCode)
        assertEquals("USD", duplicate.state.value.fxToCode)

        settings.saveFxPair("XXX", "EUR")
        val unsupported = createVm(settings = settings)
        assertEquals("CNY", unsupported.state.value.fxFromCode)
        assertEquals("EUR", unsupported.state.value.fxToCode)

        settings.saveFxPair("USD", "USD")
        val sameUsd = createVm(settings = settings)
        assertEquals("USD", sameUsd.state.value.fxFromCode)
        assertEquals("EUR", sameUsd.state.value.fxToCode)
    }

    @Test
    fun `refresh success updates table drafts and message`() {
        val settings = InMemorySettingsStore()
        val vm = createVm(
            settings = settings,
            fetcher = ExchangeRateFetcher { mapOf("USD" to 7.0, "EUR" to 8.0) },
            clock = { 5_000L },
        )
        vm.openConverterPage(ConverterPage.EXCHANGE)
        vm.refreshExchangeRates()

        val st = vm.state.value
        assertEquals("汇率已更新", st.fxMessage)
        assertFalse(st.fxRefreshing)
        assertEquals(7.0, st.fxTable.rate("USD"))
        assertEquals(8.0, st.fxTable.rate("EUR"))
        assertEquals(5_000L, st.fxTable.updatedAt)
        assertEquals("7", st.fxRateDrafts["USD"])
        assertEquals("14.2857", st.fxToText)
        assertEquals(7.0, settings.loadExchangeTable()?.rate("USD"))
    }

    @Test
    fun `refresh failure keeps cached table and reports reason`() {
        val vm = createVm(fetcher = ExchangeRateFetcher { throw IllegalStateException("boom") })
        vm.openConverterPage(ConverterPage.EXCHANGE)
        vm.refreshExchangeRates()

        val st = vm.state.value
        assertFalse(st.fxRefreshing)
        assertEquals("刷新失败：boom（已使用本地缓存）", st.fxMessage)
        assertEquals(7.15, st.fxTable.rate("USD"))
        assertEquals("13.986", st.fxToText)
    }

    @Test
    fun `refresh timeout reports friendly reason and keeps cache`() {
        val vm = createVm(
            fetcher = ExchangeRateFetcher { throw java.net.SocketTimeoutException("timeout") },
        )
        vm.openConverterPage(ConverterPage.EXCHANGE)
        vm.refreshExchangeRates()

        val st = vm.state.value
        assertFalse(st.fxRefreshing)
        assertEquals("刷新失败：连接超时，请检查网络后重试（已使用本地缓存）", st.fxMessage)
        assertEquals(7.15, st.fxTable.rate("USD"))
    }

    // ---- 换算页语音播报 ----

    @Test
    fun `converter speech is silent while voice is disabled`() {
        val speech = RecordingSpeech()
        val vm = createVm(speech = speech)
        vm.openConverterPage(ConverterPage.LENGTH)
        vm.onUnitFromTextChange("2")
        vm.openConverterPage(ConverterPage.RADIX)
        vm.onRadixInputChange(10, "255")
        vm.openConverterPage(ConverterPage.MORTGAGE)
        vm.onMortgageAmountChange("120")
        vm.openConverterPage(ConverterPage.EXCHANGE)
        vm.onFxFromTextChange("200")
        assertTrue(speech.spoken.isEmpty())
    }

    @Test
    fun `voice announces unit conversion results`() {
        val speech = RecordingSpeech()
        val vm = createVm(speech = speech)
        vm.openConverterPage(ConverterPage.LENGTH)
        vm.setVoiceEnabled(true)
        speech.spoken.clear()

        vm.onUnitFromTextChange("2")
        assertEquals("等于 200 厘米", speech.spoken.last())

        // 中间态与非法输入不播报
        vm.onUnitFromTextChange("-")
        vm.onUnitFromTextChange("abc")
        assertEquals(1, speech.spoken.size)

        vm.onUnitFromTextChange("0.5")
        vm.onUnitToTextChange("50")
        assertEquals("等于 0.5 米", speech.spoken.last())

        vm.selectUnitTo("km")
        assertEquals("等于 0.0005 千米", speech.spoken.last())

        vm.swapUnits()
        assertEquals("等于 0.5 米", speech.spoken.last())
    }

    @Test
    fun `voice announces radix results excluding the edited base`() {
        val speech = RecordingSpeech()
        val vm = createVm(speech = speech)
        vm.openConverterPage(ConverterPage.RADIX)
        vm.setVoiceEnabled(true)
        speech.spoken.clear()

        vm.onRadixInputChange(10, "255")
        assertEquals("二进制 11111111，八进制 377，十六进制 FF", speech.spoken.last())

        vm.onRadixInputChange(2, "102")
        assertEquals(1, speech.spoken.size)

        vm.onRadixInputChange(16, "FF")
        assertEquals("十进制 255，二进制 11111111，八进制 377", speech.spoken.last())

        vm.onRadixInputChange(10, "")
        assertEquals(2, speech.spoken.size)
    }

    @Test
    fun `voice announces mortgage results and stays silent on errors`() {
        val speech = RecordingSpeech()
        val vm = createVm(speech = speech)
        vm.openConverterPage(ConverterPage.MORTGAGE)
        vm.setVoiceEnabled(true)
        speech.spoken.clear()

        vm.onMortgageAmountChange("120")
        assertEquals("等额本息每月 5124.20 元，等额本金首月 6433.33 元", speech.spoken.last())

        vm.onMortgageYearsChange("0")
        assertEquals(1, speech.spoken.size)

        vm.onMortgageYearsChange("20")
        assertEquals(2, speech.spoken.size)

        vm.onMortgageAmountChange("abc")
        assertEquals(2, speech.spoken.size)
    }

    @Test
    fun `voice announces exchange results on amount and currency changes`() {
        val speech = RecordingSpeech()
        val vm = createVm(speech = speech)
        vm.openConverterPage(ConverterPage.EXCHANGE)
        vm.setVoiceEnabled(true)
        speech.spoken.clear()

        vm.onFxFromTextChange("200")
        assertEquals("等于 27.972 美元", speech.spoken.last())

        vm.onFxToTextChange("100")
        assertEquals("等于 715 人民币", speech.spoken.last())

        vm.swapFxCurrencies()
        assertEquals("等于 715 人民币", speech.spoken.last())

        vm.selectFxFrom("EUR")
        assertEquals("等于 780 人民币", speech.spoken.last())

        vm.selectFxTo("USD")
        assertEquals("等于 109.0909 美元", speech.spoken.last())

        // 手动修改汇率表与无效输入不播报
        val before = speech.spoken.size
        vm.onFxRateDraftChange("USD", "7.0")
        vm.onFxFromTextChange("abc")
        assertEquals(before, speech.spoken.size)
    }

    // ---- 进程重建恢复 ----

    @Test
    fun `saved state restores calculator session and ui toggles`() {
        val handle = SavedStateHandle()
        val vm = createVm(savedStateHandle = handle)
        vm.selectPage(AppPage.SCIENTIFIC)
        vm.press("RAD")
        vm.press("inv")
        vm.toggleRecentHistory()
        vm.toggleHistory()
        vm.press("1")
        vm.press("2")
        vm.press("+")
        vm.press("8")

        val restored = createVm(savedStateHandle = copySavedState(handle))
        val st = restored.state.value
        assertEquals(AppPage.SCIENTIFIC, st.page)
        assertEquals(Mode.SCIENTIFIC, st.mode)
        assertEquals(Angle.RAD, st.angle)
        assertTrue(st.inv)
        assertTrue(st.showHistory)
        assertFalse(st.recentHistoryExpanded)
        assertEquals("12+8", st.expression)
        assertEquals("12+8", st.expressionLine)
        assertEquals("20", st.display)
        assertFalse(st.evaluated)

        restored.press("=")
        assertEquals("20", restored.state.value.display)
        assertTrue(restored.state.value.evaluated)
    }

    @Test
    fun `saved state restores evaluated result error and continued input`() {
        val handle = SavedStateHandle()
        val vm = createVm(savedStateHandle = handle)
        vm.press("2")
        vm.press("+")
        vm.press("3")
        vm.press("=")

        val restored = createVm(savedStateHandle = copySavedState(handle))
        assertEquals("5", restored.state.value.display)
        assertEquals("2+3 =", restored.state.value.expressionLine)
        assertTrue(restored.state.value.evaluated)
        restored.press("+")
        restored.press("1")
        restored.press("=")
        assertEquals("6", restored.state.value.display)

        val errorHandle = SavedStateHandle()
        val errorVm = createVm(savedStateHandle = errorHandle)
        errorVm.press("5")
        errorVm.press("÷")
        errorVm.press("0")
        errorVm.press("=")

        val restoredError = createVm(savedStateHandle = copySavedState(errorHandle))
        assertEquals(ErrorCode.DIV_ZERO, restoredError.state.value.error)
        assertEquals("无法计算", restoredError.state.value.display)
        assertEquals("5÷0", restoredError.state.value.expression)
        restoredError.press("⌫")
        assertNull(restoredError.state.value.error)
        assertEquals("5÷", restoredError.state.value.expression)
    }

    @Test
    fun `saved state restores converter page inputs and drafts`() {
        val handle = SavedStateHandle()
        val vm = createVm(savedStateHandle = handle)
        vm.selectPage(AppPage.CONVERTER)
        vm.openConverterPage(ConverterPage.LENGTH)
        vm.onUnitFromTextChange("2")
        assertEquals("200", vm.state.value.unitToText)
        vm.openConverterPage(ConverterPage.MORTGAGE)
        vm.onMortgageAmountChange("80")
        vm.onMortgageRateChange("4.0")
        vm.openConverterPage(ConverterPage.RADIX)
        vm.onRadixInputChange(10, "255")
        vm.openConverterPage(ConverterPage.EXCHANGE)
        vm.onFxFromTextChange("200")
        vm.selectFxTo("EUR")

        val restored = createVm(savedStateHandle = copySavedState(handle))
        val st = restored.state.value
        assertEquals(AppPage.CONVERTER, st.page)
        assertEquals(ConverterPage.EXCHANGE, st.converterPage)
        assertEquals("200", st.fxFromText)
        assertEquals("25.641", st.fxToText)
        assertEquals("EUR", st.fxToCode)
        assertEquals("80", st.mortgageAmountText)
        assertEquals("4.0", st.mortgageRateText)
        assertNotNull(st.mortgageResult)
        assertEquals("255", st.radixValues[10])
        assertEquals("FF", st.radixValues[16])
        assertEquals("length", st.unitCategoryId)
        assertEquals("2", st.unitFromText)
        assertEquals("200", st.unitToText)
    }

    @Test
    fun `saved state restores settings return page and converter detail`() {
        val handle = SavedStateHandle()
        val vm = createVm(savedStateHandle = handle)
        vm.selectPage(AppPage.CONVERTER)
        vm.openConverterPage(ConverterPage.EXCHANGE)
        vm.openSettings()

        val restored = createVm(savedStateHandle = copySavedState(handle))
        assertEquals(AppPage.SETTINGS, restored.state.value.page)
        assertEquals(ConverterPage.EXCHANGE, restored.state.value.converterPage)
        assertEquals(
            BackAction.CLOSE_SETTINGS,
            backActionFor(
                restored.state.value.page,
                restored.state.value.converterPage,
                restored.state.value.showHistory,
            ),
        )
        restored.closeSettings()
        assertEquals(AppPage.CONVERTER, restored.state.value.page)
        assertEquals(ConverterPage.EXCHANGE, restored.state.value.converterPage)
    }

    @Test
    fun `malformed saved state falls back to safe defaults`() {
        val handle = SavedStateHandle(
            mapOf(
                CalculatorViewModel.KEY_PAGE to "NOT_A_PAGE",
                CalculatorViewModel.KEY_SETTINGS_RETURN_PAGE to "SETTINGS",
                CalculatorViewModel.KEY_CONVERTER_PAGE to "NOT_A_CONVERTER",
                CalculatorViewModel.KEY_UNIT_CATEGORY to "missing-category",
                CalculatorViewModel.KEY_UNIT_FROM_ID to "bogus-unit",
                CalculatorViewModel.KEY_FX_FROM_CODE to "ZZZ",
                CalculatorViewModel.KEY_FX_TO_CODE to "ZZZ",
                CalculatorViewModel.KEY_SESSION_EXPRESSION to "2+2",
                CalculatorViewModel.KEY_SESSION_EVALUATED to true,
                CalculatorViewModel.KEY_SESSION_LAST_RESULT to "",
                CalculatorViewModel.KEY_SESSION_MODE to "NOPE",
                CalculatorViewModel.KEY_SESSION_ANGLE to "NOPE",
                CalculatorViewModel.KEY_SESSION_ERROR to "NOPE",
                CalculatorViewModel.radixKey(10) to "",
                CalculatorViewModel.radixKey(2) to "",
                CalculatorViewModel.radixKey(8) to "",
                CalculatorViewModel.radixKey(16) to "",
            ),
        )
        val vm = createVm(savedStateHandle = handle)
        val st = vm.state.value
        assertEquals(AppPage.BASIC, st.page)
        assertNull(st.converterPage)
        assertEquals(Mode.STANDARD, st.mode)
        assertEquals(Angle.DEG, st.angle)
        assertTrue(!st.evaluated)
        assertNull(st.error)
        assertEquals("2+2", st.expression)
        assertEquals("4", st.display)
        assertEquals("CNY", st.fxFromCode)
        assertEquals("USD", st.fxToCode)
        assertEquals("length", st.unitCategoryId)
        assertEquals("m", st.unitFromId)
        assertEquals("cm", st.unitToId)
        assertEquals("", st.radixValues[10])
        // 未保存的历史面板状态仍按默认值加载
        assertFalse(st.showHistory)
    }

    // ---- 长按复制结果 ----

    @Test
    fun `copy result writes display value to clipboard and shows feedback`() {
        val clipboard = RecordingClipboard()
        val vm = createVm(clipboard = clipboard)
        vm.press("1")
        vm.press("+")
        vm.press("2")
        vm.press("=")
        vm.press("×")
        vm.press("2")

        // 中间预览态同样可以复制当前显示值。
        assertEquals("6", vm.state.value.display)
        assertFalse(vm.state.value.evaluated)
        vm.copyResult()
        assertEquals(listOf("6"), clipboard.copied)
        val message = vm.state.value.message
        assertNotNull(message)
        assertEquals("已复制结果", message.text)

        // 按 id 关闭提示后清空；id 不匹配不会误清。
        vm.dismissMessage(message.id + 1)
        assertEquals(message, vm.state.value.message)
        vm.dismissMessage(message.id)
        assertNull(vm.state.value.message)

        vm.press("=")
        vm.copyResult()
        assertEquals(listOf("6", "6"), clipboard.copied)
        assertNotNull(vm.state.value.message)
    }

    @Test
    fun `copy result skips error state and reports clipboard failure`() {
        val clipboard = RecordingClipboard()
        val vm = createVm(clipboard = clipboard)
        vm.press("5")
        vm.press("÷")
        vm.press("0")
        vm.press("=")
        assertNotNull(vm.state.value.error)

        // 错误态没有可复制的计算结果，不写剪贴板也不弹提示。
        vm.copyResult()
        assertTrue(clipboard.copied.isEmpty())
        assertNull(vm.state.value.message)

        // 剪贴板写入失败时给出失败提示。
        val failing = RecordingClipboard(succeed = false)
        val failingVm = createVm(clipboard = failing)
        failingVm.press("2")
        failingVm.press("=")
        failingVm.copyResult()
        assertTrue(failing.copied.isEmpty())
        assertEquals("复制失败", failingVm.state.value.message?.text)
    }

    // ---- 历史记录单条删除 ----

    @Test
    fun `delete history removes only the selected record`() {
        val store = InMemoryHistoryStore()
        val vm = createVm(store = store)
        vm.press("1")
        vm.press("+")
        vm.press("2")
        vm.press("=")
        vm.press("3")
        vm.press("×")
        vm.press("4")
        vm.press("=")

        val history = vm.state.value.history
        assertEquals(listOf("3×4", "1+2"), history.map { it.expression })
        assertTrue(history.all { it.id > 0L })
        assertEquals(2, history.map { it.id }.toSet().size)

        val removed = history.first()
        vm.deleteHistory(removed)
        assertEquals(listOf("1+2"), vm.state.value.history.map { it.expression })
        assertEquals(1, store.snapshot.size)
        assertEquals("1+2", store.snapshot.first().expression)
        assertEquals(history.last().id, store.snapshot.first().id)

        // 重复删除不存在的记录不影响其余记录
        vm.deleteHistory(removed)
        assertEquals(1, store.snapshot.size)

        // 清空仍可用
        vm.clearHistory()
        assertTrue(vm.state.value.history.isEmpty())
    }

    @Test
    fun `delete history offers undo and restores record in original position`() {
        val store = InMemoryHistoryStore()
        var now = 1_000L
        val vm = createVm(store = store, clock = { now })
        fun eval(vararg keys: String) {
            keys.forEach { vm.press(it) }
            now += 1_000L
        }
        eval("1", "+", "2", "=")
        eval("3", "×", "4", "=")
        eval("5", "+", "6", "=")

        val before = vm.state.value.history
        assertEquals(listOf("5+6", "3×4", "1+2"), before.map { it.expression })
        val target = before[1]
        vm.deleteHistory(target)
        assertEquals(listOf("5+6", "1+2"), vm.state.value.history.map { it.expression })
        assertEquals(2, store.snapshot.size)

        val message = vm.state.value.message
        assertNotNull(message)
        assertEquals("已删除记录", message.text)
        assertEquals("撤销", message.actionLabel)
        assertEquals(MessageAction.UNDO_DELETE, message.action)

        // 过期的提示 id 不会误触发撤销。
        vm.performMessageAction(message.id + 1)
        assertEquals(listOf("5+6", "1+2"), vm.state.value.history.map { it.expression })

        vm.performMessageAction(message.id)
        assertNull(vm.state.value.message)
        // 撤销后恢复原 id、时间戳与排序位置。
        assertEquals(before, vm.state.value.history)
        assertEquals(before, store.snapshot)
    }

    @Test
    fun `dismissing delete snackbar or any new message cancels undo`() {
        val store = InMemoryHistoryStore()
        val vm = createVm(store = store)
        vm.press("1")
        vm.press("+")
        vm.press("2")
        vm.press("=")
        vm.press("3")
        vm.press("×")
        vm.press("4")
        vm.press("=")

        val first = vm.state.value.history.first()
        vm.deleteHistory(first)
        val message = vm.state.value.message
        assertNotNull(message)
        vm.dismissMessage(message.id)
        assertNull(vm.state.value.message)
        // 提示关闭后待撤销记录已丢弃，再调用撤销不会恢复。
        vm.undoDelete()
        assertEquals(listOf("1+2"), vm.state.value.history.map { it.expression })

        // 删除后出现新提示（例如复制结果）会覆盖撤销入口，也不再保留待撤销记录。
        val remaining = vm.state.value.history.first()
        vm.deleteHistory(remaining)
        assertNotNull(vm.state.value.message?.action)
        vm.copyResult()
        val copyMessage = vm.state.value.message
        assertEquals("已复制结果", copyMessage?.text)
        assertNull(copyMessage?.actionLabel)
        vm.undoDelete()
        assertTrue(store.snapshot.isEmpty())
    }

    @Test
    fun `second delete replaces pending undo and clear history cancels undo`() {
        val store = InMemoryHistoryStore()
        val vm = createVm(store = store)
        vm.press("1")
        vm.press("+")
        vm.press("2")
        vm.press("=")
        vm.press("3")
        vm.press("×")
        vm.press("4")
        vm.press("=")
        vm.press("5")
        vm.press("+")
        vm.press("6")
        vm.press("=")
        assertEquals(listOf("5+6", "3×4", "1+2"), vm.state.value.history.map { it.expression })

        val newest = vm.state.value.history[0]
        val middle = vm.state.value.history[1]
        vm.deleteHistory(newest)
        val firstMessage = vm.state.value.message
        vm.deleteHistory(middle)
        val secondMessage = vm.state.value.message
        assertNotNull(firstMessage)
        assertNotNull(secondMessage)
        assertTrue(firstMessage.id != secondMessage.id)

        // 只能撤销最近一次删除。
        vm.undoDelete()
        assertEquals(listOf("3×4", "1+2"), vm.state.value.history.map { it.expression })
        assertEquals(listOf("3×4", "1+2"), store.snapshot.map { it.expression })

        // 清空历史会同时取消未完成的撤销。
        vm.deleteHistory(vm.state.value.history.first())
        assertNotNull(vm.state.value.message?.action)
        vm.clearHistory()
        assertNull(vm.state.value.message)
        vm.undoDelete()
        assertTrue(vm.state.value.history.isEmpty())
        assertTrue(store.snapshot.isEmpty())
    }

    @Test
    fun `swap exchange drops invalid source text and recomputes from target`() {
        val vm = createVm()
        vm.openConverterPage(ConverterPage.EXCHANGE)
        vm.onFxFromTextChange("abc")
        assertEquals("", vm.state.value.fxToText)

        vm.swapFxCurrencies()
        val swapped = vm.state.value
        assertEquals("USD", swapped.fxFromCode)
        assertEquals("CNY", swapped.fxToCode)
        assertEquals("", swapped.fxFromText)
        assertEquals("", swapped.fxToText)

        vm.onFxToTextChange("100")
        assertEquals("13.986", vm.state.value.fxFromText)
        vm.swapFxCurrencies()
        assertEquals("CNY", vm.state.value.fxFromCode)
        assertEquals("USD", vm.state.value.fxToCode)
        assertEquals("100", vm.state.value.fxFromText)
        assertEquals("13.986", vm.state.value.fxToText)
    }

    @Test
    fun `unsupported currency and unit selections are ignored`() {
        val settings = InMemorySettingsStore()
        val vm = createVm(settings = settings)
        vm.selectPage(AppPage.CONVERTER)
        vm.openConverterPage(ConverterPage.LENGTH)
        vm.onUnitFromTextChange("2")
        vm.selectUnitFrom("bogus")
        vm.selectUnitTo("bogus")
        assertEquals("m", vm.state.value.unitFromId)
        assertEquals("cm", vm.state.value.unitToId)
        assertEquals("200", vm.state.value.unitToText)
        assertNull(settings.loadUnitSelection("length"))

        vm.openConverterPage(ConverterPage.EXCHANGE)
        val before = vm.state.value.fxToText
        vm.selectFxFrom("ZZZ")
        vm.selectFxTo("ZZZ")
        assertEquals("CNY", vm.state.value.fxFromCode)
        assertEquals("USD", vm.state.value.fxToCode)
        assertEquals(before, vm.state.value.fxToText)
        assertNull(settings.loadFxPair())
    }

    @Test
    fun `mortgage negative amount and boundary inputs report consistent errors`() {
        val settings = InMemorySettingsStore()
        val vm = createVm(settings = settings)
        vm.openConverterPage(ConverterPage.MORTGAGE)

        vm.onMortgageAmountChange("-5")
        assertEquals("请输入有效数值（年限为 1-100 的整数）", vm.state.value.mortgageError)
        vm.onMortgageAmountChange("0")
        assertEquals("请输入有效数值（年限为 1-100 的整数）", vm.state.value.mortgageError)

        vm.onMortgageAmountChange("100")
        vm.onMortgageRateChange("100.1")
        assertEquals("请输入有效数值（年限为 1-100 的整数）", vm.state.value.mortgageError)
        vm.onMortgageYearsChange("20.5")
        vm.onMortgageRateChange("3.1")
        assertEquals("请输入有效数值（年限为 1-100 的整数）", vm.state.value.mortgageError)
        vm.onMortgageYearsChange("101")
        assertEquals("请输入有效数值（年限为 1-100 的整数）", vm.state.value.mortgageError)

        vm.onMortgageYearsChange("100")
        assertNull(vm.state.value.mortgageError)
        assertNotNull(vm.state.value.mortgageResult)

        vm.onMortgageYearsChange("1")
        vm.onMortgageRateChange("0")
        assertNull(vm.state.value.mortgageError)
        assertNotNull(vm.state.value.mortgageResult)
    }

    @Test
    fun `refresh is ignored while a refresh is already running`() {
        var fetchCount = 0
        lateinit var vm: CalculatorViewModel
        vm = createVm(
            fetcher = ExchangeRateFetcher {
                fetchCount += 1
                if (fetchCount == 1) vm.refreshExchangeRates()
                mapOf("USD" to 7.0)
            },
            clock = { 8_000L },
        )
        vm.openConverterPage(ConverterPage.EXCHANGE)
        vm.refreshExchangeRates()
        assertEquals(1, fetchCount)
        assertEquals("汇率已更新", vm.state.value.fxMessage)
        assertFalse(vm.state.value.fxRefreshing)
        assertEquals(7.0, vm.state.value.fxTable.rate("USD"))
    }

    @Test
    fun `unit conversion reports invalid and out-of-range numbers`() {
        val vm = createVm()
        vm.openConverterPage(ConverterPage.LENGTH)
        vm.onUnitFromTextChange("1e999")
        assertEquals("请输入有效数字", vm.state.value.unitError)
        assertEquals("", vm.state.value.unitToText)

        vm.onUnitFromTextChange("1e308")
        assertEquals("无法换算该数值", vm.state.value.unitError)
        assertEquals("", vm.state.value.unitToText)

        vm.onUnitFromTextChange("1e304")
        assertNull(vm.state.value.unitError)
        assertTrue(vm.state.value.unitToText.startsWith("1e+306"), vm.state.value.unitToText)

        vm.openConverterPage(ConverterPage.TEMPERATURE)
        vm.onUnitFromTextChange("-40")
        assertEquals("-40", vm.state.value.unitToText)
        vm.onUnitToTextChange("212")
        assertEquals("100", vm.state.value.unitFromText)
    }

    @Test
    fun `page switching updates mode and closes history`() {
        val vm = createVm()
        vm.toggleHistory()
        vm.selectPage(AppPage.SCIENTIFIC)
        assertEquals(AppPage.SCIENTIFIC, vm.state.value.page)
        assertEquals(Mode.SCIENTIFIC, vm.state.value.mode)
        assertFalse(vm.state.value.showHistory)

        vm.toggleHistory()
        vm.selectPage(AppPage.BASIC)
        assertEquals(AppPage.BASIC, vm.state.value.page)
        assertEquals(Mode.STANDARD, vm.state.value.mode)
        assertFalse(vm.state.value.showHistory)

        vm.selectPage(AppPage.CONVERTER)
        vm.openSettings()
        vm.closeSettings()
        assertEquals(AppPage.CONVERTER, vm.state.value.page)
        assertNull(vm.state.value.converterPage)
    }

    @Test
    fun `double zero and factorial after equals behave consistently`() {
        val vm = createVm()
        vm.press("2")
        vm.press("+")
        vm.press("3")
        vm.press("=")
        vm.press("00")
        assertEquals("00", vm.state.value.expression)
        assertEquals("0", vm.state.value.display)
        assertFalse(vm.state.value.evaluated)
        vm.press("5")
        vm.press("=")
        assertEquals("5", vm.state.value.display)
        assertEquals("005", vm.state.value.expression)

        vm.press("AC")
        vm.press("5")
        vm.press("=")
        vm.press("!")
        assertEquals("5!", vm.state.value.expression)
        assertFalse(vm.state.value.evaluated)
        vm.press("=")
        assertEquals("120", vm.state.value.display)
        assertTrue(vm.state.value.evaluated)
    }

    @Test
    fun `angle error after evaluation resets state for backspace editing`() {
        val vm = createVm()
        vm.press("RAD")
        for (key in listOf("tan(", "90", ")", "=")) vm.press(key)
        assertTrue(vm.state.value.evaluated)

        vm.press("DEG")
        vm.press("=")
        assertEquals(ErrorCode.DOMAIN, vm.state.value.error)
        assertFalse(vm.state.value.evaluated)
        assertEquals("tan(90)", vm.state.value.expression)

        vm.press("⌫")
        assertNull(vm.state.value.error)
        assertEquals("tan(90", vm.state.value.expression)
        assertEquals("tan(90", vm.state.value.expressionLine)
        assertEquals("tan(90", vm.state.value.display)
    }

    @Test
    fun `radix invalid input clears stale conversions from other bases`() {
        val vm = createVm()
        vm.openConverterPage(ConverterPage.RADIX)
        vm.onRadixInputChange(10, "255")
        assertEquals("FF", vm.state.value.radixValues[16])

        vm.onRadixInputChange(10, "2x5")
        val invalid = vm.state.value
        assertEquals("2x5", invalid.radixValues[10])
        assertEquals("", invalid.radixValues[2])
        assertEquals("", invalid.radixValues[8])
        assertEquals("", invalid.radixValues[16])
        assertEquals("输入不合法：十进制只能输入 0-9 和负号", invalid.radixError)

        vm.onRadixInputChange(10, "15")
        assertNull(vm.state.value.radixError)
        assertEquals("1111", vm.state.value.radixValues[2])
        assertEquals("17", vm.state.value.radixValues[8])
        assertEquals("F", vm.state.value.radixValues[16])
    }

    @Test
    fun `tiny positive mortgage rate produces result instead of overflow error`() {
        val vm = createVm()
        vm.openConverterPage(ConverterPage.MORTGAGE)
        vm.onMortgageAmountChange("100")
        vm.onMortgageRateChange("0.000000000001")
        vm.onMortgageYearsChange("30")
        assertNull(vm.state.value.mortgageError)
        val result = vm.state.value.mortgageResult
        assertNotNull(result)
        val monthly = result.equalInstallment.monthlyPayment
        assertTrue(monthly > 2777.0 && monthly < 2778.0, "monthly=$monthly")
    }

    @Test
    fun `init restores persisted history and voice setting`() {
        val store = InMemoryHistoryStore()
        runBlocking {
            store.add(
                HistoryRecord(
                    expression = "1+2",
                    value = "3",
                    mode = Mode.STANDARD,
                    angle = Angle.DEG,
                    timestamp = 500L,
                ),
            )
        }
        val settings = InMemorySettingsStore(voiceEnabled = true)
        val speech = RecordingSpeech()
        val vm = createVm(store = store, settings = settings, speech = speech)

        val restoredHistory = vm.state.value.history
        assertEquals(1, restoredHistory.size)
        assertEquals("1+2", restoredHistory.first().expression)
        assertTrue(vm.state.value.voiceEnabled)

        vm.press("7")
        assertEquals("7", speech.spoken.last())
    }

    @Test
    fun `init disables persisted voice when tts is unavailable`() {
        val settings = InMemorySettingsStore(voiceEnabled = true)
        val speech = RecordingSpeech(initialStatus = SpeechStatus.LANGUAGE_MISSING)
        val vm = createVm(settings = settings, speech = speech)

        assertFalse(vm.state.value.voiceEnabled)
        assertFalse(settings.isVoiceEnabled())
        assertEquals(SpeechStatus.LANGUAGE_MISSING, vm.state.value.speechStatus)
        assertTrue(vm.state.value.showSpeechUnavailableDialog)
        assertTrue(speech.spoken.isEmpty())
        assertEquals(1, speech.stopCount)
    }

    @Test
    fun `repeat equals appends history and survives saved state restore`() {
        val store = InMemoryHistoryStore()
        val handle = SavedStateHandle()
        val vm = createVm(store = store, savedStateHandle = handle)
        for (key in listOf("2", "+", "3", "=", "=")) vm.press(key)

        assertEquals("8", vm.state.value.display)
        assertEquals("5+3 =", vm.state.value.expressionLine)
        assertEquals("5+3", vm.state.value.expression)
        assertEquals(2, store.snapshot.size)
        assertEquals("5+3", store.snapshot.first().expression)
        assertEquals("8", store.snapshot.first().value)

        val restored = createVm(store = store, savedStateHandle = copySavedState(handle))
        restored.press("=")
        assertEquals("11", restored.state.value.display)
        assertEquals("8+3 =", restored.state.value.expressionLine)
        assertEquals(3, store.snapshot.size)
        assertEquals("8+3", store.snapshot.first().expression)
    }

    // ---- 历史搜索与编辑 ----

    @Test
    fun `history search filters visible records and resets on close or clear`() {
        val vm = createVm()
        vm.press("1")
        vm.press("2")
        vm.press("+")
        vm.press("8")
        vm.press("=")
        vm.press("2")
        vm.press("×")
        vm.press("7")
        vm.press("=")
        assertEquals(listOf("2×7", "12+8"), vm.state.value.history.map { it.expression })

        vm.toggleHistory()
        vm.setHistoryQuery("12")
        assertEquals(listOf("12+8"), vm.state.value.visibleHistory.map { it.expression })
        assertEquals(2, vm.state.value.history.size)

        vm.setHistoryQuery("14")
        assertEquals(listOf("2×7"), vm.state.value.visibleHistory.map { it.expression })

        vm.setHistoryQuery("NOPE")
        assertTrue(vm.state.value.visibleHistory.isEmpty())
        assertEquals(2, vm.state.value.history.size)

        // 关闭历史面板会清空搜索关键字，下次打开看到完整列表。
        vm.toggleHistory()
        assertEquals("", vm.state.value.historyQuery)
        vm.toggleHistory()
        assertEquals(2, vm.state.value.visibleHistory.size)

        vm.setHistoryQuery("12")
        vm.clearHistory()
        assertEquals("", vm.state.value.historyQuery)
        assertTrue(vm.state.value.history.isEmpty())
        assertTrue(vm.state.value.visibleHistory.isEmpty())
    }

    @Test
    fun `edit history loads editable expression without adding a record`() {
        val store = InMemoryHistoryStore()
        val vm = createVm(store = store)
        vm.press("2")
        vm.press("+")
        vm.press("3")
        vm.press("=")
        val record = vm.state.value.history.first()

        vm.toggleHistory()
        vm.setHistoryQuery("2+")
        vm.editHistory(record)

        val st = vm.state.value
        assertFalse(st.showHistory)
        assertEquals("", st.historyQuery)
        assertEquals(AppPage.BASIC, st.page)
        assertEquals("2+3", st.expression)
        assertEquals("2+3", st.expressionLine)
        assertEquals("5", st.display)
        assertFalse(st.evaluated)
        assertNull(st.error)
        assertEquals(1, store.snapshot.size)

        vm.press("×")
        vm.press("4")
        assertEquals("2+3×4", vm.state.value.expression)
        assertEquals("14", vm.state.value.display)
        assertFalse(vm.state.value.evaluated)
    }

    @Test
    fun `edit history restores scientific mode angle and saved search query`() {
        val handle = SavedStateHandle()
        val vm = createVm(savedStateHandle = handle)
        vm.toggleHistory()
        vm.setHistoryQuery("sin")
        val restored = createVm(savedStateHandle = copySavedState(handle))
        assertTrue(restored.state.value.showHistory)
        assertEquals("sin", restored.state.value.historyQuery)

        restored.editHistory(HistoryRecord("sin(30)", "0.5", Mode.SCIENTIFIC, Angle.RAD, 1L))
        assertEquals(AppPage.SCIENTIFIC, restored.state.value.page)
        assertEquals(Mode.SCIENTIFIC, restored.state.value.mode)
        assertEquals(Angle.RAD, restored.state.value.angle)
        assertEquals("sin(30)", restored.state.value.expression)
        assertFalse(restored.state.value.evaluated)
    }

    // ---- 科学记忆与 Ans ----

    @Test
    fun `ans and memory keys update state and survive saved state restore`() {
        val handle = SavedStateHandle()
        val vm = createVm(savedStateHandle = handle)
        vm.selectPage(AppPage.SCIENTIFIC)
        for (key in listOf("2", "+", "3", "=")) vm.press(key)
        assertEquals(5.0, vm.state.value.ans)

        vm.press("M+")
        assertEquals(5.0, vm.state.value.memory)
        vm.press("M+")
        assertEquals(10.0, vm.state.value.memory)
        vm.press("M-")
        assertEquals(5.0, vm.state.value.memory)

        // MR 把记忆值插入当前位置；求值后按 MR 应开始新表达式。
        vm.press("MR")
        assertEquals("5", vm.state.value.expression)
        assertFalse(vm.state.value.evaluated)
        vm.press("+")
        vm.press("2")
        vm.press("=")
        assertEquals("7", vm.state.value.display)
        assertEquals(7.0, vm.state.value.ans)

        // Ans 引用上一次结果。
        vm.press("ans")
        assertEquals("ans", vm.state.value.expression)
        vm.press("×")
        vm.press("ans")
        vm.press("=")
        assertEquals("49", vm.state.value.display)
        assertEquals(49.0, vm.state.value.ans)

        val restored = createVm(savedStateHandle = copySavedState(handle))
        assertEquals(49.0, restored.state.value.ans)
        assertEquals(5.0, restored.state.value.memory)
        restored.press("MC")
        assertNull(restored.state.value.memory)
        // 记忆为空时按 MR 不改变表达式。
        restored.press("7")
        restored.press("MR")
        assertEquals("7", restored.state.value.expression)
    }

    @Test
    fun `memory and ans keys speak when voice is enabled`() {
        val speech = RecordingSpeech()
        val vm = createVm(speech = speech)
        vm.selectPage(AppPage.SCIENTIFIC)
        vm.setVoiceEnabled(true)
        speech.spoken.clear()

        for (key in listOf("4", "=")) vm.press(key)
        vm.press("M+")
        assertEquals("记忆加", speech.spoken.last())
        vm.press("MR")
        assertEquals("读取记忆", speech.spoken.last())
        vm.press("M-")
        assertEquals("记忆减", speech.spoken.last())
        vm.press("MC")
        assertEquals("清除记忆", speech.spoken.last())
        vm.press("ans")
        assertEquals("上次结果", speech.spoken.last())
    }

    @Test
    fun `cursor edits insert at tapped position and survive saved state restore`() {
        val handle = SavedStateHandle()
        val vm = createVm(savedStateHandle = handle)
        for (key in listOf("1", "2", "3")) vm.press(key)
        vm.moveCursor(1)
        assertEquals(1, vm.state.value.cursor)

        vm.press("+")
        assertEquals("1+23", vm.state.value.expression)
        assertEquals(2, vm.state.value.cursor)
        vm.press("4")
        assertEquals("1+423", vm.state.value.expression)
        assertEquals(3, vm.state.value.cursor)
        assertEquals("424", vm.state.value.display)

        val restored = createVm(savedStateHandle = copySavedState(handle))
        assertEquals("1+423", restored.state.value.expression)
        assertEquals(3, restored.state.value.cursor)
        restored.press("0")
        assertEquals("1+4023", restored.state.value.expression)
        assertEquals(4, restored.state.value.cursor)

        restored.moveCursor(2)
        restored.press("⌫")
        assertEquals("14023", restored.state.value.expression)
        assertEquals(1, restored.state.value.cursor)
    }

    @Test
    fun `saved cursor is clamped and defaults to end for old state`() {
        val outOfRange = SavedStateHandle(
            mapOf(
                CalculatorViewModel.KEY_SESSION_EXPRESSION to "12",
                CalculatorViewModel.KEY_SESSION_CURSOR to 99,
            ),
        )
        assertEquals(2, createVm(savedStateHandle = outOfRange).state.value.cursor)

        val negative = SavedStateHandle(
            mapOf(
                CalculatorViewModel.KEY_SESSION_EXPRESSION to "12",
                CalculatorViewModel.KEY_SESSION_CURSOR to -3,
            ),
        )
        assertEquals(0, createVm(savedStateHandle = negative).state.value.cursor)

        val legacy = SavedStateHandle(
            mapOf(CalculatorViewModel.KEY_SESSION_EXPRESSION to "12"),
        )
        assertEquals(2, createVm(savedStateHandle = legacy).state.value.cursor)
    }

    @Test
    fun `malformed saved ans and memory values are ignored`() {
        val handle = SavedStateHandle(
            mapOf(
                CalculatorViewModel.KEY_SESSION_EXPRESSION to "",
                CalculatorViewModel.KEY_SESSION_ANS to "NaN",
                CalculatorViewModel.KEY_SESSION_MEMORY to "Infinity",
            ),
        )
        val vm = createVm(savedStateHandle = handle)
        assertNull(vm.state.value.ans)
        assertNull(vm.state.value.memory)
    }
}
