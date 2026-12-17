package com.thrissurgold.app

import org.junit.Assert.*
import org.junit.Test

class AnalyticsTest {
    private val rising = (0 until 40).map { 100.0 + it }

    @Test fun forecastContinuesUptrend() {
        val f = Analytics.forecast(rising, 7)
        assertEquals(7, f.size)
        assertTrue(f.last().value > rising.last())
        assertTrue(f.all { it.low <= it.value && it.value <= it.high })
    }

    @Test fun levelsAreOrdered() {
        val l = Analytics.levels(rising + listOf(135.0, 138.0)).associateBy { it.name }
        assertTrue(l.getValue("R2").value > l.getValue("R1").value)
        assertTrue(l.getValue("R1").value > l.getValue("Pivot").value)
        assertTrue(l.getValue("Pivot").value > l.getValue("S1").value)
        assertTrue(l.getValue("S1").value > l.getValue("S2").value)
    }

    @Test fun trendLabels() {
        assertEquals("Bullish", Analytics.trend(rising))
        assertEquals("Bearish", Analytics.trend(rising.reversed()))
        assertEquals("Sideways", Analytics.trend(List(40) { 100.0 }))
    }

    @Test fun monthlyGroupsByMonth() {
        val h = listOf(
            Point("2026-01-05", 0.0, 0.0, 100.0, 0.0), Point("2026-01-20", 0.0, 0.0, 200.0, 0.0),
            Point("2026-02-01", 0.0, 0.0, 300.0, 0.0),
        )
        val m = Analytics.monthly(h)
        assertEquals(listOf("Jan 26", "Feb 26"), m.map { it.first })
        assertEquals(150.0, m[0].second, 0.001)
    }

    @Test fun parsesPipelineJson() {
        val json = """{"updated":"2026-12-17T08:00:00Z","usd_oz":3600.5,"usd_inr":90.1,"factor":1.14,"calibrated_on":null,
            "history":[{"d":"2026-12-17","usd":3600.5,"fx":90.1,"r24":12000.5,"r916":10992.5}]}"""
        val s = Repository.parse(json)
        assertNull(s.calibratedOn)
        assertEquals(1, s.history.size)
        assertEquals(12000.5, s.history[0].r24, 0.001)
    }

    @Test fun rsiExtremes() {
        assertEquals(100.0, Analytics.rsi(rising)!!, 0.001)
        assertEquals(0.0, Analytics.rsi(rising.reversed())!!, 0.001)
    }

    @Test fun signalHasThreeReasonsAndMatchesScore() {
        for (series in listOf(rising, rising.reversed(), List(40) { 100.0 })) {
            val s = Analytics.signal(series)
            assertEquals(3, s.reasons.size)
            assertEquals(s.reasons.sumOf { it.score }, s.score)
            val expected = if (s.score >= 2) Action.BUY else if (s.score <= -2) Action.SELL else Action.HOLD
            assertEquals(expected, s.action)
        }
        assertEquals(Action.HOLD, Analytics.signal(List(40) { 100.0 }).action)
    }

    @Test fun trendlineOfStraightLine() {
        val t = Analytics.trendline(rising)!!
        assertEquals(1.0, t.slope, 1e-9)
        assertEquals(100.0, t.at(0.0), 1e-9)
        assertEquals(0.0, t.sigma, 1e-9)
    }

    @Test fun levelsUseHighsAndLows() {
        val closes = List(20) { 100.0 }
        val l = Analytics.levels(closes, 14, highs = List(20) { 110.0 }, lows = List(20) { 90.0 }).associateBy { it.name }
        assertTrue(l.getValue("R2").value > 110.0)
        assertTrue(l.getValue("S2").value < 90.0)
    }
}
