package org.example.project.feature.stocktrend.presentation

import org.example.project.feature.stocktrend.domain.LeaderPoolStockStatus
import org.example.project.feature.stocktrend.domain.StockTrendEntity

enum class StockTrendPage {
    STATUS,
    LEADERS,
    TEMP,
    SYMBOLS,
    CONFIG
}

enum class SignalFilter {
    ALL,
    BREAKOUT,
    BREAKDOWN
}

data class StockTrendUiState(
    val page: StockTrendPage = StockTrendPage.STATUS,
    val symbols: List<String> = emptyList(),
    val expandedSymbols: Set<String> = emptySet(),
    val detailLoadingSymbols: Set<String> = emptySet(),
    val signalFilter: SignalFilter = SignalFilter.ALL,
    val inputSymbol: String = "",
    val minPriceInput: String = "",
    val maxPriceInput: String = "",
    val token: String = "",
    val limit: String = "100",
    val isLoading: Boolean = false,
    val symbolBatchIsLoading: Boolean = false,
    val lastUpdatedAt: Long? = null,
    val resultItems: List<StockTrendEntity> = emptyList(),
    val leaderPoolIsLoading: Boolean = false,
    val leaderPoolLastUpdatedAt: Long? = null,
    val leaderPoolItems: List<LeaderPoolStockUi> = emptyList(),
    val leaderPoolErrorMessage: String? = null,
    val tempInputSymbols: String = "",
    val tempExpandedSymbols: Set<String> = emptySet(),
    val tempDetailLoadingSymbols: Set<String> = emptySet(),
    val tempIsLoading: Boolean = false,
    val tempLastUpdatedAt: Long? = null,
    val tempResultItems: List<StockTrendEntity> = emptyList(),
    val errorMessage: String? = null
)

data class StockTrendStatusCardUi(
    val symbol: String,
    val trendLabel: String,
    val trendColorKey: TrendColorKey,
    val dayText: String,
    val weekText: String,
    val min30Text: String,
    val min5Text: String,
    val isExpanded: Boolean,
    val isDetailLoading: Boolean
)

data class LeaderPoolStockUi(
    val symbol: String,
    val name: String,
    val scoreText: String,
    val themeText: String,
    val statsText: String,
    val statusText: String,
    val statusColorKey: TrendColorKey,
    val reasonSummary: String
)

enum class TrendColorKey {
    UP,
    DOWN,
    SIDEWAYS,
    UNKNOWN
}

sealed interface StockTrendIntent {
    data object Initialize : StockTrendIntent
    data class SwitchPage(val page: StockTrendPage) : StockTrendIntent
    data class ToggleExpand(val symbol: String) : StockTrendIntent
    data class ToggleTempExpand(val symbol: String) : StockTrendIntent
    data class UpdateSignalFilter(val filter: SignalFilter) : StockTrendIntent
    data class UpdateInputSymbol(val value: String) : StockTrendIntent
    data class UpdateMinPriceInput(val value: String) : StockTrendIntent
    data class UpdateMaxPriceInput(val value: String) : StockTrendIntent
    data class UpdateTempInputSymbols(val value: String) : StockTrendIntent
    data class UpdateToken(val value: String) : StockTrendIntent
    data class UpdateLimit(val value: String) : StockTrendIntent
    data object SaveConfig : StockTrendIntent
    data object AddSymbol : StockTrendIntent
    data object AddSymbolsByPriceRange : StockTrendIntent
    data object ClearAllSymbols : StockTrendIntent
    data class RemoveSymbol(val symbol: String) : StockTrendIntent
    data object AnalyzeAll : StockTrendIntent
    data object RefreshLeaderPool : StockTrendIntent
    data object AnalyzeTemporarySymbols : StockTrendIntent
}

sealed interface StockTrendEffect {
    data class ShowMessage(val message: String) : StockTrendEffect
}

internal fun LeaderPoolStockStatus.toTrendColorKey(): TrendColorKey {
    return when (this) {
        LeaderPoolStockStatus.LIMIT_UP -> TrendColorKey.UP
        LeaderPoolStockStatus.STRONG -> TrendColorKey.SIDEWAYS
        LeaderPoolStockStatus.BLAST -> TrendColorKey.DOWN
        LeaderPoolStockStatus.UNKNOWN -> TrendColorKey.UNKNOWN
    }
}
