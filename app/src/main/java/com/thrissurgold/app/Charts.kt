package com.thrissurgold.app

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

val GoldLine = Color(0xFFB8860B)
val UpGreen = Color(0xFF2E7D32)
val DownRed = Color(0xFFC62828)
val ForecastBlue = Color(0xFF1565C0)
private val AxisGrey = Color(0xFF6B6B6B)
private val GridGrey = Color(0xFFE8E0CC)

/**
 * Line chart drawn with Canvas. Touch or drag on it to read the price of a day.
 * [labels] describe [values]; forecast points get "+Nd" labels.
 */
@Composable
fun PriceChart(
    values: List<Double>,
    labels: List<String>,
    modifier: Modifier = Modifier,
    forecast: List<Forecast> = emptyList(),
    levels: List<Level> = emptyList(),
) {
    val measurer = rememberTextMeasurer()
    val axis = TextStyle(fontSize = 11.sp, color = AxisGrey)
    val dash = PathEffect.dashPathEffect(floatArrayOf(14f, 10f))
    val density = LocalDensity.current
    val leftPx = with(density) { 52.dp.toPx() }
    val rightPx = with(density) { 8.dp.toPx() }
    val total = values.size + forecast.size
    var selected by remember(values, forecast) { mutableStateOf<Int?>(null) }

    fun indexAt(xPx: Float, widthPx: Float): Int {
        val w = widthPx - leftPx - rightPx
        return (((xPx - leftPx) / w) * (total - 1)).roundToInt().coerceIn(0, total - 1)
    }

    Canvas(
        modifier
            .pointerInput(total) { detectTapGestures { selected = indexAt(it.x, size.width.toFloat()) } }
            .pointerInput(total) {
                detectHorizontalDragGestures { change, _ -> selected = indexAt(change.position.x, size.width.toFloat()) }
            },
    ) {
        if (values.size < 2) return@Canvas
        var lo = values.min()
        var hi = values.max()
        forecast.forEach { lo = min(lo, it.low); hi = max(hi, it.high) }
        levels.forEach { lo = min(lo, it.value); hi = max(hi, it.value) }
        val pad = (hi - lo).coerceAtLeast(1.0) * 0.08
        lo -= pad; hi += pad

        val top = 10.dp.toPx()
        val bottom = 24.dp.toPx()
        val w = size.width - leftPx - rightPx
        val h = size.height - top - bottom
        fun x(i: Int) = leftPx + w * i / (total - 1).coerceAtLeast(1)
        fun y(v: Double) = (top + h * (1 - (v - lo) / (hi - lo))).toFloat()

        for (k in 0..4) {
            val v = lo + (hi - lo) * k / 4
            val yy = y(v)
            drawLine(GridGrey, Offset(leftPx, yy), Offset(size.width - rightPx, yy), strokeWidth = 1f)
            val t = measurer.measure("%,.0f".format(v), axis)
            drawText(t, topLeft = Offset(leftPx - t.size.width - 6.dp.toPx(), yy - t.size.height / 2f))
        }
        for (i in listOf(0, total / 3, 2 * total / 3, total - 1).distinct()) {
            val text = if (i < values.size) labels.getOrElse(i) { "" } else "+${i - values.size + 1}d"
            val t = measurer.measure(text, axis)
            val tx = (x(i) - t.size.width / 2f).coerceIn(0f, size.width - t.size.width)
            drawText(t, topLeft = Offset(tx, size.height - t.size.height))
        }

        for (l in levels) {
            val c = when (l.kind) { 1 -> DownRed; -1 -> UpGreen; else -> Color.Gray }
            if (l.kind == 0) continue
            val yy = y(l.value)
            drawLine(c, Offset(leftPx, yy), Offset(size.width - rightPx, yy), strokeWidth = 3f, pathEffect = dash)
            val t = measurer.measure("${l.name} %,.0f".format(l.value), TextStyle(fontSize = 11.sp, color = c, fontWeight = FontWeight.Bold))
            drawText(t, topLeft = Offset(size.width - rightPx - t.size.width - 4.dp.toPx(), yy - t.size.height))
        }

        // soft fill under the price line
        val line = Path().apply {
            values.forEachIndexed { i, v -> if (i == 0) moveTo(x(i), y(v)) else lineTo(x(i), y(v)) }
        }
        val area = Path().apply {
            addPath(line)
            lineTo(x(values.size - 1), top + h)
            lineTo(x(0), top + h)
            close()
        }
        drawPath(area, Brush.verticalGradient(listOf(GoldLine.copy(alpha = 0.30f), GoldLine.copy(alpha = 0.02f)), startY = top, endY = top + h))

        if (forecast.isNotEmpty()) {
            val n = values.size
            val band = Path().apply {
                moveTo(x(n - 1), y(values.last()))
                forecast.forEachIndexed { i, f -> lineTo(x(n + i), y(f.high)) }
                for (i in forecast.indices.reversed()) lineTo(x(n + i), y(forecast[i].low))
                close()
            }
            drawPath(band, ForecastBlue.copy(alpha = 0.14f))
            val fl = Path().apply {
                moveTo(x(n - 1), y(values.last()))
                forecast.forEachIndexed { i, f -> lineTo(x(n + i), y(f.value)) }
            }
            drawPath(fl, ForecastBlue, style = Stroke(width = 6f, pathEffect = dash))
        }

        drawPath(line, GoldLine, style = Stroke(width = 6f))
        drawCircle(GoldLine, 8f, Offset(x(values.size - 1), y(values.last())))

        // touch readout
        selected?.let { i ->
            val isFc = i >= values.size
            val v = if (isFc) forecast[i - values.size].value else values[i]
            val label = if (isFc) "+${i - values.size + 1} day" else labels.getOrElse(i) { "" }
            val c = if (isFc) ForecastBlue else GoldLine
            drawLine(c, Offset(x(i), top), Offset(x(i), top + h), strokeWidth = 2f)
            drawCircle(Color.White, 11f, Offset(x(i), y(v)))
            drawCircle(c, 8f, Offset(x(i), y(v)))
            val t = measurer.measure("$label  ₹%,.0f".format(v), TextStyle(fontSize = 13.sp, color = Color.White, fontWeight = FontWeight.Bold))
            val bw = t.size.width + 20.dp.toPx()
            val bh = t.size.height + 10.dp.toPx()
            val bx = (x(i) - bw / 2).coerceIn(leftPx, size.width - bw)
            drawRoundRect(c, Offset(bx, top), Size(bw, bh), CornerRadius(10.dp.toPx()))
            drawText(t, topLeft = Offset(bx + 10.dp.toPx(), top + 5.dp.toPx()))
        }
    }
}
