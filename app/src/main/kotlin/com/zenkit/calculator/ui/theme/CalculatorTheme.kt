package com.zenkit.calculator.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.zenkit.common.designsystem.ZenKitColors

/**
 * 计算器扩展色板：在 ZenKit 暖灰 + 橙色主色之上，补齐 ColorOS 风格的 tonal 层次、
 * 键盘分区配色与语义色（错误 / 成功）。深浅色各一套，所有界面只从这里取色。
 */
@Immutable
data class CalcColors(
    val isDark: Boolean,
    val background: Color,
    val card: Color,
    val cardAlt: Color,
    val field: Color,
    val divider: Color,
    val digitKey: Color,
    val digitKeyPressed: Color,
    val digitContent: Color,
    val functionKey: Color,
    val functionKeyPressed: Color,
    val functionContent: Color,
    val utilKey: Color,
    val utilKeyPressed: Color,
    val utilContent: Color,
    val operatorKey: Color,
    val operatorKeyPressed: Color,
    val operatorContent: Color,
    val equalKey: Color,
    val equalKeyPressed: Color,
    val equalContent: Color,
    val accent: Color,
    val onAccent: Color,
    val accentSoft: Color,
    val onAccentSoft: Color,
    val mutedText: Color,
    val faintText: Color,
    val error: Color,
    val errorSoft: Color,
    val success: Color,
    val successSoft: Color,
    val outline: Color,
    val scrim: Color,
)

private val LightCalcColors = CalcColors(
    isDark = false,
    background = ZenKitColors.LightBackground,
    card = Color(0xFFFFFFFF),
    cardAlt = Color(0xFFF3F4F6),
    field = Color(0xFFF2F3F5),
    divider = Color(0xFFE4E6E9),
    digitKey = Color(0xFFFFFFFF),
    digitKeyPressed = Color(0xFFE4E6EA),
    digitContent = ZenKitColors.LightText,
    functionKey = Color(0xFFD9DBDF),
    functionKeyPressed = Color(0xFFC7CAD0),
    functionContent = Color(0xFF34363B),
    utilKey = Color(0xFFCDD0D5),
    utilKeyPressed = Color(0xFFBCC0C7),
    utilContent = Color(0xFF2B2D32),
    operatorKey = Color(0xFFFFE3C8),
    operatorKeyPressed = Color(0xFFFFCEA0),
    operatorContent = Color(0xFF964400),
    equalKey = ZenKitColors.Accent,
    equalKeyPressed = Color(0xFFED7B14),
    equalContent = Color(0xFF231300),
    accent = ZenKitColors.Accent,
    onAccent = Color(0xFF231300),
    accentSoft = Color(0xFFFFEFE0),
    onAccentSoft = Color(0xFF964400),
    mutedText = Color(0xFF6C6E73),
    faintText = Color(0xFF95979C),
    error = Color(0xFFBA1A1A),
    errorSoft = Color(0xFFFFE4E1),
    success = Color(0xFF1D7A4C),
    successSoft = Color(0xFFE1F4E9),
    outline = Color(0xFFC5C8CD),
    scrim = Color(0x66000000),
)

private val DarkCalcColors = CalcColors(
    isDark = true,
    background = ZenKitColors.DarkBackground,
    card = ZenKitColors.DarkSurface,
    cardAlt = Color(0xFF323237),
    field = Color(0xFF212125),
    divider = Color(0xFF3B3B41),
    digitKey = Color(0xFF303035),
    digitKeyPressed = Color(0xFF44444C),
    digitContent = ZenKitColors.DarkText,
    functionKey = Color(0xFF3C3C43),
    functionKeyPressed = Color(0xFF4E4E57),
    functionContent = Color(0xFFD8D9DE),
    utilKey = Color(0xFF34343A),
    utilKeyPressed = Color(0xFF47474F),
    utilContent = Color(0xFFC9CBD1),
    operatorKey = Color(0xFF4B3018),
    operatorKeyPressed = Color(0xFF603E20),
    operatorContent = Color(0xFFFFC38F),
    equalKey = ZenKitColors.DarkAccent,
    equalKeyPressed = Color(0xFFE9822D),
    equalContent = Color(0xFF231300),
    accent = ZenKitColors.DarkAccent,
    onAccent = Color(0xFF231300),
    accentSoft = Color(0xFF4A3019),
    onAccentSoft = Color(0xFFFFC38F),
    mutedText = Color(0xFFB2B3B9),
    faintText = Color(0xFF87888E),
    error = Color(0xFFFF8A80),
    errorSoft = Color(0xFF4A1F1C),
    success = Color(0xFF7ADFA8),
    successSoft = Color(0xFF1D3A2A),
    outline = Color(0xFF4A4B52),
    scrim = Color(0x99000000),
)

