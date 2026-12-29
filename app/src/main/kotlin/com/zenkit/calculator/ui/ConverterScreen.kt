package com.zenkit.calculator.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zenkit.calculator.domain.ConversionFormatter
import com.zenkit.calculator.domain.ConversionTables
import com.zenkit.calculator.domain.ConversionUnit
import com.zenkit.calculator.domain.CurrencyInfo
import com.zenkit.calculator.domain.ExchangeRateTable
import com.zenkit.calculator.ui.components.CalcCard
import com.zenkit.calculator.ui.components.CalcPrimaryButton
import com.zenkit.calculator.ui.components.ChevronLeftIcon
import com.zenkit.calculator.ui.components.ChevronRightIcon
import com.zenkit.calculator.ui.components.PickerSheet
import com.zenkit.calculator.ui.components.PressableSurface
import com.zenkit.calculator.ui.components.SectionHeader
import com.zenkit.calculator.ui.components.StaggerReveal
import com.zenkit.calculator.ui.components.SwapVertIcon
import com.zenkit.calculator.ui.components.calcFieldColors
import com.zenkit.calculator.ui.theme.LocalCalcColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val QUICK_PAGES = listOf(
    ConverterPage.EXCHANGE,
    ConverterPage.MORTGAGE,
    ConverterPage.RADIX,
)

private val UNIT_PAGES = listOf(
    ConverterPage.LENGTH,
    ConverterPage.AREA,
    ConverterPage.VOLUME,
    ConverterPage.WEIGHT,
    ConverterPage.TEMPERATURE,
    ConverterPage.SPEED,
    ConverterPage.PRESSURE,
    ConverterPage.POWER,
)

private enum class UnitTarget { FROM, TO }

private enum class FxTarget { FROM, TO }

@Composable
fun ConverterScreen(
    state: CalculatorUiState,
    viewModel: CalculatorViewModel,
    modifier: Modifier = Modifier,
    listScroll: ScrollState = rememberScrollState(),
) {
    AnimatedContent(
        targetState = state.converterPage,
        modifier = modifier.fillMaxSize(),
        transitionSpec = {
            when {
                initialState == null && targetState != null ->
                    (slideInHorizontally(tween(260)) { it / 4 } + fadeIn(tween(220, delayMillis = 20))) togetherWith
                        fadeOut(tween(120))
                initialState != null && targetState == null ->
                    fadeIn(tween(220)) togetherWith
                        (slideOutHorizontally(tween(220)) { it / 4 } + fadeOut(tween(140)))
                else -> fadeIn(tween(180)) togetherWith fadeOut(tween(120))
            }
        },
        label = "converterPageTransition",
    ) { page ->
        if (page == null) {
            ConverterList(onOpen = { viewModel.openConverterPage(it) }, scrollState = listScroll)
        } else {
            ConverterDetail(page = page, state = state, viewModel = viewModel)
        }
    }
}

@Composable
private fun ConverterList(
    onOpen: (ConverterPage) -> Unit,
    scrollState: ScrollState,
) {
    val c = LocalCalcColors.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(horizontal = 16.dp)
            .padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = "换算工具",
            modifier = Modifier.padding(start = 4.dp, top = 4.dp),
            fontSize = 24.sp,
            fontWeight = FontWeight.SemiBold,
            color = c.digitContent,
        )
        Text(
            text = "单位、进制、房贷与汇率，全部离线可用",
            modifier = Modifier.padding(start = 4.dp, bottom = 4.dp),
            fontSize = 13.sp,
            color = c.mutedText,
        )
        SectionHeader("常用")
        ConverterGroupCard(pages = QUICK_PAGES, startIndex = 0, onOpen = onOpen)
        SectionHeader("单位换算", modifier = Modifier.padding(top = 6.dp))
        ConverterGroupCard(pages = UNIT_PAGES, startIndex = QUICK_PAGES.size, onOpen = onOpen)
    }
}

