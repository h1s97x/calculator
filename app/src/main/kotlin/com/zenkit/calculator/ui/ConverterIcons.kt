package com.zenkit.calculator.ui

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import kotlin.math.cos
import kotlin.math.sin

private val IconBlue = Color(0xFF3B82F6)
private val IconBlueDeep = Color(0xFF1D4ED8)
private val IconBlueSoft = Color(0xFF93C5FD)
private val IconGreen = Color(0xFF22C55E)
private val IconGreenSoft = Color(0xFF86EFAC)
private val IconGreenDeep = Color(0xFF16A34A)
private val IconOrange = Color(0xFFF97316)

/**
 * 换算列表用的自绘 Canvas 彩色图标：按分组配色（汇率 / 房贷 / 进制为蓝色系，
 * 长度 / 面积 / 体积 / 重量 / 数据存储为绿色系，
 * 温度 / 速度 / 压强 / 功率 / 时间 / 能量 / 角度 / 频率为橙色系）。
 */
@Composable
internal fun ConverterIcon(page: ConverterPage, modifier: Modifier = Modifier) {
    val measurer = rememberTextMeasurer()
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        when (page) {
            ConverterPage.EXCHANGE -> drawExchangeIcon(measurer, w, h)
            ConverterPage.MORTGAGE -> drawMortgageIcon(w, h)
            ConverterPage.LENGTH -> drawLengthIcon(w, h)
            ConverterPage.AREA -> drawAreaIcon(w, h)
            ConverterPage.VOLUME -> drawVolumeIcon(w, h)
            ConverterPage.WEIGHT -> drawWeightIcon(measurer, w, h)
            ConverterPage.TEMPERATURE -> drawTemperatureIcon(w, h)
            ConverterPage.SPEED -> drawSpeedIcon(w, h)
            ConverterPage.PRESSURE -> drawPressureIcon(w, h)
            ConverterPage.POWER -> drawPowerIcon(w, h)
            ConverterPage.TIME -> drawTimeIcon(w, h)
            ConverterPage.DATA -> drawDataIcon(w, h)
            ConverterPage.ENERGY -> drawEnergyIcon(w, h)
            ConverterPage.ANGLE -> drawAngleIcon(w, h)
            ConverterPage.FREQUENCY -> drawFrequencyIcon(w, h)
            ConverterPage.RADIX -> drawRadixIcon(measurer, w, h)
        }
    }
}

private fun DrawScope.drawLabel(
    measurer: TextMeasurer,
    text: String,
    center: Offset,
    color: Color,
    fontSize: TextUnit,
) {
    val layout = measurer.measure(
        text = AnnotatedString(text),
        style = TextStyle(
            color = color,
            fontSize = fontSize,
            fontWeight = FontWeight.Bold,
        ),
    )
    drawText(
        textLayoutResult = layout,
        topLeft = Offset(center.x - layout.size.width / 2f, center.y - layout.size.height / 2f),
    )
}

/** 汇率：蓝色 $ 硬币，右下角带深蓝 ¥ 圆徽标。 */
private fun DrawScope.drawExchangeIcon(measurer: TextMeasurer, w: Float, h: Float) {
    val mainCenter = Offset(w * 0.42f, h * 0.44f)
    drawCircle(IconBlue, radius = w * 0.32f, center = mainCenter)
    drawLabel(measurer, "$", mainCenter, Color.White, 15.sp)
    val badgeCenter = Offset(w * 0.74f, h * 0.74f)
    drawCircle(IconBlueDeep, radius = w * 0.21f, center = badgeCenter)
    drawLabel(measurer, "¥", badgeCenter, Color.White, 10.sp)
}

/** 房贷：蓝色小房子（屋顶 + 房身 + 门）。 */
private fun DrawScope.drawMortgageIcon(w: Float, h: Float) {
    val roof = Path().apply {
        moveTo(w * 0.5f, h * 0.1f)
        lineTo(w * 0.92f, h * 0.46f)
        lineTo(w * 0.08f, h * 0.46f)
        close()
    }
    drawPath(roof, IconBlue)
    drawRoundRect(
        color = IconBlue,
        topLeft = Offset(w * 0.22f, h * 0.44f),
        size = Size(w * 0.56f, h * 0.46f),
        cornerRadius = CornerRadius(w * 0.07f, w * 0.07f),
    )
    drawRoundRect(
        color = Color(0xFFEFF6FF),
        topLeft = Offset(w * 0.43f, h * 0.6f),
        size = Size(w * 0.14f, h * 0.3f),
        cornerRadius = CornerRadius(w * 0.03f, w * 0.03f),
    )
}

