package com.zenkit.calculator.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.unit.sp
import com.zenkit.calculator.domain.Angle
import com.zenkit.calculator.domain.CalculatorFormatter
import com.zenkit.calculator.domain.ErrorCode
import com.zenkit.calculator.domain.HistoryRecord
import com.zenkit.calculator.domain.Mode
import com.zenkit.calculator.domain.ScientificKeypad
import com.zenkit.calculator.ui.components.CalcCard
import com.zenkit.calculator.ui.components.PressableSurface
import com.zenkit.calculator.ui.components.calcFieldColors
import com.zenkit.calculator.ui.components.rememberHaptics
import com.zenkit.calculator.ui.theme.LocalCalcColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class KeyKind { DIGIT, OP, FUNC, EQUAL, UTIL }

private data class CalcKey(
    val label: String,
    val press: String = label,
    val kind: KeyKind = KeyKind.DIGIT,
    val highlighted: Boolean = false,
)

private val STANDARD_ROWS: List<List<CalcKey>> = listOf(
    listOf(
        CalcKey("AC", "AC", KeyKind.UTIL),
        CalcKey("%", "%", KeyKind.OP),
        CalcKey("⌫", "⌫", KeyKind.UTIL),
        CalcKey("÷", "÷", KeyKind.OP),
    ),
    listOf(
        CalcKey("7"), CalcKey("8"), CalcKey("9"),
        CalcKey("×", "×", KeyKind.OP),
    ),
    listOf(
        CalcKey("4"), CalcKey("5"), CalcKey("6"),
        CalcKey("−", "-", KeyKind.OP),
    ),
    listOf(
        CalcKey("1"), CalcKey("2"), CalcKey("3"),
        CalcKey("+", "+", KeyKind.OP),
    ),
    listOf(
        CalcKey("00"),
        CalcKey("0"),
        CalcKey("."),
        CalcKey("=", "=", KeyKind.EQUAL),
    ),
)

private fun sciKey(id: String, inv: Boolean, kind: KeyKind = KeyKind.FUNC): CalcKey {
    val (label, press) = ScientificKeypad.resolve(id, inv)
    return CalcKey(label, press, kind)
}

/**
 * 统一键位网格（5 列 × 7 行）：右侧 4 列、下方 5 行与基础键盘完全一致，
 * 科学模式只是在左侧多 1 列、上方多 2 行：
 * sin cos tan rad deg / log ln ( ) inv / ! AC % ⌫ ÷ / ^ 7 8 9 × /
 * √ 4 5 6 − / π 1 2 3 + / e 00 0 . =
 */
private fun scientificGrid(inv: Boolean, angle: Angle): List<List<CalcKey>> = listOf(
    listOf(
        sciKey("sin", inv), sciKey("cos", inv), sciKey("tan", inv),
        CalcKey("rad", "RAD", KeyKind.UTIL, highlighted = angle == Angle.RAD),
        CalcKey("deg", "DEG", KeyKind.UTIL, highlighted = angle == Angle.DEG),
    ),
    listOf(
        sciKey("log", inv), sciKey("ln", inv),
        CalcKey("(", "(", KeyKind.FUNC),
        CalcKey(")", ")", KeyKind.FUNC),
        CalcKey("inv", "inv", KeyKind.UTIL, highlighted = inv),
    ),
    listOf(CalcKey("!", "!", KeyKind.OP)) + STANDARD_ROWS[0],
    listOf(CalcKey("^", "^", KeyKind.OP)) + STANDARD_ROWS[1],
    listOf(sciKey("sqrt", inv)) + STANDARD_ROWS[2],
    listOf(CalcKey("π", "π", KeyKind.FUNC)) + STANDARD_ROWS[3],
    listOf(CalcKey("e", "e", KeyKind.FUNC)) + STANDARD_ROWS[4],
)

