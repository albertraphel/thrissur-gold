package com.thrissurgold.app

import kotlin.math.pow
import kotlin.math.sqrt

data class Point(
    val date: String, val usd: Double, val fx: Double, val r24: Double, val r916: Double,
    val open: Double = r24, val high: Double = r24, val low: Double = r24,
)

data class Candle(val label: String, val open: Double, val high: Double, val low: Double, val close: Double)

/** Straight-line trend (least squares). at(i) is the trend value at index i; sigma is the spread around it. */
data class Trend(val slope: Double, val intercept: Double, val sigma: Double) {
    fun at(i: Double) = intercept + slope * i
}

data class Snapshot(
    val updated: String,
    val usdOz: Double,
    val usdInr: Double,
    val factor: Double,
    val calibratedOn: String?,
    val history: List<Point>,
)

data class Forecast(val day: Int, val value: Double, val low: Double, val high: Double)

enum class Action { BUY, HOLD, SELL }

data class Reason(val text: String, val ml: String, val score: Int)

data class Signal(val action: Action, val score: Int, val reasons: List<Reason>)

/** kind: -1 support, 0 pivot, 1 resistance */
data class Level(val name: String, val value: Double, val kind: Int)

object Analytics {
    private val MONTHS = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")

    /** Damped linear-trend forecast with a ~90% band from the volatility of daily changes. */
    fun forecast(values: List<Double>, days: Int = 7, window: Int = 30): List<Forecast> {
        val y = values.takeLast(window)
        val n = y.size
        if (n < 5) return emptyList()
        val mx = (n - 1) / 2.0
        val my = y.average()
        var sxy = 0.0
        var sxx = 0.0
        for (i in 0 until n) {
            sxy += (i - mx) * (y[i] - my)
            sxx += (i - mx) * (i - mx)
        }
        val slope = sxy / sxx
        val diffs = (1 until n).map { y[it] - y[it - 1] }
        val dm = diffs.average()
        val sd = sqrt(diffs.sumOf { (it - dm) * (it - dm) } / (diffs.size - 1).coerceAtLeast(1))
        val last = y.last()
        var cumulative = 0.0
        return (1..days).map { h ->
            cumulative += 0.9.pow(h.toDouble()) * slope
            val band = 1.64 * sd * sqrt(h.toDouble())
            val v = last + cumulative
            Forecast(h, v, v - band, v + band)
        }
    }

    /** Classic pivot points from the last [window] closes, plus the period high and low. */
    fun levels(values: List<Double>, window: Int = 14, highs: List<Double> = values, lows: List<Double> = values): List<Level> {
        val w = values.takeLast(window)
        if (w.size < 3) return emptyList()
        val h = highs.takeLast(window).max()
        val l = lows.takeLast(window).min()
        val c = w.last()
        val p = (h + l + c) / 3
        return listOf(
            Level("R2", p + (h - l), 1),
            Level("R1", 2 * p - l, 1),
            Level("Pivot", p, 0),
            Level("S1", 2 * p - h, -1),
            Level("S2", p - (h - l), -1),
        )
    }

    fun monthly(history: List<Point>, months: Int = 12): List<Pair<String, Double>> {
        val groups = LinkedHashMap<String, MutableList<Double>>()
        for (p in history) groups.getOrPut(p.date.substring(0, 7)) { mutableListOf() }.add(p.r24)
        return groups.entries.toList().takeLast(months).map { (k, v) ->
            val m = k.substring(5, 7).toInt() - 1
            "${MONTHS[m]} ${k.substring(2, 4)}" to v.average()
        }
    }

    fun trendline(values: List<Double>): Trend? {
        val n = values.size
        if (n < 5) return null
        val mx = (n - 1) / 2.0
        val my = values.average()
        var sxy = 0.0
        var sxx = 0.0
        for (i in 0 until n) {
            sxy += (i - mx) * (values[i] - my)
            sxx += (i - mx) * (i - mx)
        }
        val slope = sxy / sxx
        val intercept = my - slope * mx
        var ss = 0.0
        for (i in 0 until n) {
            val r = values[i] - (intercept + slope * i)
            ss += r * r
        }
        return Trend(slope, intercept, sqrt(ss / n))
    }

    fun sma(values: List<Double>, n: Int): Double? = if (values.size < n) null else values.takeLast(n).average()

