package com.zenkit.calculator.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.zenkit.calculator.ui.components.PressableSurface
import com.zenkit.calculator.ui.theme.LocalCalcColors

@Composable
fun CalculatorApp(viewModel: CalculatorViewModel) {
    val state by viewModel.state.collectAsState()
    val c = LocalCalcColors.current
    // 提升到页面层：进入换算详情再返回时保留列表的滚动位置。
    val converterListScroll = rememberScrollState()
    val snackbarHostState = remember { SnackbarHostState() }

    // 一次性提示（复制反馈 / 删除撤销）：由状态驱动，自动消失或操作后回写 ViewModel。
    LaunchedEffect(state.message?.id) {
        val message = state.message ?: return@LaunchedEffect
        val result = snackbarHostState.showSnackbar(
            message = message.text,
            actionLabel = message.actionLabel,
            duration = if (message.actionLabel == null) SnackbarDuration.Short else SnackbarDuration.Long,
        )
        when (result) {
            SnackbarResult.ActionPerformed -> viewModel.performMessageAction(message.id)
            SnackbarResult.Dismissed -> viewModel.dismissMessage(message.id)
        }
    }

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
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .imePadding()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .semantics { liveRegion = LiveRegionMode.Polite },
            )
        },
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
                        showHistory = state.showHistory,
                        recentExpanded = state.recentHistoryExpanded,
                        onSelect = { viewModel.selectPage(it) },
                        onToggleHistory = { viewModel.toggleHistory() },
                        onToggleRecent = { viewModel.toggleRecentHistory() },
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
                        showHistory = false,
                        recentExpanded = state.recentHistoryExpanded,
                        onSelect = { viewModel.selectPage(it) },
                        onToggleHistory = { viewModel.toggleHistory() },
                        onToggleRecent = { viewModel.toggleRecentHistory() },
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
    showHistory: Boolean,
    recentExpanded: Boolean,
    onSelect: (AppPage) -> Unit,
    onToggleHistory: () -> Unit,
    onToggleRecent: () -> Unit,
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
        // 左侧圆按钮：收起 / 展开主界面显示区上方的最近历史。
        PressableSurface(
            onClick = onToggleRecent,
            modifier = Modifier.size(42.dp),
            shape = CircleShape,
            color = c.card,
            pressedColor = c.cardAlt,
            pressedScale = 0.92f,
            onClickLabel = if (recentExpanded) "收起最近历史" else "展开最近历史",
            selected = recentExpanded,
        ) {
            Box(modifier = Modifier.size(42.dp), contentAlignment = Alignment.Center) {
                CollapseExpandIcon(
                    expanded = recentExpanded,
                    modifier = Modifier.size(18.dp),
                    color = if (recentExpanded) c.digitContent else c.mutedText,
                )
            }
        }
        ModeSegmentedControl(
            current = current,
            onSelect = onSelect,
            modifier = Modifier.weight(1f),
        )
        // 右侧三点溢出菜单：历史（计算器页）/ 设置。
        OverflowMenu(
            showHistoryItem = current != AppPage.CONVERTER,
            showHistory = showHistory,
            onToggleHistory = onToggleHistory,
            onSettings = onSettings,
        )
    }
}