@Composable
private fun ConverterGroupCard(
    pages: List<ConverterPage>,
    startIndex: Int,
    onOpen: (ConverterPage) -> Unit,
) {
    val c = LocalCalcColors.current
    CalcCard(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(6.dp),
    ) {
        pages.forEachIndexed { index, page ->
            StaggerReveal(index = startIndex + index) {
                if (index > 0) {
                    HorizontalDivider(
                        modifier = Modifier.padding(start = 64.dp, end = 16.dp),
                        color = c.divider.copy(alpha = 0.7f),
                    )
                }
                PressableSurface(
                    onClick = { onOpen(page) },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    color = c.card,
                    pressedColor = c.cardAlt,
                    pressedScale = 0.985f,
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .background(c.accentSoft, RoundedCornerShape(14.dp)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = converterBadge(page),
                                color = c.onAccentSoft,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = page.title,
                                color = c.digitContent,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Medium,
                            )
                            Text(
                                text = converterSubtitle(page),
                                color = c.mutedText,
                                fontSize = 12.sp,
                                modifier = Modifier.padding(top = 2.dp),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        ChevronRightIcon(modifier = Modifier.size(20.dp), color = c.faintText)
                    }
                }
            }
        }
    }
}

private fun converterBadge(page: ConverterPage): String = when (page) {
    ConverterPage.EXCHANGE -> "汇"
    ConverterPage.MORTGAGE -> "贷"
    ConverterPage.RADIX -> "进"
    ConverterPage.LENGTH -> "长"
    ConverterPage.AREA -> "面"
    ConverterPage.VOLUME -> "体"
    ConverterPage.WEIGHT -> "重"
    ConverterPage.TEMPERATURE -> "温"
    ConverterPage.SPEED -> "速"
    ConverterPage.PRESSURE -> "压"
    ConverterPage.POWER -> "功"
}

private fun converterSubtitle(page: ConverterPage): String = when (page) {
    ConverterPage.EXCHANGE -> "汇率换算与可编辑汇率表"
    ConverterPage.MORTGAGE -> "估算月供与贷款利息"
    ConverterPage.RADIX -> "十进制 / 二进制 / 八进制 / 十六进制互转"
    else -> ConversionTables.byId(page.categoryId ?: "")?.description ?: ""
}

@Composable
private fun ConverterDetail(
    page: ConverterPage,
    state: CalculatorUiState,
    viewModel: CalculatorViewModel,
) {
    val c = LocalCalcColors.current
    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 16.dp, top = 2.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PressableSurface(
                onClick = { viewModel.closeConverterPage() },
                modifier = Modifier.size(40.dp),
                shape = CircleShape,
                color = c.card,
                pressedColor = c.cardAlt,
                pressedScale = 0.92f,
                onClickLabel = "返回",
            ) {
                Box(modifier = Modifier.size(40.dp), contentAlignment = Alignment.Center) {
                    ChevronLeftIcon(modifier = Modifier.size(22.dp), color = c.digitContent)
                }
            }
            Spacer(Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (page.categoryId != null) "${page.title}换算" else page.title,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = c.digitContent,
                )
                Text(
                    text = converterSubtitle(page),
                    fontSize = 12.sp,
                    color = c.mutedText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        when (page) {
            ConverterPage.EXCHANGE -> ExchangePage(state, viewModel)
            ConverterPage.MORTGAGE -> MortgagePage(state, viewModel)
            ConverterPage.RADIX -> RadixPage(state, viewModel)
            else -> UnitPage(state, viewModel)
        }
    }
}

@Composable
private fun ErrorBanner(text: String, modifier: Modifier = Modifier) {
    val c = LocalCalcColors.current
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .semantics { liveRegion = LiveRegionMode.Polite },
        shape = RoundedCornerShape(16.dp),
        color = c.errorSoft,
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            color = c.error,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
        )
    }
}

@Composable
private fun pageScrollModifier(): Modifier = Modifier
    .fillMaxSize()
    .verticalScroll(rememberScrollState())
    .imePadding()
    .padding(horizontal = 16.dp)
    .padding(bottom = 24.dp)

// ---- 单位换算 ----

