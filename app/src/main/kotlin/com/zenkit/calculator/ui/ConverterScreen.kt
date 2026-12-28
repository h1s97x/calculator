package com.zenkit.calculator.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zenkit.calculator.domain.BaseConverter
import com.zenkit.calculator.domain.ConversionFormatter
import com.zenkit.calculator.domain.ConversionTables
import com.zenkit.calculator.domain.CurrencyInfo
import com.zenkit.calculator.domain.ExchangeRateTable
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ConverterScreen(state: CalculatorUiState, viewModel: CalculatorViewModel) {
    val page = state.converterPage
    if (page == null) {
        ConverterList(onOpen = { viewModel.openConverterPage(it) })
        return
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(onClick = { viewModel.closeConverterPage() }) {
                Text("← 返回", fontSize = 15.sp)
            }
            Text(
                text = if (page.categoryId != null) "${page.title}换算" else page.title,
                fontSize = 19.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onBackground,
            )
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
private fun ConverterList(onOpen: (ConverterPage) -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = "选择换算类型",
            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.55f),
            fontSize = 12.sp,
            modifier = Modifier.padding(start = 4.dp, bottom = 2.dp),
        )
        for (page in ConverterPage.entries) {
            Surface(
                onClick = { onOpen(page) },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = page.title,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Medium,
                        )
                        Text(
                            text = converterSubtitle(page),
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                            fontSize = 12.sp,
                            modifier = Modifier.padding(top = 2.dp),
                        )
                    }
                    Text(
                        text = "›",
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f),
                        fontSize = 22.sp,
                    )
                }
            }
        }
    }
}

private fun converterSubtitle(page: ConverterPage): String = when (page) {
    ConverterPage.EXCHANGE -> "汇率换算与可编辑汇率表"
    ConverterPage.MORTGAGE -> "估算月供与贷款利息"
    ConverterPage.RADIX -> "十进制 / 二进制 / 八进制 / 十六进制互转"
    else -> ConversionTables.byId(page.categoryId ?: "")?.description ?: ""
}

// ---- 单位换算 ----

@Composable
private fun UnitPage(state: CalculatorUiState, viewModel: CalculatorViewModel) {
    val category = ConversionTables.byId(state.unitCategoryId)
    if (category == null) {
        Text("未知换算类型", modifier = Modifier.padding(16.dp))
        return
    }
    val fromUnit = category.unit(state.unitFromId) ?: category.units.first()
    val toUnit = category.unit(state.unitToId) ?: category.units.last()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        UnitInputCard(
            label = "原始单位",
            value = state.unitFromText,
            onValueChange = { viewModel.onUnitFromTextChange(it) },
            selected = fromUnit,
            units = category.units,
            onSelectUnit = { viewModel.selectUnitFrom(it) },
        )

        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            TextButton(onClick = { viewModel.swapUnits() }) {
                Text("⇅ 互换单位", fontSize = 14.sp)
            }
        }

        UnitInputCard(
            label = "目标单位",
            value = state.unitToText,
            onValueChange = { viewModel.onUnitToTextChange(it) },
            selected = toUnit,
            units = category.units,
            onSelectUnit = { viewModel.selectUnitTo(it) },
        )

        if (state.unitError != null) {
            Text(
                text = state.unitError,
                color = MaterialTheme.colorScheme.error,
                fontSize = 13.sp,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        }
        Text(
            text = "两侧均可输入，实时双向换算",
            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.5f),
            fontSize = 12.sp,
            modifier = Modifier.padding(horizontal = 4.dp),
        )
    }
}

@Composable
private fun UnitInputCard(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    selected: com.zenkit.calculator.domain.ConversionUnit,
    units: List<com.zenkit.calculator.domain.ConversionUnit>,
    onSelectUnit: (String) -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = label,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f),
                fontSize = 12.sp,
            )
            UnitDropdown(selected = selected, units = units, onSelect = onSelectUnit)
            OutlinedTextField(
                value = value,
                onValueChange = onValueChange,
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                placeholder = { Text("请输入数值", fontSize = 20.sp) },
                textStyle = TextStyle(
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Medium,
                    textAlign = TextAlign.End,
                    color = MaterialTheme.colorScheme.onSurface,
                ),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                colors = fieldColors(),
            )
        }
    }
}

