package com.zenkit.calculator.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zenkit.calculator.BuildConfig
import com.zenkit.calculator.data.SpeechStatus
import com.zenkit.calculator.data.isUnavailable
import com.zenkit.calculator.data.openSystemTtsSettings
import com.zenkit.calculator.ui.components.CalcCard
import com.zenkit.calculator.ui.components.ChevronLeftIcon
import com.zenkit.calculator.ui.components.PressableSurface
import com.zenkit.calculator.ui.components.SectionHeader
import com.zenkit.calculator.ui.components.StaggerReveal
import com.zenkit.calculator.ui.components.rememberHaptics
import com.zenkit.calculator.ui.theme.LocalCalcColors

@Composable
fun SettingsScreen(
    state: CalculatorUiState,
    viewModel: CalculatorViewModel,
    modifier: Modifier = Modifier,
) {
    val c = LocalCalcColors.current
    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 16.dp, top = 2.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PressableSurface(
                onClick = { viewModel.closeSettings() },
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
                    text = "设置",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = c.digitContent,
                )
                Text(
                    text = "所有改动即时生效并自动保存",
                    fontSize = 12.sp,
                    color = c.mutedText,
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            StaggerReveal(0) {
                Column {
                    SectionHeader("偏好设置")
                    VoiceCard(
                        enabled = state.voiceEnabled,
                        speechStatus = state.speechStatus,
                        onToggle = { viewModel.setVoiceEnabled(it) },
                    )
                }
            }

            StaggerReveal(1) {
                Column {
                    SectionHeader("关于", modifier = Modifier.padding(top = 6.dp))
                    AboutCard()
                }
            }

            StaggerReveal(2) {
                Column {
                    SectionHeader("隐私与数据", modifier = Modifier.padding(top = 6.dp))
                    PrivacyCard()
                }
            }
        }
    }

    if (state.showSpeechUnavailableDialog) {
        SpeechUnavailableDialog(
            speechStatus = state.speechStatus,
            onDismiss = { viewModel.dismissSpeechUnavailableDialog() },
        )
    }
}

@Composable
private fun SpeechUnavailableDialog(speechStatus: SpeechStatus, onDismiss: () -> Unit) {
    val c = LocalCalcColors.current
    val context = LocalContext.current
    val message = when (speechStatus) {
        SpeechStatus.ENGINE_MISSING ->
            "没有检测到可用的系统语音引擎，暂时无法播报。请先在系统设置中启用或安装文字转语音引擎，完成后返回即可重新开启。"
        SpeechStatus.FAILED ->
            "系统语音引擎初始化或播报失败，暂时无法播报。请检查系统文字转语音设置（引擎与中文语音包）后返回重试。"
        else ->
            "没有检测到可用的中文语音数据，暂时无法播报。请先下载系统语音包（约 17MB），安装后返回即可开启语音播报。"
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.card,
        titleContentColor = c.digitContent,
        textContentColor = c.mutedText,
        shape = RoundedCornerShape(28.dp),
        title = {
            Text(
                text = "系统语音不可用",
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold,
            )
        },
        text = {
            Text(
                text = message,
                fontSize = 14.sp,
                lineHeight = 20.sp,
            )
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onDismiss()
                    openSystemTtsSettings(context)
                },
                colors = ButtonDefaults.textButtonColors(contentColor = c.accent),
            ) {
                Text("去下载", fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                colors = ButtonDefaults.textButtonColors(contentColor = c.mutedText),
            ) {
                Text("取消")
            }
        },
    )
}

