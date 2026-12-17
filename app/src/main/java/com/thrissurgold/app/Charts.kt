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
import androidx.compose.ui.graphics.drawscope.clipRect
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
val GoldBright = Color(0xFFF5C542)
val UpGreen = Color(0xFF2E7D32)
val DownRed = Color(0xFFC62828)
val ForecastBlue = Color(0xFF5B8DEF)

// TradingView-like dark palette
val ChartBg = Color(0xFF131722)
val ChartGrid = Color(0xFF2A2E39)
val ChartText = Color(0xFFB2B5BE)
val CandleUp = Color(0xFF26A69A)
val CandleDown = Color(0xFFEF5350)
val TrendBlue = Color(0xFF2962FF)
val AvgOrange = Color(0xFFFF9800)

/**
 * TradingView-style chart drawn with Canvas: candles or line, regression trend channel, 20-day average,
 * support/resistance, 7-day forecast and a last-price tag. Touch or drag to read a day's price.
 */
@Composable
fun PriceChart(
    candles: List<Candle>,
    modifier: Modifier = Modifier,
    candleStyle: Boolean = true,
    forecast: List<Forecast> = emptyList(),
    levels: List<Level> = emptyList(),
    showTrend: Boolean = false,
    showAverage: Boolean = false,
) {
    val ml = LocalMl.current
    val measurer = rememberTextMeasurer()
    val axis = TextStyle(fontSize = 11.sp, color = ChartText)
    val dash = PathEffect.dashPathEffect(floatArrayOf(14f, 10f))
    val density = LocalDensity.current
    val leftPx = with(density) { 8.dp.toPx() }
    val rightPx = with(density) { 62.dp.toPx() }
    val total = candles.size + forecast.size
    var selected by remember(candles, forecast) { mutableStateOf<Int?>(null) }

    fun indexAt(xPx: Float, widthPx: Float): Int {
        val w = widthPx - leftPx - rightPx
        return (((xPx - leftPx) / w) * total - 0.5f).roundToInt().coerceIn(0, total - 1)
    }

    Canvas(
        modifier
            .pointerInput(total) { detectTapGestures { selected = indexAt(it.x, size.width.toFloat()) } }
            .pointerInput(total) {
                detectHorizontalDragGestures { change, _ -> selected = indexAt(change.position.x, size.width.toFloat()) }
            },
    ) {
        if (candles.size < 2) return@Canvas
        val closes = candles.map { it.close }
        val n = candles.size
        val trend = if (showTrend) Analytics.trendline(closes) else null

        var lo = candles.minOf { it.low }
        var hi = candles.maxOf { it.high }
        forecast.forEach { lo = min(lo, it.low); hi = max(hi, it.high) }
        levels.forEach { if (it.kind != 0) { lo = min(lo, it.value); hi = max(hi, it.value) } }
        val pad = (hi - lo).coerceAtLeast(1.0) * 0.08
        lo -= pad; hi += pad

        val top = 10.dp.toPx()
        val bottom = 24.dp.toPx()
        val w = size.width - leftPx - rightPx
        val h = size.height - top - bottom
        fun x(i: Int) = leftPx + w * (i + 0.5f) / total
        fun y(v: Double) = (top + h * (1 - (v - lo) / (hi - lo))).toFloat()
        val plotRight = size.width - rightPx

        // grid + price scale on the right
        for (k in 0..4) {
            val v = lo + (hi - lo) * k / 4
            val yy = y(v)
            drawLine(ChartGrid, Offset(leftPx, yy), Offset(plotRight, yy), strokeWidth = 1f)
            val t = measurer.measure("%,.0f".format(v), axis)
            drawText(t, topLeft = Offset(plotRight + 8.dp.toPx(), yy - t.size.height / 2f))
        }
        for (i in listOf(0, total / 3, 2 * total / 3, total - 1).distinct()) {
            val text = if (i < n) candles[i].label else if (ml) "+${i - n + 1} ദി." else "+${i - n + 1}d"
            val t = measurer.measure(text, axis)
            val tx = (x(i) - t.size.width / 2f).coerceIn(0f, plotRight - t.size.width)
            drawText(t, topLeft = Offset(tx, size.height - t.size.height))
        }

        clipRect(left = 0f, top = top, right = plotRight, bottom = top + h) {
            // support / resistance lines
            for (l in levels) {
                if (l.kind == 0) continue
                val c = if (l.kind > 0) CandleDown else CandleUp
                val yy = y(l.value)
                drawLine(c.copy(alpha = 0.9f), Offset(leftPx, yy), Offset(plotRight, yy), strokeWidth = 3f, pathEffect = dash)
                val t = measurer.measure(
                    (if (l.kind > 0) (if (ml) "റെസിസ്റ്റൻസ് " else "Resistance ") else (if (ml) "സപ്പോർട്ട് " else "Support ")) + "%,.0f".format(l.value),
                    TextStyle(fontSize = 11.sp, color = c, fontWeight = FontWeight.Bold),
                )
                drawText(t, topLeft = Offset(leftPx + 6.dp.toPx(), yy - t.size.height - 1.dp.toPx()))
            }

            // trendline with channel (extends into the forecast area)
            if (trend != null) {
                val k = 1.5 * trend.sigma
                val last = total - 1
                val band = Path().apply {
                    moveTo(x(0), y(trend.at(0.0) + k))
                    lineTo(x(last), y(trend.at(last.toDouble()) + k))
                    lineTo(x(last), y(trend.at(last.toDouble()) - k))
                    lineTo(x(0), y(trend.at(0.0) - k))
                    close()
                }
                drawPath(band, TrendBlue.copy(alpha = 0.10f))
                for (off in listOf(k, -k)) {
                    drawLine(TrendBlue.copy(alpha = 0.7f), Offset(x(0), y(trend.at(0.0) + off)),
                        Offset(x(last), y(trend.at(last.toDouble()) + off)), strokeWidth = 2f, pathEffect = dash)
                }
                drawLine(TrendBlue, Offset(x(0), y(trend.at(0.0))), Offset(x(last), y(trend.at(last.toDouble()))), strokeWidth = 4f)
            }

            // forecast band + dotted line
            if (forecast.isNotEmpty()) {
                val band = Path().apply {
                    moveTo(x(n - 1), y(closes.last()))
                    forecast.forEachIndexed { i, f -> lineTo(x(n + i), y(f.high)) }
                    for (i in forecast.indices.reversed()) lineTo(x(n + i), y(forecast[i].low))
                    close()
                }
                drawPath(band, ForecastBlue.copy(alpha = 0.18f))
                val fl = Path().apply {
                    moveTo(x(n - 1), y(closes.last()))
                    forecast.forEachIndexed { i, f -> lineTo(x(n + i), y(f.value)) }
                }
                drawPath(fl, ForecastBlue, style = Stroke(width = 6f, pathEffect = dash))
            }

            // average line
            if (showAverage && n >= 20) {
                val avg = Path()
                var started = false
                for (i in 19 until n) {
                    val a = closes.subList(i - 19, i + 1).average()
                    if (!started) { avg.moveTo(x(i), y(a)); started = true } else avg.lineTo(x(i), y(a))
                }
                drawPath(avg, AvgOrange, style = Stroke(width = 4f))
            }

            // candles or line
            if (candleStyle) {
                val bodyW = (w / total * 0.62f).coerceAtLeast(2f)
                candles.forEachIndexed { i, c ->
                    val col = if (c.close >= c.open) CandleUp else CandleDown
                    val cx = x(i)
                    drawLine(col, Offset(cx, y(c.high)), Offset(cx, y(c.low)), strokeWidth = 2f)
                    val yTop = y(max(c.open, c.close))
                    val yBot = y(min(c.open, c.close))
                    drawRect(col, Offset(cx - bodyW / 2, yTop), Size(bodyW, (yBot - yTop).coerceAtLeast(2f)))
                }
            } else {
                val line = Path().apply {
                    closes.forEachIndexed { i, v -> if (i == 0) moveTo(x(i), y(v)) else lineTo(x(i), y(v)) }
                }
                val area = Path().apply {
                    addPath(line)
                    lineTo(x(n - 1), top + h)
                    lineTo(x(0), top + h)
                    close()
                }
                drawPath(area, Brush.verticalGradient(listOf(GoldBright.copy(alpha = 0.30f), GoldBright.copy(alpha = 0.02f)), startY = top, endY = top + h))
                drawPath(line, GoldBright, style = Stroke(width = 6f))
            }
        }

        // last price tag on the scale
        val lastC = candles.last()
        val tagCol = if (lastC.close >= candles[n - 2].close) CandleUp else CandleDown
        val tag = measurer.measure("%,.0f".format(lastC.close), TextStyle(fontSize = 11.sp, color = Color.White, fontWeight = FontWeight.Bold))
        val ty = y(lastC.close)
        drawLine(tagCol.copy(alpha = 0.6f), Offset(x(n - 1), ty), Offset(plotRight, ty), strokeWidth = 1f, pathEffect = dash)
        drawRoundRect(tagCol, Offset(plotRight + 2.dp.toPx(), ty - tag.size.height / 2f - 2.dp.toPx()),
            Size(rightPx - 4.dp.toPx(), tag.size.height + 4.dp.toPx()), CornerRadius(4.dp.toPx()))
        drawText(tag, topLeft = Offset(plotRight + 8.dp.toPx(), ty - tag.size.height / 2f))

        // touch readout
        selected?.let { i ->
            val isFc = i >= n
            val v = if (isFc) forecast[i - n].value else candles[i].close
            val label = if (isFc) (if (ml) "+${i - n + 1} ദിവസം (കണക്ക്)" else "+${i - n + 1} day (estimate)") else candles[i].label
            drawLine(ChartText.copy(alpha = 0.6f), Offset(x(i), top), Offset(x(i), top + h), strokeWidth = 1.5f, pathEffect = dash)
            drawCircle(Color.White, 9f, Offset(x(i), y(v)))
            val t = measurer.measure("$label   ₹%,.0f".format(v), TextStyle(fontSize = 13.sp, color = Color.White, fontWeight = FontWeight.Bold))
            val bw = t.size.width + 20.dp.toPx()
            val bh = t.size.height + 10.dp.toPx()
            val bx = (x(i) - bw / 2).coerceIn(leftPx, plotRight - bw)
            drawRoundRect(Color(0xFF363A45), Offset(bx, top), Size(bw, bh), CornerRadius(8.dp.toPx()))
            drawText(t, topLeft = Offset(bx + 10.dp.toPx(), top + 5.dp.toPx()))
        }
    }
}