@Composable
private fun UnitPage(state: CalculatorUiState, viewModel: CalculatorViewModel) {
    val c = LocalCalcColors.current
    val category = ConversionTables.byId(state.unitCategoryId)
    if (category == null) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("未知换算类型", color = c.mutedText)
        }
        return
    }
    val fromUnit = category.unit(state.unitFromId) ?: category.units.first()
    val toUnit = category.unit(state.unitToId) ?: category.units.last()
    var pickerTarget by remember { mutableStateOf<UnitTarget?>(null) }

    Column(
        modifier = pageScrollModifier(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        StaggerReveal(0) {
            UnitInputCard(
                label = "原始数值",
                value = state.unitFromText,
                onValueChange = viewModel::onUnitFromTextChange,
                selected = fromUnit,
                onSelectUnit = { pickerTarget = UnitTarget.FROM },
            )
        }

        AnimatedVisibility(
            visible = state.unitError != null,
            enter = fadeIn(tween(180)) + expandVertically(tween(200)),
            exit = fadeOut(tween(120)) + shrinkVertically(tween(160)),
        ) {
            ErrorBanner(text = state.unitError.orEmpty())
        }

        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            PressableSurface(
                onClick = { viewModel.swapUnits() },
                modifier = Modifier.size(44.dp),
                shape = CircleShape,
                color = c.card,
                pressedColor = c.cardAlt,
                pressedScale = 0.9f,
                onClickLabel = "互换单位",
            ) {
                Box(modifier = Modifier.size(44.dp), contentAlignment = Alignment.Center) {
                    SwapVertIcon(modifier = Modifier.size(20.dp), color = c.accent)
                }
            }
        }

        StaggerReveal(1) {
            UnitInputCard(
                label = "换算结果",
                value = state.unitToText,
                onValueChange = viewModel::onUnitToTextChange,
                selected = toUnit,
                onSelectUnit = { pickerTarget = UnitTarget.TO },
            )
        }

        Text(
            text = "两侧都可以输入，修改任一侧会自动换算另一侧；所选单位会自动记住。",
            modifier = Modifier.padding(horizontal = 4.dp),
            fontSize = 12.sp,
            color = c.mutedText,
            lineHeight = 17.sp,
        )
    }

    val target = pickerTarget
    if (target != null) {
        PickerSheet(
            title = if (target == UnitTarget.FROM) "选择原始单位" else "选择换算单位",
            options = category.units,
            selected = if (target == UnitTarget.FROM) fromUnit else toUnit,
            optionKey = { it.id },
            optionLabel = { it.name },
            optionSecondary = { "单位符号：${it.symbol}" },
            onSelect = { unit ->
                if (target == UnitTarget.FROM) viewModel.selectUnitFrom(unit.id) else viewModel.selectUnitTo(unit.id)
            },
            onDismiss = { pickerTarget = null },
        )
    }
}

@Composable
private fun UnitInputCard(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    selected: ConversionUnit,
    onSelectUnit: () -> Unit,
) {
    val c = LocalCalcColors.current
    CalcCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        contentPadding = PaddingValues(16.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = label,
                    modifier = Modifier.weight(1f),
                    color = c.mutedText,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                )
                Text(
                    text = "符号 ${selected.symbol}",
                    color = c.faintText,
                    fontSize = 12.sp,
                )
            }
            OutlinedTextField(
                value = value,
                onValueChange = onValueChange,
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                placeholder = { Text("0", fontSize = 28.sp, color = c.faintText) },
                textStyle = TextStyle(
                    fontSize = 30.sp,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.End,
                    color = c.digitContent,
                    fontFeatureSettings = "tnum",
                ),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                colors = calcFieldColors(),
            )
            PressableSurface(
                onClick = onSelectUnit,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = c.accentSoft,
                pressedColor = c.operatorKeyPressed,
                pressedScale = 0.985f,
                onClickLabel = "切换单位",
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = selected.name,
                        modifier = Modifier.weight(1f),
                        color = c.onAccentSoft,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "切换单位",
                        color = c.onAccentSoft.copy(alpha = 0.75f),
                        fontSize = 12.sp,
                    )
                    ChevronRightIcon(
                        modifier = Modifier.size(16.dp),
                        color = c.onAccentSoft.copy(alpha = 0.75f),
                    )
                }
            }
        }
    }
}

// ---- 进制换算 ----

private val RADIX_ORDER = listOf(10, 2, 8, 16)

private fun radixName(base: Int): String = when (base) {
    10 -> "十进制"
    2 -> "二进制"
    8 -> "八进制"
    16 -> "十六进制"
    else -> "$base 进制"
}

private fun radixTag(base: Int): String = when (base) {
    10 -> "DEC"
    2 -> "BIN"
    8 -> "OCT"
    16 -> "HEX"
    else -> base.toString()
}