/** 居中胶囊分段控件：选中胶囊在三个页签之间滑动。 */
@Composable
private fun ModeSegmentedControl(
    current: AppPage,
    onSelect: (AppPage) -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = LocalCalcColors.current
    val tabs = listOf(
        AppPage.BASIC to "基础",
        AppPage.SCIENTIFIC to "科学",
        AppPage.CONVERTER to "换算",
    )
    val selectedIndex = tabs.indexOfFirst { it.first == current }.coerceAtLeast(0)
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(999.dp),
        color = c.card,
        border = BorderStroke(1.dp, c.divider.copy(alpha = 0.55f)),
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp)
                .height(36.dp),
        ) {
            val tabWidth = maxWidth / tabs.size.toFloat()
            val indicatorOffset by animateDpAsState(
                targetValue = tabWidth * selectedIndex,
                animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing),
                label = "tabIndicator",
            )
            Box(
                modifier = Modifier
                    .offset(x = indicatorOffset)
                    .width(tabWidth)
                    .fillMaxHeight()
                    .background(c.accentSoft, RoundedCornerShape(999.dp)),
            )
            Row(modifier = Modifier.fillMaxSize()) {
                tabs.forEachIndexed { index, (page, label) ->
                    ModeTab(
                        label = label,
                        selected = index == selectedIndex,
                        modifier = Modifier.weight(1f),
                        onClick = { onSelect(page) },
                    )
                }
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
    val foreground by animateColorAsState(
        targetValue = if (selected) c.onAccentSoft else c.mutedText,
        animationSpec = tween(180),
        label = "tabFg",
    )
    PressableSurface(
        onClick = { if (!selected) onClick() },
        modifier = modifier.fillMaxHeight(),
        shape = RoundedCornerShape(999.dp),
        color = Color.Transparent,
        pressedColor = c.cardAlt.copy(alpha = 0.6f),
        pressedScale = 0.96f,
        role = Role.Tab,
        selected = selected,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(),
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

@Composable
private fun OverflowMenu(
    showHistoryItem: Boolean,
    showHistory: Boolean,
    onToggleHistory: () -> Unit,
    onSettings: () -> Unit,
) {
    val c = LocalCalcColors.current
    val density = LocalDensity.current
    var expanded by remember { mutableStateOf(false) }
    Box {
        PressableSurface(
            onClick = { expanded = true },
            modifier = Modifier.size(42.dp),
            shape = CircleShape,
            color = c.card,
            pressedColor = c.cardAlt,
            pressedScale = 0.92f,
            onClickLabel = "更多选项",
        ) {
            Box(modifier = Modifier.size(42.dp), contentAlignment = Alignment.Center) {
                MoreVertIcon(modifier = Modifier.size(20.dp), color = c.digitContent)
            }
        }
        if (expanded) {
            Popup(
                alignment = Alignment.TopEnd,
                offset = IntOffset(x = 0, y = with(density) { 48.dp.roundToPx() }),
                onDismissRequest = { expanded = false },
                properties = PopupProperties(focusable = true),
            ) {
                Surface(
                    modifier = Modifier.width(156.dp),
                    shape = RoundedCornerShape(18.dp),
                    color = c.card,
                    border = BorderStroke(1.dp, c.divider.copy(alpha = 0.55f)),
                    shadowElevation = 8.dp,
                ) {
                    Column(
                        modifier = Modifier.padding(6.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        if (showHistoryItem) {
                            MenuItem(
                                label = if (showHistory) "键盘" else "历史",
                                onClick = {
                                    expanded = false
                                    onToggleHistory()
                                },
                            )
                        }
                        MenuItem(
                            label = "设置",
                            onClick = {
                                expanded = false
                                onSettings()
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MenuItem(label: String, onClick: () -> Unit) {
    val c = LocalCalcColors.current
    PressableSurface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = Color.Transparent,
        pressedColor = c.cardAlt,
        pressedScale = 0.98f,
        onClickLabel = label,
    ) {
        Text(
            text = label,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 11.dp),
            color = c.digitContent,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
        )
    }
}

/** 自绘竖排三点溢出菜单图标。 */
@Composable
private fun MoreVertIcon(
    modifier: Modifier = Modifier,
    color: Color,
) {
    Canvas(modifier = modifier) {
        val radius = size.width * 0.09f
        val cx = size.width / 2f
        listOf(0.22f, 0.5f, 0.78f).forEach { fraction ->
            drawCircle(color = color, radius = radius, center = Offset(cx, size.height * fraction))
        }
    }
}

/** 自绘对角双箭头图标：展开 / 收起最近历史。 */
@Composable
private fun CollapseExpandIcon(
    expanded: Boolean,
    modifier: Modifier = Modifier,
    color: Color,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = 1.8.dp.toPx()
        val center = Offset(w / 2f, h / 2f)
        if (expanded) {
            // 收起：两个箭头指向中心。
            drawLine(color, Offset(w * 0.78f, h * 0.22f), center, stroke, StrokeCap.Round)
            drawLine(color, Offset(w * 0.78f, h * 0.22f), Offset(w * 0.78f, h * 0.46f), stroke, StrokeCap.Round)
            drawLine(color, Offset(w * 0.78f, h * 0.22f), Offset(w * 0.54f, h * 0.22f), stroke, StrokeCap.Round)
            drawLine(color, Offset(w * 0.22f, h * 0.78f), center, stroke, StrokeCap.Round)
            drawLine(color, Offset(w * 0.22f, h * 0.78f), Offset(w * 0.22f, h * 0.54f), stroke, StrokeCap.Round)
            drawLine(color, Offset(w * 0.22f, h * 0.78f), Offset(w * 0.46f, h * 0.78f), stroke, StrokeCap.Round)
        } else {
            // 展开：两个箭头从中心指向对角。
            drawLine(color, center, Offset(w * 0.8f, h * 0.2f), stroke, StrokeCap.Round)
            drawLine(color, Offset(w * 0.8f, h * 0.2f), Offset(w * 0.8f, h * 0.46f), stroke, StrokeCap.Round)
            drawLine(color, Offset(w * 0.8f, h * 0.2f), Offset(w * 0.54f, h * 0.2f), stroke, StrokeCap.Round)
            drawLine(color, center, Offset(w * 0.2f, h * 0.8f), stroke, StrokeCap.Round)
            drawLine(color, Offset(w * 0.2f, h * 0.8f), Offset(w * 0.2f, h * 0.54f), stroke, StrokeCap.Round)
            drawLine(color, Offset(w * 0.2f, h * 0.8f), Offset(w * 0.46f, h * 0.8f), stroke, StrokeCap.Round)
        }
    }
}
