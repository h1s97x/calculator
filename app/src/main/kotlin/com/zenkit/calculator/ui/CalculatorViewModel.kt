package com.zenkit.calculator.ui

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zenkit.calculator.data.HistoryStore
import com.zenkit.calculator.data.InMemorySettingsStore
import com.zenkit.calculator.data.NoopSpeechAnnouncer
import com.zenkit.calculator.data.NoopTextClipboard
import com.zenkit.calculator.data.SettingsStore
import com.zenkit.calculator.data.SpeechAnnouncer
import com.zenkit.calculator.data.SpeechStatus
import com.zenkit.calculator.data.TextClipboard
import com.zenkit.calculator.data.isUnavailable
import com.zenkit.calculator.domain.Angle
import com.zenkit.calculator.domain.BaseConverter
import com.zenkit.calculator.domain.CalculatorSession
import com.zenkit.calculator.domain.ConversionFormatter
import com.zenkit.calculator.domain.ConversionTables
import com.zenkit.calculator.domain.ErrorCode
import com.zenkit.calculator.domain.ExchangeRateFetcher
import com.zenkit.calculator.domain.ExchangeRateRepository
import com.zenkit.calculator.domain.ExchangeRateTable
import com.zenkit.calculator.domain.HistoryRecord
import com.zenkit.calculator.domain.HistoryRules
import com.zenkit.calculator.domain.Mode
import com.zenkit.calculator.domain.MortgageCalculator
import com.zenkit.calculator.domain.RefreshOutcome
import com.zenkit.calculator.domain.VoiceText
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class AppPage { BASIC, SCIENTIFIC, CONVERTER, SETTINGS }

/** 系统返回键的动作，按优先级从高到低排列。 */
enum class BackAction { CLOSE_SETTINGS, CLOSE_CONVERTER_DETAIL, CLOSE_HISTORY }

/**
 * 决定系统返回键当前应执行的动作：设置页 > 换算详情页 > 历史面板。
 * 例如从汇率详情页进入设置后按返回，应先关闭设置并回到汇率详情，而不是误关详情页。
 */
fun backActionFor(page: AppPage, converterPage: ConverterPage?, showHistory: Boolean): BackAction? = when {
    page == AppPage.SETTINGS -> BackAction.CLOSE_SETTINGS
    page == AppPage.CONVERTER && converterPage != null -> BackAction.CLOSE_CONVERTER_DETAIL
    showHistory -> BackAction.CLOSE_HISTORY
    else -> null
}

enum class ConverterPage(val title: String, val categoryId: String?) {
    EXCHANGE("汇率", null),
    MORTGAGE("房贷", null),
    LENGTH("长度", "length"),
    AREA("面积", "area"),
    VOLUME("体积", "volume"),
    WEIGHT("重量", "weight"),
    TEMPERATURE("温度", "temperature"),
    SPEED("速度", "speed"),
    PRESSURE("压强", "pressure"),
    POWER("功率", "power"),
    TIME("时间", "time"),
    DATA("数据存储", "data"),
    ENERGY("能量", "energy"),
    ANGLE("角度", "angle"),
    FREQUENCY("频率", "frequency"),
    RADIX("进制", null),
}

/** 一次性提示上的可执行动作。 */
enum class MessageAction { UNDO_DELETE, }

/** 一次性界面提示（复制反馈、删除撤销等），由界面层以 Snackbar 展示。 */
data class UiMessage(
    val id: Long,
    val text: String,
    val actionLabel: String? = null,
    val action: MessageAction? = null,
)

data class CalculatorUiState(
    val expressionLine: String = "",
    val display: String = "0",
    val expression: String = "",
    /** 表达式编辑光标位置（仅未求值时有效）。 */
    val cursor: Int = 0,
    val evaluated: Boolean = false,
    val error: ErrorCode? = null,
    /** 每次出现错误都自增，用于触发错误摇晃动画（重复报同一错误也能触发）。 */
    val errorTick: Int = 0,
    val mode: Mode = Mode.STANDARD,
    val angle: Angle = Angle.DEG,
    /** 上次成功求值的结果（科学页 Ans 键与记忆栏显示用）。 */
    val ans: Double? = null,
    /** 记忆寄存器当前值；null 表示未存过记忆。 */
    val memory: Double? = null,
    val history: List<HistoryRecord> = emptyList(),
    /** 历史搜索关键字，实时过滤 [visibleHistory]。 */
    val historyQuery: String = "",
    val showHistory: Boolean = false,
    /** 显示区上方是否展开最近几条历史（顶栏左侧圆按钮控制）。 */
    val recentHistoryExpanded: Boolean = true,
    // 顶部页面与科学键盘
    val page: AppPage = AppPage.BASIC,
    val inv: Boolean = false,
    val voiceEnabled: Boolean = false,
    /** 系统 TTS 可用性（由 SpeechAnnouncer 上报）。 */
    val speechStatus: SpeechStatus = SpeechStatus.READY,
    /** 语音不可用时尝试开启，弹出「去下载语音数据」引导弹窗。 */
    val showSpeechUnavailableDialog: Boolean = false,
    // 换算
    val converterPage: ConverterPage? = null,
    val unitCategoryId: String = "length",
    val unitFromId: String = "m",
    val unitToId: String = "cm",
    val unitFromText: String = "1",
    val unitToText: String = "100",
    val unitError: String? = null,
    val radixValues: Map<Int, String> = mapOf(
        10 to "10",
        2 to "1010",
        8 to "12",
        16 to "A",
    ),
    val radixError: String? = null,
    val mortgageAmountText: String = "100",
    val mortgageRateText: String = "3.1",
    val mortgageYearsText: String = "30",
    val mortgageError: String? = null,
    val mortgageResult: MortgageCalculator.Result? = null,
    val fxTable: ExchangeRateTable = ExchangeRateTable.defaults(),
    val fxFromCode: String = "CNY",
    val fxToCode: String = "USD",
    val fxFromText: String = "100",
    val fxToText: String = "",
    val fxRateDrafts: Map<String, String> = emptyMap(),
    val fxRefreshing: Boolean = false,
    val fxMessage: String? = null,
    /** 当前待展示的一次性提示（复制结果 / 删除撤销）；展示或手动关闭后清空。 */
    val message: UiMessage? = null,
) {
    /** 按关键字过滤后的历史列表；搜索只影响展示，不改变底层存储的 200 条记录。 */
    val visibleHistory: List<HistoryRecord>
        get() = HistoryRules.filter(history, historyQuery)
}

