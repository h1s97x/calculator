package com.zenkit.calculator.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.zenkit.calculator.data.HistoryStore
import com.zenkit.calculator.domain.Angle
import com.zenkit.calculator.domain.CalculatorSession
import com.zenkit.calculator.domain.ErrorCode
import com.zenkit.calculator.domain.HistoryRecord
import com.zenkit.calculator.domain.Mode
import com.zenkit.calculator.domain.RmbAmountFormatter
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class CalculatorUiState(
    val expressionLine: String = "",
    val display: String = "0",
    val expression: String = "",
    val evaluated: Boolean = false,
    val error: ErrorCode? = null,
    val mode: Mode = Mode.STANDARD,
    val angle: Angle = Angle.DEG,
    val history: List<HistoryRecord> = emptyList(),
    val showHistory: Boolean = false,
    val showRmb: Boolean = false,
    val rmbText: String? = null,
)

class CalculatorViewModel(
    private val store: HistoryStore,
    private val clock: () -> Long = { System.currentTimeMillis() },
) : ViewModel() {

    private val session = CalculatorSession(clock = clock)

    private val _state = MutableStateFlow(CalculatorUiState())
    val state: StateFlow<CalculatorUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            store.history.collect { records ->
                _state.update { it.copy(history = records) }
            }
        }
    }

    fun press(key: String) {
        if (key in FUNCTION_KEYS && session.evaluated && session.error == null && session.lastResult != null) {
            // §4：求值后输入函数 → 用函数包裹结果。
            session.replaceExpression("$key${session.lastResult})")
            pushState()
            return
        }
        session.press(key)
        if (key == "=" && session.error == null && session.evaluated) {
            val record = session.history.firstOrNull()
            if (record != null) {
                viewModelScope.launch { store.add(record) }
            }
        }
        pushState()
    }

    fun toggleMode() {
        session.changeMode(if (session.mode == Mode.STANDARD) Mode.SCIENTIFIC else Mode.STANDARD)
        pushState()
    }

    fun cycleAngle() {
        val next = when (session.angle) {
            Angle.DEG -> Angle.RAD
            Angle.RAD -> Angle.GRAD
            Angle.GRAD -> Angle.DEG
        }
        session.changeAngle(next)
        pushState()
    }

    fun toggleHistory() {
        _state.update { it.copy(showHistory = !it.showHistory) }
    }

    fun toggleRmb() {
        _state.update { it.copy(showRmb = !it.showRmb) }
        pushState()
    }

    fun clearHistory() {
        viewModelScope.launch { store.clear() }
    }

    fun replay(record: HistoryRecord) {
        session.replay(record)
        pushState()
        _state.update { it.copy(showHistory = false) }
    }

    private fun pushState() {
        val exprLine = if (session.evaluated) {
            "${session.lastExpr ?: session.expression} ="
        } else {
            session.expression
        }
        val rmb = if (_state.value.showRmb) computeRmb() else null
        _state.update {
            it.copy(
                expressionLine = exprLine,
                display = session.value,
                expression = session.expression,
                evaluated = session.evaluated,
                error = session.error,
                mode = session.mode,
                angle = session.angle,
                rmbText = rmb,
            )
        }
    }

    private fun computeRmb(): String? {
        if (session.error != null) return null
        val text = if (session.evaluated && session.lastResult != null) {
            session.lastResult
        } else {
            session.preview.ifEmpty { null }
        }
        val number = text?.toDoubleOrNull() ?: return null
        return RmbAmountFormatter.format(number)
    }

    companion object {
        private val FUNCTION_KEYS = setOf(
            "sin(", "cos(", "tan(", "asin(", "acos(", "atan(",
            "ln(", "log(", "sqrt(", "abs(", "mod(",
        )

        fun factory(store: HistoryStore): ViewModelProvider.Factory = viewModelFactory {
            initializer { CalculatorViewModel(store) }
        }
    }
}
