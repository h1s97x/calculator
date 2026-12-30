package com.zenkit.calculator.domain

/**
 * 计算语义规范（源自 legacy 分支 spec/semantics.md）。
 * 纯 Kotlin 实现，不依赖 Android。
 */
enum class Angle { DEG, RAD, GRAD }

enum class ErrorCode { SYNTAX, DIV_ZERO, DOMAIN, UNKNOWN, EMPTY }

enum class Mode { STANDARD, SCIENTIFIC }

sealed interface EvalResult {
    data class Ok(val value: Double) : EvalResult
    data class Err(val code: ErrorCode) : EvalResult
}

object CalculatorEngine {

    private val FUNCTIONS = setOf(
        "sin", "cos", "tan", "asin", "acos", "atan",
        "ln", "log", "exp", "pow10", "sqrt", "sqr", "mod", "abs",
    )

    // 数值越小优先级越高。
    private val PREC = mapOf(
        "pct" to 2,
        "^" to 3,
        "neg" to 4,
        "pos" to 4,
        "*" to 5,
        "/" to 5,
        "+" to 6,
        "-" to 6,
    )

    private sealed interface Token {
        data class Num(val v: Double) : Token
        data class Const(val v: Double) : Token
        data class Func(val name: String) : Token
        data class Op(val op: String, val postfix: Boolean = false) : Token
        data object Lp : Token
        data object Rp : Token
        data object Comma : Token
    }

    private sealed interface RpnItem {
        data class Num(val v: Double) : RpnItem
        data class Op(val op: String) : RpnItem
        data class Call(val name: String, val argc: Int) : RpnItem
    }

    private sealed interface StackItem {
        data class Op(val op: String, val prec: Int, val right: Boolean) : StackItem
        data object Lp : StackItem
        data class Call(val name: String, val argc: Int) : StackItem
    }

    private val NUMBER_REGEX = Regex("""^(?:\d+\.?\d*|\.\d+)(?:[eE][+-]?\d+)?""")
    private val WORD_REGEX = Regex("""^[a-zA-Z]+""")
    private val DIGIT_RUN_REGEX = Regex("""^\d+""")

    fun normalize(input: String): String = input
        .replace(Regex("""\s+"""), "")
        .replace("×", "*")
        .replace("÷", "/")
        .replace("−", "-")
        .replace("–", "-")
        .replace("√", "sqrt")
        .replace("π", "pi")

    private fun tokenize(raw: String, ans: Double?): Any /* List<Token> | ErrorCode */ {
        val s = normalize(raw)
        if (s.isEmpty()) return ErrorCode.EMPTY

        val out = mutableListOf<Token>()
        var i = 0
        while (i < s.length) {
            val ch = s[i]
            if (ch.isDigit() || ch == '.') {
                val rest = s.substring(i)
                val m = NUMBER_REGEX.find(rest) ?: return ErrorCode.SYNTAX
                val text = m.value
                val v = text.toDoubleOrNull() ?: return ErrorCode.SYNTAX
                if (!v.isFinite()) return ErrorCode.SYNTAX
                out.add(Token.Num(v))
                i += text.length
                continue
            }
            if (ch in 'a'..'z' || ch in 'A'..'Z') {
                val rest = s.substring(i)
                val m = WORD_REGEX.find(rest) ?: return ErrorCode.SYNTAX
                var word = m.value
                var consumed = word.length
                val afterWord = rest.substring(consumed)
                if (afterWord.isNotEmpty() && afterWord[0].isDigit()) {
                    val digits = DIGIT_RUN_REGEX.find(afterWord)?.value.orEmpty()
                    if ((word + digits) in FUNCTIONS) {
                        word += digits
                        consumed += digits.length
                    }
                }
                when {
                    word == "pi" -> out.add(Token.Const(Math.PI))
                    word == "e" -> out.add(Token.Const(Math.E))
                    word == "ans" -> out.add(Token.Const(ans ?: return ErrorCode.UNKNOWN))
                    word in FUNCTIONS -> out.add(Token.Func(word))
                    else -> return ErrorCode.UNKNOWN
                }
                i += consumed
                continue
            }
            when (ch) {
                '+', '-', '*', '/', '^' -> out.add(Token.Op(ch.toString()))
                '%' -> out.add(Token.Op("pct", postfix = true))
                '!' -> out.add(Token.Op("!", postfix = true))
                '(' -> out.add(Token.Lp)
                ')' -> out.add(Token.Rp)
                ',' -> out.add(Token.Comma)
                else -> return ErrorCode.UNKNOWN
            }
            i += 1
        }
        return out
    }

    private fun isValueEnd(t: Token?): Boolean {
        if (t == null) return false
        return when (t) {
            is Token.Num, is Token.Const, Token.Rp -> true
            is Token.Op -> t.postfix
            else -> false
        }
    }

    private fun startsImplicitOperand(prev: Token, cur: Token): Boolean = when (cur) {
        is Token.Lp, is Token.Const, is Token.Func -> true
        // 括号或常数（π / e）后紧跟数字也视为隐式乘法，如 (1+2)3、π2、e2；
        // 数字后紧跟数字（2.5.3）与后缀运算符后紧跟数字（10%3）仍按语法错误处理。
        is Token.Num -> prev is Token.Rp || prev is Token.Const
        else -> false
    }