@Composable
private fun VoiceCard(
    enabled: Boolean,
    speechStatus: SpeechStatus,
    onToggle: (Boolean) -> Unit,
) {
    val c = LocalCalcColors.current
    val haptics = rememberHaptics()
    val statusBg by animateColorAsState(
        targetValue = if (enabled) c.successSoft else c.cardAlt,
        animationSpec = tween(200),
        label = "voiceStatusBg",
    )
    val statusFg by animateColorAsState(
        targetValue = if (enabled) c.success else c.mutedText,
        animationSpec = tween(200),
        label = "voiceStatusFg",
    )
    CalcCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        contentPadding = PaddingValues(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "语音播报",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Medium,
                        color = c.digitContent,
                    )
                    Spacer(Modifier.width(8.dp))
                    Surface(shape = RoundedCornerShape(999.dp), color = statusBg) {
                        AnimatedContent(
                            targetState = enabled,
                            transitionSpec = { fadeIn(tween(160)) togetherWith fadeOut(tween(100)) },
                            label = "voiceStatus",
                        ) { on ->
                            Text(
                                text = if (on) "已开启" else "已关闭",
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                color = statusFg,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
                val unavailable = speechStatus.isUnavailable
                Text(
                    text = when {
                        speechStatus == SpeechStatus.ENGINE_MISSING ->
                            "当前系统缺少可用的语音引擎，开启前需先在系统设置中启用或安装。"
                        speechStatus == SpeechStatus.LANGUAGE_MISSING ->
                            "当前系统缺少中文语音数据，开启前需先下载安装语音包。"
                        speechStatus == SpeechStatus.FAILED ->
                            "系统语音引擎初始化或播报失败，请检查系统文字转语音设置后重试。"
                        else ->
                            "实时播报计算器按键与结果，以及换算页的换算结果；使用系统离线文字转语音引擎，开启时会立即朗读一句提示。"
                    },
                    modifier = Modifier.padding(top = 6.dp),
                    color = if (unavailable) c.error else c.mutedText,
                    fontSize = 12.sp,
                    lineHeight = 17.sp,
                )
            }
            Spacer(Modifier.width(12.dp))
            Switch(
                checked = enabled,
                onCheckedChange = {
                    haptics.select()
                    onToggle(it)
                },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color.White,
                    checkedTrackColor = c.accent,
                    checkedBorderColor = Color.Transparent,
                    uncheckedThumbColor = c.faintText,
                    uncheckedTrackColor = c.cardAlt,
                    uncheckedBorderColor = c.outline,
                ),
            )
        }
    }
}

@Composable
private fun AboutCard() {
    val c = LocalCalcColors.current
    CalcCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        contentPadding = PaddingValues(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "计算器",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = c.digitContent,
                )
                Text(
                    text = "版本 v${BuildConfig.VERSION_NAME}（${BuildConfig.VERSION_CODE}）",
                    modifier = Modifier.padding(top = 2.dp),
                    fontSize = 12.sp,
                    color = c.mutedText,
                    style = TextStyle(fontFeatureSettings = "tnum"),
                )
            }
            Surface(shape = RoundedCornerShape(999.dp), color = c.accentSoft) {
                Text(
                    text = "v2",
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    color = c.onAccentSoft,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
        HorizontalDivider(
            modifier = Modifier.padding(vertical = 14.dp),
            color = c.divider,
        )
        Text(
            text = "关于计算器",
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            color = c.digitContent,
        )
        Text(
            text = "支持基础计算、科学计算（三角函数、反函数、阶乘、对数、幂与根号等）以及常用换算：汇率、房贷、长度、面积、体积、重量、温度、速度、压强、功率、时间、数据存储、能量、角度、频率与进制互转。",
            modifier = Modifier.padding(top = 6.dp),
            color = c.mutedText,
            fontSize = 13.sp,
            lineHeight = 19.sp,
        )
    }
}

@Composable
private fun PrivacyCard() {
    val c = LocalCalcColors.current
    CalcCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        contentPadding = PaddingValues(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .background(c.accentSoft, RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "隐",
                    color = c.onAccentSoft,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            Spacer(Modifier.width(10.dp))
            Text(
                text = "隐私说明",
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = c.digitContent,
            )
        }
        Spacer(Modifier.size(10.dp))
        PrivacyBullet("除手动点击「联网刷新」获取公开汇率外不访问网络，且不会自动发起网络请求。")
        PrivacyBullet("全部计算在本机完成；历史记录、汇率缓存与设置仅保存在本机，不收集、不上传任何个人信息。")
        PrivacyBullet("语音播报调用系统文字转语音引擎，离线运行。")
    }
}

@Composable
private fun PrivacyBullet(text: String) {
    val c = LocalCalcColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Box(
            modifier = Modifier
                .padding(top = 7.dp)
                .size(6.dp)
                .background(c.accent, CircleShape),
        )
        Spacer(Modifier.width(10.dp))
        Text(
            text = text,
            modifier = Modifier.weight(1f),
            color = c.mutedText,
            fontSize = 13.sp,
            lineHeight = 19.sp,
        )
    }
}