    fun trend(values: List<Double>): String {
        val s5 = sma(values, 5) ?: return "Not enough data"
        val s20 = sma(values, 20) ?: return "Not enough data"
        val diff = (s5 - s20) / s20
        return when {
            diff > 0.003 -> "Bullish"
            diff < -0.003 -> "Bearish"
            else -> "Sideways"
        }
    }

    /** Relative strength index (0-100). Below ~30 = fell fast, above ~70 = rose fast. */
    fun rsi(values: List<Double>, period: Int = 14): Double? {
        if (values.size < period + 1) return null
        val d = values.takeLast(period + 1).zipWithNext { a, b -> b - a }
        val gain = d.filter { it > 0 }.sum() / period
        val loss = -d.filter { it < 0 }.sum() / period
        return if (loss == 0.0) 100.0 else 100 - 100 / (1 + gain / loss)
    }

    /**
     * Simple, explainable signal from three checks (each -1, 0 or +1):
     * where the price sits in the last 30 days, how fast it moved lately (RSI), and the 7-day estimate.
     * Total >= 2 -> BUY, <= -2 -> SELL, otherwise HOLD.
     */
    fun signal(values: List<Double>): Signal {
        val w = values.takeLast(30)
        if (w.size < 15) return Signal(Action.HOLD, 0, listOf(Reason("Not enough price history yet", "ആവശ്യത്തിന് വില വിവരം ഇതുവരെ ലഭ്യമല്ല", 0)))
        val reasons = mutableListOf<Reason>()

        val lo = w.min()
        val hi = w.max()
        val pos = if (hi > lo) (w.last() - lo) / (hi - lo) else 0.5
        reasons += when {
            pos <= 0.33 -> Reason("Price is low compared to the last month", "കഴിഞ്ഞ ഒരു മാസത്തെ അപേക്ഷിച്ച് വില കുറവാണ്", 1)
            pos >= 0.67 -> Reason("Price is high compared to the last month", "കഴിഞ്ഞ ഒരു മാസത്തെ അപേക്ഷിച്ച് വില കൂടുതലാണ്", -1)
            else -> Reason("Price is in the middle of last month's range", "വില കഴിഞ്ഞ മാസത്തെ ശരാശരി നിലയിലാണ്", 0)
        }

        val r = rsi(values)
        reasons += when {
            r != null && r < 35 -> Reason("Price fell quickly in the last 2 weeks, it may bounce back", "കഴിഞ്ഞ 2 ആഴ്ചയിൽ വില പെട്ടെന്ന് കുറഞ്ഞു, തിരിച്ചു കയറാൻ സാധ്യതയുണ്ട്", 1)
            r != null && r > 65 -> Reason("Price rose quickly in the last 2 weeks, it may cool down", "കഴിഞ്ഞ 2 ആഴ്ചയിൽ വില പെട്ടെന്ന് കൂടി, ഇനി കുറയാൻ സാധ്യതയുണ്ട്", -1)
            else -> Reason("Price moved steadily in the last 2 weeks", "കഴിഞ്ഞ 2 ആഴ്ചയിൽ വില സാവധാനം മാത്രമാണ് മാറിയത്", 0)
        }

        val fc = forecast(values, 7)
        val change = if (fc.isEmpty()) 0.0 else (fc.last().value - values.last()) / values.last()
        reasons += when {
            change > 0.01 -> Reason("Our estimate: price may go up next week", "ഞങ്ങളുടെ കണക്കുകൂട്ടൽ: അടുത്ത ആഴ്ച വില കൂടാൻ സാധ്യത", 1)
            change < -0.01 -> Reason("Our estimate: price may go down next week", "ഞങ്ങളുടെ കണക്കുകൂട്ടൽ: അടുത്ത ആഴ്ച വില കുറയാൻ സാധ്യത", -1)
            else -> Reason("Our estimate: price may stay about the same next week", "ഞങ്ങളുടെ കണക്കുകൂട്ടൽ: അടുത്ത ആഴ്ച വില ഏകദേശം ഇതുപോലെ തുടരാം", 0)
        }

        val total = reasons.sumOf { it.score }
        val action = when {
            total >= 2 -> Action.BUY
            total <= -2 -> Action.SELL
            else -> Action.HOLD
        }
        return Signal(action, total, reasons)
    }
}