@Composable
private fun RadixPage(state: CalculatorUiState, viewModel: CalculatorViewModel) {
    val c = LocalCalcColors.current
    Column(
        modifier = pageScrollModifier(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            text = "输入任意一种进制，其余进制会实时换算；支持负整数。",
            modifier = Modifier.padding(horizontal = 4.dp),
            fontSize = 12.sp,
            color = c.mutedText,
        )
        AnimatedVisibility(
            visible = state.radixError != null,
            enter = fadeIn(tween(180)) + expandVertically(tween(200)),
            exit = fadeOut(tween(120)) + shrinkVertically(tween(160)),
        ) {
            ErrorBanner(text = state.radixError.orEmpty())
        }
        RADIX_ORDER.forEachIndexed { index, base ->
            StaggerReveal(index) {
                CalcCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = radixName(base),
                            modifier = Modifier.weight(1f),
                            color = c.mutedText,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                        )
                        Surface(shape = RoundedCornerShape(999.dp), color = c.cardAlt) {
                            Text(
                                text = radixTag(base),
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                color = c.mutedText,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = state.radixValues[base] ?: "",
                        onValueChange = { viewModel.onRadixInputChange(base, it) },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        placeholder = { Text("0", fontSize = 20.sp, color = c.faintText) },
                        textStyle = TextStyle(
                            fontFamily = FontFamily.Monospace,
                            fontSize = 21.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = c.digitContent,
                        ),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = if (base == 10 || base == 2) KeyboardType.Number else KeyboardType.Text,
                        ),
                        colors = calcFieldColors(),
                    )
                }
            }
        }
        Text(
            text = "十进制可输入 0-9，二进制仅 0-1，八进制 0-7，十六进制 0-9 与 A-F。",
            modifier = Modifier.padding(horizontal = 4.dp),
            fontSize = 12.sp,
            color = c.mutedText,
            lineHeight = 17.sp,
        )
    }
}

// ---- 房贷 ----

@Composable
private fun MortgagePage(state: CalculatorUiState, viewModel: CalculatorViewModel) {
    val c = LocalCalcColors.current
    Column(
        modifier = pageScrollModifier(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        StaggerReveal(0) {
            CalcCard(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(16.dp),
            ) {
                Text(
                    text = "贷款信息",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = c.digitContent,
                )
                Text(
                    text = "修改后自动计算并保存在本机",
                    modifier = Modifier.padding(top = 2.dp, bottom = 12.dp),
                    fontSize = 12.sp,
                    color = c.mutedText,
                )
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    LabeledField(
                        label = "贷款金额",
                        unit = "万元",
                        value = state.mortgageAmountText,
                        onValueChange = viewModel::onMortgageAmountChange,
                    )
                    LabeledField(
                        label = "年利率",
                        unit = "%",
                        value = state.mortgageRateText,
                        onValueChange = viewModel::onMortgageRateChange,
                    )
                    LabeledField(
                        label = "贷款年限",
                        unit = "年",
                        value = state.mortgageYearsText,
                        onValueChange = viewModel::onMortgageYearsChange,
                        integer = true,
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = state.mortgageError != null,
            enter = fadeIn(tween(180)) + expandVertically(tween(200)),
            exit = fadeOut(tween(120)) + shrinkVertically(tween(160)),
        ) {
            ErrorBanner(text = state.mortgageError.orEmpty())
        }

        val result = state.mortgageResult
        if (result != null) {
            StaggerReveal(1) {
                CalcCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .animateContentSize(),
                    contentPadding = PaddingValues(18.dp),
                ) {
                    SectionTitle(title = "等额本息", badge = "每月还款相同")
                    Spacer(Modifier.height(10.dp))
                    ResultRow(
                        label = "每月月供",
                        value = formatMoney(result.equalInstallment.monthlyPayment),
                        emphasize = true,
                    )
                    Spacer(Modifier.height(8.dp))
                    ResultRow("支付总利息", formatMoney(result.equalInstallment.totalInterest))
                    Spacer(Modifier.height(8.dp))
                    ResultRow("还款总额", formatMoney(result.equalInstallment.totalPayment))

                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 14.dp),
                        color = c.divider,
                    )

                    SectionTitle(title = "等额本金", badge = "首月最多，逐月递减")
                    Spacer(Modifier.height(10.dp))
                    ResultRow(
                        label = "首月月供",
                        value = formatMoney(result.equalPrincipal.firstMonthPayment),
                        emphasize = true,
                    )
                    Spacer(Modifier.height(8.dp))
                    ResultRow("每月递减", formatMoney(result.equalPrincipal.monthlyDecrease))
                    Spacer(Modifier.height(8.dp))
                    ResultRow("支付总利息", formatMoney(result.equalPrincipal.totalInterest))
                    Spacer(Modifier.height(8.dp))
                    ResultRow("还款总额", formatMoney(result.equalPrincipal.totalPayment))
                }
            }
        }

        Text(
            text = "等额本息：每月还款金额相同，前期利息占比高；等额本金：首月月供最高，之后逐月递减，总利息更少。结果仅供参考。",
            modifier = Modifier.padding(horizontal = 4.dp),
            fontSize = 12.sp,
            color = c.mutedText,
            lineHeight = 17.sp,
        )
    }
}