/** 长度：带白色刻度的绿色尺子。 */
private fun DrawScope.drawLengthIcon(w: Float, h: Float) {
    val topLeft = Offset(w * 0.06f, h * 0.3f)
    val rectSize = Size(w * 0.88f, h * 0.4f)
    val corner = CornerRadius(w * 0.08f, w * 0.08f)
    drawRoundRect(IconGreenSoft, topLeft = topLeft, size = rectSize, cornerRadius = corner)
    drawRoundRect(IconGreen, topLeft = topLeft, size = rectSize, cornerRadius = corner, style = Stroke(w * 0.055f))
    listOf(0.22f, 0.36f, 0.5f, 0.64f, 0.78f).forEachIndexed { index, x ->
        val tick = if (index % 2 == 0) h * 0.2f else h * 0.13f
        val startY = h * 0.34f
        drawLine(
            color = IconGreenDeep,
            start = Offset(w * x, startY),
            end = Offset(w * x, startY + tick),
            strokeWidth = w * 0.045f,
            cap = StrokeCap.Round,
        )
    }
}

/** 面积：绿色方框，右上角加深绿色角标。 */
private fun DrawScope.drawAreaIcon(w: Float, h: Float) {
    drawRect(
        color = IconGreen,
        topLeft = Offset(w * 0.12f, h * 0.26f),
        size = Size(w * 0.52f, h * 0.52f),
        style = Stroke(w * 0.07f),
    )
    val cornerX = w * 0.86f
    val cornerY = h * 0.16f
    drawLine(
        color = IconGreenDeep,
        start = Offset(cornerX - w * 0.24f, cornerY),
        end = Offset(cornerX, cornerY),
        strokeWidth = w * 0.085f,
        cap = StrokeCap.Round,
    )
    drawLine(
        color = IconGreenDeep,
        start = Offset(cornerX, cornerY),
        end = Offset(cornerX, cornerY + h * 0.24f),
        strokeWidth = w * 0.085f,
        cap = StrokeCap.Round,
    )
}

/** 体积：浅绿顶面 + 中绿左侧面 + 深绿右侧面的立方体。 */
private fun DrawScope.drawVolumeIcon(w: Float, h: Float) {
    val top = Path().apply {
        moveTo(w * 0.5f, h * 0.08f)
        lineTo(w * 0.88f, h * 0.28f)
        lineTo(w * 0.5f, h * 0.48f)
        lineTo(w * 0.12f, h * 0.28f)
        close()
    }
    val left = Path().apply {
        moveTo(w * 0.12f, h * 0.28f)
        lineTo(w * 0.5f, h * 0.48f)
        lineTo(w * 0.5f, h * 0.92f)
        lineTo(w * 0.12f, h * 0.72f)
        close()
    }
    val right = Path().apply {
        moveTo(w * 0.88f, h * 0.28f)
        lineTo(w * 0.5f, h * 0.48f)
        lineTo(w * 0.5f, h * 0.92f)
        lineTo(w * 0.88f, h * 0.72f)
        close()
    }
    drawPath(left, IconGreen)
    drawPath(right, IconGreenDeep)
    drawPath(top, IconGreenSoft)
}

/** 重量：绿色砝码，带提环与「KG」字样。 */
private fun DrawScope.drawWeightIcon(measurer: TextMeasurer, w: Float, h: Float) {
    drawArc(
        color = IconGreen,
        startAngle = 180f,
        sweepAngle = 180f,
        useCenter = false,
        topLeft = Offset(w * 0.36f, h * 0.06f),
        size = Size(w * 0.28f, h * 0.26f),
        style = Stroke(w * 0.065f, cap = StrokeCap.Round),
    )
    val body = Path().apply {
        moveTo(w * 0.3f, h * 0.36f)
        lineTo(w * 0.7f, h * 0.36f)
        lineTo(w * 0.86f, h * 0.86f)
        lineTo(w * 0.14f, h * 0.86f)
        close()
    }
    drawPath(body, IconGreen)
    drawLabel(measurer, "KG", Offset(w * 0.5f, h * 0.62f), Color.White, 9.sp)
}

