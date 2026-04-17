package org.example.project.feature.stocktrend.presentation

import org.example.project.feature.stocktrend.domain.LeaderPoolStockEntity
import org.example.project.feature.stocktrend.domain.StockTrendEntity
import org.example.project.feature.stocktrend.domain.TimeframeTrendEntity
import org.example.project.trend.TrendAnalysisResult
import kotlin.math.round

val StockTrendUiState.filteredStatusCards: List<StockTrendStatusCardUi>
    get() = resultItems.toStatusCards(
        expandedSymbols = expandedSymbols,
        detailLoadingSymbols = detailLoadingSymbols,
        filter = signalFilter
    )

val StockTrendUiState.tempStatusCards: List<StockTrendStatusCardUi>
    get() = tempResultItems.toStatusCards(
        expandedSymbols = tempExpandedSymbols,
        detailLoadingSymbols = tempDetailLoadingSymbols,
        filter = null
    )

val StockTrendUiState.leaderPoolCards: List<LeaderPoolStockUi>
    get() = leaderPoolItems

private fun List<StockTrendEntity>.toStatusCards(
    expandedSymbols: Set<String>,
    detailLoadingSymbols: Set<String>,
    filter: SignalFilter?
): List<StockTrendStatusCardUi> = asSequence()
    .filter { item -> filter == null || matchesFilter(item, filter) }
    .map { item ->
        val dayTrendState = item.day.analysis?.trendState?.name ?: "UNKNOWN"
        val isDetailLoading = detailLoadingSymbols.contains(item.symbol)
        StockTrendStatusCardUi(
            symbol = item.symbol,
            trendLabel = toZhState(dayTrendState),
            trendColorKey = dayTrendState.toTrendColorKey(),
            dayText = buildTimeframeText(item.day),
            weekText = buildDetailTimeframeText(item.week, isDetailLoading),
            min30Text = buildDetailTimeframeText(item.min30, isDetailLoading),
            min5Text = buildDetailTimeframeText(item.min5, isDetailLoading),
            isExpanded = expandedSymbols.contains(item.symbol),
            isDetailLoading = isDetailLoading
        )
    }
    .toList()

private fun matchesFilter(item: StockTrendEntity, filter: SignalFilter): Boolean {
    return when (filter) {
        SignalFilter.ALL -> true
        SignalFilter.BREAKOUT -> item.day.analysis?.signal?.name == "BREAKOUT_UP"
        SignalFilter.BREAKDOWN -> item.day.analysis?.signal?.name == "BREAKDOWN_DOWN"
    }
}

private fun String.toTrendColorKey(): TrendColorKey {
    return when (this) {
        "UP" -> TrendColorKey.UP
        "DOWN" -> TrendColorKey.DOWN
        "SIDEWAYS" -> TrendColorKey.SIDEWAYS
        else -> TrendColorKey.UNKNOWN
    }
}

internal fun List<LeaderPoolStockEntity>.toLeaderPoolCards(): List<LeaderPoolStockUi> {
    return map { item ->
        LeaderPoolStockUi(
            symbol = item.symbol,
            name = item.name,
            scoreText = "评分 ${roundTo(item.leaderScore, 1)}",
            themeText = item.primaryTheme ?: "未识别题材",
            statsText = "5日上榜${item.appearanceCount5d}次 | 涨停${item.limitUpCount5d} | 强势${item.strongCount5d} | 炸板${item.blastCount5d} | 最高${item.highestLimitBoard}板",
            statusText = item.latestStatus.toZhLeaderStatus(),
            statusColorKey = item.latestStatus.toTrendColorKey(),
            reasonSummary = item.reasonSummary
        )
    }
}

private fun buildTimeframeText(frame: TimeframeTrendEntity): String {
    if (frame.errorMessage != null) {
        return "错误: ${frame.errorMessage}"
    }
    if (frame.analysis == null) {
        return "无数据"
    }
    return buildResultText(frame.analysis)
}

private fun buildDetailTimeframeText(frame: TimeframeTrendEntity?, isLoading: Boolean): String {
    if (frame == null) {
        return if (isLoading) "加载中..." else "点击展开后加载"
    }
    return buildTimeframeText(frame)
}

private fun buildResultText(result: TrendAnalysisResult): String {
    val slopePart = if (result.line != null) {
        ", 斜率=${roundTo(result.line.slope, 6)}"
    } else {
        ""
    }
    return "状态=${toZhState(result.trendState.name)}, 信号=${toZhSignal(result.signal.name)}, 原因=${toZhReason(result.reason)}, 置信度=${roundTo(result.confidence, 2)}, 样本=${result.usedBars}$slopePart"
}

private fun roundTo(value: Double, digits: Int): Double {
    val factor = (1..digits).fold(1.0) { acc, _ -> acc * 10.0 }
    return round(value * factor) / factor
}

private fun toZhState(value: String): String = when (value) {
    "UP" -> "上升"
    "DOWN" -> "下降"
    "SIDEWAYS" -> "震荡"
    "UNKNOWN" -> "未知"
    else -> value
}

private fun toZhSignal(value: String): String = when (value) {
    "NONE" -> "无"
    "BREAKOUT_UP" -> "向上突破"
    "BREAKDOWN_DOWN" -> "向下跌破"
    else -> value
}

private fun org.example.project.feature.stocktrend.domain.LeaderPoolStockStatus.toZhLeaderStatus(): String = when (this) {
    org.example.project.feature.stocktrend.domain.LeaderPoolStockStatus.LIMIT_UP -> "最新涨停"
    org.example.project.feature.stocktrend.domain.LeaderPoolStockStatus.STRONG -> "最新强势"
    org.example.project.feature.stocktrend.domain.LeaderPoolStockStatus.BLAST -> "最新炸板"
    org.example.project.feature.stocktrend.domain.LeaderPoolStockStatus.UNKNOWN -> "状态未知"
}

private fun toZhReason(value: String): String = when (value) {
    "insufficient_bars" -> "样本不足"
    "insufficient_bars_for_line_detection" -> "样本不足(无法画线)"
    "no_line_detection_in_state" -> "当前状态不画线"
    "not_enough_valid_pivots_for_down_resistance" -> "高点不足(无法画压力线)"
    "close_crossed_above_down_resistance" -> "收盘上破压力线"
    "no_breakout" -> "未突破"
    "not_enough_valid_pivots_for_up_support" -> "低点不足(无法画支撑线)"
    "close_crossed_below_up_support" -> "收盘跌破支撑线"
    "no_breakdown" -> "未跌破"
    else -> value
}
