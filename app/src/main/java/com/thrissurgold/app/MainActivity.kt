package com.thrissurgold.app

import android.content.Context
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
import androidx.compose.ui.platform.LocalContext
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

/** true when the screen is shown in Malayalam */
internal val LocalMl = compositionLocalOf { false }

/** Picks the English or Malayalam text. Numbers stay in 0-9 as people in Kerala are used to. */
@Composable
private fun tr(en: String, ml: String): String = if (LocalMl.current) ml else en

private fun ago(iso: String, ml: Boolean): String = runCatching {
    val m = Duration.between(Instant.parse(iso), Instant.now()).toMinutes()
    when {
        m < 2 -> if (ml) "ഇപ്പോൾ" else "just now"
        m < 60 -> if (ml) "$m മിനിറ്റ് മുമ്പ്" else "$m minutes ago"
        m < 120 -> if (ml) "1 മണിക്കൂർ മുമ്പ്" else "1 hour ago"
        m < 48 * 60 -> if (ml) "${m / 60} മണിക്കൂർ മുമ്പ്" else "${m / 60} hours ago"
        else -> if (ml) "${m / 1440} ദിവസം മുമ്പ്" else "${m / 1440} days ago"
    }
}.getOrDefault(iso)

@Composable
fun GoldApp(vm: GoldViewModel = viewModel()) {
    val ui by vm.state.collectAsStateWithLifecycle()
    val prefs = LocalContext.current.getSharedPreferences("settings", Context.MODE_PRIVATE)
    var ml by remember { mutableStateOf(prefs.getBoolean("ml", Locale.getDefault().language == "ml")) }

    CompositionLocalProvider(LocalMl provides ml) {
        MaterialTheme(colorScheme = lightColorScheme(primary = GoldDark, secondary = GoldLight)) {
            Column(Modifier.fillMaxSize().background(Cream).verticalScroll(rememberScrollState())) {
                val s = ui.snapshot
                HeaderCard(ui, s, vm::refresh, onLanguage = { ml = !ml; prefs.edit().putBoolean("ml", ml).apply() })
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    if (s == null) {
                        if (ui.loading) {
                            CircularProgressIndicator(Modifier.align(Alignment.CenterHorizontally), color = GoldDark)
                            Text(tr("Getting today's price…", "ഇന്നത്തെ വില എടുക്കുന്നു…"), Modifier.fillMaxWidth(), textAlign = TextAlign.Center, color = Soft)
                        } else Text(
                            tr("No data yet. Please check your internet and tap Refresh.",
                                "വിവരം ഇതുവരെ ലഭ്യമല്ല. ഇന്റർനെറ്റ് പരിശോധിച്ച് പുതുക്കുക അമർത്തുക."),
                            fontSize = 16.sp, color = Ink, lineHeight = 24.sp,
                        )
                    } else {
                        val closes = remember(s) { s.history.map { it.r24 } }
                        AdviceCard(remember(s) { Analytics.signal(closes) })
                        Tiles(s)
                        ChartCard(s, closes)
                        val cal = s.calibratedOn
                        Text(
                            tr(
                                "Prices are estimates worked out from the world gold price and the dollar rate" +
                                    (if (cal != null) ", matched to the Kerala rate on $cal" else "") +
                                    ". They are not the official rate. Please ask your jeweller before you buy or sell. " +
                                    "Advice and forecasts are only guesses from past prices, not financial advice.",
                                "വിലകൾ ലോക സ്വർണ്ണവിലയും ഡോളർ നിരക്കും വച്ച് കണക്കാക്കിയ ഏകദേശ വിലയാണ്" +
                                    (if (cal != null) ", കേരള നിരക്കുമായി $cal ന് ഒത്തുനോക്കിയത്" else "") +
                                    ". ഇത് ഔദ്യോഗിക നിരക്കല്ല. വാങ്ങുന്നതിനോ വിൽക്കുന്നതിനോ മുമ്പ് നിങ്ങളുടെ ജ്വല്ലറിയിൽ ചോദിച്ച് ഉറപ്പാക്കുക. " +
                                    "നിർദ്ദേശങ്ങളും പ്രവചനങ്ങളും മുൻകാല വിലകളിൽ നിന്നുള്ള ഏകദേശ ഊഹങ്ങൾ മാത്രമാണ്, സാമ്പത്തിക ഉപദേശമല്ല.",
                            ),
                            fontSize = 12.sp, color = Soft, lineHeight = 19.sp,
                        )
                        Text("Exchange rates by ExchangeRate-API (exchangerate-api.com)", fontSize = 11.sp, color = Soft)
                    }
                    Spacer(Modifier.navigationBarsPadding())
                }
            }
        }
    }
}