/** 温度：橙色温度计（管 + 球 + 刻度）。 */
private fun DrawScope.drawTemperatureIcon(w: Float, h: Float) {
    drawRoundRect(
        color = IconOrange,
        topLeft = Offset(w * 0.36f, h * 0.08f),
        size = Size(w * 0.28f, h * 0.56f),
        cornerRadius = CornerRadius(w * 0.14f, w * 0.14f),
        style = Stroke(w * 0.06f),
    )
    drawCircle(IconOrange, radius = w * 0.19f, center = Offset(w * 0.5f, h * 0.74f))
    drawLine(
        color = IconOrange,
        start = Offset(w * 0.5f, h * 0.3f),
        end = Offset(w * 0.5f, h * 0.66f),
        strokeWidth = w * 0.075f,
        cap = StrokeCap.Round,
    )
    drawCircle(Color.White, radius = w * 0.055f, center = Offset(w * 0.5f, h * 0.74f))
    listOf(0.24f, 0.36f, 0.48f).forEach { y ->
        drawLine(
            color = IconOrange.copy(alpha = 0.8f),
            start = Offset(w * 0.7f, h * y),
            end = Offset(w * 0.82f, h * y),
            strokeWidth = w * 0.04f,
            cap = StrokeCap.Round,
        )
    }
}

/** 速度：橙色半圆表盘 + 刻度 + 指针。 */
private fun DrawScope.drawSpeedIcon(w: Float, h: Float) {
    val cx = w * 0.5f
    val cy = h * 0.62f
    val r = w * 0.34f
    drawArc(
        color = IconOrange,
        startAngle = 180f,
        sweepAngle = 180f,
        useCenter = false,
        topLeft = Offset(cx - r, cy - r),
        size = Size(r * 2, r * 2),
        style = Stroke(w * 0.075f, cap = StrokeCap.Round),
    )
    listOf(200f, 240f, 270f, 300f, 340f).forEach { deg ->
        val rad = Math.toRadians(deg.toDouble())
        val cosV = cos(rad).toFloat()
        val sinV = sin(rad).toFloat()
        drawLine(
            color = IconOrange.copy(alpha = 0.9f),
            start = Offset(cx + (r - w * 0.1f) * cosV, cy + (r - w * 0.1f) * sinV),
            end = Offset(cx + (r - w * 0.02f) * cosV, cy + (r - w * 0.02f) * sinV),
            strokeWidth = w * 0.035f,
            cap = StrokeCap.Round,
        )
    }
    drawLine(
        color = IconOrange,
        start = Offset(cx, cy),
        end = Offset(cx + r * 0.62f, cy - r * 0.5f),
        strokeWidth = w * 0.07f,
        cap = StrokeCap.Round,
    )
    drawCircle(IconOrange, radius = w * 0.075f, center = Offset(cx, cy))
}

/** 压强：橙色圆形压力表（整圈表盘 + 刻度 + 指针）。 */
private fun DrawScope.drawPressureIcon(w: Float, h: Float) {
    val center = Offset(w * 0.5f, h * 0.52f)
    val r = w * 0.36f
    drawCircle(IconOrange, radius = r, center = center, style = Stroke(w * 0.07f))
    listOf(45f, 135f, 225f, 315f).forEach { deg ->
        val rad = Math.toRadians(deg.toDouble())
        val cosV = cos(rad).toFloat()
        val sinV = sin(rad).toFloat()
        drawLine(
            color = IconOrange.copy(alpha = 0.9f),
            start = Offset(center.x + (r - w * 0.11f) * cosV, center.y + (r - w * 0.11f) * sinV),
            end = Offset(center.x + (r - w * 0.02f) * cosV, center.y + (r - w * 0.02f) * sinV),
            strokeWidth = w * 0.035f,
            cap = StrokeCap.Round,
        )
    }
    drawLine(
        color = IconOrange,
        start = center,
        end = Offset(center.x + r * 0.55f, center.y - r * 0.45f),
        strokeWidth = w * 0.07f,
        cap = StrokeCap.Round,
    )
    drawCircle(IconOrange, radius = w * 0.075f, center = center)
}

/** 功率：橙色圆底白色闪电。 */
private fun DrawScope.drawPowerIcon(w: Float, h: Float) {
    drawCircle(IconOrange, radius = w * 0.4f, center = Offset(w * 0.5f, h * 0.5f))
    val bolt = Path().apply {
        moveTo(w * 0.56f, h * 0.16f)
        lineTo(w * 0.3f, h * 0.54f)
        lineTo(w * 0.46f, h * 0.54f)
        lineTo(w * 0.4f, h * 0.86f)
        lineTo(w * 0.7f, h * 0.44f)
        lineTo(w * 0.53f, h * 0.44f)
        close()
    }
    drawPath(bolt, Color.White)
}

/** 时间：橙色时钟（圆环 + 时针分针）。 */
private fun DrawScope.drawTimeIcon(w: Float, h: Float) {
    val center = Offset(w * 0.5f, h * 0.5f)
    val r = w * 0.36f
    drawCircle(IconOrange, radius = r, center = center, style = Stroke(w * 0.07f))
    drawLine(
        color = IconOrange,
        start = center,
        end = Offset(center.x, center.y - r * 0.55f),
        strokeWidth = w * 0.07f,
        cap = StrokeCap.Round,
    )
    drawLine(
        color = IconOrange,
        start = center,
        end = Offset(center.x + r * 0.42f, center.y + r * 0.12f),
        strokeWidth = w * 0.07f,
        cap = StrokeCap.Round,
    )
    drawCircle(IconOrange, radius = w * 0.055f, center = center)
}

