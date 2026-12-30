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

    /** 当前编辑光标位置（0..expression.length），按键默认在光标处插入。 */
    var cursor: Int = 0
        private set

    var evaluated: Boolean = false
        private set
    var error: ErrorCode? = null
        private set
    var lastResult: String? = null
        private set
    var lastExpr: String? = null
        private set

    /** 上一次成功求值的原始数值，供表达式中的 ans 引用。 */
    var ans: Double? = null
        private set

    /** 记忆寄存器（M+ / M- / MR / MC）。 */
    var memory: Double? = null
        private set

    private var repeatOp: String? = null
    private var repeatOperand: String? = null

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
        val repeatOp: String? = null,
        val repeatOperand: String? = null,
        val ans: Double? = null,
        val memory: Double? = null,
        val cursor: Int = expression.length,
    )

    fun snapshot(): Snapshot = Snapshot(
        expression = expression,
        evaluated = evaluated,
        error = error,
        lastResult = lastResult,
        lastExpr = lastExpr,
        mode = mode,
        angle = angle,
        repeatOp = repeatOp,
        repeatOperand = repeatOperand,
        ans = ans,
        memory = memory,
        cursor = cursor,
    )

    fun restore(snapshot: Snapshot) {
        expression = snapshot.expression
        cursor = snapshot.cursor.coerceIn(0, expression.length)
        error = snapshot.error
        lastResult = snapshot.lastResult
        // 缺少结果文本的完成态不可信，退回预览态。
        evaluated = snapshot.evaluated && snapshot.lastResult != null
        // 没有结果时，残留的上次求值表达式同样不可信。
        lastExpr = snapshot.lastExpr.takeIf { lastResult != null }
        repeatOp = snapshot.repeatOp.takeIf { evaluated && lastResult != null }
        repeatOperand = snapshot.repeatOperand.takeIf { evaluated && lastResult != null && repeatOp != null }
        mode = snapshot.mode
        angle = snapshot.angle
        ans = snapshot.ans?.takeIf { it.isFinite() }
        memory = snapshot.memory?.takeIf { it.isFinite() }
    }

    /** 实时预览：不写历史、不设置完成态。 */
    val preview: String
        get() {
            if (expression.isEmpty() || error != null) return ""
            val r = CalculatorEngine.evaluate(expression, angle, ans)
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
            cursor = 0
            error = null
            evaluated = false
            lastResult = null
            lastExpr = null
            repeatOp = null
            repeatOperand = null
        }

        if (evaluated) {
            if (key in OPERATORS) {
                // §4：求值后运算符基于结果续算。
                expression = lastResult ?: expression
                cursor = expression.length
                evaluated = false
            } else {
                // 求值后的非运算符按键（数字、常数、括号、函数片段等）开始新表达式，
                // 避免把旧表达式拼在末尾导致显示与内部表达式错位。
                expression = ""
                cursor = 0
                evaluated = false
                lastResult = null
                lastExpr = null
                repeatOp = null
                repeatOperand = null
            }
        }
        insertAt(cursor, key)
    }

    /** 把光标移动到指定位置（超出范围时夹到表达式两端）。 */
    fun moveCursor(position: Int) {
        cursor = position.coerceIn(0, expression.length)
    }

    /** 在指定位置插入文本，并把光标移到插入内容之后。 */
    fun insertAt(position: Int, text: String) {
        val pos = position.coerceIn(0, expression.length)
        expression = expression.substring(0, pos) + text + expression.substring(pos)
        cursor = (pos + text.length).coerceIn(0, expression.length)
    }

    /**
     * 删除指定位置前的内容：默认删除一个字符；若光标前正好是完整函数片段（如 `sin(`），
     * 与该片段一起整体删除，保持退格删除函数片段的既有手感。
     */
    fun deleteAt(position: Int) {
        val pos = position.coerceIn(0, expression.length)
        if (pos == 0) {
            cursor = 0
            return
        }
        val before = expression.substring(0, pos)
        val remove = FN_FRAGMENT.find(before)?.value?.length ?: 1
        expression = before.dropLast(remove) + expression.substring(pos)
        cursor = (pos - remove).coerceIn(0, expression.length)
    }

    private fun compute() {
        if (expression.isEmpty()) {
            fail(ErrorCode.EMPTY)
            return
        }
        if (evaluated && lastResult != null) {
            val op = repeatOp
            val operand = repeatOperand
            if (op != null && operand != null) {
                // 已完成求值后再次按「=」：用当前结果重复最后一次顶层二元运算。
                expression = "${lastResult!!}$op$operand"
            }
        }
        evaluateCurrent(expression)
    }

    private fun evaluateCurrent(expr: String) {
        when (val r = CalculatorEngine.evaluate(expr, angle, ans)) {
            is EvalResult.Err -> fail(r.code)
            is EvalResult.Ok -> {
                ans = r.value
                val v = CalculatorFormatter.format(r.value)
                // §4：求值后表达式区保留「完整表达式 =」，不被结果替换。
                lastExpr = expr
                lastResult = v
                evaluated = true
                error = null
                cursor = expression.length
                val repeat = lastBinaryOperation(expr)
                repeatOp = repeat?.first
                repeatOperand = repeat?.second
                addRecord(
                    HistoryRecord(
                        expression = expr,
                        value = v,
                        mode = mode,
                        angle = angle,
                        timestamp = clock(),
                    ),
                )
            }
        }
    }

    /**
     * 找出表达式最右侧的顶层二元运算符及其右操作数，用于重复按「=」。
     * 括号内运算符、开头的正负号与科学计数法的指数符号（如 `2e-3`）不会被误判为二元运算。
     */
    private fun lastBinaryOperation(expr: String): Pair<String, String>? {
        var depth = 0
        var expectOperand = true
        var lastIndex = -1
        var lastOp: String? = null
        var i = 0
        while (i < expr.length) {
            val ch = expr[i]
            when {
                ch.isDigit() || ch == '.' -> {
                    val m = NUMBER_REGEX.find(expr.substring(i))
                    if (m != null) {
                        i += m.value.length
                        expectOperand = false
                        continue
                    }
                    expectOperand = false
                }
                ch.isLetter() -> {
                    while (i < expr.length && expr[i].isLetter()) i += 1
                    expectOperand = false
                    continue
                }
                ch == '(' -> {
                    depth += 1
                    expectOperand = true
                }
                ch == ')' -> {
                    depth = (depth - 1).coerceAtLeast(0)
                    expectOperand = false
                }
                depth == 0 && ch in BINARY_OPERATORS -> {
                    lastOp = ch.toString()
                    lastIndex = i
                    expectOperand = true
                }
                depth == 0 && (ch == '+' || ch == '-') && !expectOperand -> {
                    lastOp = ch.toString()
                    lastIndex = i
                    expectOperand = true
                }
            }
            i += 1
        }
        val op = lastOp ?: return null
        if (lastIndex < 0) return null
        val operand = expr.substring(lastIndex + 1)
        if (operand.isEmpty()) return null
        return op to operand
    }

    /** 求值失败时清除上一次的完成态与旧结果，退格应编辑原表达式而不是截断旧结果。 */
    private fun fail(code: ErrorCode) {
        error = code
        cursor = expression.length
        evaluated = false
        lastResult = null
        lastExpr = null
        repeatOp = null
        repeatOperand = null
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
            cursor = expression.length
            evaluated = false
            lastResult = null
            lastExpr = null
            repeatOp = null
            repeatOperand = null
            error = null
            return
        }
        deleteAt(cursor)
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
        cursor = expression.length
        evaluated = false
        error = null
        val r = CalculatorEngine.evaluate(record.expression, record.angle, ans)
        if (r is EvalResult.Ok) {
            ans = r.value
            lastResult = CalculatorFormatter.format(r.value)
            lastExpr = record.expression
            evaluated = true
            val repeat = lastBinaryOperation(record.expression)
            repeatOp = repeat?.first
            repeatOperand = repeat?.second
        } else {
            lastResult = null
            lastExpr = null
            repeatOp = null
            repeatOperand = null
            error = (r as EvalResult.Err).code
        }
    }

    /** 记忆加：把当前显示数值累加到记忆寄存器；空表达式或错误态忽略。 */
    fun memoryAdd() {
        val v = currentNumericValue() ?: return
        val next = (memory ?: 0.0) + v
        if (next.isFinite()) memory = next
    }

    /** 记忆减：从记忆寄存器减去当前显示数值；空表达式或错误态忽略。 */
    fun memorySubtract() {
        val v = currentNumericValue() ?: return
        val next = (memory ?: 0.0) - v
        if (next.isFinite()) memory = next
    }

    fun memoryClear() {
        memory = null
    }

    /** 记忆读取文本：按当前规则格式化后的记忆值，未存过返回 null。 */
    val memoryText: String?
        get() = memory?.let { CalculatorFormatter.format(it) }

    private fun currentNumericValue(): Double? {
        if (error != null) return null
        if (evaluated && lastResult != null) return lastResult!!.toDoubleOrNull()
        if (expression.isEmpty()) return null
        val r = CalculatorEngine.evaluate(expression, angle, ans)
        return if (r is EvalResult.Ok) r.value else null
    }

    /** 回填一条历史记录为可继续编辑的表达式：恢复模式与角度，但不求值、不写历史。 */
    fun edit(record: HistoryRecord) {
        angle = record.angle
        mode = record.mode
        replaceExpression(record.expression)
    }

    fun changeMode(newMode: Mode) {
        // §4：模式切换不清空表达式、结果、错误态、角度单位或历史。
        mode = newMode
    }

    fun changeAngle(newAngle: Angle) {
        angle = newAngle
        // 角度单位变化后再次按「=」应重新求值原表达式，而不是重复旧运算。
        repeatOp = null
        repeatOperand = null
    }

    /** 用给定表达式开始新一轮输入（如求值后用函数包裹结果），不写历史。 */
    fun replaceExpression(expr: String) {
        expression = expr
        cursor = expression.length
        evaluated = false
        error = null
        lastResult = null
        lastExpr = null
        repeatOp = null
        repeatOperand = null
    }

    fun clearAll() {
        expression = ""
        cursor = 0
        evaluated = false
        error = null
        lastResult = null
        lastExpr = null
        repeatOp = null
        repeatOperand = null
    }

    companion object {
        private val OPERATORS = setOf("+", "-", "×", "÷", "*", "/", "^", "%", "!")
        private val BINARY_OPERATORS = setOf('×', '÷', '*', '/', '^')
        private val NUMBER_REGEX = Regex("""^(?:\d+\.?\d*|\.\d+)(?:[eE][+-]?\d+)?""")
        private val FN_FRAGMENT = Regex("(?:sin|cos|tan|asin|acos|atan|ln|log|exp|pow10|sqrt|sqr|mod|abs)\\($")
    }
}
