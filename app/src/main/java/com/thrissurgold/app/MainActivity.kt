package com.thrissurgold.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import java.text.NumberFormat
import java.util.Locale

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { GoldApp() }
    }
}

private const val GST = 1.03
private val inr: NumberFormat = NumberFormat.getCurrencyInstance(Locale.forLanguageTag("en-IN")).apply { maximumFractionDigits = 0 }
private fun rupee(v: Double) = inr.format(v)
private fun dollar(v: Double) = "$" + "%,.2f".format(v)

@Composable
fun GoldApp(vm: GoldViewModel = viewModel()) {
    val ui by vm.state.collectAsStateWithLifecycle()
    MaterialTheme(colorScheme = lightColorScheme(primary = GoldLine, secondary = Color(0xFF7A5A00))) {
        Scaffold(containerColor = Color(0xFFFFFBF3)) { pad ->
            Column(
                Modifier.padding(pad).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Header(ui, onRefresh = vm::refresh)
                val s = ui.snapshot
                if (s == null) {
                    if (ui.loading) CircularProgressIndicator(Modifier.align(Alignment.CenterHorizontally))
                    else Text(ui.error ?: "No data yet.")
                } else {
                    Rates(s)
                    ChartSection(s)
                    Text(
                        "Rates are estimates computed from the international gold price and USD/INR" +
                            (if (s.calibratedOn != null) ", calibrated to the posted Kerala rate on ${s.calibratedOn}" else ", not yet calibrated to the posted Kerala rate") +
                            ". They are not an official AKGSMA/Thrissur rate; confirm with your jeweller before buying or selling. " +
                            "Forecasts and support/resistance levels are statistical and are not financial advice.",
                        fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun Header(ui: UiState, onRefresh: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text("Thrissur Gold", fontSize = 24.sp, fontWeight = FontWeight.Bold)
            val upd = ui.snapshot?.updated?.replace("T", " ")?.removeSuffix("Z")
            Text(
                when {
                    ui.error != null -> ui.error
                    upd != null -> "Updated $upd UTC" + if (ui.fromCache && ui.loading) " (saved)" else ""
                    else -> "Loading…"
                } ?: "",
                fontSize = 12.sp, color = if (ui.error != null) DownRed else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        TextButton(onClick = onRefresh, enabled = !ui.loading) { Text(if (ui.loading) "…" else "Refresh") }
    }
}

@Composable
private fun RateCard(title: String, subtitle: String, perGram: Double, change: Double?, modifier: Modifier = Modifier, unitG: Int = 8) {
    Card(modifier, colors = CardDefaults.cardColors(containerColor = Color(0xFFFFF3CD))) {
        Column(Modifier.padding(14.dp)) {
            Text(title, fontWeight = FontWeight.SemiBold)
            Text(subtitle, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(6.dp))
            Text(rupee(perGram) + " /g", fontSize = 24.sp, fontWeight = FontWeight.Bold)
            if (change != null) {
                val up = change >= 0
                Text(
                    (if (up) "▲ " else "▼ ") + "%,.0f".format(kotlin.math.abs(change)) + " today",
                    color = if (up) UpGreen else DownRed, fontSize = 12.sp,
                )
            }
            Text("${rupee(perGram * unitG)} per $unitG g" + (if (unitG == 8) " (1 pavan)" else ""), fontSize = 13.sp)
        }
    }
}

@Composable
private fun Rates(s: Snapshot) {
    val last = s.history.last()
    val prev = s.history.getOrNull(s.history.size - 2)
    val ch916 = prev?.let { last.r916 - it.r916 }
    val ch24 = prev?.let { last.r24 - it.r24 }

    RateCard("916 gold (22K)", "Today with 3% GST, before making charges", last.r916 * GST, ch916?.times(GST), Modifier.fillMaxWidth())
    RateCard("24K gold (RTGS)", "Today with 3% GST", last.r24 * GST, ch24?.times(GST), Modifier.fillMaxWidth(), 10)
    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = Color(0xFFECE6F0))) {
        Column(Modifier.padding(14.dp)) {
            Text("Cash value (no bill, no GST)", fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(6.dp))
            Row { Text("916 / gram", Modifier.weight(1f)); Text(rupee(last.r916), fontWeight = FontWeight.Bold) }
            Row { Text("916 / pavan", Modifier.weight(1f)); Text(rupee(last.r916 * 8), fontWeight = FontWeight.Bold) }
            Row { Text("24K / gram", Modifier.weight(1f)); Text(rupee(last.r24), fontWeight = FontWeight.Bold) }
        }
    }
    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = Color(0xFFE3F2FD))) {
        Column(Modifier.padding(14.dp)) {
            Text("Gold in US dollars", fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(6.dp))
            Row { Text("Spot / ounce", Modifier.weight(1f)); Text(dollar(s.usdOz), fontWeight = FontWeight.Bold) }
            Row { Text("Spot / gram (24K)", Modifier.weight(1f)); Text(dollar(s.usdOz / 31.1035), fontWeight = FontWeight.Bold) }
            Row { Text("USD / INR", Modifier.weight(1f)); Text("%.2f".format(s.usdInr), fontWeight = FontWeight.Bold) }
        }
    }
}

@Composable
private fun ChartSection(s: Snapshot) {
    var tab by remember { mutableIntStateOf(0) }
    val titles = listOf("Daily", "Monthly", "Forecast")
    val closes = remember(s) { s.history.map { it.r24 } }

    TabRow(selectedTabIndex = tab, containerColor = Color.Transparent) {
        titles.forEachIndexed { i, t -> Tab(selected = tab == i, onClick = { tab = i }, text = { Text(t) }) }
    }
    val chartMod = Modifier.fillMaxWidth().height(260.dp)
    when (tab) {
        0 -> {
            val d = s.history.takeLast(30)
            Text("Last 30 days, 24K per gram", fontSize = 12.sp)
            PriceChart(d.map { it.r24 }, d.map { it.date.substring(5) }, chartMod)
        }
        1 -> {
            val m = remember(s) { Analytics.monthly(s.history) }
            Text("Monthly average, 24K per gram", fontSize = 12.sp)
            PriceChart(m.map { it.second }, m.map { it.first }, chartMod)
        }
        else -> {
            val d = s.history.takeLast(45)
            val fc = remember(s) { Analytics.forecast(closes, 7) }
            val lv = remember(s) { Analytics.levels(closes) }
            Text("7-day forecast (dashed blue) with ~90% range, plus support (green) and resistance (red)", fontSize = 12.sp)
            PriceChart(d.map { it.r24 }, d.map { it.date.substring(5) }, chartMod, fc, lv)
            Text("Trend (5 vs 20 day average): ${Analytics.trend(closes)}", fontWeight = FontWeight.SemiBold)
            if (fc.isNotEmpty()) Text("Day ${fc.last().day} estimate: ${rupee(fc.last().value)} /g " +
                "(range ${rupee(fc.last().low)} to ${rupee(fc.last().high)})", fontSize = 13.sp)
            lv.forEach { Text("${it.name}: ${rupee(it.value)} /g", fontSize = 13.sp) }
            Text("Prices shown are 24K per gram before GST.", fontSize = 11.sp)
        }
    }
}
