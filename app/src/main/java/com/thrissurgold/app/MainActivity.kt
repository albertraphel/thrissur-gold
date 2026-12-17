package com.thrissurgold.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import java.text.NumberFormat
import java.time.Duration
import java.time.Instant
import java.util.Locale
import kotlin.math.abs

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { GoldApp() }
    }
}

private const val GST = 1.03
private val Cream = Color(0xFFFFF8E7)
private val Maroon = Color(0xFF5A1A1A)
private val GoldDark = Color(0xFF8A5A00)
private val GoldLight = Color(0xFFE0A91F)
private val Ink = Color(0xFF2B2118)
private val Soft = Color(0xFF7A6A55)
private val inr: NumberFormat = NumberFormat.getCurrencyInstance(Locale.forLanguageTag("en-IN")).apply { maximumFractionDigits = 0 }
private fun rupee(v: Double) = inr.format(v)
private fun dollar(v: Double) = "$" + "%,.2f".format(v)

private fun ago(iso: String): String = runCatching {
    val m = Duration.between(Instant.parse(iso), Instant.now()).toMinutes()
    when {
        m < 2 -> "just now"
        m < 60 -> "$m minutes ago"
        m < 120 -> "1 hour ago"
        m < 48 * 60 -> "${m / 60} hours ago"
        else -> "${m / 1440} days ago"
    }
}.getOrDefault(iso)

@Composable
fun GoldApp(vm: GoldViewModel = viewModel()) {
    val ui by vm.state.collectAsStateWithLifecycle()
    MaterialTheme(colorScheme = lightColorScheme(primary = GoldDark, secondary = GoldLight)) {
        Column(Modifier.fillMaxSize().background(Cream).verticalScroll(rememberScrollState())) {
            val s = ui.snapshot
            HeaderCard(ui, s, vm::refresh)
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                if (s == null) {
                    if (ui.loading) {
                        CircularProgressIndicator(Modifier.align(Alignment.CenterHorizontally), color = GoldDark)
                        Text("Getting today's price…", Modifier.fillMaxWidth(), textAlign = TextAlign.Center, color = Soft)
                    } else Text(ui.error ?: "No data yet. Please check your internet and tap Refresh.", fontSize = 16.sp, color = Ink)
                } else {
                    val closes = remember(s) { s.history.map { it.r24 } }
                    AdviceCard(remember(s) { Analytics.signal(closes) })
                    Tiles(s)
                    ChartCard(s, closes)
                    Text(
                        "Prices are estimates worked out from the world gold price and the dollar rate" +
                            (if (s.calibratedOn != null) ", matched to the Kerala rate on ${s.calibratedOn}" else "") +
                            ". They are not the official rate. Please ask your jeweller before you buy or sell. " +
                            "Advice and forecasts are only guesses from past prices, not financial advice.",
                        fontSize = 12.sp, color = Soft, lineHeight = 17.sp,
                    )
                }
                Spacer(Modifier.navigationBarsPadding())
            }
        }
    }
}

@Composable
private fun HeaderCard(ui: UiState, s: Snapshot?, onRefresh: () -> Unit) {
    Column(
        Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(bottomStart = 32.dp, bottomEnd = 32.dp))
            .background(Brush.verticalGradient(listOf(Maroon, GoldDark)))
            .statusBarsPadding().padding(horizontal = 20.dp, vertical = 14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Thrissur Gold", Modifier.weight(1f), color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Text(
                if (ui.loading) "Loading…" else "↻ Refresh",
                Modifier.clip(RoundedCornerShape(50)).clickable(enabled = !ui.loading, onClick = onRefresh)
                    .background(Color.White.copy(alpha = 0.18f)).padding(horizontal = 14.dp, vertical = 8.dp),
                color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
            )
        }
        Spacer(Modifier.height(18.dp))
        Text("Today's 916 gold price", color = Color.White.copy(alpha = 0.85f), fontSize = 16.sp)
        if (s != null) {
            val last = s.history.last()
            val prev = s.history.getOrNull(s.history.size - 2)
            val price = last.r916 * GST
            Text(rupee(price), color = Color.White, fontSize = 46.sp, fontWeight = FontWeight.ExtraBold)
            Text("for 1 gram  (with 3% GST)", color = Color.White.copy(alpha = 0.85f), fontSize = 14.sp)
            Spacer(Modifier.height(10.dp))
            Text("1 pavan (8 grams) = ${rupee(price * 8)}", color = Color(0xFFFFE08A), fontSize = 17.sp, fontWeight = FontWeight.Bold)
            if (prev != null) {
                val ch = (last.r916 - prev.r916) * GST
                val up = ch >= 0
                Spacer(Modifier.height(10.dp))
                Text(
                    (if (up) "▲ ${rupee(abs(ch))} higher" else "▼ ${rupee(abs(ch))} lower") + " than yesterday",
                    Modifier.clip(RoundedCornerShape(50)).background(Color.White).padding(horizontal = 14.dp, vertical = 6.dp),
                    color = if (up) UpGreen else DownRed, fontSize = 14.sp, fontWeight = FontWeight.Bold,
                )
            }
            Spacer(Modifier.height(10.dp))
            Text(
                "Updated " + ago(s.updated) + if (ui.error != null) "  •  no internet, showing saved price" else "",
                color = Color.White.copy(alpha = 0.75f), fontSize = 12.sp,
            )
        } else {
            Text("—", color = Color.White, fontSize = 46.sp, fontWeight = FontWeight.ExtraBold)
        }
        Spacer(Modifier.height(6.dp))
    }
}

