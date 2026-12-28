package com.zenkit.calculator.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun CalculatorApp(viewModel: CalculatorViewModel) {
    val state by viewModel.state.collectAsState()

    BackHandler(enabled = state.page == AppPage.SETTINGS) {
        viewModel.selectPage(AppPage.BASIC)
    }
    BackHandler(enabled = state.page == AppPage.CONVERTER && state.converterPage != null) {
        viewModel.closeConverterPage()
    }

    Scaffold(containerColor = MaterialTheme.colorScheme.background) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            if (state.page == AppPage.SETTINGS) {
                SettingsHeader(onBack = { viewModel.selectPage(AppPage.BASIC) })
                SettingsScreen(state = state, viewModel = viewModel)
            } else {
                TopModeBar(
                    current = state.page,
                    onSelect = { viewModel.selectPage(it) },
                    onSettings = { viewModel.selectPage(AppPage.SETTINGS) },
                )
                when (state.page) {
                    AppPage.BASIC, AppPage.SCIENTIFIC -> CalculatorScreen(state = state, viewModel = viewModel)
                    AppPage.CONVERTER -> ConverterScreen(state = state, viewModel = viewModel)
                    AppPage.SETTINGS -> Unit
                }
            }
        }
    }
}

@Composable
private fun TopModeBar(
    current: AppPage,
    onSelect: (AppPage) -> Unit,
    onSettings: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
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
        TextButton(onClick = onSettings) {
            Text(
                text = "设置",
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f),
                fontSize = 14.sp,
            )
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
    val scheme = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(999.dp),
        color = if (selected) scheme.primary.copy(alpha = 0.16f) else Color.Transparent,
    ) {
        Box(
            modifier = Modifier.padding(vertical = 9.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = label,
                color = if (selected) scheme.primary else scheme.onBackground.copy(alpha = 0.72f),
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                fontSize = 16.sp,
            )
        }
    }
}

@Composable
private fun SettingsHeader(onBack: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TextButton(onClick = onBack) {
            Text("← 返回", fontSize = 15.sp)
        }
        Text(
            text = "设置",
            fontSize = 20.sp,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onBackground,
        )
    }
}