    private fun insertImplicitMultiplication(tokens: List<Token>): List<Token> {
        val out = mutableListOf<Token>()
        for (cur in tokens) {
            val prev = out.lastOrNull()
            if (prev != null && isValueEnd(prev) && startsImplicitOperand(prev, cur)) {
                out.add(Token.Op("*"))
            }
            out.add(cur)
        }
        return out
    }

    private fun isUnaryPosition(prev: Token?): Boolean {
        if (prev == null) return true
        if (prev is Token.Lp || prev is Token.Comma) return true
        if (prev is Token.Op) return !prev.postfix
        return false
    }

    private fun toRpn(tokens: List<Token>): Any /* List<RpnItem> | ErrorCode */ {
        val output = mutableListOf<RpnItem>()
        val stack = mutableListOf<StackItem>()
        var pendingFunc: String? = null
        var prevToken: Token? = null

        for (tok in tokens) {
            when (tok) {
                is Token.Num -> output.add(RpnItem.Num(tok.v))
                is Token.Const -> output.add(RpnItem.Num(tok.v))
                is Token.Func -> {
                    if (pendingFunc != null) return ErrorCode.SYNTAX
                    pendingFunc = tok.name
                }
                Token.Lp -> {
                    val pf = pendingFunc
                    if (pf != null) {
                        stack.add(StackItem.Call(pf, 1))
                        pendingFunc = null
                    } else {
                        stack.add(StackItem.Lp)
                    }
                }
                Token.Comma -> {
                    var found = false
                    while (stack.isNotEmpty()) {
                        val top = stack.last()
                        if (top is StackItem.Lp || top is StackItem.Call) {
                            found = true
                            break
                        }
                        top as StackItem.Op
                        output.add(RpnItem.Op(top.op))
                        stack.removeAt(stack.lastIndex)
                    }
                    if (!found) return ErrorCode.SYNTAX
                    val top = stack.last()
                    if (top is StackItem.Call) {
                        stack[stack.lastIndex] = top.copy(argc = top.argc + 1)
                    }
                }
                Token.Rp -> {
                    var found: StackItem? = null
                    while (stack.isNotEmpty()) {
                        val top = stack.last()
                        if (top is StackItem.Lp || top is StackItem.Call) {
                            found = top
                            break
                        }
                        top as StackItem.Op
                        output.add(RpnItem.Op(top.op))
                        stack.removeAt(stack.lastIndex)
                    }
                    if (found == null) return ErrorCode.SYNTAX
                    stack.removeAt(stack.lastIndex)
                    if (found is StackItem.Call) {
                        output.add(RpnItem.Call(found.name, found.argc))
                    }
                }
                is Token.Op -> {
                    val unary = (tok.op == "-" || tok.op == "+") && isUnaryPosition(prevToken)
                    if (unary) {
                        val op = if (tok.op == "-") "neg" else "pos"
                        stack.add(StackItem.Op(op, PREC.getValue(op), right = true))
                    } else if (tok.postfix) {
                        output.add(RpnItem.Op(tok.op))
                    } else {
                        val prec = PREC.getValue(tok.op)
                        val right = tok.op == "^"
                        while (stack.isNotEmpty()) {
                            val top = stack.last()
                            if (top !is StackItem.Op) break
                            val shouldPop = if (right) top.prec < prec else top.prec <= prec
                            if (!shouldPop) break
                            output.add(RpnItem.Op(top.op))
                            stack.removeAt(stack.lastIndex)
                        }
                        stack.add(StackItem.Op(tok.op, prec, right))
                    }
                }
            }
            prevToken = tok
        }

        if (pendingFunc != null) return ErrorCode.SYNTAX
        while (stack.isNotEmpty()) {
            val top = stack.removeAt(stack.lastIndex)
            if (top !is StackItem.Op) return ErrorCode.SYNTAX
            output.add(RpnItem.Op(top.op))
        }
        return output
    }

    private fun toRad(x: Double, angle: Angle): Double = when (angle) {
        Angle.DEG -> x * Math.PI / 180.0
        Angle.GRAD -> x * Math.PI / 200.0
        Angle.RAD -> x
    }

    private fun fromRad(x: Double, angle: Angle): Double = when (angle) {
        Angle.DEG -> x * 180.0 / Math.PI
        Angle.GRAD -> x * 200.0 / Math.PI
        Angle.RAD -> x
    }

