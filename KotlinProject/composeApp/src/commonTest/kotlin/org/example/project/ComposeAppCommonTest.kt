package org.example.project

import org.example.project.trend.KLine
import org.example.project.trend.ShortTermTrendAnalyzer
import org.example.project.trend.TrendConfig
import org.example.project.trend.TrendSignal
import org.example.project.trend.TrendState
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ComposeAppCommonTest {

    @Test
    fun detectDowntrendBreakout() {
        val data = buildDowntrendWithLatestBreakout()
        val result = ShortTermTrendAnalyzer.analyze(
            kLines = data,
            config = TrendConfig(minBars = 40, lineLookback = 50, maWindow = 12, slopeWindow = 10)
        )

        assertEquals(TrendState.DOWN, result.trendState)
        assertEquals(TrendSignal.BREAKOUT_UP, result.signal)
        assertTrue(result.line != null)
    }

    @Test
    fun detectUptrendBreakdown() {
        val data = buildUptrendWithLatestBreakdown()
        val result = ShortTermTrendAnalyzer.analyze(
            kLines = data,
            config = TrendConfig(minBars = 40, lineLookback = 50, maWindow = 12, slopeWindow = 10)
        )

        assertEquals(TrendState.UP, result.trendState)
        assertEquals(TrendSignal.BREAKDOWN_DOWN, result.signal)
        assertTrue(result.line != null)
    }

    @Test
    fun returnLowConfidenceWhenBarsTooShort() {
        val data = List(20) { i ->
            val close = 100.0 + i * 0.2
            KLine(
                open = close - 0.3,
                high = close + 0.8,
                low = close - 0.9,
                close = close
            )
        }
        val result = ShortTermTrendAnalyzer.analyze(
            kLines = data,
            config = TrendConfig(minBars = 60)
        )

        assertEquals(TrendSignal.NONE, result.signal)
        assertEquals("insufficient_bars_for_line_detection", result.reason)
        assertTrue(result.confidence <= 0.45)
    }

    private fun buildDowntrendWithLatestBreakout(): List<KLine> {
        val bars = mutableListOf<KLine>()
        val base = 120.0
        for (i in 0 until 59) {
            val trend = base - i * 0.7
            val pivotBoost = when (i) {
                8 -> 3.5
                23 -> 2.8
                40 -> 2.1
                else -> 0.0
            }
            val close = trend - 0.2 + (if (i % 2 == 0) -0.15 else 0.15)
            val high = close + 1.2 + pivotBoost
            val low = close - 1.1
            bars += KLine(open = close - 0.4, high = high, low = low, close = close)
        }

        val prevClose = 79.0
        bars += KLine(open = 79.2, high = 80.4, low = 78.0, close = prevClose)
        val latestClose = 79.8
        bars += KLine(open = 79.1, high = 82.0, low = 78.8, close = latestClose)
        return bars
    }

    private fun buildUptrendWithLatestBreakdown(): List<KLine> {
        val bars = mutableListOf<KLine>()
        val base = 70.0
        for (i in 0 until 59) {
            val trend = base + i * 0.65
            val pivotDrop = when (i) {
                7 -> 3.0
                24 -> 2.4
                42 -> 1.8
                else -> 0.0
            }
            val close = trend + 0.2 + (if (i % 2 == 0) -0.12 else 0.12)
            val low = close - 1.1 - pivotDrop
            val high = close + 1.0
            bars += KLine(open = close - 0.3, high = high, low = low, close = close)
        }

        val prevClose = 111.2
        bars += KLine(open = 110.9, high = 112.0, low = 110.1, close = prevClose)
        val latestClose = 103.6
        bars += KLine(open = 109.8, high = 110.2, low = 102.8, close = latestClose)
        return bars
    }
}
