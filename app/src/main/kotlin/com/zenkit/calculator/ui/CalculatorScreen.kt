package com.zenkit.calculator.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.tween
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zenkit.calculator.domain.Angle
import com.zenkit.calculator.domain.ErrorCode
import com.zenkit.calculator.domain.HistoryRecord
import com.zenkit.calculator.domain.Mode
import com.zenkit.calculator.domain.ScientificKeypad
import com.zenkit.calculator.ui.components.CalcCard
import com.zenkit.calculator.ui.components.PressableSurface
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
        CalcKey("⌫", "⌫", KeyKind.UTIL),
        CalcKey("%", "%", KeyKind.OP),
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
        CalcKey("0"), CalcKey("."),
        CalcKey("π", "π", KeyKind.FUNC),
        CalcKey("=", "=", KeyKind.EQUAL),
    ),
)

private fun sciKey(id: String, inv: Boolean, kind: KeyKind = KeyKind.FUNC): CalcKey {
    val (label, press) = ScientificKeypad.resolve(id, inv)
    return CalcKey(label, press, kind)
}

/**
 * 科学模式 5 列 × 7 行布局：
 * sin cos tan log ln / ( ) inv rad-deg ! / π e √ x² ^ / AC 7 8 9 ÷ /
 * ⌫ 4 5 6 × / % 1 2 3 − / 00 0 . + =
 */
private fun scientificRows(inv: Boolean, angle: Angle): List<List<CalcKey>> = listOf(
    listOf(
        sciKey("sin", inv), sciKey("cos", inv), sciKey("tan", inv),
        sciKey("log", inv), sciKey("ln", inv),
    ),
    listOf(
        CalcKey("(", "(", KeyKind.FUNC),
        CalcKey(")", ")", KeyKind.FUNC),
        CalcKey("inv", "inv", KeyKind.UTIL, highlighted = inv),
        CalcKey(angleLabel(angle), "ANGLE", KeyKind.UTIL),
        CalcKey("!", "!", KeyKind.OP),
    ),
    listOf(
        CalcKey("π", "π", KeyKind.FUNC),
        CalcKey("e", "e", KeyKind.FUNC),
        sciKey("sqrt", inv),
        sciKey("sqr", inv),
        CalcKey("^", "^", KeyKind.OP),
    ),
    listOf(
        CalcKey("AC", "AC", KeyKind.UTIL),
        CalcKey("7"), CalcKey("8"), CalcKey("9"),
        CalcKey("÷", "÷", KeyKind.OP),
    ),
    listOf(
        CalcKey("⌫", "⌫", KeyKind.UTIL),
        CalcKey("4"), CalcKey("5"), CalcKey("6"),
        CalcKey("×", "×", KeyKind.OP),
    ),
    listOf(
        CalcKey("%", "%", KeyKind.OP),
        CalcKey("1"), CalcKey("2"), CalcKey("3"),
        CalcKey("−", "-", KeyKind.OP),
    ),
    listOf(
        CalcKey("00"),
        CalcKey("0"),
        CalcKey("."),
        CalcKey("+", "+", KeyKind.OP),
        CalcKey("=", "=", KeyKind.EQUAL),
    ),
)

fun errorMessage(code: ErrorCode?): String = when (code) {
    ErrorCode.DIV_ZERO -> "除数不能为零"
    ErrorCode.DOMAIN -> "超出定义域"
    ErrorCode.SYNTAX -> "表达式有误"
    ErrorCode.UNKNOWN -> "未知函数或符号"
    ErrorCode.EMPTY -> "请输入表达式"
    null -> ""
}

private fun angleLabel(angle: Angle): String = when (angle) {
    Angle.DEG -> "DEG"
    Angle.RAD -> "RAD"
    Angle.GRAD -> "GRAD"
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
        DisplayCard(state = state)

        Spacer(Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (state.mode == Mode.SCIENTIFIC) {
                ActionChip(
                    label = "角度 ${angleLabel(state.angle)}",
                    active = true,
                    onClick = { viewModel.press("ANGLE") },
                )
            }
            Spacer(Modifier.weight(1f))
            ActionChip(
                label = "大写",
                active = state.showRmb,
                onClick = { viewModel.toggleRmb() },
            )
            ActionChip(
                label = if (state.showHistory) "键盘" else "历史",
                active = state.showHistory,
                onClick = { viewModel.toggleHistory() },
            )
        }

        AnimatedVisibility(
            visible = state.showRmb,
            enter = expandVertically(tween(220)) + fadeIn(tween(200)),
            exit = shrinkVertically(tween(180)) + fadeOut(tween(120)),
        ) {
            CalcCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp),
                shape = RoundedCornerShape(18.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "大写金额",
                        fontSize = 12.sp,
                        color = c.mutedText,
                        fontWeight = FontWeight.Medium,
                    )
                    Spacer(Modifier.width(12.dp))
                    AnimatedContent(
                        targetState = state.rmbText ?: "—",
                        transitionSpec = { fadeIn(tween(160)) togetherWith fadeOut(tween(100)) },
                        modifier = Modifier.weight(1f),
                        contentAlignment = Alignment.CenterStart,
                        label = "rmbText",
                    ) { text ->
                        Text(
                            text = text,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium,
                            color = c.digitContent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = TextStyle(fontFeatureSettings = "tnum"),
                        )
                    }
                }
            }
        }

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
                        history = state.history,
                        onReplay = { viewModel.replay(it) },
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