val LocalCalcColors = staticCompositionLocalOf { LightCalcColors }

val CalcShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp),
)

private val BaseTypography = Typography()

private fun tabular(style: androidx.compose.ui.text.TextStyle) =
    style.copy(fontFeatureSettings = "tnum")

private val CalcTypography = Typography(
    displayLarge = tabular(BaseTypography.displayLarge).copy(fontWeight = FontWeight.SemiBold),
    displayMedium = tabular(BaseTypography.displayMedium).copy(fontWeight = FontWeight.SemiBold),
    displaySmall = tabular(BaseTypography.displaySmall).copy(fontWeight = FontWeight.SemiBold),
    headlineLarge = tabular(BaseTypography.headlineLarge).copy(fontWeight = FontWeight.SemiBold),
    headlineMedium = tabular(BaseTypography.headlineMedium).copy(fontWeight = FontWeight.SemiBold),
    headlineSmall = tabular(BaseTypography.headlineSmall).copy(fontWeight = FontWeight.SemiBold),
    titleLarge = tabular(BaseTypography.titleLarge).copy(fontWeight = FontWeight.SemiBold),
    titleMedium = tabular(BaseTypography.titleMedium).copy(fontWeight = FontWeight.Medium),
    titleSmall = tabular(BaseTypography.titleSmall).copy(fontWeight = FontWeight.Medium),
    bodyLarge = tabular(BaseTypography.bodyLarge),
    bodyMedium = tabular(BaseTypography.bodyMedium),
    bodySmall = tabular(BaseTypography.bodySmall),
    labelLarge = tabular(BaseTypography.labelLarge),
    labelMedium = tabular(BaseTypography.labelMedium),
    labelSmall = tabular(BaseTypography.labelSmall),
)

private fun calcColorScheme(c: CalcColors) = if (c.isDark) {
    darkColorScheme(
        primary = c.accent,
        onPrimary = c.onAccent,
        primaryContainer = c.accentSoft,
        onPrimaryContainer = c.onAccentSoft,
        secondary = c.mutedText,
        onSecondary = c.background,
        secondaryContainer = c.functionKey,
        onSecondaryContainer = c.functionContent,
        tertiary = c.success,
        onTertiary = c.background,
        tertiaryContainer = c.successSoft,
        onTertiaryContainer = c.success,
        background = c.background,
        onBackground = c.digitContent,
        surface = c.card,
        onSurface = c.digitContent,
        surfaceVariant = c.functionKey,
        onSurfaceVariant = c.functionContent,
        surfaceContainerLowest = c.background,
        surfaceContainerLow = c.cardAlt,
        surfaceContainer = c.card,
        surfaceContainerHigh = c.cardAlt,
        surfaceContainerHighest = c.functionKey,
        outline = c.outline,
        outlineVariant = c.divider,
        error = c.error,
        onError = Color(0xFF3B0906),
        errorContainer = c.errorSoft,
        onErrorContainer = c.error,
        scrim = c.scrim,
        inverseSurface = c.digitContent,
        inverseOnSurface = c.background,
    )
} else {
    lightColorScheme(
        primary = c.accent,
        onPrimary = c.onAccent,
        primaryContainer = c.accentSoft,
        onPrimaryContainer = c.onAccentSoft,
        secondary = c.mutedText,
        onSecondary = c.card,
        secondaryContainer = c.functionKey,
        onSecondaryContainer = c.functionContent,
        tertiary = c.success,
        onTertiary = c.card,
        tertiaryContainer = c.successSoft,
        onTertiaryContainer = c.success,
        background = c.background,
        onBackground = c.digitContent,
        surface = c.card,
        onSurface = c.digitContent,
        surfaceVariant = c.functionKey,
        onSurfaceVariant = c.functionContent,
        surfaceContainerLowest = c.background,
        surfaceContainerLow = c.cardAlt,
        surfaceContainer = c.card,
        surfaceContainerHigh = c.cardAlt,
        surfaceContainerHighest = c.functionKey,
        outline = c.outline,
        outlineVariant = c.divider,
        error = c.error,
        onError = Color.White,
        errorContainer = c.errorSoft,
        onErrorContainer = c.error,
        scrim = c.scrim,
        inverseSurface = c.digitContent,
        inverseOnSurface = c.card,
    )
}

@Composable
fun CalculatorTheme(
    darkTheme: Boolean = false,
    content: @Composable () -> Unit,
) {
    val colors = if (darkTheme) DarkCalcColors else LightCalcColors
    CompositionLocalProvider(LocalCalcColors provides colors) {
        MaterialTheme(
            colorScheme = calcColorScheme(colors),
            typography = CalcTypography,
            shapes = CalcShapes,
            content = content,
        )
    }
}
