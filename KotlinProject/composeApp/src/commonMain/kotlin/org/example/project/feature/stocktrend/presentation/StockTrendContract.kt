package org.example.project.feature.stocktrend.presentation

import org.example.project.feature.stocktrend.domain.StockTrendEntity

enum class StockTrendPage {
    STATUS,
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
    val token: String = "",
    val limit: String = "100",
    val isLoading: Boolean = false,
    val lastUpdatedAt: Long? = null,
    val resultItems: List<StockTrendEntity> = emptyList(),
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
    data class UpdateTempInputSymbols(val value: String) : StockTrendIntent
    data class UpdateToken(val value: String) : StockTrendIntent
    data class UpdateLimit(val value: String) : StockTrendIntent
    data object SaveConfig : StockTrendIntent
    data object AddSymbol : StockTrendIntent
    data class RemoveSymbol(val symbol: String) : StockTrendIntent
    data object AnalyzeAll : StockTrendIntent
    data object AnalyzeTemporarySymbols : StockTrendIntent
}

sealed interface StockTrendEffect {
    data class ShowMessage(val message: String) : StockTrendEffect
}