@Composable
private fun WhiteCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Card(
        modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
    ) { Column(Modifier.padding(16.dp), content = content) }
}

@Composable
private fun AdviceCard(sig: Signal) {
    val (color, word, line) = when (sig.action) {
        Action.BUY -> Triple(UpGreen, "BUY", "The price looks low right now. A good time to buy.")
        Action.SELL -> Triple(DownRed, "SELL", "The price looks high right now. A good time to sell.")
        Action.HOLD -> Triple(Color(0xFFE08A00), "HOLD", "No clear direction. Better to wait and watch.")
    }
    WhiteCard {
        Text("Today's advice", fontSize = 15.sp, color = Soft, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.clip(RoundedCornerShape(16.dp)).background(color).padding(horizontal = 22.dp, vertical = 12.dp)) {
                Text(word, color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.ExtraBold)
            }
            Spacer(Modifier.width(14.dp))
            Text(line, Modifier.weight(1f), fontSize = 17.sp, color = Ink, fontWeight = FontWeight.SemiBold, lineHeight = 22.sp)
        }
        Spacer(Modifier.height(12.dp))
        sig.reasons.forEach { r ->
            Row(Modifier.padding(vertical = 3.dp), verticalAlignment = Alignment.Top) {
                Box(Modifier.padding(top = 6.dp).size(10.dp).clip(CircleShape).background(
                    when { r.score > 0 -> UpGreen; r.score < 0 -> DownRed; else -> Color(0xFFBDB3A0) }))
                Spacer(Modifier.width(10.dp))
                Text(r.text, fontSize = 15.sp, color = Ink)
            }
        }
        Spacer(Modifier.height(8.dp))
        Text("Based only on the last month of prices. Nobody can be sure where gold will go.", fontSize = 12.sp, color = Soft)
    }
}

@Composable
private fun Tile(title: String, big: String, small: List<String>, bg: Color, modifier: Modifier = Modifier) {
    Column(modifier.clip(RoundedCornerShape(22.dp)).background(bg).padding(14.dp)) {
        Text(title, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = Ink)
        Spacer(Modifier.height(6.dp))
        Text(big, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, color = Ink)
        small.forEach { Text(it, fontSize = 13.sp, color = Soft) }
    }
}

@Composable
private fun Tiles(s: Snapshot) {
    val last = s.history.last()
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Tile("24 carat (pure)", rupee(last.r24 * GST), listOf("per gram, with GST", "10 grams: ${rupee(last.r24 * GST * 10)}"),
            Color(0xFFFFE7A8), Modifier.weight(1f))
        Tile("Cash price", rupee(last.r916), listOf("916, per gram, no GST", "1 pavan: ${rupee(last.r916 * 8)}"),
            Color(0xFFEADCF5), Modifier.weight(1f))
    }
    Tile("Gold in US dollars", dollar(s.usdOz) + " per ounce",
        listOf("1 gram of pure gold = ${dollar(s.usdOz / 31.1035)}", "1 dollar = ₹%.2f".format(s.usdInr)),
        Color(0xFFD9ECFB), Modifier.fillMaxWidth())
}

@Composable
private fun Pill(text: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Text(
        text,
        modifier.clip(RoundedCornerShape(50)).background(if (selected) GoldLight else Color(0xFF2A2E39))
            .clickable(onClick = onClick).padding(vertical = 10.dp),
        textAlign = TextAlign.Center, fontSize = 14.sp, fontWeight = FontWeight.Bold,
        color = if (selected) Color(0xFF131722) else ChartText,
    )
}

@Composable
private fun Toggle(text: String, on: Boolean, color: Color, onClick: () -> Unit) {
    Text(
        (if (on) "✓ " else "") + text,
        Modifier.clip(RoundedCornerShape(10.dp)).background(if (on) color.copy(alpha = 0.25f) else Color(0xFF1E222D))
            .clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 7.dp),
        fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = if (on) Color.White else ChartText,
    )
}