@Composable
private fun UnitDropdown(
    selected: com.zenkit.calculator.domain.ConversionUnit,
    units: List<com.zenkit.calculator.domain.ConversionUnit>,
    onSelect: (String) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    val scheme = MaterialTheme.colorScheme
    Box(modifier = Modifier.fillMaxWidth()) {
        Surface(
            onClick = { expanded = true },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            color = scheme.primary.copy(alpha = 0.12f),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "${selected.name} (${selected.symbol})",
                    modifier = Modifier.weight(1f),
                    color = scheme.onSurface,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Medium,
                )
                Text("▾", color = scheme.onSurface.copy(alpha = 0.55f), fontSize = 14.sp)
            }
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            for (unit in units) {
                DropdownMenuItem(
                    text = { Text("${unit.name} (${unit.symbol})") },
                    onClick = {
                        expanded = false
                        onSelect(unit.id)
                    },
                )
            }
        }
    }
}

// ---- 进制换算 ----

private val RADIX_ORDER = listOf(10, 2, 8, 16)

private fun radixTitle(base: Int): String = when (base) {
    10 -> "十进制 (DEC)"
    2 -> "二进制 (BIN)"
    8 -> "八进制 (OCT)"
    16 -> "十六进制 (HEX)"
    else -> "$base 进制"
}

@Composable
private fun RadixPage(state: CalculatorUiState, viewModel: CalculatorViewModel) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            text = "输入任意一种进制，其余进制自动转换（支持负数与整数）",
            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.55f),
            fontSize = 12.sp,
            modifier = Modifier.padding(horizontal = 4.dp),
        )
        for (base in RADIX_ORDER) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
            ) {
                Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                    Text(
                        text = radixTitle(base),
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f),
                        fontSize = 12.sp,
                    )
                    OutlinedTextField(
                        value = state.radixValues[base] ?: "",
                        onValueChange = { viewModel.onRadixInputChange(base, it) },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        textStyle = TextStyle(
                            fontFamily = FontFamily.Monospace,
                            fontSize = 20.sp,
                            color = MaterialTheme.colorScheme.onSurface,
                        ),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = if (base == 10 || base == 2) KeyboardType.Number else KeyboardType.Text,
                        ),
                        colors = fieldColors(),
                    )
                }
            }
        }
        if (state.radixError != null) {
            Text(
                text = state.radixError,
                color = MaterialTheme.colorScheme.error,
                fontSize = 13.sp,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        }
    }
}

// ---- 房贷 ----

@Composable
private fun MortgagePage(state: CalculatorUiState, viewModel: CalculatorViewModel) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface,
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "贷款信息",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                LabeledField(
                    label = "贷款金额（万元）",
                    value = state.mortgageAmountText,
                    onValueChange = { viewModel.onMortgageAmountChange(it) },
                )
                LabeledField(
                    label = "年利率（%）",
                    value = state.mortgageRateText,
                    onValueChange = { viewModel.onMortgageRateChange(it) },
                )
                LabeledField(
                    label = "贷款年限（年）",
                    value = state.mortgageYearsText,
                    onValueChange = { viewModel.onMortgageYearsChange(it) },
                    integer = true,
                )
            }
        }

        if (state.mortgageError != null) {
            Text(
                text = state.mortgageError,
                color = MaterialTheme.colorScheme.error,
                fontSize = 13.sp,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        }

        val result = state.mortgageResult
        if (result != null) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "等额本息",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    ResultRow("每月月供", formatMoney(result.equalInstallment.monthlyPayment))
                    ResultRow("支付总利息", formatMoney(result.equalInstallment.totalInterest))
                    ResultRow("还款总额", formatMoney(result.equalInstallment.totalPayment))

                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 4.dp),
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f),
                    )

                    Text(
                        text = "等额本金",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    ResultRow("首月月供", formatMoney(result.equalPrincipal.firstMonthPayment))
                    ResultRow("每月递减", formatMoney(result.equalPrincipal.monthlyDecrease))
                    ResultRow("支付总利息", formatMoney(result.equalPrincipal.totalInterest))
                    ResultRow("还款总额", formatMoney(result.equalPrincipal.totalPayment))
                }
            }
        }
    }
}