@Composable
private fun SectionTitle(title: String, badge: String? = null) {
    val c = LocalCalcColors.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = title,
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold,
            color = c.digitContent,
        )
        if (badge != null) {
            Spacer(Modifier.width(8.dp))
            Surface(shape = RoundedCornerShape(999.dp), color = c.cardAlt) {
                Text(
                    text = badge,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    color = c.mutedText,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                )
            }
        }
    }
}

@Composable
private fun LabeledField(
    label: String,
    unit: String,
    value: String,
    onValueChange: (String) -> Unit,
    integer: Boolean = false,
) {
    val c = LocalCalcColors.current
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = Modifier.fillMaxWidth(),
        singleLine = true,
        shape = RoundedCornerShape(16.dp),
        label = { Text(label, fontSize = 13.sp) },
        suffix = { Text(unit, fontSize = 13.sp, color = c.mutedText) },
        textStyle = TextStyle(
            fontSize = 20.sp,
            fontWeight = FontWeight.SemiBold,
            color = c.digitContent,
            fontFeatureSettings = "tnum",
        ),
        keyboardOptions = KeyboardOptions(
            keyboardType = if (integer) KeyboardType.Number else KeyboardType.Decimal,
        ),
        colors = calcFieldColors(),
    )
}

@Composable
private fun ResultRow(label: String, value: String, emphasize: Boolean = false) {
    val c = LocalCalcColors.current
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = label,
            modifier = Modifier.weight(1f),
            color = if (emphasize) c.digitContent else c.mutedText,
            fontSize = 14.sp,
            fontWeight = if (emphasize) FontWeight.Medium else FontWeight.Normal,
        )
        Text(
            text = value,
            color = if (emphasize) c.onAccentSoft else c.digitContent,
            fontSize = if (emphasize) 22.sp else 15.sp,
            fontWeight = if (emphasize) FontWeight.SemiBold else FontWeight.Medium,
            style = TextStyle(fontFeatureSettings = "tnum"),
        )
    }
}

private fun formatMoney(value: Double): String =
    String.format(Locale.US, "%,.2f 元", value)

// ---- 汇率 ----

