package org.example.project.feature.stocktrend.domain

import org.example.project.trend.TrendAnalysisResult

enum class KTimeframe(val value: String, val label: String) {
    DAY("d", "日K"),
    WEEK("w", "周K"),
    MIN_30("30", "30分K"),
    MIN_5("5", "5分K")
}

data class StockApiParams(
    val token: String,
    val limit: Int,
    val adjust: String = "n"
)

data class TimeframeTrendEntity(
    val timeframe: KTimeframe,
    val analysis: TrendAnalysisResult?,
    val errorMessage: String? = null
)

data class StockTrendDetailEntity(
    val week: TimeframeTrendEntity,
    val min30: TimeframeTrendEntity,
    val min5: TimeframeTrendEntity
)

data class StockTrendEntity(
    val symbol: String,
    val day: TimeframeTrendEntity,
    val week: TimeframeTrendEntity? = null,
    val min30: TimeframeTrendEntity? = null,
    val min5: TimeframeTrendEntity? = null
)

enum class LeaderPoolStockStatus {
    LIMIT_UP,
    STRONG,
    BLAST,
    UNKNOWN
}

data class LeaderPoolStockEntity(
    val symbol: String,
    val name: String,
    val leaderScore: Double,
    val primaryTheme: String? = null,
    val appearanceCount5d: Int,
    val limitUpCount5d: Int,
    val strongCount5d: Int,
    val blastCount5d: Int,
    val highestLimitBoard: Int,
    val latestStatus: LeaderPoolStockStatus,
    val reasonSummary: String
)

data class LeaderPoolEntity(
    val windowDays: Int,
    val generatedAt: Long,
    val items: List<LeaderPoolStockEntity>
)

data class LeaderPoolSnapshotEntity(
    val pool: LeaderPoolEntity? = null,
    val lastUpdatedAt: Long? = null
)

data class StockTrendConfig(
    val token: String = "",
    val limit: Int = 100
)

data class StockTrendPrefsEntity(
    val symbols: List<String>,
    val config: StockTrendConfig
)

data class PriceRangeBatchAddResultEntity(
    val savedSymbols: List<String>,
    val matchedSymbols: List<String>
)

sealed interface StockTrendError {
    data object InvalidSymbol : StockTrendError
    data object InvalidPriceRange : StockTrendError
    data object EmptySymbolList : StockTrendError
    data object EmptySymbolInput : StockTrendError
    data object EmptyToken : StockTrendError
    data class Network(val message: String) : StockTrendError
    data class Unexpected(val message: String) : StockTrendError
}

sealed interface DomainResult<out T> {
    data class Success<T>(val value: T) : DomainResult<T>
    data class Failure(val error: StockTrendError) : DomainResult<Nothing>
}