@Composable
private fun LabeledField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    integer: Boolean = false,
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = label,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
            fontSize = 12.sp,
        )
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            textStyle = TextStyle(fontSize = 18.sp, color = MaterialTheme.colorScheme.onSurface),
            keyboardOptions = KeyboardOptions(
                keyboardType = if (integer) KeyboardType.Number else KeyboardType.Decimal,
            ),
            colors = fieldColors(),
        )
    }
}

@Composable
private fun ResultRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = label,
            modifier = Modifier.weight(1f),
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f),
            fontSize = 14.sp,
        )
        Text(
            text = value,
            color = MaterialTheme.colorScheme.primary,
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

private fun formatMoney(value: Double): String =
    String.format(Locale.US, "%,.2f 元", value)

// ---- 汇率 ----

@Composable
private fun ExchangePage(state: CalculatorUiState, viewModel: CalculatorViewModel) {
    val table = state.fxTable
    val fromInfo = currencyInfo(state.fxFromCode)
    val toInfo = currencyInfo(state.fxToCode)
    val cross = table.convert(1.0, state.fxFromCode, state.fxToCode)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface,
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                CurrencyAmountRow(
                    label = "持有",
                    selected = fromInfo,
                    amount = state.fxFromText,
                    onSelect = { viewModel.selectFxFrom(it) },
                    onAmountChange = { viewModel.onFxFromTextChange(it) },
                )
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    TextButton(onClick = { viewModel.swapFxCurrencies() }) {
                        Text("⇅ 互换币种", fontSize = 14.sp)
                    }
                }
                CurrencyAmountRow(
                    label = "兑换",
                    selected = toInfo,
                    amount = state.fxToText,
                    onSelect = { viewModel.selectFxTo(it) },
                    onAmountChange = { viewModel.onFxToTextChange(it) },
                )
                if (cross != null) {
                    Text(
                        text = "参考汇率：1 ${state.fxFromCode} = ${ConversionFormatter.format(cross, 6)} ${state.fxToCode}",
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f),
                        fontSize = 12.sp,
                    )
                }
            }
        }

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface,
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = formatUpdatedAt(table.updatedAt),
                            color = MaterialTheme.colorScheme.onSurface,
                            fontSize = 14.sp,
                        )
                        Text(
                            text = "离线可用；点击刷新将访问公开汇率接口，失败自动回退本地缓存",
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                            fontSize = 11.sp,
                            modifier = Modifier.padding(top = 2.dp),
                        )
                    }
                    Button(
                        onClick = { viewModel.refreshExchangeRates() },
                        enabled = !state.fxRefreshing,
                    ) {
                        Text(if (state.fxRefreshing) "刷新中…" else "联网刷新")
                    }
                }
                if (state.fxMessage != null) {
                    Text(
                        text = state.fxMessage,
                        color = if (state.fxMessage.startsWith("刷新失败")) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.primary
                        },
                        fontSize = 12.sp,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
            }
        }

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface,
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "汇率表（1 单位外币 = 人民币）",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "可直接编辑，修改后自动保存在本机，离线生效",
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                    fontSize = 12.sp,
                )
                Spacer(Modifier.height(2.dp))
                for (info in ExchangeRateTable.DEFAULT_CURRENCIES) {
                    if (info.code == ExchangeRateTable.BASE_CODE) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            CurrencyBadge(info)
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = info.name,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontSize = 15.sp,
                                )
                                Text(
                                    text = "${info.code} · 基准货币",
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                                    fontSize = 11.sp,
                                )
                            }
                            Text(
                                text = "1",
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                                fontSize = 16.sp,
                            )
                        }
                    } else {
                        val draft = state.fxRateDrafts[info.code]
                            ?: table.rate(info.code)?.let { ConversionFormatter.format(it, 6) }.orEmpty()
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            CurrencyBadge(info)
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = info.name,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontSize = 15.sp,
                                )
                                Text(
                                    text = info.code,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                                    fontSize = 11.sp,
                                )
                            }
                            OutlinedTextField(
                                value = draft,
                                onValueChange = { viewModel.onFxRateDraftChange(info.code, it) },
                                modifier = Modifier.width(124.dp),
                                singleLine = true,
                                textStyle = TextStyle(
                                    fontSize = 15.sp,
                                    textAlign = TextAlign.End,
                                    color = MaterialTheme.colorScheme.onSurface,
                                ),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                colors = fieldColors(),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CurrencyBadge(info: CurrencyInfo) {
    val scheme = MaterialTheme.colorScheme
    Box(
        modifier = Modifier
            .width(34.dp)
            .height(34.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = RoundedCornerShape(999.dp),
            color = scheme.primary.copy(alpha = 0.14f),
            modifier = Modifier.fillMaxSize(),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    text = info.symbol.take(1),
                    color = scheme.primary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}

@Composable
private fun CurrencyAmountRow(
    label: String,
    selected: CurrencyInfo,
    amount: String,
    onSelect: (String) -> Unit,
    onAmountChange: (String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = label,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f),
            fontSize = 12.sp,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            CurrencyDropdown(selected = selected, onSelect = onSelect)
            OutlinedTextField(
                value = amount,
                onValueChange = onAmountChange,
                modifier = Modifier.weight(1f),
                singleLine = true,
                placeholder = { Text("0", fontSize = 20.sp) },
                textStyle = TextStyle(
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Medium,
                    textAlign = TextAlign.End,
                    color = MaterialTheme.colorScheme.onSurface,
                ),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                colors = fieldColors(),
            )
        }
    }
}

@Composable
private fun CurrencyDropdown(selected: CurrencyInfo, onSelect: (String) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    val scheme = MaterialTheme.colorScheme
    Box {
        Surface(
            onClick = { expanded = true },
            shape = RoundedCornerShape(12.dp),
            color = scheme.primary.copy(alpha = 0.12f),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "${selected.code} ${selected.name}",
                    color = scheme.onSurface,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                )
                Text(
                    text = " ▾",
                    color = scheme.onSurface.copy(alpha = 0.55f),
                    fontSize = 12.sp,
                )
            }
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            for (info in ExchangeRateTable.DEFAULT_CURRENCIES) {
                DropdownMenuItem(
                    text = { Text("${info.code} ${info.name}") },
                    onClick = {
                        expanded = false
                        onSelect(info.code)
                    },
                )
            }
        }
    }
}

private fun currencyInfo(code: String): CurrencyInfo =
    ExchangeRateTable.DEFAULT_CURRENCIES.firstOrNull { it.code == code }
        ?: ExchangeRateTable.DEFAULT_CURRENCIES.first()

private fun formatUpdatedAt(timestamp: Long): String {
    if (timestamp <= 0L) return "更新于 --（内置离线汇率）"
    val fmt = SimpleDateFormat("yyyy/MM/dd HH:mm", Locale.CHINA)
    return "更新于 ${fmt.format(Date(timestamp))}"
}

@Composable
private fun fieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = MaterialTheme.colorScheme.primary,
    unfocusedBorderColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.18f),
    focusedContainerColor = Color.Transparent,
    unfocusedContainerColor = Color.Transparent,
    cursorColor = MaterialTheme.colorScheme.primary,
    focusedTextColor = MaterialTheme.colorScheme.onSurface,
    unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
)