@Composable
private fun ExchangePage(state: CalculatorUiState, viewModel: CalculatorViewModel) {
    val c = LocalCalcColors.current
    val table = state.fxTable
    val fromInfo = currencyInfo(state.fxFromCode)
    val toInfo = currencyInfo(state.fxToCode)
    val cross = table.convert(1.0, state.fxFromCode, state.fxToCode)
    var pickerTarget by remember { mutableStateOf<FxTarget?>(null) }

    Column(
        modifier = pageScrollModifier(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        StaggerReveal(0) {
            CalcCard(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(16.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    CurrencyAmountCard(
                        label = "持有",
                        selected = fromInfo,
                        amount = state.fxFromText,
                        onAmountChange = viewModel::onFxFromTextChange,
                        onSelect = { pickerTarget = FxTarget.FROM },
                    )
                    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        PressableSurface(
                            onClick = { viewModel.swapFxCurrencies() },
                            modifier = Modifier.size(42.dp),
                            shape = CircleShape,
                            color = c.cardAlt,
                            pressedColor = c.divider,
                            pressedScale = 0.9f,
                            onClickLabel = "互换币种",
                        ) {
                            Box(modifier = Modifier.size(42.dp), contentAlignment = Alignment.Center) {
                                SwapVertIcon(modifier = Modifier.size(20.dp), color = c.accent)
                            }
                        }
                    }
                    CurrencyAmountCard(
                        label = "兑换",
                        selected = toInfo,
                        amount = state.fxToText,
                        onAmountChange = viewModel::onFxToTextChange,
                        onSelect = { pickerTarget = FxTarget.TO },
                    )
                }
            }
        }

        val rateText = cross?.let {
            "1 ${state.fxFromCode} = ${ConversionFormatter.format(it, 6)} ${state.fxToCode}"
        } ?: "—"
        StaggerReveal(1) {
            CalcCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "参考汇率",
                        color = c.mutedText,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                    )
                    Spacer(Modifier.weight(1f))
                    AnimatedContent(
                        targetState = rateText,
                        transitionSpec = { fadeIn(tween(160)) togetherWith fadeOut(tween(100)) },
                        label = "crossRate",
                    ) { text ->
                        Text(
                            text = text,
                            color = c.digitContent,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            style = TextStyle(fontFeatureSettings = "tnum"),
                        )
                    }
                }
            }
        }

        StaggerReveal(2) {
            CalcCard(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(16.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "汇率数据",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = c.digitContent,
                        )
                        Text(
                            text = formatUpdatedAt(table.updatedAt),
                            modifier = Modifier.padding(top = 2.dp),
                            fontSize = 12.sp,
                            color = c.mutedText,
                        )
                    }
                    val updated = table.updatedAt > 0L
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = if (updated) c.successSoft else c.accentSoft,
                    ) {
                        Text(
                            text = if (updated) "已更新" else "内置离线",
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            color = if (updated) c.success else c.onAccentSoft,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
                Text(
                    text = "离线可用。点击「联网刷新」会访问公开汇率接口，失败时自动回退本地缓存。",
                    modifier = Modifier.padding(top = 8.dp, bottom = 12.dp),
                    fontSize = 12.sp,
                    color = c.mutedText,
                    lineHeight = 17.sp,
                )
                CalcPrimaryButton(
                    text = if (state.fxRefreshing) "刷新中…" else "联网刷新",
                    onClick = { viewModel.refreshExchangeRates() },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !state.fxRefreshing,
                )
                AnimatedVisibility(
                    visible = state.fxMessage != null,
                    enter = fadeIn(tween(180)) + expandVertically(tween(200)),
                    exit = fadeOut(tween(120)) + shrinkVertically(tween(160)),
                ) {
                    val message = state.fxMessage.orEmpty()
                    val isError = !message.startsWith("汇率已更新")
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 10.dp)
                            .semantics { liveRegion = LiveRegionMode.Polite },
                        shape = RoundedCornerShape(14.dp),
                        color = if (isError) c.errorSoft else c.successSoft,
                    ) {
                        Text(
                            text = message,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            color = if (isError) c.error else c.success,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }
            }
        }

        StaggerReveal(3) {
            CalcCard(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(16.dp),
            ) {
                Text(
                    text = "汇率表",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = c.digitContent,
                )
                Text(
                    text = "1 单位外币 = 人民币。可直接修改，修改后自动保存并立即生效。",
                    modifier = Modifier.padding(top = 2.dp, bottom = 8.dp),
                    fontSize = 12.sp,
                    color = c.mutedText,
                    lineHeight = 17.sp,
                )
                ExchangeRateTable.DEFAULT_CURRENCIES.forEach { info ->
                    RateRow(info = info, state = state, viewModel = viewModel)
                }
            }
        }
    }

    val target = pickerTarget
    if (target != null) {
        PickerSheet(
            title = if (target == FxTarget.FROM) "选择持有币种" else "选择兑换币种",
            options = ExchangeRateTable.DEFAULT_CURRENCIES,
            selected = if (target == FxTarget.FROM) fromInfo else toInfo,
            optionKey = { it.code },
            optionLabel = { "${it.code}  ${it.name}" },
            optionSecondary = { "货币符号 ${it.symbol}" },
            optionLeading = { CurrencyBadge(it) },
            onSelect = { info ->
                if (target == FxTarget.FROM) viewModel.selectFxFrom(info.code) else viewModel.selectFxTo(info.code)
            },
            onDismiss = { pickerTarget = null },
        )
    }
}

