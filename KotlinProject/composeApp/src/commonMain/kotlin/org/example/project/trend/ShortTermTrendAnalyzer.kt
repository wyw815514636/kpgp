package org.example.project.trend

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

data class KLine(
    val open: Double,
    val high: Double,
    val low: Double,
    val close: Double,
    val volume: Double = 0.0,
    val label: String? = null
)

enum class TrendState {
    UP,
    DOWN,
    SIDEWAYS,
    UNKNOWN
}

enum class TrendSignal {
    NONE,
    BREAKOUT_UP,
    BREAKDOWN_DOWN
}

enum class TrendLineType {
    DOWN_RESISTANCE,
    UP_SUPPORT
}

data class TrendLine(
    val slope: Double,
    val intercept: Double,
    val pivotIndices: List<Int>
)

data class TrendConfig(
    val minBars: Int = 60,
    val maWindow: Int = 20,
    val slopeWindow: Int = 15,
    val pivotLeft: Int = 2,
    val pivotRight: Int = 2,
    val lineLookback: Int = 60,
    val minPivotPoints: Int = 2,
    val upSlopeThreshold: Double = 0.0018,
    val downSlopeThreshold: Double = -0.0018,
    val sidewaysSlopeThreshold: Double = 0.0010
)

data class TrendAnalysisResult(
    val trendState: TrendState,
    val signal: TrendSignal,
    val lineType: TrendLineType?,
    val line: TrendLine?,
    val previousLineValue: Double?,
    val latestLineValue: Double?,
    val confidence: Double,
    val reason: String,
    val usedBars: Int
)

object ShortTermTrendAnalyzer {
    fun analyze(kLines: List<KLine>, config: TrendConfig = TrendConfig()): TrendAnalysisResult {
        if (kLines.size < 2) {
            return TrendAnalysisResult(
                trendState = TrendState.UNKNOWN,
                signal = TrendSignal.NONE,
                lineType = null,
                line = null,
                previousLineValue = null,
                latestLineValue = null,
                confidence = 0.0,
                reason = "insufficient_bars",
                usedBars = kLines.size
            )
        }

        val currentState = classifyTrendState(kLines, config)
        val preBreakState = classifyTrendState(kLines.dropLast(1), config)
        val stateForSignal = if (preBreakState != TrendState.UNKNOWN) preBreakState else currentState
        val confidence = estimateConfidence(kLines, stateForSignal, config)
        if (kLines.size < config.minBars) {
            return TrendAnalysisResult(
                trendState = stateForSignal,
                signal = TrendSignal.NONE,
                lineType = null,
                line = null,
                previousLineValue = null,
                latestLineValue = null,
                confidence = min(confidence, 0.45),
                reason = "insufficient_bars_for_line_detection",
                usedBars = kLines.size
            )
        }

        val downSide = detectBreakoutFromDownResistance(kLines, config, confidence)
        val upSide = detectBreakdownFromUpSupport(kLines, config, confidence)

        if (upSide.signal == TrendSignal.BREAKDOWN_DOWN) {
            return upSide.copy(trendState = stateForSignal)
        }
        if (downSide.signal == TrendSignal.BREAKOUT_UP) {
            return downSide.copy(trendState = stateForSignal)
        }

        return when (stateForSignal) {
            TrendState.DOWN -> downSide.copy(trendState = stateForSignal)
            TrendState.UP -> upSide.copy(trendState = stateForSignal)
            TrendState.SIDEWAYS, TrendState.UNKNOWN -> TrendAnalysisResult(
                trendState = stateForSignal,
                signal = TrendSignal.NONE,
                lineType = null,
                line = null,
                previousLineValue = null,
                latestLineValue = null,
                confidence = confidence,
                reason = "no_line_detection_in_state",
                usedBars = kLines.size
            )
        }
    }

