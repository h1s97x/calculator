package com.zenkit.calculator.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zenkit.calculator.ui.components.PressableSurface
import com.zenkit.calculator.ui.theme.LocalCalcColors

@Composable
fun CalculatorApp(viewModel: CalculatorViewModel) {
    val state by viewModel.state.collectAsState()
    val c = LocalCalcColors.current
    // 提升到页面层：进入换算详情再返回时保留列表的滚动位置。
    val converterListScroll = rememberScrollState()

    // 只注册一个返回处理器，按显示层级从高到低依次关闭：设置 > 换算详情 > 历史面板。
    val backAction = backActionFor(state.page, state.converterPage, state.showHistory)
    BackHandler(enabled = backAction != null) {
        when (backAction) {
            BackAction.CLOSE_SETTINGS -> viewModel.closeSettings()
            BackAction.CLOSE_CONVERTER_DETAIL -> viewModel.closeConverterPage()
            BackAction.CLOSE_HISTORY -> viewModel.toggleHistory()
            null -> Unit
        }
    }

    Scaffold(
        containerColor = c.background,
        contentWindowInsets = WindowInsets.safeDrawing,
    ) { padding ->
        // 以页面为目标态、以「分区」为 contentKey：基础/科学同一分区不做整页转场，
        // 同时保证转场时退出的旧页面仍按旧页面渲染（例如从科学页进设置，退出时不会闪成基础键盘）。
        AnimatedContent(
            targetState = state.page,
            contentKey = { sectionOf(it) },
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            transitionSpec = {
                val direction = if (sectionOf(targetState) > sectionOf(initialState)) 1 else -1
                (slideInHorizontally(tween(280)) { direction * it / 5 } + fadeIn(tween(220, delayMillis = 30))) togetherWith
                    (slideOutHorizontally(tween(220)) { -direction * it / 8 } + fadeOut(tween(150)))
            },
            label = "sectionTransition",
        ) { page ->
            when (page) {
                AppPage.BASIC, AppPage.SCIENTIFIC -> Column(modifier = Modifier.fillMaxSize()) {
                    TopModeBar(
                        current = page,
                        onSelect = { viewModel.selectPage(it) },
                        onSettings = { viewModel.openSettings() },
                    )
                    CalculatorScreen(
                        state = state,
                        viewModel = viewModel,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                    )
                }
                AppPage.CONVERTER -> Column(modifier = Modifier.fillMaxSize()) {
                    TopModeBar(
                        current = AppPage.CONVERTER,
                        onSelect = { viewModel.selectPage(it) },
                        onSettings = { viewModel.openSettings() },
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                    ) {
                        ConverterScreen(
                            state = state,
                            viewModel = viewModel,
                            listScroll = converterListScroll,
                        )
                    }
                }
                AppPage.SETTINGS -> SettingsScreen(state = state, viewModel = viewModel)
            }
        }
    }
}

private fun sectionOf(page: AppPage): Int = when (page) {
    AppPage.BASIC, AppPage.SCIENTIFIC -> 0
    AppPage.CONVERTER -> 1
    AppPage.SETTINGS -> 2
}

@Composable
private fun TopModeBar(
    current: AppPage,
    onSelect: (AppPage) -> Unit,
    onSettings: () -> Unit,
) {
    val c = LocalCalcColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Surface(
            modifier = Modifier.weight(1f),
            shape = RoundedCornerShape(999.dp),
            color = c.card,
            border = BorderStroke(1.dp, c.divider.copy(alpha = 0.55f)),
        ) {
            Row(
                modifier = Modifier.padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                ModeTab("基础", selected = current == AppPage.BASIC, modifier = Modifier.weight(1f)) {
                    onSelect(AppPage.BASIC)
                }
                ModeTab("科学", selected = current == AppPage.SCIENTIFIC, modifier = Modifier.weight(1f)) {
                    onSelect(AppPage.SCIENTIFIC)
                }
                ModeTab("换算", selected = current == AppPage.CONVERTER, modifier = Modifier.weight(1f)) {
                    onSelect(AppPage.CONVERTER)
                }
            }
        }
        PressableSurface(
            onClick = onSettings,
            modifier = Modifier.size(42.dp),
            shape = CircleShape,
            color = c.card,
            pressedColor = c.cardAlt,
            pressedScale = 0.92f,
            onClickLabel = "设置",
        ) {
            Box(modifier = Modifier.size(42.dp), contentAlignment = Alignment.Center) {
                TuneIcon(modifier = Modifier.size(20.dp), color = c.mutedText)
            }
        }
    }
}

@Composable
private fun ModeTab(
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val c = LocalCalcColors.current
    val background by animateColorAsState(
        targetValue = if (selected) c.accentSoft else Color.Transparent,
        animationSpec = tween(180),
        label = "tabBg",
    )
    val foreground by animateColorAsState(
        targetValue = if (selected) c.onAccentSoft else c.mutedText,
        animationSpec = tween(180),
        label = "tabFg",
    )
    PressableSurface(
        onClick = { if (!selected) onClick() },
        modifier = modifier.height(36.dp),
        shape = RoundedCornerShape(999.dp),
        color = background,
        pressedColor = if (selected) c.accentSoft else c.cardAlt,
        pressedScale = 0.96f,
        role = Role.Tab,
        selected = selected,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(36.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = label,
                color = foreground,
                fontSize = 14.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                maxLines = 1,
            )
        }
    }
}

/** 自绘滑杆「设置」图标，避免额外引入图标依赖。 */
@Composable
private fun TuneIcon(
    modifier: Modifier = Modifier,
    color: Color,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val strokeWidth = 1.9.dp.toPx()
        val rows = listOf(0.24f to 0.64f, 0.5f to 0.36f, 0.76f to 0.56f)
        rows.forEach { (y, knobX) ->
            val yPx = h * y
            val centerX = w * knobX
            val gap = w * 0.16f
            drawLine(
                color = color,
                start = Offset(w * 0.12f, yPx),
                end = Offset(centerX - gap, yPx),
                strokeWidth = strokeWidth,
                cap = StrokeCap.Round,
            )
            drawLine(
                color = color,
                start = Offset(centerX + gap, yPx),
                end = Offset(w * 0.88f, yPx),
                strokeWidth = strokeWidth,
                cap = StrokeCap.Round,
            )
            drawCircle(
                color = color,
                radius = w * 0.11f,
                center = Offset(centerX, yPx),
            )
        }
    }
}