@Composable
private fun CurrencyAmountCard(
    label: String,
    selected: CurrencyInfo,
    amount: String,
    onAmountChange: (String) -> Unit,
    onSelect: () -> Unit,
) {
    val c = LocalCalcColors.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = label,
                modifier = Modifier.weight(1f),
                color = c.mutedText,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
            )
            Text(
                text = selected.code,
                color = c.faintText,
                fontSize = 12.sp,
            )
        }
        OutlinedTextField(
            value = amount,
            onValueChange = onAmountChange,
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            placeholder = { Text("0", fontSize = 28.sp, color = c.faintText) },
            textStyle = TextStyle(
                fontSize = 30.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.End,
                color = c.digitContent,
                fontFeatureSettings = "tnum",
            ),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            colors = calcFieldColors(),
        )
        PressableSurface(
            onClick = onSelect,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = c.accentSoft,
            pressedColor = c.operatorKeyPressed,
            pressedScale = 0.985f,
            onClickLabel = "切换币种",
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CurrencyBadge(selected)
                Spacer(Modifier.width(10.dp))
                Text(
                    text = "${selected.code}  ${selected.name}",
                    modifier = Modifier.weight(1f),
                    color = c.onAccentSoft,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "切换",
                    color = c.onAccentSoft.copy(alpha = 0.75f),
                    fontSize = 12.sp,
                )
                ChevronRightIcon(
                    modifier = Modifier.size(16.dp),
                    color = c.onAccentSoft.copy(alpha = 0.75f),
                )
            }
        }
    }
}

@Composable
private fun RateRow(
    info: CurrencyInfo,
    state: CalculatorUiState,
    viewModel: CalculatorViewModel,
) {
    val c = LocalCalcColors.current
    val isBase = info.code == ExchangeRateTable.BASE_CODE
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CurrencyBadge(info)
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = info.name,
                color = c.digitContent,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
            )
            Text(
                text = if (isBase) "${info.code} · 基准货币" else info.code,
                modifier = Modifier.padding(top = 1.dp),
                color = c.mutedText,
                fontSize = 11.sp,
            )
        }
        if (isBase) {
            Box(
                modifier = Modifier
                    .width(116.dp)
                    .height(44.dp)
                    .background(c.field, RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.CenterEnd,
            ) {
                Text(
                    text = "1",
                    modifier = Modifier.padding(end = 12.dp),
                    color = c.mutedText,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                )
            }
        } else {
            val draft = state.fxRateDrafts[info.code]
                ?: state.fxTable.rate(info.code)?.let { ConversionFormatter.format(it, 6) }.orEmpty()
            val invalid = draft.isNotBlank() &&
                draft.trim().toDoubleOrNull()?.let { it.isFinite() && it > 0.0 } != true
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { viewModel.onFxRateDraftChange(info.code, it) },
                    modifier = Modifier.width(116.dp),
                    singleLine = true,
                    isError = invalid,
                    shape = RoundedCornerShape(12.dp),
                    textStyle = TextStyle(
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                        textAlign = TextAlign.End,
                        color = c.digitContent,
                        fontFeatureSettings = "tnum",
                    ),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    colors = calcFieldColors(),
                )
                AnimatedVisibility(
                    visible = invalid,
                    enter = fadeIn(tween(140)),
                    exit = fadeOut(tween(100)),
                ) {
                    Text(
                        text = "需为大于 0 的数字",
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                        color = c.error,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }
        }
    }
}

@Composable
private fun CurrencyBadge(info: CurrencyInfo) {
    val c = LocalCalcColors.current
    Box(
        modifier = Modifier
            .size(36.dp)
            .background(c.accentSoft, RoundedCornerShape(12.dp)),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = info.symbol.take(1),
            color = c.onAccentSoft,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

private fun currencyInfo(code: String): CurrencyInfo =
    ExchangeRateTable.DEFAULT_CURRENCIES.firstOrNull { it.code == code }
        ?: ExchangeRateTable.DEFAULT_CURRENCIES.first()

private fun formatUpdatedAt(timestamp: Long): String {
    if (timestamp <= 0L) return "内置离线汇率 · 尚未联网更新"
    val fmt = SimpleDateFormat("yyyy/MM/dd HH:mm", Locale.CHINA)
    return "最近更新：${fmt.format(Date(timestamp))}"
}