    private fun classifyTrendState(kLines: List<KLine>, config: TrendConfig): TrendState {
        if (kLines.size < max(config.maWindow, config.slopeWindow)) {
            return TrendState.UNKNOWN
        }

        val closes = kLines.map { it.close }
        val latestClose = closes.last()
        val ma = closes.takeLast(config.maWindow).average()
        val slope = normalizedSlope(closes, config.slopeWindow) ?: return TrendState.UNKNOWN

        return when {
            slope > config.upSlopeThreshold && latestClose >= ma -> TrendState.UP
            slope < config.downSlopeThreshold && latestClose <= ma -> TrendState.DOWN
            abs(slope) <= config.sidewaysSlopeThreshold -> TrendState.SIDEWAYS
            else -> TrendState.SIDEWAYS
        }
    }

    private fun detectBreakoutFromDownResistance(
        kLines: List<KLine>,
        config: TrendConfig,
        baseConfidence: Double
    ): TrendAnalysisResult {
        val pivots = findPivotHighIndices(kLines, config.pivotLeft, config.pivotRight)
        val line = fitLine(
            indices = pivots.filter { it >= kLines.size - config.lineLookback },
            values = kLines.map { it.high },
            slopeMustBePositive = false,
            minPivotPoints = config.minPivotPoints
        )
            ?: return TrendAnalysisResult(
                trendState = TrendState.DOWN,
                signal = TrendSignal.NONE,
                lineType = TrendLineType.DOWN_RESISTANCE,
                line = null,
                previousLineValue = null,
                latestLineValue = null,
                confidence = baseConfidence * 0.8,
                reason = "not_enough_valid_pivots_for_down_resistance",
                usedBars = kLines.size
            )

        val prevIndex = kLines.lastIndex - 1
        val latestIndex = kLines.lastIndex
        val prevLine = lineAt(line, prevIndex)
        val latestLine = lineAt(line, latestIndex)

        val prevPrice = kLines[prevIndex].close
        val latestClose = kLines[latestIndex].close
        val latestHigh = kLines[latestIndex].high
        val isBreakout = prevPrice <= prevLine && (latestClose > latestLine || latestHigh > latestLine)

        return TrendAnalysisResult(
            trendState = TrendState.DOWN,
            signal = if (isBreakout) TrendSignal.BREAKOUT_UP else TrendSignal.NONE,
            lineType = TrendLineType.DOWN_RESISTANCE,
            line = line,
            previousLineValue = prevLine,
            latestLineValue = latestLine,
            confidence = if (isBreakout) min(1.0, baseConfidence + 0.1) else baseConfidence,
            reason = if (isBreakout) "close_crossed_above_down_resistance" else "no_breakout",
            usedBars = kLines.size
        )
    }

    private fun detectBreakdownFromUpSupport(
        kLines: List<KLine>,
        config: TrendConfig,
        baseConfidence: Double
    ): TrendAnalysisResult {
        val pivots = findPivotLowIndices(kLines, config.pivotLeft, config.pivotRight)
        val line = fitLine(
            indices = pivots.filter { it >= kLines.size - config.lineLookback },
            values = kLines.map { it.low },
            slopeMustBePositive = true,
            minPivotPoints = config.minPivotPoints
        )
            ?: return TrendAnalysisResult(
                trendState = TrendState.UP,
                signal = TrendSignal.NONE,
                lineType = TrendLineType.UP_SUPPORT,
                line = null,
                previousLineValue = null,
                latestLineValue = null,
                confidence = baseConfidence * 0.8,
                reason = "not_enough_valid_pivots_for_up_support",
                usedBars = kLines.size
            )

        val prevIndex = kLines.lastIndex - 1
        val latestIndex = kLines.lastIndex
        val prevLine = lineAt(line, prevIndex)
        val latestLine = lineAt(line, latestIndex)

        val prevPrice = kLines[prevIndex].close
        val latestClose = kLines[latestIndex].close
        val latestLow = kLines[latestIndex].low
        val isBreakdown = prevPrice >= prevLine && (latestClose < latestLine || latestLow < latestLine)

        return TrendAnalysisResult(
            trendState = TrendState.UP,
            signal = if (isBreakdown) TrendSignal.BREAKDOWN_DOWN else TrendSignal.NONE,
            lineType = TrendLineType.UP_SUPPORT,
            line = line,
            previousLineValue = prevLine,
            latestLineValue = latestLine,
            confidence = if (isBreakdown) min(1.0, baseConfidence + 0.1) else baseConfidence,
            reason = if (isBreakdown) "close_crossed_below_up_support" else "no_breakdown",
            usedBars = kLines.size
        )
    }

