package com.zenkit.calculator.ui.components

import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldColors
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zenkit.calculator.ui.theme.LocalCalcColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/** 触感反馈封装：按键轻敲、选择确认、长按与错误提示。 */
class Haptics internal constructor(private val view: View) {
    fun tap() {
        view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
    }

    fun select() {
        val code = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            HapticFeedbackConstants.CONFIRM
        } else {
            HapticFeedbackConstants.VIRTUAL_KEY
        }
        view.performHapticFeedback(code)
    }

    fun longPress() {
        view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
    }

    fun reject() {
        val code = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            HapticFeedbackConstants.REJECT
        } else {
            HapticFeedbackConstants.LONG_PRESS
        }
        view.performHapticFeedback(code)
    }
}

@Composable
fun rememberHaptics(): Haptics {
    val view = LocalView.current
    return remember(view) { Haptics(view) }
}

/**
 * 通用可按压容器：按压缩放（spring 弹回）+ 背景高亮 + 触感反馈。
 * repeatable=true 时按下立即触发一次，长按后按固定间隔连续触发（用于退格键）。
 */
@Composable
fun PressableSurface(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(20.dp),
    color: Color = LocalCalcColors.current.card,
    pressedColor: Color = color,
    pressedScale: Float = 0.97f,
    enabled: Boolean = true,
    repeatable: Boolean = false,
    repeatDelayMillis: Long = 420L,
    repeatIntervalMillis: Long = 65L,
    haptics: Haptics = rememberHaptics(),
    onClickLabel: String? = null,
    role: Role = Role.Button,
    selected: Boolean? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val currentOnClick by rememberUpdatedState(onClick)
    val currentHaptics by rememberUpdatedState(haptics)
    val semanticRole = role
    val semanticSelected = selected
    val scope = rememberCoroutineScope()
    var pressed by remember { mutableStateOf(false) }

    val scale by animateFloatAsState(
        targetValue = if (pressed) pressedScale else 1f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = 700f),
        label = "pressScale",
    )
    val background by animateColorAsState(
        targetValue = if (pressed) pressedColor else color,
        animationSpec = tween(durationMillis = 110),
        label = "pressColor",
    )

    Surface(
        shape = shape,
        color = background,
        contentColor = MaterialTheme.colorScheme.onSurface,
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .alpha(if (enabled) 1f else 0.42f)
            .pointerInput(enabled, repeatable) {
                if (!enabled) return@pointerInput
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    pressed = true
                    currentHaptics.tap()
                    val repeatJob = if (repeatable) {
                        scope.launch {
                            currentOnClick()
                            delay(repeatDelayMillis)
                            while (isActive) {
                                currentOnClick()
                                delay(repeatIntervalMillis)
                            }
                        }
                    } else {
                        null
                    }
                    val up = waitForUpOrCancellation()
                    pressed = false
                    repeatJob?.cancel()
                    if (!repeatable && up != null) {
                        currentOnClick()
                    }
                }
            }
            .semantics {
                this.role = semanticRole
                if (semanticSelected != null) this.selected = semanticSelected
                if (enabled) {
                    onClick(label = onClickLabel) {
                        currentOnClick()
                        true
                    }
                } else {
                    disabled()
                }
            },
    ) {
        Box(content = content)
    }
}

/** 圆角卡片：统一 24dp 大圆角、1dp 细描边与卡片底色。 */
@Composable
fun CalcCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(24.dp),
    color: Color = LocalCalcColors.current.card,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    val c = LocalCalcColors.current
    Surface(
        modifier = modifier,
        shape = shape,
        color = color,
        border = BorderStroke(1.dp, c.divider.copy(alpha = 0.55f)),
    ) {
        Column(modifier = Modifier.padding(contentPadding), content = content)
    }
}