@Composable
private fun ActionChip(
    label: String,
    active: Boolean,
    onClick: () -> Unit,
) {
    val c = LocalCalcColors.current
    val bg by androidx.compose.animation.animateColorAsState(
        targetValue = if (active) c.accentSoft else c.card,
        animationSpec = tween(180),
        label = "chipBg",
    )
    val fg by androidx.compose.animation.animateColorAsState(
        targetValue = if (active) c.onAccentSoft else c.mutedText,
        animationSpec = tween(180),
        label = "chipFg",
    )
    PressableSurface(
        onClick = onClick,
        shape = RoundedCornerShape(999.dp),
        color = bg,
        pressedColor = if (active) c.accentSoft else c.cardAlt,
        pressedScale = 0.94f,
        selected = active,
    ) {
        Text(
            text = label,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            color = fg,
            fontSize = 13.sp,
            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1,
        )
    }
}

@Composable
private fun DisplayCard(state: CalculatorUiState) {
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
        ExpressionLine(text = state.expressionLine)
        Spacer(Modifier.height(2.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(72.dp)
                .graphicsLayer { translationX = shake.value.dp.toPx() },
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
private fun ExpressionLine(text: String) {
    val c = LocalCalcColors.current
    Box(
        modifier = Modifier.fillMaxWidth().height(26.dp),
        contentAlignment = Alignment.CenterEnd,
    ) {
        AnimatedContent(
            targetState = text,
            transitionSpec = {
                (fadeIn(tween(160)) + slideInVertically(tween(200)) { it / 2 }) togetherWith fadeOut(tween(100))
            },
            contentAlignment = Alignment.CenterEnd,
            label = "expressionLine",
        ) { line ->
            val scroll = rememberScrollState()
            LaunchedEffect(line, scroll.maxValue) {
                if (scroll.maxValue > 0) scroll.animateScrollTo(scroll.maxValue)
            }
            Text(
                text = line,
                modifier = Modifier.horizontalScroll(scroll),
                color = c.mutedText,
                fontSize = 18.sp,
                maxLines = 1,
                softWrap = false,
                style = TextStyle(fontFeatureSettings = "tnum"),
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
    AnimatedContent(
        targetState = state.mode,
        transitionSpec = {
            (fadeIn(tween(220)) + scaleIn(tween(260), initialScale = 0.96f)) togetherWith
                (fadeOut(tween(140)) + scaleOut(tween(180), targetScale = 0.98f))
        },
        modifier = modifier,
        label = "keypadMode",
    ) { mode ->
        if (mode == Mode.SCIENTIFIC) {
            KeyGrid(
                rows = scientificRows(state.inv, state.angle),
                columns = 5,
                compact = true,
                onKey = { onKey(it.press) },
            )
        } else {
            KeyGrid(
                rows = STANDARD_ROWS,
                columns = 4,
                compact = false,
                onKey = { onKey(it.press) },
            )
        }
    }
}

@Composable
private fun KeyGrid(
    rows: List<List<CalcKey>>,
    columns: Int,
    compact: Boolean,
    onKey: (CalcKey) -> Unit,
    modifier: Modifier = Modifier,
) {
    val hGap = if (compact) 9.dp else 12.dp
    val vGap = if (compact) 9.dp else 12.dp
    val maxKey = if (compact) 76.dp else 92.dp
    BoxWithConstraints(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        val byWidth = (maxWidth - hGap * (columns - 1).toFloat()) / columns.toFloat()
        val byHeight = (maxHeight - vGap * (rows.size - 1).toFloat()) / rows.size.toFloat()
        val keySize = minOf(byWidth, byHeight, maxKey).coerceAtLeast(40.dp)
        Column(
            modifier = Modifier
                .width(keySize * columns.toFloat() + hGap * (columns - 1).toFloat())
                .height(keySize * rows.size.toFloat() + vGap * (rows.size - 1).toFloat()),
            verticalArrangement = Arrangement.spacedBy(vGap),
        ) {
            rows.forEach { row ->
                Row(
                    modifier = Modifier.fillMaxWidth().height(keySize),
                    horizontalArrangement = Arrangement.spacedBy(hGap),
                ) {
                    row.forEach { key ->
                        KeyButton(
                            key = key,
                            compact = compact,
                            onClick = { onKey(key) },
                            modifier = Modifier.size(keySize),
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
    "+" -> "加"
    "-" -> "减"
    "×" -> "乘"
    "÷" -> "除"
    else -> key.label
}

@Composable
private fun HistoryPanel(
    history: List<HistoryRecord>,
    onReplay: (HistoryRecord) -> Unit,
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
                        text = if (history.isEmpty()) "算完后会自动保存在这里" else "点按可回填，右侧按钮可单条删除",
                        fontSize = 12.sp,
                        color = c.mutedText,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
                if (history.isNotEmpty()) {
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
            if (history.isEmpty()) {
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
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    itemsIndexed(
                        items = history,
                        key = { index, record -> if (record.id != 0L) "id-${record.id}" else "row-$index" },
                    ) { _, record ->
                        HistoryRow(
                            record = record,
                            onClick = { onReplay(record) },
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
        Spacer(Modifier.width(8.dp))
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