    private fun findPivotHighIndices(kLines: List<KLine>, left: Int, right: Int): List<Int> {
        val indices = mutableListOf<Int>()
        for (i in left until (kLines.size - right)) {
            val value = kLines[i].high
            var isPivot = true
            for (j in (i - left)..(i + right)) {
                if (j == i) {
                    continue
                }
                if (kLines[j].high >= value) {
                    isPivot = false
                    break
                }
            }
            if (isPivot) {
                indices += i
            }
        }
        return indices
    }

    private fun findPivotLowIndices(kLines: List<KLine>, left: Int, right: Int): List<Int> {
        val indices = mutableListOf<Int>()
        for (i in left until (kLines.size - right)) {
            val value = kLines[i].low
            var isPivot = true
            for (j in (i - left)..(i + right)) {
                if (j == i) {
                    continue
                }
                if (kLines[j].low <= value) {
                    isPivot = false
                    break
                }
            }
            if (isPivot) {
                indices += i
            }
        }
        return indices
    }

    private fun fitLine(
        indices: List<Int>,
        values: List<Double>,
        slopeMustBePositive: Boolean,
        minPivotPoints: Int
    ): TrendLine? {
        if (indices.size < minPivotPoints) {
            return null
        }
        val xMean = indices.average()
        val yMean = indices.map { values[it] }.average()

        var numerator = 0.0
        var denominator = 0.0
        for (index in indices) {
            val dx = index - xMean
            numerator += dx * (values[index] - yMean)
            denominator += dx * dx
        }
        if (denominator == 0.0) {
            return null
        }

        val slope = numerator / denominator
        if (slopeMustBePositive && slope <= 0.0) {
            return null
        }
        if (!slopeMustBePositive && slope >= 0.0) {
            return null
        }

        val intercept = yMean - slope * xMean
        return TrendLine(slope = slope, intercept = intercept, pivotIndices = indices)
    }

    private fun lineAt(line: TrendLine, x: Int): Double = line.slope * x + line.intercept

    private fun normalizedSlope(closes: List<Double>, window: Int): Double? {
        if (closes.size < window || window < 2) {
            return null
        }

        val segment = closes.takeLast(window)
        val xMean = (window - 1) / 2.0
        val yMean = segment.average()
        if (yMean == 0.0) {
            return null
        }

        var numerator = 0.0
        var denominator = 0.0
        for (i in segment.indices) {
            val dx = i - xMean
            numerator += dx * (segment[i] - yMean)
            denominator += dx * dx
        }
        if (denominator == 0.0) {
            return null
        }

        val slope = numerator / denominator
        return slope / yMean
    }

    private fun estimateConfidence(kLines: List<KLine>, state: TrendState, config: TrendConfig): Double {
        if (state == TrendState.UNKNOWN) {
            return 0.0
        }

        val closes = kLines.map { it.close }
        val slope = normalizedSlope(closes, min(config.slopeWindow, closes.size)) ?: return 0.2
        val slopeStrength = min(1.0, abs(slope) / max(abs(config.upSlopeThreshold), abs(config.downSlopeThreshold)))
        val barsFactor = min(1.0, kLines.size.toDouble() / (config.minBars * 1.5))
        return (0.35 + 0.4 * slopeStrength + 0.25 * barsFactor).coerceIn(0.0, 1.0)
    }
}
