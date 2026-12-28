package com.zenkit.calculator.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zenkit.calculator.domain.Angle
import com.zenkit.calculator.domain.ErrorCode
import com.zenkit.calculator.domain.HistoryRecord
import com.zenkit.calculator.domain.Mode
import com.zenkit.calculator.domain.ScientificKeypad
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
 * 科学模式 5×5 布局：
 * sin cos tan log ln / ( ) inv rad-deg ! / AC % ⌫ ÷ ^ / π e √ × − / 00 0 . + =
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
        CalcKey("AC", "AC", KeyKind.UTIL),
        CalcKey("%", "%", KeyKind.OP),
        CalcKey("⌫", "⌫", KeyKind.UTIL),
        CalcKey("÷", "÷", KeyKind.OP),
        CalcKey("^", "^", KeyKind.OP),
    ),
    listOf(
        CalcKey("π", "π", KeyKind.FUNC),
        CalcKey("e", "e", KeyKind.FUNC),
        sciKey("sqrt", inv),
        CalcKey("×", "×", KeyKind.OP),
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

@Composable
fun CalculatorScreen(state: CalculatorUiState, viewModel: CalculatorViewModel) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp, vertical = 4.dp),
    ) {
        DisplayArea(
            history = state.history,
            expressionLine = state.expressionLine,
            display = if (state.error != null) errorMessage(state.error) else state.display,
            isError = state.error != null,
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (state.mode == Mode.SCIENTIFIC) {
                Text(
                    text = "角度 ${angleLabel(state.angle)}",
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.55f),
                    fontSize = 12.sp,
                    modifier = Modifier.padding(end = 8.dp),
                )
            }
            TextButton(onClick = { viewModel.toggleRmb() }) {
                Text(if (state.showRmb) "隐藏大写" else "大写", fontSize = 14.sp)
            }
            TextButton(onClick = { viewModel.toggleHistory() }) {
                Text(if (state.showHistory) "键盘" else "历史", fontSize = 14.sp)
            }
        }

        if (state.showRmb) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 2.dp),
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface,
            ) {
                Text(
                    text = "大写：" + (state.rmbText ?: "—"),
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }

        if (state.showHistory) {
            HistoryPanel(
                history = state.history,
                onReplay = { viewModel.replay(it) },
                onClear = { viewModel.clearHistory() },
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(top = 4.dp),
            )
        } else {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(top = 4.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (state.mode == Mode.SCIENTIFIC) {
                    KeyRows(
                        rows = scientificRows(state.inv, state.angle),
                        onKey = { viewModel.press(it.press) },
                        columns = 5,
                        modifier = Modifier.weight(1f),
                    )
                } else {
                    KeyRows(
                        rows = STANDARD_ROWS,
                        onKey = { viewModel.press(it.press) },
                        columns = 4,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

private fun angleLabel(angle: Angle): String = when (angle) {
    Angle.DEG -> "DEG"
    Angle.RAD -> "RAD"
    Angle.GRAD -> "GRAD"
}

@Composable
private fun DisplayArea(
    history: List<HistoryRecord>,
    expressionLine: String,
    display: String,
    isError: Boolean,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 104.dp)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.End,
        verticalArrangement = Arrangement.Bottom,
    ) {
        if (history.isNotEmpty()) {
            history.take(3).reversed().forEach { record ->
                Text(
                    text = "${record.expression} = ${record.value}",
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.38f),
                    fontSize = 14.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.End,
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = expressionLine,
            modifier = Modifier.fillMaxWidth(),
            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.55f),
            fontSize = 20.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.End,
        )
        Spacer(Modifier.width(4.dp))
        Text(
            text = display,
            modifier = Modifier.fillMaxWidth(),
            color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onBackground,
            fontSize = when {
                display.length > 16 -> 28.sp
                display.length > 10 -> 38.sp
                else -> 52.sp
            },
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.End,
        )
    }
}

@Composable
private fun KeyRows(
    rows: List<List<CalcKey>>,
    onKey: (CalcKey) -> Unit,
    columns: Int,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        for (row in rows) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                for (key in row) {
                    KeyButton(
                        key = key,
                        compact = columns >= 5,
                        onClick = { onKey(key) },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                    )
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
    val scheme = MaterialTheme.colorScheme
    val background: Color
    val content: Color
    if (key.highlighted) {
        background = scheme.primary
        content = scheme.onPrimary
    } else {
        when (key.kind) {
            KeyKind.DIGIT -> {
                background = scheme.surface
                content = scheme.onSurface
            }
            KeyKind.OP -> {
                background = scheme.primary.copy(alpha = 0.18f)
                content = scheme.onBackground
            }
            KeyKind.FUNC -> {
                background = scheme.surface
                content = scheme.onSurface
            }
            KeyKind.UTIL -> {
                background = scheme.surface
                content = scheme.onSurface.copy(alpha = 0.78f)
            }
            KeyKind.EQUAL -> {
                background = scheme.primary
                content = scheme.onPrimary
            }
        }
    }
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(if (compact) 14.dp else 18.dp),
        color = background,
        contentColor = content,
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = key.label,
                fontSize = when {
                    compact && key.label.length > 4 -> 12.sp
                    compact && key.label.length > 2 -> 14.sp
                    compact -> 17.sp
                    key.label.length > 3 -> 15.sp
                    else -> 22.sp
                },
                fontWeight = FontWeight.Medium,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun HistoryPanel(
    history: List<HistoryRecord>,
    onReplay: (HistoryRecord) -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "历史记录",
                    modifier = Modifier.weight(1f),
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                TextButton(onClick = onClear) { Text("清空") }
            }
            if (history.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "暂无历史记录",
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    items(history) { record ->
                        HistoryRow(record = record, onClick = { onReplay(record) })
                    }
                }
            }
        }
    }
}

@Composable
private fun HistoryRow(record: HistoryRecord, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.End,
    ) {
        Text(
            text = "${record.expression} =",
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
            fontSize = 14.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = record.value,
            color = MaterialTheme.colorScheme.onSurface,
            fontSize = 22.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = "${historyMeta(record)}  ${formatTime(record.timestamp)}",
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f),
            fontSize = 11.sp,
        )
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
