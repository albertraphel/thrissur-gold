package com.thrissurgold.app

import kotlin.math.pow
import kotlin.math.sqrt

data class Point(val date: String, val usd: Double, val fx: Double, val r24: Double, val r916: Double)

data class Snapshot(
    val updated: String,
    val usdOz: Double,
    val usdInr: Double,
    val factor: Double,
    val calibratedOn: String?,
    val history: List<Point>,
)

data class Forecast(val day: Int, val value: Double, val low: Double, val high: Double)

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
    fun levels(values: List<Double>, window: Int = 14): List<Level> {
        val w = values.takeLast(window)
        if (w.size < 3) return emptyList()
        val h = w.max()
        val l = w.min()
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
}
