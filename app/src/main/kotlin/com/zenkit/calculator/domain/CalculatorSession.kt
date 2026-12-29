package com.zenkit.calculator.domain

/**
 * 按键状态机，对应 legacy 分支 spec/semantics.md §4 / §5 与 core/session.mts。
 * 只做纯逻辑，不涉及 UI 与持久化。
 */
class CalculatorSession(
    var angle: Angle = Angle.DEG,
    var mode: Mode = Mode.STANDARD,
    private val clock: () -> Long = { 0L },
) {
    var expression: String = ""
        private set
    var evaluated: Boolean = false
        private set
    var error: ErrorCode? = null
        private set
    var lastResult: String? = null
        private set
    var lastExpr: String? = null
        private set

    private val _history = mutableListOf<HistoryRecord>()
    val history: List<HistoryRecord> get() = _history

    /** 可持久化的会话快照（进程重建后恢复计算状态）。 */
    data class Snapshot(
        val expression: String,
        val evaluated: Boolean,
        val error: ErrorCode?,
        val lastResult: String?,
        val lastExpr: String?,
        val mode: Mode,
        val angle: Angle,
    )

    fun snapshot(): Snapshot = Snapshot(
        expression = expression,
        evaluated = evaluated,
        error = error,
        lastResult = lastResult,
        lastExpr = lastExpr,
        mode = mode,
        angle = angle,
    )

    fun restore(snapshot: Snapshot) {
        expression = snapshot.expression
        error = snapshot.error
        lastResult = snapshot.lastResult
        // 缺少结果文本的完成态不可信，退回预览态。
        evaluated = snapshot.evaluated && snapshot.lastResult != null
        // 没有结果时，残留的上次求值表达式同样不可信。
        lastExpr = snapshot.lastExpr.takeIf { lastResult != null }
        mode = snapshot.mode
        angle = snapshot.angle
    }

    /** 实时预览：不写历史、不设置完成态。 */
    val preview: String
        get() {
            if (expression.isEmpty() || error != null) return ""
            val r = CalculatorEngine.evaluate(expression, angle)
            return if (r is EvalResult.Ok) CalculatorFormatter.format(r.value) else ""
        }

    val value: String
        get() {
            if (error != null) return "无法计算"
            if (evaluated && lastResult != null) return lastResult!!
            val p = preview
            return if (p.isNotEmpty()) p else if (expression.isNotEmpty()) expression else "0"
        }

    fun press(key: String) {
        when (key) {
            "=" -> {
                compute()
                return
            }
            "AC" -> {
                clearAll()
                return
            }
            "⌫", "Backspace" -> {
                backspace()
                return
            }
        }

        if (error != null) {
            expression = ""
            error = null
            evaluated = false
            lastResult = null
            lastExpr = null
        }

        if (evaluated) {
            if (key in OPERATORS) {
                // §4：求值后运算符基于结果续算。
                expression = lastResult ?: expression
                evaluated = false
            } else {
                // 求值后的非运算符按键（数字、常数、括号、函数片段等）开始新表达式，
                // 避免把旧表达式拼在末尾导致显示与内部表达式错位。
                expression = ""
                evaluated = false
                lastResult = null
                lastExpr = null
            }
        }
        expression += key
    }

    private fun compute() {
        if (expression.isEmpty()) {
            fail(ErrorCode.EMPTY)
            return
        }
        when (val r = CalculatorEngine.evaluate(expression, angle)) {
            is EvalResult.Err -> fail(r.code)
            is EvalResult.Ok -> {
                val v = CalculatorFormatter.format(r.value)
                // §4：求值后表达式区保留「完整表达式 =」，不被结果替换。
                lastExpr = expression
                lastResult = v
                evaluated = true
                error = null
                addRecord(
                    HistoryRecord(
                        expression = expression,
                        value = v,
                        mode = mode,
                        angle = angle,
                        timestamp = clock(),
                    ),
                )
            }
        }
    }

    /** 求值失败时清除上一次的完成态与旧结果，退格应编辑原表达式而不是截断旧结果。 */
    private fun fail(code: ErrorCode) {
        error = code
        evaluated = false
        lastResult = null
        lastExpr = null
    }

    private fun backspace() {
        // 错误态下按退格：先清除错误提示，再从表达式末尾删一个字符。
        if (error != null) {
            error = null
        }
        // §4：求值后从结果字符串删除末字符。
        if (evaluated && lastResult != null) {
            val s = lastResult!!
            expression = if (s.length > 1) s.dropLast(1) else ""
            evaluated = false
            lastResult = null
            lastExpr = null
            error = null
            return
        }
        val fnFragment = FN_FRAGMENT.find(expression)
        if (fnFragment != null) {
            expression = expression.dropLast(fnFragment.value.length)
            return
        }
        expression = expression.dropLast(1)
    }

    fun addRecord(item: HistoryRecord) {
        val next = HistoryRules.insertTrimmed(_history, item)
        _history.clear()
        _history.addAll(next)
    }

    /** §5.3：回填表达式并恢复模式与角度单位；回填本身不写历史。 */
    fun replay(record: HistoryRecord) {
        angle = record.angle
        mode = record.mode
        expression = record.expression
        evaluated = false
        error = null
        val r = CalculatorEngine.evaluate(record.expression, record.angle)
        if (r is EvalResult.Ok) {
            lastResult = CalculatorFormatter.format(r.value)
            lastExpr = record.expression
            evaluated = true
        } else {
            lastResult = null
            lastExpr = null
            error = (r as EvalResult.Err).code
        }
    }

    fun changeMode(newMode: Mode) {
        // §4：模式切换不清空表达式、结果、错误态、角度单位或历史。
        mode = newMode
    }

    fun changeAngle(newAngle: Angle) {
        angle = newAngle
    }

    /** 用给定表达式开始新一轮输入（如求值后用函数包裹结果），不写历史。 */
    fun replaceExpression(expr: String) {
        expression = expr
        evaluated = false
        error = null
        lastResult = null
        lastExpr = null
    }

    fun clearAll() {
        expression = ""
        evaluated = false
        error = null
        lastResult = null
        lastExpr = null
    }

    companion object {
        private val OPERATORS = setOf("+", "-", "×", "÷", "*", "/", "^", "%", "!")
        private val FN_FRAGMENT = Regex("(?:sin|cos|tan|asin|acos|atan|ln|log|exp|pow10|sqrt|sqr|mod|abs)\\($")
    }
}