@Composable
private fun Legend(color: Color, text: String) {
    Row(Modifier.padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(12.dp).clip(CircleShape).background(color))
        Spacer(Modifier.width(8.dp))
        Text(text, fontSize = 13.sp, color = Color(0xFFD1D4DC))
    }
}

@Composable
private fun ChartCard(s: Snapshot, closes: List<Double>) {
    var tab by remember { mutableIntStateOf(0) }
    var candleStyle by remember { mutableStateOf(true) }
    var trend by remember { mutableStateOf(true) }
    var average by remember { mutableStateOf(false) }
    val white = Color(0xFFD1D4DC)

    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(ChartBg).padding(16.dp)) {
        Text("Price chart", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Color.White)
        Text("Pure (24K) gold, rupees per gram, no GST. Touch the chart to see a day's price.", fontSize = 13.sp, color = ChartText)
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Pill("30 days", tab == 0, Modifier.weight(1f)) { tab = 0 }
            Pill("12 months", tab == 1, Modifier.weight(1f)) { tab = 1 }
            Pill("Next 7 days", tab == 2, Modifier.weight(1f)) { tab = 2 }
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (tab != 1) Toggle(if (candleStyle) "Candles" else "Line", true, GoldLight) { candleStyle = !candleStyle }
            Toggle("Trendline", trend, TrendBlue) { trend = !trend }
            if (tab != 1) Toggle("20-day average", average, AvgOrange) { average = !average }
        }
        Spacer(Modifier.height(8.dp))
        val chartMod = Modifier.fillMaxWidth().height(300.dp)
        fun candlesOf(n: Int) = s.history.takeLast(n).map { Candle(it.date.substring(5), it.open, it.high, it.low, it.r24) }
        when (tab) {
            0 -> PriceChart(candlesOf(60).takeLast(30), chartMod, candleStyle, showTrend = trend, showAverage = average)
            1 -> {
                val m = remember(s) { Analytics.monthly(s.history) }
                PriceChart(m.map { Candle(it.first, it.second, it.second, it.second, it.second) }, chartMod, false, showTrend = trend)
                Text("Each point is the average price of that month.", fontSize = 12.sp, color = ChartText)
            }
            else -> {
                val fc = remember(s) { Analytics.forecast(closes, 7) }
                val lv = remember(s) {
                    val h = s.history
                    Analytics.levels(closes, 14, h.map { it.high }, h.map { it.low })
                }
                PriceChart(candlesOf(45), chartMod, candleStyle, fc, lv, trend, average)
                Spacer(Modifier.height(6.dp))
                Legend(CandleUp, "Green candle: price went up that day.  Red: went down")
                if (trend) Legend(TrendBlue, "Blue line: the main direction of the price")
                Legend(ForecastBlue, "Dotted line: where it may go in the next 7 days")
                Legend(CandleUp, "Green dashed line: price may stop falling here (support)")
                Legend(CandleDown, "Red dashed line: price may stop rising here (resistance)")
                Spacer(Modifier.height(8.dp))
                if (fc.isNotEmpty()) Text(
                    "In 7 days: about ${rupee(fc.last().value)} per gram (could be ${rupee(fc.last().low)} to ${rupee(fc.last().high)})",
                    fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = Color.White,
                )
                Spacer(Modifier.height(6.dp))
                val names = mapOf("R2" to "Strong resistance (hard to rise above)", "R1" to "Resistance (may stop rising)",
                    "S1" to "Support (may stop falling)", "S2" to "Strong support (hard to fall below)")
                lv.filter { it.kind != 0 }.forEach {
                    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
                        Text(names[it.name] ?: it.name, Modifier.weight(1f), fontSize = 13.sp, color = white)
                        Text(rupee(it.value), fontSize = 14.sp, fontWeight = FontWeight.Bold, color = if (it.kind > 0) CandleDown else CandleUp)
                    }
                }
            }
        }
        if (trend) {
            val t = Analytics.trendline(closes.takeLast(if (tab == 2) 45 else 30))
            if (t != null && tab != 1) {
                val perDay = t.slope
                Spacer(Modifier.height(8.dp))
                Text(
                    when {
                        perDay > 0.0005 * closes.last() -> "Main direction: UP, about ${rupee(perDay)} more each day"
                        perDay < -0.0005 * closes.last() -> "Main direction: DOWN, about ${rupee(-perDay)} less each day"
                        else -> "Main direction: SIDEWAYS, price is staying about the same"
                    },
                    fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = GoldBright,
                )
            }
        }
    }
}