@Composable
fun SectionHeader(
    text: String,
    modifier: Modifier = Modifier,
) {
    val c = LocalCalcColors.current
    Text(
        text = text,
        modifier = modifier.padding(start = 8.dp, end = 8.dp, top = 6.dp, bottom = 8.dp),
        style = MaterialTheme.typography.labelMedium,
        color = c.mutedText,
        fontWeight = FontWeight.Medium,
        letterSpacing = 0.6.sp,
    )
}

/** 实心主按钮（橙色底），用于「刷新汇率」等主操作。 */
@Composable
fun CalcPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = RoundedCornerShape(16.dp),
    haptics: Haptics = rememberHaptics(),
) {
    val c = LocalCalcColors.current
    PressableSurface(
        onClick = onClick,
        modifier = modifier.height(48.dp),
        shape = shape,
        color = c.equalKey,
        pressedColor = c.equalKeyPressed,
        pressedScale = 0.97f,
        enabled = enabled,
        haptics = haptics,
    ) {
        Box(modifier = Modifier.fillMaxWidth().height(48.dp), contentAlignment = Alignment.Center) {
            Text(
                text = text,
                color = c.equalContent,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun calcFieldColors(): TextFieldColors {
    val c = LocalCalcColors.current
    return OutlinedTextFieldDefaults.colors(
        focusedTextColor = c.digitContent,
        unfocusedTextColor = c.digitContent,
        disabledTextColor = c.digitContent,
        errorTextColor = c.digitContent,
        focusedContainerColor = c.field,
        unfocusedContainerColor = c.field,
        disabledContainerColor = c.field,
        errorContainerColor = c.field,
        cursorColor = c.accent,
        errorCursorColor = c.error,
        focusedBorderColor = c.accent,
        unfocusedBorderColor = Color.Transparent,
        disabledBorderColor = Color.Transparent,
        errorBorderColor = c.error,
        focusedLabelColor = c.accent,
        unfocusedLabelColor = c.mutedText,
        disabledLabelColor = c.faintText,
        errorLabelColor = c.error,
        focusedPlaceholderColor = c.faintText,
        unfocusedPlaceholderColor = c.faintText,
        errorPlaceholderColor = c.faintText,
        focusedLeadingIconColor = c.mutedText,
        unfocusedLeadingIconColor = c.mutedText,
        focusedTrailingIconColor = c.mutedText,
        unfocusedTrailingIconColor = c.mutedText,
        focusedSupportingTextColor = c.mutedText,
        unfocusedSupportingTextColor = c.mutedText,
        errorSupportingTextColor = c.error,
    )
}

/** 列表项 / 卡片依次上浮淡入。 */
@Composable
fun StaggerReveal(
    index: Int,
    modifier: Modifier = Modifier,
    stepMillis: Long = 36L,
    content: @Composable () -> Unit,
) {
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (index > 0) delay(index * stepMillis)
        visible = true
    }
    val progress by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = tween(durationMillis = 280, easing = FastOutSlowInEasing),
        label = "staggerReveal",
    )
    Box(
        modifier = modifier.graphicsLayer {
            alpha = progress
            translationY = (1f - progress) * 24.dp.toPx()
        },
    ) {
        content()
    }
}

/** 底部选择弹层（单位 / 币种等）。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun <T> PickerSheet(
    title: String,
    options: List<T>,
    selected: T?,
    optionKey: (T) -> String,
    optionLabel: (T) -> String,
    onSelect: (T) -> Unit,
    onDismiss: () -> Unit,
    optionSecondary: ((T) -> String)? = null,
    optionLeading: (@Composable (T) -> Unit)? = null,
) {
    val c = LocalCalcColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = c.card,
        contentColor = c.digitContent,
        scrimColor = c.scrim,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 10.dp, bottom = 4.dp)
                    .size(width = 36.dp, height = 4.dp)
                    .background(c.outline, RoundedCornerShape(999.dp)),
            )
        },
    ) {
        Text(
            text = title,
            modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 8.dp, bottom = 12.dp),
            style = MaterialTheme.typography.titleMedium,
            fontSize = 18.sp,
            fontWeight = FontWeight.SemiBold,
            color = c.digitContent,
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 520.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 12.dp)
                .padding(bottom = 16.dp)
                .navigationBarsPadding(),
        ) {
            options.forEach { option ->
                val isSelected = option == selected
                val rowBg by animateColorAsState(
                    targetValue = if (isSelected) c.accentSoft else Color.Transparent,
                    label = "pickerRowBg",
                )
                PressableSurface(
                    onClick = {
                        onSelect(option)
                        onDismiss()
                    },
                    modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                    shape = RoundedCornerShape(16.dp),
                    color = rowBg,
                    pressedColor = if (isSelected) c.accentSoft else c.cardAlt,
                    pressedScale = 0.985f,
                    selected = isSelected,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (optionLeading != null) {
                            Box(modifier = Modifier.padding(end = 12.dp)) {
                                optionLeading(option)
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = optionLabel(option),
                                fontSize = 16.sp,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (isSelected) c.onAccentSoft else c.digitContent,
                            )
                            if (optionSecondary != null) {
                                Text(
                                    text = optionSecondary(option),
                                    fontSize = 12.sp,
                                    color = c.mutedText,
                                    modifier = Modifier.padding(top = 2.dp),
                                )
                            }
                        }
                        if (isSelected) {
                            CheckIcon(
                                modifier = Modifier.size(22.dp),
                                color = c.accent,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ChevronLeftIcon(
    modifier: Modifier = Modifier,
    color: Color = LocalContentColor.current,
) {
    Canvas(modifier = modifier.size(22.dp)) {
        val w = size.width
        val h = size.height
        val path = Path().apply {
            moveTo(w * 0.62f, h * 0.2f)
            lineTo(w * 0.32f, h * 0.5f)
            lineTo(w * 0.62f, h * 0.8f)
        }
        drawPath(
            path = path,
            color = color,
            style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
    }
}

@Composable
fun ChevronRightIcon(
    modifier: Modifier = Modifier,
    color: Color = LocalContentColor.current,
) {
    Canvas(modifier = modifier.size(22.dp)) {
        val w = size.width
        val h = size.height
        val path = Path().apply {
            moveTo(w * 0.38f, h * 0.2f)
            lineTo(w * 0.68f, h * 0.5f)
            lineTo(w * 0.38f, h * 0.8f)
        }
        drawPath(
            path = path,
            color = color,
            style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
    }
}

@Composable
fun SwapVertIcon(
    modifier: Modifier = Modifier,
    color: Color = LocalContentColor.current,
) {
    Canvas(modifier = modifier.size(20.dp)) {
        val w = size.width
        val h = size.height
        val style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        val down = Path().apply {
            moveTo(w * 0.34f, h * 0.16f)
            lineTo(w * 0.34f, h * 0.78f)
            moveTo(w * 0.16f, h * 0.58f)
            lineTo(w * 0.34f, h * 0.82f)
            lineTo(w * 0.52f, h * 0.58f)
        }
        val up = Path().apply {
            moveTo(w * 0.66f, h * 0.84f)
            lineTo(w * 0.66f, h * 0.22f)
            moveTo(w * 0.48f, h * 0.42f)
            lineTo(w * 0.66f, h * 0.18f)
            lineTo(w * 0.84f, h * 0.42f)
        }
        drawPath(down, color = color, style = style)
        drawPath(up, color = color, style = style)
    }
}

@Composable
fun CheckIcon(
    modifier: Modifier = Modifier,
    color: Color = LocalContentColor.current,
    strokeWidth: Dp = 2.2.dp,
) {
    Canvas(modifier = modifier.size(22.dp)) {
        val w = size.width
        val h = size.height
        val path = Path().apply {
            moveTo(w * 0.2f, h * 0.54f)
            lineTo(w * 0.42f, h * 0.75f)
            lineTo(w * 0.82f, h * 0.28f)
        }
        drawPath(
            path = path,
            color = color,
            style = Stroke(width = strokeWidth.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
    }
}