/** 数据存储：绿色三层存储条（每层右侧带白色指示点）。 */
private fun DrawScope.drawDataIcon(w: Float, h: Float) {
    listOf(0.14f, 0.4f, 0.66f).forEach { top ->
        drawRoundRect(
            color = IconGreen,
            topLeft = Offset(w * 0.12f, h * top),
            size = Size(w * 0.76f, h * 0.22f),
            cornerRadius = CornerRadius(w * 0.08f, w * 0.08f),
        )
        drawCircle(
            color = Color.White,
            radius = w * 0.04f,
            center = Offset(w * 0.74f, h * (top + 0.11f)),
        )
    }
}

/** 能量：橙色电池（电极 + 外框 + 内部闪电）。 */
private fun DrawScope.drawEnergyIcon(w: Float, h: Float) {
    drawRoundRect(
        color = IconOrange,
        topLeft = Offset(w * 0.14f, h * 0.26f),
        size = Size(w * 0.68f, h * 0.52f),
        cornerRadius = CornerRadius(w * 0.1f, w * 0.1f),
        style = Stroke(w * 0.065f),
    )
    drawRoundRect(
        color = IconOrange,
        topLeft = Offset(w * 0.82f, h * 0.42f),
        size = Size(w * 0.08f, h * 0.2f),
        cornerRadius = CornerRadius(w * 0.04f, w * 0.04f),
    )
    val bolt = Path().apply {
        moveTo(w * 0.54f, h * 0.32f)
        lineTo(w * 0.34f, h * 0.55f)
        lineTo(w * 0.48f, h * 0.55f)
        lineTo(w * 0.44f, h * 0.72f)
        lineTo(w * 0.66f, h * 0.47f)
        lineTo(w * 0.51f, h * 0.47f)
        close()
    }
    drawPath(bolt, IconOrange)
}

/** 角度：橙色顶点射线与夹角圆弧。 */
private fun DrawScope.drawAngleIcon(w: Float, h: Float) {
    val vertex = Offset(w * 0.16f, h * 0.82f)
    drawLine(
        color = IconOrange,
        start = vertex,
        end = Offset(w * 0.86f, h * 0.82f),
        strokeWidth = w * 0.065f,
        cap = StrokeCap.Round,
    )
    drawLine(
        color = IconOrange,
        start = vertex,
        end = Offset(w * 0.74f, h * 0.16f),
        strokeWidth = w * 0.065f,
        cap = StrokeCap.Round,
    )
    drawArc(
        color = IconOrange.copy(alpha = 0.75f),
        startAngle = 311f,
        sweepAngle = 49f,
        useCenter = false,
        topLeft = Offset(vertex.x - w * 0.46f, vertex.y - h * 0.46f),
        size = Size(w * 0.46f * 2f, h * 0.46f * 2f),
        style = Stroke(w * 0.05f, cap = StrokeCap.Round),
    )
}

/** 频率：橙色正弦波形。 */
private fun DrawScope.drawFrequencyIcon(w: Float, h: Float) {
    val path = Path()
    val steps = 32
    for (i in 0..steps) {
        val x = i.toFloat() / steps
        val y = 0.5f + 0.3f * sin(x * Math.PI * 4).toFloat()
        if (i == 0) path.moveTo(w * x, h * y) else path.lineTo(w * x, h * y)
    }
    drawPath(
        path = path,
        color = IconOrange,
        style = Stroke(w * 0.075f, cap = StrokeCap.Round),
    )
}

/** 进制：蓝色纸张（右上角折角），中间写「01」。 */
private fun DrawScope.drawRadixIcon(measurer: TextMeasurer, w: Float, h: Float) {
    drawRoundRect(
        color = IconBlue,
        topLeft = Offset(w * 0.16f, h * 0.1f),
        size = Size(w * 0.68f, h * 0.8f),
        cornerRadius = CornerRadius(w * 0.12f, w * 0.12f),
    )
    val fold = Path().apply {
        moveTo(w * 0.68f, h * 0.1f)
        lineTo(w * 0.84f, h * 0.26f)
        lineTo(w * 0.68f, h * 0.26f)
        close()
    }
    drawPath(fold, IconBlueSoft)
    drawLabel(measurer, "01", Offset(w * 0.48f, h * 0.6f), Color.White, 14.sp)
}