class CalculatorViewModel(
    private val store: HistoryStore,
    private val settingsStore: SettingsStore = InMemorySettingsStore(),
    rateFetcher: ExchangeRateFetcher? = null,
    private val speech: SpeechAnnouncer = NoopSpeechAnnouncer,
    private val clipboard: TextClipboard = NoopTextClipboard,
    private val clock: () -> Long = { System.currentTimeMillis() },
    /** 测试可注入的协程作用域与 IO 调度器；不传时使用 viewModelScope 与 Dispatchers.IO。 */
    private val coroutineScope: CoroutineScope? = null,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val savedStateHandle: SavedStateHandle = SavedStateHandle(),
) : ViewModel() {

    private val scope: CoroutineScope get() = coroutineScope ?: viewModelScope

    private val session = CalculatorSession(clock = clock)
    private var settingsReturnPage: AppPage = AppPage.BASIC
    private val exchangeRepository: ExchangeRateRepository

    private val _state = MutableStateFlow(CalculatorUiState())
    val state: StateFlow<CalculatorUiState> = _state.asStateFlow()

    init {
        val cached = settingsStore.loadExchangeTable() ?: ExchangeRateTable.defaults(0L)
        exchangeRepository = ExchangeRateRepository(rateFetcher, cached)
        val savedPair = settingsStore.loadFxPair()
        val fxFrom = savedPair?.first?.takeIf(::isSupportedCurrency) ?: "CNY"
        val fxTo = savedPair?.second?.takeIf { it != fxFrom && isSupportedCurrency(it) }
            ?: if (fxFrom == "USD") "EUR" else "USD"
        val savedMortgage = settingsStore.loadMortgageInputs()
        val amountText = savedMortgage?.first ?: "100"
        val rateText = savedMortgage?.second ?: "3.1"
        val yearsText = savedMortgage?.third ?: "30"
        val mortgage = calcMortgage(amountText, rateText, yearsText)
        _state.value = _state.value.copy(
            voiceEnabled = settingsStore.isVoiceEnabled(),
            speechStatus = speech.status.value,
            fxTable = cached,
            fxFromCode = fxFrom,
            fxToCode = fxTo,
            fxToText = fxConverted(cached, "100", fxFrom, fxTo),
            fxRateDrafts = cached.cnyPerUnit.mapValues { (_, v) -> ConversionFormatter.format(v, 6) },
            mortgageAmountText = amountText,
            mortgageRateText = rateText,
            mortgageYearsText = yearsText,
            mortgageResult = mortgage.first,
            mortgageError = mortgage.second,
        )
        restoreFromSavedState()
        pushState()
        scope.launch {
            store.history.collect { records ->
                _state.update { it.copy(history = records) }
            }
        }
        scope.launch {
            speech.status.collect { status -> onSpeechStatusChanged(status) }
        }
        scope.launch {
            _state.collect { persistState(it) }
        }
    }

    // ---- 进程重建恢复 ----

    private fun restoreFromSavedState() {
        if (savedStateHandle.contains(KEY_SESSION_EXPRESSION)) {
            val mode = savedStateHandle.get<String>(KEY_SESSION_MODE)
                ?.let { runCatching { Mode.valueOf(it) }.getOrNull() }
                ?: Mode.STANDARD
            val angle = savedStateHandle.get<String>(KEY_SESSION_ANGLE)
                ?.let { runCatching { Angle.valueOf(it) }.getOrNull() }
                ?: Angle.DEG
            val errorName = savedStateHandle.get<String>(KEY_SESSION_ERROR).orEmpty()
            val error = errorName.takeIf { it.isNotEmpty() }
                ?.let { runCatching { ErrorCode.valueOf(it) }.getOrNull() }
            session.restore(
                CalculatorSession.Snapshot(
                    expression = savedStateHandle.get<String>(KEY_SESSION_EXPRESSION).orEmpty(),
                    evaluated = savedStateHandle.get<Boolean>(KEY_SESSION_EVALUATED) ?: false,
                    error = error,
                    lastResult = savedStateHandle.get<String>(KEY_SESSION_LAST_RESULT)
                        ?.takeIf { it.isNotEmpty() },
                    lastExpr = savedStateHandle.get<String>(KEY_SESSION_LAST_EXPR).orEmpty()
                        .takeIf { it.isNotEmpty() },
                    mode = mode,
                    angle = angle,
                    repeatOp = savedStateHandle.get<String>(KEY_SESSION_REPEAT_OP)
                        ?.takeIf { it.isNotEmpty() },
                    repeatOperand = savedStateHandle.get<String>(KEY_SESSION_REPEAT_OPERAND)
                        ?.takeIf { it.isNotEmpty() },
                    ans = savedStateHandle.get<String>(KEY_SESSION_ANS)
                        ?.toDoubleOrNull()
                        ?.takeIf { it.isFinite() },
                    memory = savedStateHandle.get<String>(KEY_SESSION_MEMORY)
                        ?.toDoubleOrNull()
                        ?.takeIf { it.isFinite() },
                    cursor = savedStateHandle.get<Int>(KEY_SESSION_CURSOR)
                        ?: savedStateHandle.get<String>(KEY_SESSION_EXPRESSION).orEmpty().length,
                ),
            )
        }
        val st = _state.value
        val page = savedStateHandle.get<String>(KEY_PAGE)
            ?.let { runCatching { AppPage.valueOf(it) }.getOrNull() }
            ?: st.page
        val converterPage = if (page == AppPage.CONVERTER || page == AppPage.SETTINGS) {
            savedStateHandle.get<String>(KEY_CONVERTER_PAGE).orEmpty()
                .takeIf { it.isNotEmpty() }
                ?.let { runCatching { ConverterPage.valueOf(it) }.getOrNull() }
        } else {
            null
        }
        savedStateHandle.get<String>(KEY_SETTINGS_RETURN_PAGE)
            ?.let { runCatching { AppPage.valueOf(it) }.getOrNull() }
            ?.takeIf { it != AppPage.SETTINGS }
            ?.let { settingsReturnPage = it }

        val savedCategory = savedStateHandle.get<String>(KEY_UNIT_CATEGORY)
            ?.let { ConversionTables.byId(it) }
        val category = savedCategory ?: ConversionTables.byId(st.unitCategoryId)
        val unitCategoryId = category?.id ?: st.unitCategoryId
        val unitFromId = savedStateHandle.get<String>(KEY_UNIT_FROM_ID)
            ?.takeIf { category?.unit(it) != null }
            ?: category?.defaultFromId
            ?: st.unitFromId
        val unitToId = savedStateHandle.get<String>(KEY_UNIT_TO_ID)
            ?.takeIf { category?.unit(it) != null }
            ?: category?.defaultToId
            ?: st.unitToId

        val radixValues = if (savedStateHandle.contains(radixKey(10))) {
            BaseConverter.BASES.associateWith { base -> savedStateHandle.get<String>(radixKey(base)).orEmpty() }
        } else {
            st.radixValues
        }
        val mortgageAmountText = savedStateHandle.get<String>(KEY_MORTGAGE_AMOUNT) ?: st.mortgageAmountText
        val mortgageRateText = savedStateHandle.get<String>(KEY_MORTGAGE_RATE) ?: st.mortgageRateText
        val mortgageYearsText = savedStateHandle.get<String>(KEY_MORTGAGE_YEARS) ?: st.mortgageYearsText
        val hasSavedMortgage = savedStateHandle.contains(KEY_MORTGAGE_AMOUNT)
        val (mortgageResult, mortgageError) = if (hasSavedMortgage) {
            calcMortgage(mortgageAmountText, mortgageRateText, mortgageYearsText)
        } else {
            st.mortgageResult to st.mortgageError
        }

        val fxFromCode = savedStateHandle.get<String>(KEY_FX_FROM_CODE)
            ?.takeIf(::isSupportedCurrency)
            ?: st.fxFromCode
        val fxToCode = savedStateHandle.get<String>(KEY_FX_TO_CODE)
            ?.takeIf { it != fxFromCode && isSupportedCurrency(it) }
            ?: st.fxToCode.takeIf { it != fxFromCode }
            ?: if (fxFromCode == "USD") "EUR" else "USD"
        val fxFromText = if (savedStateHandle.contains(KEY_FX_FROM_TEXT)) {
            savedStateHandle.get<String>(KEY_FX_FROM_TEXT).orEmpty()
        } else {
            st.fxFromText
        }
        val fxToText = if (savedStateHandle.contains(KEY_FX_TO_TEXT)) {
            savedStateHandle.get<String>(KEY_FX_TO_TEXT).orEmpty()
        } else {
            st.fxToText
        }

        _state.value = st.copy(
            page = page,
            converterPage = converterPage,
            showHistory = savedStateHandle.get<Boolean>(KEY_SHOW_HISTORY) ?: st.showHistory,
            historyQuery = savedStateHandle.get<String>(KEY_HISTORY_QUERY) ?: st.historyQuery,
            recentHistoryExpanded = savedStateHandle.get<Boolean>(KEY_RECENT_EXPANDED)
                ?: st.recentHistoryExpanded,
            inv = savedStateHandle.get<Boolean>(KEY_INV) ?: st.inv,
            unitCategoryId = unitCategoryId,
            unitFromId = unitFromId,
            unitToId = unitToId,
            unitFromText = savedStateHandle.get<String>(KEY_UNIT_FROM_TEXT) ?: st.unitFromText,
            unitToText = savedStateHandle.get<String>(KEY_UNIT_TO_TEXT) ?: st.unitToText,
            unitError = savedStateHandle.get<String>(KEY_UNIT_ERROR)?.takeIf { it.isNotEmpty() },
            radixValues = radixValues,
            radixError = savedStateHandle.get<String>(KEY_RADIX_ERROR)?.takeIf { it.isNotEmpty() },
            mortgageAmountText = mortgageAmountText,
            mortgageRateText = mortgageRateText,
            mortgageYearsText = mortgageYearsText,
            mortgageResult = mortgageResult,
            mortgageError = mortgageError,
            fxFromCode = fxFromCode,
            fxToCode = fxToCode,
            fxFromText = fxFromText,
            fxToText = fxToText,
        )
    }

    private fun persistState(st: CalculatorUiState) {
        savedStateHandle[KEY_SESSION_EXPRESSION] = session.expression
        savedStateHandle[KEY_SESSION_EVALUATED] = session.evaluated
        savedStateHandle[KEY_SESSION_ERROR] = session.error?.name.orEmpty()
        savedStateHandle[KEY_SESSION_LAST_RESULT] = session.lastResult.orEmpty()
        savedStateHandle[KEY_SESSION_LAST_EXPR] = session.lastExpr.orEmpty()
        savedStateHandle[KEY_SESSION_REPEAT_OP] = session.snapshot().repeatOp.orEmpty()
        savedStateHandle[KEY_SESSION_REPEAT_OPERAND] = session.snapshot().repeatOperand.orEmpty()
        savedStateHandle[KEY_SESSION_ANS] = session.ans?.toString().orEmpty()
        savedStateHandle[KEY_SESSION_MEMORY] = session.memory?.toString().orEmpty()
        savedStateHandle[KEY_SESSION_CURSOR] = session.cursor
        savedStateHandle[KEY_SESSION_MODE] = session.mode.name
        savedStateHandle[KEY_SESSION_ANGLE] = session.angle.name
        savedStateHandle[KEY_PAGE] = st.page.name
        savedStateHandle[KEY_CONVERTER_PAGE] = st.converterPage?.name.orEmpty()
        savedStateHandle[KEY_SETTINGS_RETURN_PAGE] = settingsReturnPage.name
        savedStateHandle[KEY_SHOW_HISTORY] = st.showHistory
        savedStateHandle[KEY_HISTORY_QUERY] = st.historyQuery
        savedStateHandle[KEY_RECENT_EXPANDED] = st.recentHistoryExpanded
        savedStateHandle[KEY_INV] = st.inv
        savedStateHandle[KEY_UNIT_CATEGORY] = st.unitCategoryId
        savedStateHandle[KEY_UNIT_FROM_ID] = st.unitFromId
        savedStateHandle[KEY_UNIT_TO_ID] = st.unitToId
        savedStateHandle[KEY_UNIT_FROM_TEXT] = st.unitFromText
        savedStateHandle[KEY_UNIT_TO_TEXT] = st.unitToText
        savedStateHandle[KEY_UNIT_ERROR] = st.unitError.orEmpty()
        for (base in BaseConverter.BASES) {
            savedStateHandle[radixKey(base)] = st.radixValues[base].orEmpty()
        }
        savedStateHandle[KEY_RADIX_ERROR] = st.radixError.orEmpty()
        savedStateHandle[KEY_MORTGAGE_AMOUNT] = st.mortgageAmountText
        savedStateHandle[KEY_MORTGAGE_RATE] = st.mortgageRateText
        savedStateHandle[KEY_MORTGAGE_YEARS] = st.mortgageYearsText
        savedStateHandle[KEY_FX_FROM_CODE] = st.fxFromCode
        savedStateHandle[KEY_FX_TO_CODE] = st.fxToCode
        savedStateHandle[KEY_FX_FROM_TEXT] = st.fxFromText
        savedStateHandle[KEY_FX_TO_TEXT] = st.fxToText
    }

    // ---- 计算器 ----

    fun press(key: String) {
        when (key) {
            "inv" -> {
                _state.update { it.copy(inv = !it.inv) }
                speakControlKey("inv")
                return
            }
            "ANGLE" -> {
                val next = nextAngle(session.angle)
                session.changeAngle(next)
                pushState()
                speakControlKey(if (next == Angle.RAD) "RAD" else "DEG")
                return
            }
            "RAD" -> {
                session.changeAngle(Angle.RAD)
                pushState()
                speakControlKey("RAD")
                return
            }
            "DEG" -> {
                session.changeAngle(Angle.DEG)
                pushState()
                speakControlKey("DEG")
                return
            }
            "MC" -> {
                session.memoryClear()
                pushState()
                speakControlKey("MC")
                return
            }
            "M+" -> {
                session.memoryAdd()
                pushState()
                speakControlKey("M+")
                return
            }
            "M-" -> {
                session.memorySubtract()
                pushState()
                speakControlKey("M-")
                return
            }
            "MR" -> {
                val text = session.memoryText
                if (text != null) {
                    session.press(text)
                    pushState()
                    speakControlKey("MR")
                }
                return
            }
        }

        val wrapsResult = key in FUNCTION_KEYS && session.evaluated && session.error == null && session.lastResult != null
        if (wrapsResult) {
            // §4：求值后输入函数 → 用函数包裹结果。
            session.replaceExpression("$key${session.lastResult})")
        } else {
            session.press(key)
        }
        if (!wrapsResult && key == "=" && session.error == null && session.evaluated) {
            val record = session.history.firstOrNull()
            if (record != null) {
                scope.launch { store.add(record) }
            }
        }
        // 只有真正发起求值（按 =）才触发错误摇晃，切换角度等操作不应重复震动。
        pushState(errorAttempt = key == "=")
        if (_state.value.voiceEnabled) {
            speakKey(key)
        }
    }

    /** 点击表达式行把光标移动到指定位置。 */
    fun moveCursor(position: Int) {
        session.moveCursor(position)
        pushState()
    }

    /** 控制类按键（角度 / 反函数）的即时播报，不参与长按退格节流。 */
    private fun speakControlKey(key: String) {
        if (!_state.value.voiceEnabled) return
        val text = VoiceText.keySpeech(key) ?: return
        speech.speak(text)
    }

    private fun speakKey(key: String) {
        if (key == "=") {
            if (session.error != null) {
                speech.speak(VoiceText.errorSpeech())
            } else {
                speech.speak(VoiceText.resultSpeech(session.value))
            }
        } else {
            val text = VoiceText.keySpeech(key) ?: return
            if (key == "⌫" || key == "Backspace") {
                // 长按连续退格时限制播报频率，避免每个重复周期都重新朗读「退格」。
                val now = clock()
                val last = lastBackspaceSpeechAt
                if (last != Long.MIN_VALUE && now - last in 0 until BACKSPACE_SPEECH_INTERVAL_MS) return
                lastBackspaceSpeechAt = now
            }
            speech.speak(text)
        }
    }

    private var lastBackspaceSpeechAt: Long = Long.MIN_VALUE
    private var messageSeq: Long = 0L
    private var pendingDeleted: HistoryRecord? = null

    /** 复制显示区当前结果到系统剪贴板，并通过 [CalculatorUiState.message] 提示成功或失败。 */
    fun copyResult() {
        val st = _state.value
        if (st.error != null || st.display.isEmpty()) return
        if (clipboard.copy(st.display)) {
            showMessage("已复制结果")
        } else {
            showMessage("复制失败")
        }
    }

    /** 关闭指定 id 的提示；id 不匹配时忽略，避免旧提示的自动关闭误清新提示。 */
    fun dismissMessage(id: Long) {
        val current = _state.value.message
        if (current?.id != id) return
        if (current.action == MessageAction.UNDO_DELETE) pendingDeleted = null
        _state.update { it.copy(message = null) }
    }

    /** 执行提示上的动作（如撤销删除）；提示 id 不匹配时忽略。 */
    fun performMessageAction(id: Long) {
        val current = _state.value.message ?: return
        if (current.id != id) return
        when (current.action) {
            MessageAction.UNDO_DELETE -> undoDelete()
            null -> dismissMessage(id)
        }
    }

    private fun showMessage(
        text: String,
        actionLabel: String? = null,
        action: MessageAction? = null,
    ) {
        messageSeq += 1
        if (action != MessageAction.UNDO_DELETE) pendingDeleted = null
        _state.update { it.copy(message = UiMessage(messageSeq, text, actionLabel, action)) }
    }

    private fun nextAngle(current: Angle): Angle = when (current) {
        Angle.DEG -> Angle.RAD
        Angle.RAD -> Angle.DEG
        Angle.GRAD -> Angle.DEG
    }

    fun selectPage(page: AppPage) {
        when (page) {
            AppPage.BASIC, AppPage.SCIENTIFIC -> {
                session.changeMode(if (page == AppPage.BASIC) Mode.STANDARD else Mode.SCIENTIFIC)
                pushState()
                _state.update { it.copy(page = page, showHistory = false, historyQuery = "") }
            }
            AppPage.CONVERTER -> _state.update {
                it.copy(page = AppPage.CONVERTER, converterPage = null, showHistory = false, historyQuery = "")
            }
            AppPage.SETTINGS -> openSettings()
        }
    }

    /** 打开设置页，并记住来处，返回时回到原页面（科学 / 换算 / 详情页）。 */
    fun openSettings() {
        val current = _state.value.page
        if (current != AppPage.SETTINGS) settingsReturnPage = current
        _state.update { it.copy(page = AppPage.SETTINGS, showHistory = false, historyQuery = "") }
    }

    fun closeSettings() {
        val target = if (settingsReturnPage == AppPage.SETTINGS) AppPage.BASIC else settingsReturnPage
        _state.update { it.copy(page = target) }
    }

    fun toggleHistory() {
        _state.update {
            if (it.showHistory) {
                it.copy(showHistory = false, historyQuery = "")
            } else {
                it.copy(showHistory = true)
            }
        }
    }

    fun setHistoryQuery(query: String) {
        _state.update { it.copy(historyQuery = query) }
    }

    fun toggleRecentHistory() {
        _state.update { it.copy(recentHistoryExpanded = !it.recentHistoryExpanded) }
    }

    fun clearHistory() {
        pendingDeleted = null
        _state.update {
            val message = if (it.message?.action == MessageAction.UNDO_DELETE) null else it.message
            it.copy(historyQuery = "", message = message)
        }
        scope.launch { store.clear() }
    }

    /** 删除单条历史，并在界面提示中提供一次「撤销」机会；重复删除不存在的记录会被忽略。 */
    fun deleteHistory(record: HistoryRecord) {
        val exists = record.id != 0L && _state.value.history.any { it.id == record.id }
        if (!exists) return
        pendingDeleted = record
        scope.launch { store.remove(record) }
        showMessage("已删除记录", actionLabel = "撤销", action = MessageAction.UNDO_DELETE)
    }

    /** 撤销最近一次单条删除：恢复原记录（保留 id、时间戳与排序位置）。 */
    fun undoDelete() {
        val record = pendingDeleted ?: return
        pendingDeleted = null
        _state.update {
            if (it.message?.action == MessageAction.UNDO_DELETE) it.copy(message = null) else it
        }
        scope.launch { store.restore(record) }
    }

    fun replay(record: HistoryRecord) {
        session.replay(record)
        pushState(errorAttempt = true)
        val page = if (session.mode == Mode.SCIENTIFIC) AppPage.SCIENTIFIC else AppPage.BASIC
        _state.update { it.copy(showHistory = false, historyQuery = "", page = page) }
    }

    /** 编辑回填：把历史表达式载入输入区继续修改，而不是直接展示上次结果。 */
    fun editHistory(record: HistoryRecord) {
        session.edit(record)
        pushState()
        val page = if (session.mode == Mode.SCIENTIFIC) AppPage.SCIENTIFIC else AppPage.BASIC
        _state.update { it.copy(showHistory = false, historyQuery = "", page = page) }
    }

    // ---- 设置 / 语音 ----

    fun setVoiceEnabled(enabled: Boolean) {
        if (enabled && _state.value.speechStatus.isUnavailable) {
            // 系统缺少中文语音数据或引擎：不打开开关，改为引导下载语音包。
            _state.update { it.copy(showSpeechUnavailableDialog = true) }
            return
        }
        settingsStore.setVoiceEnabled(enabled)
        _state.update { it.copy(voiceEnabled = enabled) }
        if (enabled) {
            // 开启时立即播报一句，让用户马上确认语音播报真的生效。
            speech.speak(VoiceText.voiceEnabledSpeech())
        } else {
            speech.stop()
        }
    }

    fun dismissSpeechUnavailableDialog() {
        _state.update { it.copy(showSpeechUnavailableDialog = false) }
    }

    /** 从系统语音设置返回后重新检测 TTS 引擎与中文语音数据。 */
    fun refreshSpeechStatus() {
        speech.refresh()
    }

    private fun onSpeechStatusChanged(status: SpeechStatus) {
        val unavailable = status.isUnavailable
        val wasEnabled = _state.value.voiceEnabled
        if (unavailable && wasEnabled) {
            settingsStore.setVoiceEnabled(false)
            speech.stop()
        }
        _state.update {
            it.copy(
                speechStatus = status,
                voiceEnabled = if (unavailable && wasEnabled) false else it.voiceEnabled,
                showSpeechUnavailableDialog = if (unavailable && wasEnabled) {
                    true
                } else {
                    it.showSpeechUnavailableDialog
                },
            )
        }
    }

    /** 换算页结果播报：语音关闭或没有有效结果时保持静默。 */
    private fun speakConversion(text: String?) {
        if (!_state.value.voiceEnabled || text.isNullOrBlank()) return
        speech.speak(text)
    }

    private fun pushState(errorAttempt: Boolean = false) {
        val exprLine = if (session.evaluated) {
            "${session.lastExpr ?: session.expression} ="
        } else {
            session.expression
        }
        _state.update {
            it.copy(
                expressionLine = exprLine,
                display = session.value,
                expression = session.expression,
                cursor = session.cursor,
                evaluated = session.evaluated,
                error = session.error,
                errorTick = if (errorAttempt && session.error != null) it.errorTick + 1 else it.errorTick,
                mode = session.mode,
                angle = session.angle,
                ans = session.ans,
                memory = session.memory,
                inv = it.inv,
            )
        }
    }

    // ---- 换算：页面导航 ----

    fun openConverterPage(page: ConverterPage) {
        when (page) {
            ConverterPage.EXCHANGE -> _state.update { st ->
                st.copy(
                    converterPage = page,
                    // 每次进入汇率页都按当前生效汇率重建草稿，避免上次未提交的非法输入残留。
                    fxRateDrafts = st.fxTable.cnyPerUnit.mapValues { (_, v) -> ConversionFormatter.format(v, 6) },
                    fxToText = fxConverted(st.fxTable, st.fxFromText, st.fxFromCode, st.fxToCode),
                    fxMessage = null,
                )
            }
            ConverterPage.MORTGAGE -> _state.update { st ->
                val (result, err) = calcMortgage(st.mortgageAmountText, st.mortgageRateText, st.mortgageYearsText)
                st.copy(converterPage = page, mortgageResult = result, mortgageError = err)
            }
            ConverterPage.RADIX -> _state.update { it.copy(converterPage = page, radixError = null) }
            else -> {
                val category = ConversionTables.byId(page.categoryId ?: return) ?: return
                val saved = settingsStore.loadUnitSelection(category.id)
                val fromId = saved?.first?.takeIf { category.unit(it) != null } ?: category.defaultFromId
                val toId = saved?.second?.takeIf { category.unit(it) != null } ?: category.defaultToId
                val toText = category.convert(fromId, toId, 1.0)?.let { ConversionFormatter.format(it) }.orEmpty()
                _state.update { st ->
                    st.copy(
                        converterPage = page,
                        unitCategoryId = category.id,
                        unitFromId = fromId,
                        unitToId = toId,
                        unitFromText = "1",
                        unitToText = toText,
                        unitError = null,
                    )
                }
            }
        }
    }

    fun closeConverterPage() {
        _state.update { it.copy(converterPage = null) }
    }

    // ---- 单位换算 ----

    fun onUnitFromTextChange(text: String) {
        _state.update { recomputeUnitFrom(it.copy(unitFromText = text)) }
        speakUnitResult(resultSideTo = true)
    }

    fun onUnitToTextChange(text: String) {
        _state.update { recomputeUnitTo(it.copy(unitToText = text)) }
        speakUnitResult(resultSideTo = false)
    }

    fun selectUnitFrom(unitId: String) {
        if (ConversionTables.byId(_state.value.unitCategoryId)?.unit(unitId) == null) return
        _state.update { recomputeUnitFrom(it.copy(unitFromId = unitId)) }
        persistUnitSelection()
        speakUnitResult(resultSideTo = true)
    }

    fun selectUnitTo(unitId: String) {
        if (ConversionTables.byId(_state.value.unitCategoryId)?.unit(unitId) == null) return
        _state.update { recomputeUnitFrom(it.copy(unitToId = unitId)) }
        persistUnitSelection()
        speakUnitResult(resultSideTo = true)
    }

    fun swapUnits() {
        _state.update { st ->
            val swapped = st.copy(
                unitFromId = st.unitToId,
                unitToId = st.unitFromId,
                unitFromText = st.unitToText,
                unitToText = st.unitFromText,
                unitError = null,
            )
            recomputeUnitFrom(swapped)
        }
        persistUnitSelection()
        speakUnitResult(resultSideTo = true)
    }

    private fun persistUnitSelection() {
        val st = _state.value
        settingsStore.saveUnitSelection(st.unitCategoryId, st.unitFromId, st.unitToId)
    }

    /** 语音播报单位换算结果：结果在哪一侧就朗读那一侧，例如「等于 200 厘米」。 */
    private fun speakUnitResult(resultSideTo: Boolean) {
        val st = _state.value
        if (st.unitError != null) return
        val category = ConversionTables.byId(st.unitCategoryId) ?: return
        val result = if (resultSideTo) st.unitToText else st.unitFromText
        if (result.isBlank()) return
        val unitName = category.unit(if (resultSideTo) st.unitToId else st.unitFromId)?.name ?: return
        speakConversion(VoiceText.resultSpeech(result, unitName))
    }

    private fun recomputeUnitFrom(st: CalculatorUiState): CalculatorUiState {
        val category = ConversionTables.byId(st.unitCategoryId) ?: return st
        val text = st.unitFromText.trim()
        if (text.isEmpty() || text.isIncompleteNumber()) return st.copy(unitToText = "", unitError = null)
        val value = text.toDoubleOrNull()
        if (value == null || !value.isFinite()) return st.copy(unitToText = "", unitError = "请输入有效数字")
        val converted = category.convert(st.unitFromId, st.unitToId, value)
            ?: return st.copy(unitToText = "", unitError = "无法换算该数值")
        return st.copy(unitToText = ConversionFormatter.format(converted), unitError = null)
    }

    private fun recomputeUnitTo(st: CalculatorUiState): CalculatorUiState {
        val category = ConversionTables.byId(st.unitCategoryId) ?: return st
        val text = st.unitToText.trim()
        if (text.isEmpty() || text.isIncompleteNumber()) return st.copy(unitFromText = "", unitError = null)
        val value = text.toDoubleOrNull()
        if (value == null || !value.isFinite()) return st.copy(unitFromText = "", unitError = "请输入有效数字")
        val converted = category.convert(st.unitToId, st.unitFromId, value)
            ?: return st.copy(unitFromText = "", unitError = "无法换算该数值")
        return st.copy(unitFromText = ConversionFormatter.format(converted), unitError = null)
    }

    /**
     * 输入到一半的数字（如负号、单独的小数点、只差指数的科学计数法 `1e` / `1e-`）：
     * 不报错，静默等待用户继续输入。
     */
    private fun String.isIncompleteNumber(): Boolean =
        this == "-" || this == "+" || this == "." || this == "-." || this == "+." ||
            INCOMPLETE_EXPONENT.matches(this)

    // ---- 进制换算 ----

    fun onRadixInputChange(base: Int, text: String) {
        _state.update { st ->
            val trimmed = text.trim()
            val drafts = st.radixValues.toMutableMap()
            drafts[base] = text
            if (trimmed.isEmpty()) {
                st.copy(
                    radixValues = BaseConverter.BASES.associateWith { "" },
                    radixError = null,
                )
            } else if (trimmed == "-") {
                // 负号是输入负数的中间态：不报错，同时清空其它进制避免展示过期结果。
                st.copy(
                    radixValues = BaseConverter.BASES.associateWith { b -> if (b == base) text else "" },
                    radixError = null,
                )
            } else {
                when (val r = BaseConverter.convert(trimmed, base)) {
                    is BaseConverter.Result.Ok -> st.copy(radixValues = r.values, radixError = null)
                    is BaseConverter.Result.Empty -> st.copy(radixValues = drafts, radixError = null)
                    is BaseConverter.Result.Err -> st.copy(
                        // 非法输入时清空其它进制，避免继续展示与当前输入不对应的过期结果。
                        radixValues = BaseConverter.BASES.associateWith { b -> if (b == base) text else "" },
                        radixError = r.message,
                    )
                }
            }
        }
        val st = _state.value
        if (st.radixError == null) {
            speakConversion(VoiceText.radixSpeech(base, st.radixValues))
        }
    }

    // ---- 房贷 ----

    fun onMortgageAmountChange(text: String) {
        _state.update { updateMortgage(it.copy(mortgageAmountText = text)) }
        speakMortgageResult()
    }

    fun onMortgageRateChange(text: String) {
        _state.update { updateMortgage(it.copy(mortgageRateText = text)) }
        speakMortgageResult()
    }

    fun onMortgageYearsChange(text: String) {
        _state.update { updateMortgage(it.copy(mortgageYearsText = text)) }
        speakMortgageResult()
    }

    private fun speakMortgageResult() {
        val result = _state.value.mortgageResult ?: return
        speakConversion(VoiceText.mortgageSpeech(result))
    }

    private fun updateMortgage(st: CalculatorUiState): CalculatorUiState {
        val (result, err) = calcMortgage(st.mortgageAmountText, st.mortgageRateText, st.mortgageYearsText)
        if (result != null) {
            settingsStore.saveMortgageInputs(
                st.mortgageAmountText.trim(),
                st.mortgageRateText.trim(),
                st.mortgageYearsText.trim(),
            )
        }
        return st.copy(mortgageResult = result, mortgageError = err)
    }

    private fun calcMortgage(amountText: String, rateText: String, yearsText: String): Pair<MortgageCalculator.Result?, String?> {
        val amountWan = amountText.trim().toDoubleOrNull()
        val rate = rateText.trim().toDoubleOrNull()
        val yearsRaw = yearsText.trim().toDoubleOrNull()
        if (amountWan == null || rate == null || yearsRaw == null) {
            return null to "请输入有效的贷款金额、年利率和年限"
        }
        if (!amountWan.isFinite() || !rate.isFinite() || !yearsRaw.isFinite()) {
            return null to "请输入有效的贷款金额、年利率和年限"
        }
        if (amountWan <= 0.0 || rate < 0.0 || rate > 100.0 || yearsRaw <= 0.0 || yearsRaw % 1.0 != 0.0 || yearsRaw > 100.0) {
            return null to "请输入有效数值（年限为 1-100 的整数）"
        }
        val principal = amountWan * 10000.0
        if (!principal.isFinite()) {
            return null to "输入超出范围"
        }
        val result = MortgageCalculator.calculate(principal, rate, yearsRaw.toInt())
        return if (result == null) null to "输入超出范围" else result to null
    }

    // ---- 汇率 ----

    fun onFxFromTextChange(text: String) {
        _state.update { st ->
            st.copy(
                fxFromText = text,
                fxToText = fxConverted(st.fxTable, text, st.fxFromCode, st.fxToCode),
            )
        }
        speakFxResult(resultSideTo = true)
    }

    fun onFxToTextChange(text: String) {
        _state.update { st ->
            st.copy(
                fxToText = text,
                fxFromText = fxConverted(st.fxTable, text, st.fxToCode, st.fxFromCode),
            )
        }
        speakFxResult(resultSideTo = false)
    }

    fun selectFxFrom(code: String) {
        if (!isSupportedCurrency(code)) return
        _state.update { st ->
            if (st.fxToCode == code) {
                st.copy(
                    fxFromCode = code,
                    fxToCode = st.fxFromCode,
                    fxToText = fxConverted(st.fxTable, st.fxFromText, code, st.fxFromCode),
                )
            } else {
                st.copy(
                    fxFromCode = code,
                    fxToText = fxConverted(st.fxTable, st.fxFromText, code, st.fxToCode),
                )
            }
        }
        persistFxPair()
        speakFxResult(resultSideTo = true)
    }

    fun selectFxTo(code: String) {
        if (!isSupportedCurrency(code)) return
        _state.update { st ->
            if (st.fxFromCode == code) {
                st.copy(
                    fxToCode = code,
                    fxFromCode = st.fxToCode,
                    fxToText = fxConverted(st.fxTable, st.fxFromText, st.fxToCode, code),
                )
            } else {
                st.copy(
                    fxToCode = code,
                    fxToText = fxConverted(st.fxTable, st.fxFromText, st.fxFromCode, code),
                )
            }
        }
        persistFxPair()
        speakFxResult(resultSideTo = true)
    }

    fun swapFxCurrencies() {
        _state.update { st ->
            // 互换后以原目标金额作为新源金额，并按当前汇率表重新计算目标值；
            // 原源输入非法时目标为空，避免把非法文本当作换算结果展示。
            st.copy(
                fxFromCode = st.fxToCode,
                fxToCode = st.fxFromCode,
                fxFromText = st.fxToText,
                fxToText = fxConverted(st.fxTable, st.fxToText, st.fxToCode, st.fxFromCode),
            )
        }
        persistFxPair()
        speakFxResult(resultSideTo = true)
    }

    private fun persistFxPair() {
        val st = _state.value
        settingsStore.saveFxPair(st.fxFromCode, st.fxToCode)
    }

    /** 语音播报汇率换算结果；手动修改汇率表与联网刷新只更新表格 / 状态消息，不朗读。 */
    private fun speakFxResult(resultSideTo: Boolean) {
        val st = _state.value
        val result = if (resultSideTo) st.fxToText else st.fxFromText
        if (result.isBlank()) return
        val code = if (resultSideTo) st.fxToCode else st.fxFromCode
        val name = ExchangeRateTable.DEFAULT_CURRENCIES.firstOrNull { it.code == code }?.name ?: return
        speakConversion(VoiceText.resultSpeech(result, name))
    }

    fun onFxRateDraftChange(code: String, text: String) {
        // 基准货币 CNY 固定为 1、不支持的币种不会写入汇率表，直接忽略整次编辑，
        // 避免草稿里残留无效键或把内置汇率的更新时间改成当前时间。
        if (!isSupportedCurrency(code) || code == ExchangeRateTable.BASE_CODE) return
        _state.update { st ->
            val drafts = st.fxRateDrafts.toMutableMap()
            drafts[code] = text
            val trimmed = text.trim()
            // 手改汇率表后上一次的刷新提示已过期；非法草稿只在对应行内提示，不写入全局消息。
            if (trimmed.isEmpty()) {
                return@update st.copy(fxRateDrafts = drafts, fxMessage = null)
            }
            val parsed = trimmed.toDoubleOrNull()
            if (parsed == null || !parsed.isFinite() || parsed <= 0.0) {
                return@update st.copy(fxRateDrafts = drafts, fxMessage = null)
            }
            val newTable = st.fxTable.withRate(code, parsed).copy(updatedAt = clock())
            exchangeRepository.updateManual(newTable)
            settingsStore.saveExchangeTable(newTable)
            st.copy(
                fxRateDrafts = drafts,
                fxTable = newTable,
                fxToText = fxConverted(newTable, st.fxFromText, st.fxFromCode, st.fxToCode),
                fxMessage = null,
            )
        }
    }

    fun refreshExchangeRates() {
        if (_state.value.fxRefreshing) return
        _state.update { it.copy(fxRefreshing = true, fxMessage = null) }
        scope.launch {
            val outcome = withContext(ioDispatcher) { exchangeRepository.refresh(clock()) }
            when (outcome) {
                is RefreshOutcome.Success -> {
                    val table = outcome.table
                    settingsStore.saveExchangeTable(table)
                    _state.update { st ->
                        val drafts = table.cnyPerUnit.mapValues { (_, v) -> ConversionFormatter.format(v, 6) }
                        st.copy(
                            fxTable = table,
                            fxRateDrafts = drafts,
                            fxToText = fxConverted(table, st.fxFromText, st.fxFromCode, st.fxToCode),
                            fxRefreshing = false,
                            fxMessage = "汇率已更新",
                        )
                    }
                }
                is RefreshOutcome.Failure -> _state.update { st ->
                    st.copy(
                        fxTable = outcome.cachedTable,
                        fxRefreshing = false,
                        fxMessage = "刷新失败：${outcome.message}（已使用本地缓存）",
                    )
                }
            }
        }
    }

    private fun fxConverted(table: ExchangeRateTable, text: String, fromCode: String, toCode: String): String {
        val amount = text.trim().toDoubleOrNull() ?: return ""
        if (!amount.isFinite()) return ""
        val converted = table.convert(amount, fromCode, toCode) ?: return ""
        return ConversionFormatter.format(converted, 4)
    }

    override fun onCleared() {
        speech.shutdown()
        super.onCleared()
    }

    companion object {
        private const val BACKSPACE_SPEECH_INTERVAL_MS = 800L

        /** 已有有效尾数、仅差指数数字的输入（如 `1e`、`1e+`、`-2.5E-`）。 */
        private val INCOMPLETE_EXPONENT = Regex("""^[+-]?(?:\d+\.?\d*|\.\d+)[eE][+-]?$""")
        private val FUNCTION_KEYS = setOf(
            "sin(", "cos(", "tan(", "asin(", "acos(", "atan(",
            "ln(", "log(", "exp(", "pow10(", "sqrt(", "sqr(", "abs(", "mod(",
        )

        private fun isSupportedCurrency(code: String): Boolean =
            ExchangeRateTable.DEFAULT_CURRENCIES.any { it.code == code }

        internal fun radixKey(base: Int): String = "radix_$base"

        internal const val KEY_SESSION_EXPRESSION = "session_expression"
        internal const val KEY_SESSION_EVALUATED = "session_evaluated"
        internal const val KEY_SESSION_ERROR = "session_error"
        internal const val KEY_SESSION_LAST_RESULT = "session_last_result"
        internal const val KEY_SESSION_LAST_EXPR = "session_last_expr"
        internal const val KEY_SESSION_REPEAT_OP = "session_repeat_op"
        internal const val KEY_SESSION_REPEAT_OPERAND = "session_repeat_operand"
        internal const val KEY_SESSION_ANS = "session_ans"
        internal const val KEY_SESSION_MEMORY = "session_memory"
        internal const val KEY_SESSION_CURSOR = "session_cursor"
        internal const val KEY_SESSION_MODE = "session_mode"
        internal const val KEY_SESSION_ANGLE = "session_angle"
        internal const val KEY_PAGE = "page"
        internal const val KEY_CONVERTER_PAGE = "converter_page"
        internal const val KEY_SETTINGS_RETURN_PAGE = "settings_return_page"
        internal const val KEY_SHOW_HISTORY = "show_history"
        internal const val KEY_HISTORY_QUERY = "history_query"
        internal const val KEY_RECENT_EXPANDED = "recent_history_expanded"
        internal const val KEY_INV = "inv"
        internal const val KEY_UNIT_CATEGORY = "unit_category"
        internal const val KEY_UNIT_FROM_ID = "unit_from_id"
        internal const val KEY_UNIT_TO_ID = "unit_to_id"
        internal const val KEY_UNIT_FROM_TEXT = "unit_from_text"
        internal const val KEY_UNIT_TO_TEXT = "unit_to_text"
        internal const val KEY_UNIT_ERROR = "unit_error"
        internal const val KEY_RADIX_ERROR = "radix_error"
        internal const val KEY_MORTGAGE_AMOUNT = "mortgage_amount"
        internal const val KEY_MORTGAGE_RATE = "mortgage_rate"
        internal const val KEY_MORTGAGE_YEARS = "mortgage_years"
        internal const val KEY_FX_FROM_CODE = "fx_from_code"
        internal const val KEY_FX_TO_CODE = "fx_to_code"
        internal const val KEY_FX_FROM_TEXT = "fx_from_text"
        internal const val KEY_FX_TO_TEXT = "fx_to_text"
    }
}