    private fun applyFunction(name: String, args: List<Double>, angle: Angle): Any /* Double | ErrorCode */ {
        val expected = if (name == "mod") 2 else 1
        if (args.size != expected) return ErrorCode.SYNTAX
        val x = args[0]
        return when (name) {
            "sin" -> Math.sin(toRad(x, angle))
            "cos" -> Math.cos(toRad(x, angle))
            "tan" -> {
                val r = toRad(x, angle)
                if (Math.abs(Math.cos(r)) < 1e-15) ErrorCode.DOMAIN else Math.tan(r)
            }
            "asin" -> if (x < -1 || x > 1) ErrorCode.DOMAIN else fromRad(Math.asin(x), angle)
            "acos" -> if (x < -1 || x > 1) ErrorCode.DOMAIN else fromRad(Math.acos(x), angle)
            "atan" -> fromRad(Math.atan(x), angle)
            "ln" -> if (x <= 0) ErrorCode.DOMAIN else Math.log(x)
            "log" -> if (x <= 0) ErrorCode.DOMAIN else Math.log10(x)
            "sqrt" -> if (x < 0) ErrorCode.DOMAIN else Math.sqrt(x)
            "sqr" -> x * x
            "exp" -> Math.exp(x)
            "pow10" -> Math.pow(10.0, x)
            "abs" -> Math.abs(x)
            "mod" -> {
                val b = args[1]
                if (b == 0.0) ErrorCode.DIV_ZERO else x % b
            }
            else -> ErrorCode.UNKNOWN
        }
    }

    /** 阶乘：仅支持 0..170 的整数，其它返回 DOMAIN。 */
    private fun factorial(x: Double): Any /* Double | ErrorCode */ {
        if (x < 0 || x != Math.floor(x) || x > 170) return ErrorCode.DOMAIN
        var r = 1.0
        var i = 2
        val n = x.toInt()
        while (i <= n) {
            r *= i
            i += 1
        }
        return if (r.isFinite()) r else ErrorCode.DOMAIN
    }

    /**
     * 求值栈元素：isPercent 标记该值由后缀 `%` 得到（已是百分数小数，如 10% = 0.1）。
     * 当它直接作为加减法的右操作数、且左值本身不是百分数时，按「左值的百分比」参与运算：
     * 100 + 20% = 120、100 - 20% = 80；乘除、括号内其余运算与独立 `50%` 仍按除以 100 计算。
     */
    private data class EvalValue(val v: Double, val isPercent: Boolean = false)

    private fun evaluateRpn(rpn: List<RpnItem>, angle: Angle): EvalResult {
        val st = ArrayDeque<EvalValue>()
        for (item in rpn) {
            when (item) {
                is RpnItem.Num -> st.addLast(EvalValue(item.v))
                is RpnItem.Call -> {
                    val expected = if (item.name == "mod") 2 else 1
                    if (item.argc != expected || st.size < expected) return EvalResult.Err(ErrorCode.SYNTAX)
                    val args = ArrayList<Double>(expected)
                    repeat(expected) { args.add(0, st.removeLast().v) }
                    val r = applyFunction(item.name, args, angle)
                    if (r is ErrorCode) return EvalResult.Err(r)
                    val v = r as Double
                    if (!v.isFinite()) return EvalResult.Err(ErrorCode.DOMAIN)
                    st.addLast(EvalValue(v))
                }
                is RpnItem.Op -> {
                    val op = item.op
                    if (op == "neg" || op == "pos" || op == "pct" || op == "!") {
                        if (st.size < 1) return EvalResult.Err(ErrorCode.SYNTAX)
                        val a = st.removeLast()
                        if (op == "!") {
                            val f = factorial(a.v)
                            if (f is ErrorCode) return EvalResult.Err(f)
                            st.addLast(EvalValue(f as Double))
                        } else {
                            st.addLast(
                                when (op) {
                                    "neg" -> EvalValue(-a.v, a.isPercent)
                                    "pct" -> EvalValue(a.v / 100.0, isPercent = true)
                                    else -> a
                                },
                            )
                        }
                        continue
                    }
                    if (st.size < 2) return EvalResult.Err(ErrorCode.SYNTAX)
                    val b = st.removeLast()
                    val a = st.removeLast()
                    val v = when (op) {
                        "+" -> if (b.isPercent && !a.isPercent) a.v + a.v * b.v else a.v + b.v
                        "-" -> if (b.isPercent && !a.isPercent) a.v - a.v * b.v else a.v - b.v
                        "*" -> a.v * b.v
                        "/" -> if (b.v == 0.0) return EvalResult.Err(ErrorCode.DIV_ZERO) else a.v / b.v
                        "^" -> Math.pow(a.v, b.v)
                        else -> return EvalResult.Err(ErrorCode.SYNTAX)
                    }
                    if (!v.isFinite()) return EvalResult.Err(ErrorCode.DOMAIN)
                    st.addLast(EvalValue(v))
                }
            }
        }
        if (st.size != 1) return EvalResult.Err(ErrorCode.SYNTAX)
        return EvalResult.Ok(st.last().v)
    }

    @Suppress("UNCHECKED_CAST")
    fun evaluate(input: String, angle: Angle = Angle.DEG, ans: Double? = null): EvalResult {
        val tokens = tokenize(input, ans)
        if (tokens is ErrorCode) return EvalResult.Err(tokens)
        val rpn = toRpn(insertImplicitMultiplication(tokens as List<Token>))
        if (rpn is ErrorCode) return EvalResult.Err(rpn)
        return evaluateRpn(rpn as List<RpnItem>, angle)
    }
}