@Composable
private fun HeaderPill(text: String, enabled: Boolean = true, onClick: () -> Unit) {
    Text(
        text,
        Modifier.clip(RoundedCornerShape(50)).clickable(enabled = enabled, onClick = onClick)
            .background(Color.White.copy(alpha = 0.18f)).padding(horizontal = 14.dp, vertical = 8.dp),
        color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
    )
}

@Composable
private fun HeaderCard(ui: UiState, s: Snapshot?, onRefresh: () -> Unit, onLanguage: () -> Unit) {
    val ml = LocalMl.current
    Column(
        Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(bottomStart = 32.dp, bottomEnd = 32.dp))
            .background(Brush.verticalGradient(listOf(Maroon, GoldDark)))
            .statusBarsPadding().padding(horizontal = 20.dp, vertical = 14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(tr("Thrissur Gold", "തൃശ്ശൂർ സ്വർണ്ണം"), Modifier.weight(1f), color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            HeaderPill(if (ml) "English" else "മലയാളം", onClick = onLanguage)
            Spacer(Modifier.width(8.dp))
            HeaderPill(
                if (ui.loading) tr("Loading…", "ലോഡ് ചെയ്യുന്നു…") else "↻ " + tr("Refresh", "പുതുക്കുക"),
                enabled = !ui.loading, onClick = onRefresh,
            )
        }
        Spacer(Modifier.height(18.dp))
        Text(tr("Today's 916 gold price", "ഇന്നത്തെ 916 സ്വർണ്ണ വില"), color = Color.White.copy(alpha = 0.85f), fontSize = 16.sp)
        if (s != null) {
            val last = s.history.last()
            val prev = s.history.getOrNull(s.history.size - 2)
            val price = last.r916 * GST
            Text(rupee(price), color = Color.White, fontSize = 46.sp, fontWeight = FontWeight.ExtraBold)
            Text(tr("for 1 gram  (with 3% GST)", "1 ഗ്രാമിന്  (3% ജിഎസ്ടി ഉൾപ്പെടെ)"), color = Color.White.copy(alpha = 0.85f), fontSize = 14.sp)
            Spacer(Modifier.height(10.dp))
            Text(tr("1 pavan (8 grams) = ", "1 പവൻ (8 ഗ്രാം) = ") + rupee(price * 8),
                color = Color(0xFFFFE08A), fontSize = 17.sp, fontWeight = FontWeight.Bold)
            if (prev != null) {
                val ch = (last.r916 - prev.r916) * GST
                val up = ch >= 0
                val amount = rupee(abs(ch))
                Spacer(Modifier.height(10.dp))
                Text(
                    if (ml) (if (up) "▲ ഇന്നലത്തേക്കാൾ $amount കൂടുതൽ" else "▼ ഇന്നലത്തേക്കാൾ $amount കുറവ്")
                    else (if (up) "▲ $amount higher than yesterday" else "▼ $amount lower than yesterday"),
                    Modifier.clip(RoundedCornerShape(50)).background(Color.White).padding(horizontal = 14.dp, vertical = 6.dp),
                    color = if (up) UpGreen else DownRed, fontSize = 14.sp, fontWeight = FontWeight.Bold,
                )
            }
            Spacer(Modifier.height(10.dp))
            Text(
                tr("Updated ", "അപ്ഡേറ്റ് ചെയ്തത്: ") + ago(s.updated, ml) +
                    if (ui.error != null) tr("  •  no internet, showing saved price", "  •  ഇന്റർനെറ്റ് ഇല്ല, സേവ് ചെയ്ത വില കാണിക്കുന്നു") else "",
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
    val ml = LocalMl.current
    val color = when (sig.action) { Action.BUY -> UpGreen; Action.SELL -> DownRed; Action.HOLD -> Color(0xFFE08A00) }
    val word = when (sig.action) {
        Action.BUY -> tr("BUY", "വാങ്ങുക")
        Action.SELL -> tr("SELL", "വിൽക്കുക")
        Action.HOLD -> tr("HOLD", "കാത്തിരിക്കുക")
    }
    val line = when (sig.action) {
        Action.BUY -> tr("The price looks low right now. A good time to buy.", "വില ഇപ്പോൾ കുറവാണെന്ന് തോന്നുന്നു. വാങ്ങാൻ നല്ല സമയം.")
        Action.SELL -> tr("The price looks high right now. A good time to sell.", "വില ഇപ്പോൾ കൂടുതലാണെന്ന് തോന്നുന്നു. വിൽക്കാൻ നല്ല സമയം.")
        Action.HOLD -> tr("No clear direction. Better to wait and watch.", "വ്യക്തമായ ദിശയില്ല. കാത്തിരുന്ന് നോക്കുന്നതാണ് നല്ലത്.")
    }
    WhiteCard {
        Text(tr("Today's advice", "ഇന്നത്തെ നിർദ്ദേശം"), fontSize = 15.sp, color = Soft, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.clip(RoundedCornerShape(16.dp)).background(color).padding(horizontal = 18.dp, vertical = 12.dp)) {
                Text(word, color = Color.White, fontSize = if (ml) 20.sp else 30.sp, fontWeight = FontWeight.ExtraBold)
            }
            Spacer(Modifier.width(14.dp))
            Text(line, Modifier.weight(1f), fontSize = 17.sp, color = Ink, fontWeight = FontWeight.SemiBold, lineHeight = if (ml) 26.sp else 22.sp)
        }
        Spacer(Modifier.height(12.dp))
        sig.reasons.forEach { r ->
            Row(Modifier.padding(vertical = 3.dp), verticalAlignment = Alignment.Top) {
                Box(Modifier.padding(top = 7.dp).size(10.dp).clip(CircleShape).background(
                    when { r.score > 0 -> UpGreen; r.score < 0 -> DownRed; else -> Color(0xFFBDB3A0) }))
                Spacer(Modifier.width(10.dp))
                Text(tr(r.text, r.ml), fontSize = 15.sp, color = Ink, lineHeight = if (ml) 23.sp else 20.sp)
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            tr("Based only on the last month of prices. Nobody can be sure where gold will go.",
                "കഴിഞ്ഞ ഒരു മാസത്തെ വിലകളെ മാത്രം അടിസ്ഥാനമാക്കിയാണ്. സ്വർണ്ണവില എങ്ങോട്ട് പോകുമെന്ന് ആർക്കും ഉറപ്പിച്ചു പറയാനാവില്ല."),
            fontSize = 12.sp, color = Soft, lineHeight = if (ml) 19.sp else 16.sp,
        )
    }
}

@Composable
private fun Tile(title: String, big: String, small: List<String>, bg: Color, modifier: Modifier = Modifier) {
    Column(modifier.clip(RoundedCornerShape(22.dp)).background(bg).padding(14.dp)) {
        Text(title, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = Ink)
        Spacer(Modifier.height(6.dp))
        Text(big, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, color = Ink)
        small.forEach { Text(it, fontSize = 13.sp, color = Soft, lineHeight = 19.sp) }
    }
}

@Composable
private fun Tiles(s: Snapshot) {
    val last = s.history.last()
    Row(Modifier.height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Tile(tr("24 carat (pure)", "24 കാരറ്റ് (ശുദ്ധ സ്വർണ്ണം)"), rupee(last.r24 * GST),
            listOf(tr("per gram, with GST", "ഒരു ഗ്രാമിന്, ജിഎസ്ടി ഉൾപ്പെടെ"), tr("10 grams: ", "10 ഗ്രാം: ") + rupee(last.r24 * GST * 10)),
            Color(0xFFFFE7A8), Modifier.weight(1f).fillMaxHeight())
        Tile(tr("Cash price", "ക്യാഷ് വില"), rupee(last.r916),
            listOf(tr("916, per gram, no GST", "916, ഒരു ഗ്രാമിന്, ജിഎസ്ടി ഇല്ലാതെ"), tr("1 pavan: ", "1 പവൻ: ") + rupee(last.r916 * 8)),
            Color(0xFFEADCF5), Modifier.weight(1f).fillMaxHeight())
    }
    Tile(tr("Gold in US dollars", "അമേരിക്കൻ ഡോളറിൽ സ്വർണ്ണവില"), dollar(s.usdOz) + tr(" per ounce", " ഒരു ഔൺസിന്"),
        listOf(tr("1 gram of pure gold = ", "1 ഗ്രാം ശുദ്ധ സ്വർണ്ണം = ") + dollar(s.usdOz / 31.1035),
            tr("1 dollar = ₹", "1 ഡോളർ = ₹") + "%.2f".format(s.usdInr)),
        Color(0xFFD9ECFB), Modifier.fillMaxWidth())
}

@Composable
private fun Pill(text: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Text(
        text,
        modifier.clip(RoundedCornerShape(50)).background(if (selected) GoldLight else Color(0xFF2A2E39))
            .clickable(onClick = onClick).padding(horizontal = 4.dp, vertical = 10.dp),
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
    Row(Modifier.padding(vertical = 3.dp), verticalAlignment = Alignment.Top) {
        Box(Modifier.padding(top = 4.dp).size(12.dp).clip(CircleShape).background(color))
        Spacer(Modifier.width(8.dp))
        Text(text, fontSize = 13.sp, color = Color(0xFFD1D4DC), lineHeight = 19.sp)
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
        Text(tr("Price chart", "വില ചാർട്ട്"), fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Color.White)
        Text(
            tr("Pure (24K) gold, rupees per gram, no GST. Touch the chart to see a day's price.",
                "ശുദ്ധ (24K) സ്വർണ്ണം, ഒരു ഗ്രാമിന് രൂപയിൽ, ജിഎസ്ടി ഇല്ലാതെ. ഒരു ദിവസത്തെ വില കാണാൻ ചാർട്ടിൽ തൊടുക."),
            fontSize = 13.sp, color = ChartText, lineHeight = 19.sp,
        )
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Pill(tr("30 days", "30 ദിവസം"), tab == 0, Modifier.weight(1f)) { tab = 0 }
            Pill(tr("12 months", "12 മാസം"), tab == 1, Modifier.weight(1f)) { tab = 1 }
            Pill(tr("Next 7 days", "അടുത്ത 7 ദിവസം"), tab == 2, Modifier.weight(1f)) { tab = 2 }
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (tab != 1) Toggle(if (candleStyle) tr("Candles", "കാൻഡിൽ") else tr("Line", "വര"), true, GoldLight) { candleStyle = !candleStyle }
            Toggle(tr("Trendline", "ട്രെൻഡ് ലൈൻ"), trend, TrendBlue) { trend = !trend }
            if (tab != 1) Toggle(tr("20-day average", "20 ദിവസ ശരാശരി"), average, AvgOrange) { average = !average }
        }
        Spacer(Modifier.height(8.dp))
        val chartMod = Modifier.fillMaxWidth().height(300.dp)
        fun candlesOf(n: Int) = s.history.takeLast(n).map { Candle(it.date.substring(5), it.open, it.high, it.low, it.r24) }
        when (tab) {
            0 -> PriceChart(candlesOf(30), chartMod, candleStyle, showTrend = trend, showAverage = average)
            1 -> {
                val m = remember(s) { Analytics.monthly(s.history) }
                PriceChart(m.map { Candle(it.first, it.second, it.second, it.second, it.second) }, chartMod, false, showTrend = trend)
                Text(tr("Each point is the average price of that month.", "ഓരോ പോയിന്റും ആ മാസത്തെ ശരാശരി വിലയാണ്."), fontSize = 12.sp, color = ChartText)
            }
            else -> {
                val fc = remember(s) { Analytics.forecast(closes, 7) }
                val lv = remember(s) {
                    val h = s.history
                    Analytics.levels(closes, 14, h.map { it.high }, h.map { it.low })
                }
                PriceChart(candlesOf(45), chartMod, candleStyle, fc, lv, trend, average)
                Spacer(Modifier.height(6.dp))
                Legend(CandleUp, tr("Green candle: price went up that day.  Red: went down", "പച്ച കാൻഡിൽ: അന്ന് വില കൂടി. ചുവപ്പ്: വില കുറഞ്ഞു"))
                if (trend) Legend(TrendBlue, tr("Blue line: the main direction of the price", "നീല വര: വിലയുടെ പ്രധാന ദിശ"))
                Legend(ForecastBlue, tr("Dotted line: where it may go in the next 7 days", "ഡോട്ട് വര: അടുത്ത 7 ദിവസത്തിൽ വില പോകാവുന്ന ദിശ"))
                Legend(CandleUp, tr("Green dashed line: price may stop falling here (support)", "പച്ച കട്ട് വര: വില കുറയുന്നത് ഇവിടെ നിൽക്കാം (സപ്പോർട്ട്)"))
                Legend(CandleDown, tr("Red dashed line: price may stop rising here (resistance)", "ചുവപ്പ് കട്ട് വര: വില കൂടുന്നത് ഇവിടെ നിൽക്കാം (റെസിസ്റ്റൻസ്)"))
                Spacer(Modifier.height(8.dp))
                if (fc.isNotEmpty()) Text(
                    tr("In 7 days: about ${rupee(fc.last().value)} per gram (could be ${rupee(fc.last().low)} to ${rupee(fc.last().high)})",
                        "7 ദിവസത്തിൽ: ഏകദേശം ${rupee(fc.last().value)} ഒരു ഗ്രാമിന് (${rupee(fc.last().low)} മുതൽ ${rupee(fc.last().high)} വരെ ആകാം)"),
                    fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = Color.White, lineHeight = 22.sp,
                )
                Spacer(Modifier.height(6.dp))
                val names = mapOf(
                    "R2" to tr("Strong resistance (hard to rise above)", "ശക്തമായ റെസിസ്റ്റൻസ് (ഇതിന് മുകളിൽ കയറാൻ പ്രയാസം)"),
                    "R1" to tr("Resistance (may stop rising)", "റെസിസ്റ്റൻസ് (വില കൂടുന്നത് നിൽക്കാം)"),
                    "S1" to tr("Support (may stop falling)", "സപ്പോർട്ട് (വില കുറയുന്നത് നിൽക്കാം)"),
                    "S2" to tr("Strong support (hard to fall below)", "ശക്തമായ സപ്പോർട്ട് (ഇതിന് താഴേക്ക് പോകാൻ പ്രയാസം)"),
                )
                lv.filter { it.kind != 0 }.forEach {
                    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(names[it.name] ?: it.name, Modifier.weight(1f), fontSize = 13.sp, color = white, lineHeight = 19.sp)
                        Spacer(Modifier.width(8.dp))
                        Text(rupee(it.value), fontSize = 14.sp, fontWeight = FontWeight.Bold, color = if (it.kind > 0) CandleDown else CandleUp)
                    }
                }
            }
        }
        if (trend && tab != 1) {
            val t = Analytics.trendline(closes.takeLast(if (tab == 2) 45 else 30))
            if (t != null) {
                val perDay = t.slope
                Spacer(Modifier.height(8.dp))
                Text(
                    when {
                        perDay > 0.0005 * closes.last() -> tr("Main direction: UP, about ${rupee(perDay)} more each day",
                            "പ്രധാന ദിശ: മുകളിലേക്ക്, ദിവസം ഏകദേശം ${rupee(perDay)} കൂടുന്നു")
                        perDay < -0.0005 * closes.last() -> tr("Main direction: DOWN, about ${rupee(-perDay)} less each day",
                            "പ്രധാന ദിശ: താഴേക്ക്, ദിവസം ഏകദേശം ${rupee(-perDay)} കുറയുന്നു")
                        else -> tr("Main direction: SIDEWAYS, price is staying about the same",
                            "പ്രധാന ദിശ: മാറ്റമില്ലാതെ, വില ഏകദേശം ഇതുപോലെ തുടരുന്നു")
                    },
                    fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = GoldBright, lineHeight = 21.sp,
                )
            }
        }
    }
}
