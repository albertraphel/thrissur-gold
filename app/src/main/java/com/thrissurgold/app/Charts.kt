package com.thrissurgold.app

import androidx.compose.foundation.Canvas
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.max
import kotlin.math.min

val GoldLine = Color(0xFFB8860B)
val UpGreen = Color(0xFF2E7D32)
val DownRed = Color(0xFFC62828)

/**
 * Line chart drawn with Canvas (no chart library needed).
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
    val axis = TextStyle(fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    val grid = MaterialTheme.colorScheme.outlineVariant
    val dash = PathEffect.dashPathEffect(floatArrayOf(14f, 10f))

    Canvas(modifier) {
        if (values.size < 2) return@Canvas
        val total = values.size + forecast.size
        var lo = values.min()
        var hi = values.max()
        forecast.forEach { lo = min(lo, it.low); hi = max(hi, it.high) }
        levels.forEach { lo = min(lo, it.value); hi = max(hi, it.value) }
        val pad = (hi - lo).coerceAtLeast(1.0) * 0.08
        lo -= pad; hi += pad

        val left = 56.dp.toPx()
        val right = 6.dp.toPx()
        val top = 8.dp.toPx()
        val bottom = 22.dp.toPx()
        val w = size.width - left - right
        val h = size.height - top - bottom
        fun x(i: Int) = left + w * i / (total - 1).coerceAtLeast(1)
        fun y(v: Double) = (top + h * (1 - (v - lo) / (hi - lo))).toFloat()

        // grid + y labels
        for (k in 0..4) {
            val v = lo + (hi - lo) * k / 4
            val yy = y(v)
            drawLine(grid, Offset(left, yy), Offset(size.width - right, yy), strokeWidth = 1f)
            val t = measurer.measure("%,.0f".format(v), axis)
            drawText(t, topLeft = Offset(left - t.size.width - 6.dp.toPx(), yy - t.size.height / 2f))
        }
        // x labels
        val idx = listOf(0, total / 3, 2 * total / 3, total - 1).distinct()
        for (i in idx) {
            val text = if (i < values.size) labels.getOrElse(i) { "" } else "+${i - values.size + 1}d"
            val t = measurer.measure(text, axis)
            val tx = (x(i) - t.size.width / 2f).coerceIn(0f, size.width - t.size.width)
            drawText(t, topLeft = Offset(tx, size.height - t.size.height))
        }

        // support / resistance
        for (l in levels) {
            val c = when (l.kind) { 1 -> DownRed; -1 -> UpGreen; else -> Color.Gray }
            val yy = y(l.value)
            drawLine(c, Offset(left, yy), Offset(size.width - right, yy), strokeWidth = 2f, pathEffect = dash)
            val t = measurer.measure("${l.name} %,.0f".format(l.value), TextStyle(fontSize = 10.sp, color = c))
            drawText(t, topLeft = Offset(size.width - right - t.size.width - 4.dp.toPx(), yy - t.size.height))
        }

        // forecast band + dashed line
        if (forecast.isNotEmpty()) {
            val n = values.size
            val band = Path().apply {
                moveTo(x(n - 1), y(values.last()))
                forecast.forEachIndexed { i, f -> lineTo(x(n + i), y(f.high)) }
                for (i in forecast.indices.reversed()) lineTo(x(n + i), y(forecast[i].low))
                close()
            }
            drawPath(band, GoldLine.copy(alpha = 0.18f))
            val fl = Path().apply {
                moveTo(x(n - 1), y(values.last()))
                forecast.forEachIndexed { i, f -> lineTo(x(n + i), y(f.value)) }
            }
            drawPath(fl, Color(0xFF1565C0), style = Stroke(width = 4f, pathEffect = dash))
        }

        // history line
        val path = Path().apply {
            values.forEachIndexed { i, v -> if (i == 0) moveTo(x(i), y(v)) else lineTo(x(i), y(v)) }
        }
        drawPath(path, GoldLine, style = Stroke(width = 5f))
        drawCircle(GoldLine, 6f, Offset(x(values.size - 1), y(values.last())))
    }
}