fun errorMessage(code: ErrorCode?): String = when (code) {
    ErrorCode.DIV_ZERO -> "除数不能为零"
    ErrorCode.DOMAIN -> "超出定义域"
    ErrorCode.SYNTAX -> "表达式有误"
    ErrorCode.UNKNOWN -> "未知函数或符号"
    ErrorCode.EMPTY -> "请输入表达式"
    null -> ""
}

@Composable
fun CalculatorScreen(
    state: CalculatorUiState,
    viewModel: CalculatorViewModel,
    modifier: Modifier = Modifier,
) {
    val c = LocalCalcColors.current
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
    ) {
        DisplayCard(
            state = state,
            onKey = { viewModel.press(it) },
            onCursorChange = { viewModel.moveCursor(it) },
            onCopy = { viewModel.copyResult() },
        )

        Spacer(Modifier.height(10.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(top = 6.dp, bottom = 8.dp),
        ) {
            AnimatedContent(
                targetState = state.showHistory,
                transitionSpec = {
                    (fadeIn(tween(200)) + scaleIn(tween(220), initialScale = 0.97f)) togetherWith
                        (fadeOut(tween(120)) + scaleOut(tween(150), targetScale = 0.98f))
                },
                modifier = Modifier.fillMaxSize(),
                label = "historySwitch",
            ) { showHistory ->
                if (showHistory) {
                    HistoryPanel(
                        history = state.visibleHistory,
                        totalCount = state.history.size,
                        query = state.historyQuery,
                        onQueryChange = { viewModel.setHistoryQuery(it) },
                        onReplay = { viewModel.replay(it) },
                        onEdit = { viewModel.editHistory(it) },
                        onDelete = { viewModel.deleteHistory(it) },
                        onClear = { viewModel.clearHistory() },
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    KeypadArea(
                        state = state,
                        onKey = { viewModel.press(it) },
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }
    }
}

/** 科学模式记忆栏：不增加键盘行数，把 Ans / 记忆键放在显示卡顶部。 */
@Composable
private fun MemoryBar(
    ans: Double?,
    memory: Double?,
    onKey: (String) -> Unit,
) {
    val c = LocalCalcColors.current
    val hasMemory = memory != null
    val memoryLabel = memory?.let { CalculatorFormatter.format(it) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MemoryPill(
            label = "Ans",
            description = if (ans != null) "上次结果 ${CalculatorFormatter.format(ans)}" else "暂无上次结果",
            highlighted = ans != null,
            enabled = ans != null,
            onClick = { onKey("ans") },
            modifier = Modifier.weight(1f),
        )
        MemoryPill(
            label = "MC",
            description = "清除记忆",
            highlighted = false,
            enabled = hasMemory,
            onClick = { onKey("MC") },
            modifier = Modifier.weight(1f),
        )
        MemoryPill(
            label = "MR",
            description = if (memoryLabel != null) "读取记忆 $memoryLabel" else "记忆为空",
            highlighted = hasMemory,
            enabled = hasMemory,
            onClick = { onKey("MR") },
            modifier = Modifier.weight(1f),
        )
        MemoryPill(
            label = "M+",
            description = "当前数值累加到记忆",
            highlighted = false,
            enabled = true,
            onClick = { onKey("M+") },
            modifier = Modifier.weight(1f),
        )
        MemoryPill(
            label = "M-",
            description = "从记忆减去当前数值",
            highlighted = false,
            enabled = true,
            onClick = { onKey("M-") },
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun MemoryPill(
    label: String,
    description: String,
    highlighted: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = LocalCalcColors.current
    PressableSurface(
        onClick = onClick,
        modifier = modifier.height(28.dp),
        shape = RoundedCornerShape(999.dp),
        color = if (highlighted) c.accentSoft else c.cardAlt,
        pressedColor = if (highlighted) c.operatorKeyPressed else c.divider,
        pressedScale = 0.95f,
        enabled = enabled,
        onClickLabel = description,
    ) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(
                text = label,
                color = if (highlighted) c.onAccentSoft else c.mutedText,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

@Composable
private fun RecentHistoryLines(
    history: List<HistoryRecord>,
    visible: Boolean,
) {
    val c = LocalCalcColors.current
    val recent = history.take(2)
    AnimatedVisibility(
        visible = visible && recent.isNotEmpty(),
        enter = fadeIn(tween(180)) + expandVertically(tween(200)),
        exit = fadeOut(tween(120)) + shrinkVertically(tween(160)),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 2.dp),
            horizontalAlignment = Alignment.End,
        ) {
            recent.forEach { record ->
                Text(
                    text = "${record.expression}=${record.value}",
                    color = c.mutedText.copy(alpha = 0.85f),
                    fontSize = 12.sp,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                    style = TextStyle(fontFeatureSettings = "tnum"),
                )
            }
        }
    }
}

@Composable
private fun DisplayCard(
    state: CalculatorUiState,
    onKey: (String) -> Unit,
    onCursorChange: (Int) -> Unit,
    onCopy: () -> Unit,
) {
    val c = LocalCalcColors.current
    val haptics = rememberHaptics()
    val shake = remember { Animatable(0f) }

    LaunchedEffect(state.errorTick) {
        if (state.error != null) {
            haptics.reject()
            shake.snapTo(0f)
            shake.animateTo(
                targetValue = 0f,
                animationSpec = keyframes {
                    durationMillis = 420
                    -12f at 45
                    12f at 100
                    -9f at 160
                    9f at 220
                    -5f at 280
                    5f at 340
                    0f at 420
                },
            )
        }
    }

    CalcCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
    ) {
        if (state.mode == Mode.SCIENTIFIC) {
            MemoryBar(
                ans = state.ans,
                memory = state.memory,
                onKey = onKey,
            )
        }
        // 刚求值的结果已在下方表达式与结果区展示，最近历史里跳过这一条，避免重复。
        val recentHistory = if (state.evaluated && state.error == null) {
            val latest = state.history.firstOrNull()
            if (latest != null && latest.expression == state.expression && latest.value == state.display) {
                state.history.drop(1)
            } else {
                state.history
            }
        } else {
            state.history
        }
        RecentHistoryLines(
            history = recentHistory,
            visible = state.recentHistoryExpanded,
        )
        ExpressionLine(
            text = state.expressionLine,
            cursor = state.cursor,
            editable = !state.evaluated && state.expressionLine == state.expression,
            onCursorChange = onCursorChange,
        )
        Spacer(Modifier.height(2.dp))
        val copyModifier = if (state.error == null) {
            Modifier
                .pointerInput(state.display) {
                    detectTapGestures(
                        onLongPress = {
                            haptics.longPress()
                            onCopy()
                        },
                    )
                }
                .semantics {
                    onLongClick(label = "复制结果") {
                        onCopy()
                        true
                    }
                }
        } else {
            Modifier
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(72.dp)
                .graphicsLayer { translationX = shake.value.dp.toPx() }
                .then(copyModifier),
            contentAlignment = Alignment.CenterEnd,
        ) {
            AnimatedContent(
                targetState = if (state.error != null) "err:${state.error.name}" else "val:${state.display}",
                transitionSpec = {
                    (fadeIn(tween(180)) + slideInVertically(tween(220)) { it / 3 }) togetherWith
                        (fadeOut(tween(120)) + slideOutVertically(tween(140)) { -it / 4 })
                },
                contentAlignment = Alignment.CenterEnd,
                label = "displayValue",
            ) { target ->
                if (target.startsWith("err:")) {
                    val code = runCatching { ErrorCode.valueOf(target.removePrefix("err:")) }
                        .getOrDefault(ErrorCode.UNKNOWN)
                    Surface(
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                        shape = RoundedCornerShape(14.dp),
                        color = c.errorSoft,
                    ) {
                        Text(
                            text = errorMessage(code),
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                            color = c.error,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                        )
                    }
                } else {
                    val value = target.removePrefix("val:")
                    Text(
                        text = value,
                        color = c.digitContent,
                        fontSize = when {
                            value.length > 16 -> 30.sp
                            value.length > 11 -> 38.sp
                            else -> 52.sp
                        },
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.End,
                        style = TextStyle(fontFeatureSettings = "tnum"),
                    )
                }
            }
        }
    }
}

@Composable
private fun ExpressionLine(
    text: String,
    cursor: Int,
    editable: Boolean,
    onCursorChange: (Int) -> Unit,
) {
    val c = LocalCalcColors.current
    val density = LocalDensity.current
    val scroll = rememberScrollState()
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    var viewportWidth by remember { mutableStateOf(0) }
    LaunchedEffect(text, cursor, editable, layout, viewportWidth) {
        val l = layout ?: return@LaunchedEffect
        if (viewportWidth <= 0) return@LaunchedEffect
        val target = if (editable) cursor.coerceIn(0, text.length) else text.length
        val x = l.getHorizontalPosition(target, usePrimaryDirection = true)
        val margin = with(density) { 24.dp.toPx() }
        val current = scroll.value.toFloat()
        val desired = when {
            x - margin < current -> x - margin
            x + margin > current + viewportWidth -> x + margin - viewportWidth
            else -> current
        }
        if (desired != current) {
            scroll.animateScrollTo(desired.toInt().coerceIn(0, scroll.maxValue))
        }
    }
    Box(
        modifier = Modifier.fillMaxWidth().height(26.dp),
        contentAlignment = Alignment.CenterEnd,
    ) {
        Box(
            modifier = Modifier
                .onSizeChanged { viewportWidth = it.width }
                .horizontalScroll(scroll),
        ) {
            Text(
                text = text,
                modifier = Modifier
                    .pointerInput(editable, text) {
                        if (!editable) return@pointerInput
                        detectTapGestures { pos ->
                            val l = layout ?: return@detectTapGestures
                            onCursorChange(l.getOffsetForPosition(pos))
                        }
                    }
                    .drawWithContent {
                        drawContent()
                        if (!editable) return@drawWithContent
                        val l = layout ?: return@drawWithContent
                        val x = l.getHorizontalPosition(
                            cursor.coerceIn(0, text.length),
                            usePrimaryDirection = true,
                        )
                        drawLine(
                            color = c.accent,
                            start = Offset(x, 3.dp.toPx()),
                            end = Offset(x, size.height - 3.dp.toPx()),
                            strokeWidth = 2.dp.toPx(),
                        )
                    },
                color = c.mutedText,
                fontSize = 18.sp,
                maxLines = 1,
                softWrap = false,
                style = TextStyle(fontFeatureSettings = "tnum"),
                onTextLayout = { layout = it },
            )
        }
    }
}

@Composable
private fun KeypadArea(
    state: CalculatorUiState,
    onKey: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    // 0 = 基础态（仅内部 4×5 键，居中放大），1 = 科学态（5×7 全量键）。
    val progress = remember { Animatable(if (state.mode == Mode.SCIENTIFIC) 1f else 0f) }
    LaunchedEffect(state.mode) {
        progress.animateTo(
            targetValue = if (state.mode == Mode.SCIENTIFIC) 1f else 0f,
            animationSpec = tween(durationMillis = 300, easing = FastOutSlowInEasing),
        )
    }
    val grid = scientificGrid(state.inv, state.angle)
    val compact = state.mode == Mode.SCIENTIFIC
    BoxWithConstraints(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopStart,
    ) {
        val gapStd = 12.dp
        val gapSci = 9.dp
        val keyStd = minOf(
            (maxWidth - gapStd * 3) / 4f,
            (maxHeight - gapStd * 4) / 5f,
            92.dp,
        ).coerceAtLeast(36.dp)
        val keySci = minOf(
            (maxWidth - gapSci * 4) / 5f,
            (maxHeight - gapSci * 6) / 7f,
            76.dp,
        ).coerceAtLeast(30.dp)
        val x0Std = (maxWidth - (keyStd * 4 + gapStd * 3)) / 2f
        val y0Std = (maxHeight - (keyStd * 5 + gapStd * 4)) / 2f
        val x0Sci = (maxWidth - (keySci * 5 + gapSci * 4)) / 2f
        val y0Sci = (maxHeight - (keySci * 7 + gapSci * 6)) / 2f
        val p = progress.value
        grid.forEachIndexed { rowIndex, row ->
            row.forEachIndexed { colIndex, key ->
                // 内部 4×5（列 1..4、行 2..6）在两态下都存在；外圈（左列 + 顶两行）仅科学态出现。
                val inner = rowIndex >= 2 && colIndex >= 1
                if (inner || p > 0.001f) {
                    val sciCenterX = x0Sci + (keySci + gapSci) * colIndex + keySci / 2f
                    val sciCenterY = y0Sci + (keySci + gapSci) * rowIndex + keySci / 2f
                    val centerX: Dp
                    val centerY: Dp
                    val keySize: Dp
                    val alpha: Float
                    if (inner) {
                        val stdCenterX = x0Std + (keyStd + gapStd) * (colIndex - 1) + keyStd / 2f
                        val stdCenterY = y0Std + (keyStd + gapStd) * (rowIndex - 2) + keyStd / 2f
                        centerX = lerp(stdCenterX, sciCenterX, p)
                        centerY = lerp(stdCenterY, sciCenterY, p)
                        keySize = lerp(keyStd, keySci, p)
                        alpha = 1f
                    } else {
                        centerX = sciCenterX
                        centerY = sciCenterY
                        keySize = keySci * (0.6f + 0.4f * p)
                        alpha = ((p - 0.15f) / 0.85f).coerceIn(0f, 1f)
                    }
                    Box(
                        modifier = Modifier
                            .offset(x = centerX - keySize / 2f, y = centerY - keySize / 2f)
                            .size(keySize)
                            .graphicsLayer { this.alpha = alpha },
                    ) {
                        KeyButton(
                            key = key,
                            compact = compact,
                            onClick = {
                                if (inner || p > 0.55f) onKey(key.press)
                            },
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun KeyButton(
    key: CalcKey,
    compact: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = LocalCalcColors.current
    val background: Color
    val pressed: Color
    val content: Color
    if (key.highlighted) {
        background = c.accent
        pressed = c.equalKeyPressed
        content = c.onAccent
    } else {
        when (key.kind) {
            KeyKind.DIGIT -> {
                background = c.digitKey
                pressed = c.digitKeyPressed
                content = c.digitContent
            }
            KeyKind.OP -> {
                background = c.operatorKey
                pressed = c.operatorKeyPressed
                content = c.operatorContent
            }
            KeyKind.FUNC -> {
                background = c.functionKey
                pressed = c.functionKeyPressed
                content = c.functionContent
            }
            KeyKind.UTIL -> {
                background = c.utilKey
                pressed = c.utilKeyPressed
                content = c.utilContent
            }
            KeyKind.EQUAL -> {
                background = c.equalKey
                pressed = c.equalKeyPressed
                content = c.equalContent
            }
        }
    }
    PressableSurface(
        onClick = onClick,
        modifier = modifier,
        shape = CircleShape,
        color = background,
        pressedColor = pressed,
        pressedScale = 0.93f,
        repeatable = key.press == "⌫",
        onClickLabel = keyAccessibilityLabel(key),
    ) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(
                text = key.label,
                color = content,
                fontSize = keyFontSize(key, compact),
                fontWeight = if (key.kind == KeyKind.UTIL || key.kind == KeyKind.EQUAL) {
                    FontWeight.SemiBold
                } else {
                    FontWeight.Medium
                },
                maxLines = 1,
                softWrap = false,
                style = TextStyle(fontFeatureSettings = "tnum"),
            )
        }
    }
}

private fun keyFontSize(key: CalcKey, compact: Boolean): TextUnit {
    val length = key.label.length
    return if (compact) {
        when {
            length >= 5 -> 11.sp
            length == 4 -> 12.sp
            length == 3 -> 14.sp
            length == 2 -> 16.sp
            else -> 19.sp
        }
    } else {
        when {
            length >= 3 -> 17.sp
            length == 2 -> 22.sp
            key.label == "." -> 32.sp
            else -> 28.sp
        }
    }
}

private fun keyAccessibilityLabel(key: CalcKey): String = when (key.press) {
    "AC" -> "清空"
    "⌫" -> "删除最后一个字符，长按连续删除"
    "=" -> "等于"
    "RAD" -> "弧度"
    "DEG" -> "角度"
    "+" -> "加"
    "-" -> "减"
    "×" -> "乘"
    "÷" -> "除"
    else -> key.label
}

@Composable
private fun HistoryPanel(
    history: List<HistoryRecord>,
    totalCount: Int,
    query: String,
    onQueryChange: (String) -> Unit,
    onReplay: (HistoryRecord) -> Unit,
    onEdit: (HistoryRecord) -> Unit,
    onDelete: (HistoryRecord) -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = LocalCalcColors.current
    val haptics = rememberHaptics()
    var confirmClear by remember { mutableStateOf(false) }
    Box(modifier = modifier) {
        CalcCard(
            modifier = Modifier.fillMaxSize(),
            shape = RoundedCornerShape(26.dp),
            contentPadding = PaddingValues(0.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 14.dp, top = 14.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "历史记录",
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = c.digitContent,
                    )
                    Text(
                        text = when {
                            totalCount == 0 -> "算完后会自动保存在这里"
                            query.isNotBlank() && history.isEmpty() -> "没有匹配的记录"
                            else -> "点按回填结果，编可改原式，删可删除"
                        },
                        fontSize = 12.sp,
                        color = c.mutedText,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
                if (totalCount > 0) {
                    PressableSurface(
                        onClick = {
                            haptics.select()
                            confirmClear = true
                        },
                        shape = RoundedCornerShape(999.dp),
                        color = c.cardAlt,
                        pressedColor = c.divider,
                        pressedScale = 0.94f,
                        onClickLabel = "清空历史记录",
                    ) {
                        Text(
                            text = "清空",
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            color = c.mutedText,
                        )
                    }
                }
            }
            if (totalCount > 0) {
                OutlinedTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 2.dp),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    placeholder = {
                        Text("搜索表达式或结果", fontSize = 14.sp, color = c.faintText)
                    },
                    leadingIcon = {
                        Text("搜", fontSize = 12.sp, color = c.mutedText)
                    },
                    trailingIcon = if (query.isNotEmpty()) {
                        {
                            PressableSurface(
                                onClick = { onQueryChange("") },
                                modifier = Modifier.size(30.dp),
                                shape = CircleShape,
                                color = c.cardAlt,
                                pressedColor = c.divider,
                                pressedScale = 0.9f,
                                onClickLabel = "清除搜索关键字",
                            ) {
                                Box(modifier = Modifier.size(30.dp), contentAlignment = Alignment.Center) {
                                    Text("×", fontSize = 16.sp, color = c.mutedText)
                                }
                            }
                        }
                    } else {
                        null
                    },
                    textStyle = TextStyle(fontSize = 14.sp, color = c.digitContent),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    colors = calcFieldColors(),
                )
            }
            if (totalCount == 0) {
                Box(
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            modifier = Modifier
                                .size(68.dp)
                                .background(c.cardAlt, CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "历史",
                                color = c.faintText,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                        Text(
                            text = "暂无历史记录",
                            modifier = Modifier.padding(top = 14.dp),
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium,
                            color = c.mutedText,
                        )
                        Text(
                            text = "完成一次计算后会自动保存在这里",
                            modifier = Modifier.padding(top = 4.dp, bottom = 24.dp),
                            fontSize = 12.sp,
                            color = c.faintText,
                        )
                    }
                }
            } else if (history.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "没有匹配的记录",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium,
                            color = c.mutedText,
                        )
                        Text(
                            text = "换个关键字试试，或清除搜索",
                            modifier = Modifier.padding(top = 4.dp, bottom = 24.dp),
                            fontSize = 12.sp,
                            color = c.faintText,
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    itemsIndexed(
                        items = history,
                        key = { index, record -> if (record.id != 0L) "id-${record.id}" else "row-$index" },
                    ) { _, record ->
                        HistoryRow(
                            record = record,
                            onClick = { onReplay(record) },
                            onEdit = { onEdit(record) },
                            onDelete = { onDelete(record) },
                            modifier = Modifier.animateItem(),
                        )
                    }
                }
            }
        }
    }
    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            containerColor = c.card,
            titleContentColor = c.digitContent,
            textContentColor = c.mutedText,
            shape = RoundedCornerShape(28.dp),
            title = {
                Text(
                    text = "清空历史记录？",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            },
            text = {
                Text(
                    text = "将删除全部已保存的计算记录，此操作无法撤销。",
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        haptics.select()
                        confirmClear = false
                        onClear()
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = c.error),
                ) {
                    Text("清空", fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { confirmClear = false },
                    colors = ButtonDefaults.textButtonColors(contentColor = c.mutedText),
                ) {
                    Text("取消")
                }
            },
        )
    }
}

@Composable
private fun HistoryRow(
    record: HistoryRecord,
    onClick: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = LocalCalcColors.current
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PressableSurface(
            onClick = onClick,
            modifier = Modifier.weight(1f),
            shape = RoundedCornerShape(16.dp),
            color = c.cardAlt,
            pressedColor = c.divider,
            pressedScale = 0.985f,
            onClickLabel = "回填这条记录",
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalAlignment = Alignment.End,
            ) {
                Text(
                    text = "${record.expression} =",
                    color = c.mutedText,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = TextStyle(fontFeatureSettings = "tnum"),
                )
                Text(
                    text = record.value,
                    color = c.digitContent,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = TextStyle(fontFeatureSettings = "tnum"),
                )
                Text(
                    text = "${historyMeta(record)}  ·  ${formatTime(record.timestamp)}",
                    color = c.faintText,
                    fontSize = 11.sp,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
        }
        Spacer(Modifier.width(6.dp))
        PressableSurface(
            onClick = onEdit,
            modifier = Modifier
                .size(40.dp)
                .semantics {
                    contentDescription = "编辑记录 ${record.expression} 等于 ${record.value}"
                },
            shape = CircleShape,
            color = c.cardAlt,
            pressedColor = c.divider,
            pressedScale = 0.9f,
            onClickLabel = "编辑这条记录",
        ) {
            Box(
                modifier = Modifier.size(40.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "编",
                    color = c.onAccentSoft,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                )
            }
        }
        Spacer(Modifier.width(6.dp))
        PressableSurface(
            onClick = onDelete,
            modifier = Modifier
                .size(40.dp)
                .semantics {
                    contentDescription = "删除记录 ${record.expression} 等于 ${record.value}"
                },
            shape = CircleShape,
            color = c.cardAlt,
            pressedColor = c.divider,
            pressedScale = 0.9f,
            onClickLabel = "删除这条记录",
        ) {
            Box(
                modifier = Modifier.size(40.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "删",
                    color = c.mutedText,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                )
            }
        }
    }
}

private fun historyMeta(record: HistoryRecord): String {
    val angle = when (record.angle) {
        Angle.DEG -> "DEG"
        Angle.RAD -> "RAD"
        Angle.GRAD -> "GRAD"
    }
    return if (record.mode == Mode.SCIENTIFIC) "科学 $angle" else "基础"
}

private fun formatTime(timestamp: Long): String =
    SimpleDateFormat("MM-dd HH:mm", Locale.CHINA).format(Date(timestamp))
