package org.example.project.feature.stocktrend.data

import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.supervisorScope
import org.example.project.feature.stocktrend.domain.DomainResult
import org.example.project.feature.stocktrend.domain.KTimeframe
import org.example.project.feature.stocktrend.domain.StockApiParams
import org.example.project.feature.stocktrend.domain.StockTrendConfig
import org.example.project.feature.stocktrend.domain.StockTrendDetailEntity
import org.example.project.feature.stocktrend.domain.StockTrendEntity
import org.example.project.feature.stocktrend.domain.StockTrendError
import org.example.project.feature.stocktrend.domain.StockTrendPrefsEntity
import org.example.project.feature.stocktrend.domain.StockTrendRepository
import org.example.project.feature.stocktrend.domain.TimeframeTrendEntity
import org.example.project.feature.stocktrend.domain.isMainBoardCode
import org.example.project.feature.stocktrend.domain.normalizeMainBoardSymbol
import org.example.project.trend.KLine
import org.example.project.trend.ShortTermTrendAnalyzer
import org.example.project.trend.TrendAnalysisResult
import org.example.project.trend.TrendConfig

internal typealias StockTrendAnalyzer = (List<KLine>) -> TrendAnalysisResult

internal class StockTrendRepositoryImpl(
    private val remoteDataSource: StockTrendRemoteDataSource = MairuiRemoteDataSource(),
    private val localDataSource: StockTrendLocalDataSource = StockPrefsLocalDataSource(),
    private val analyzer: StockTrendAnalyzer = { bars ->
        ShortTermTrendAnalyzer.analyze(
            kLines = bars,
            config = TrendConfig(
                minBars = 2,
                lineLookback = bars.size.coerceAtLeast(2)
            )
        )
    }
) : StockTrendRepository {
    override suspend fun getSavedPrefs(): DomainResult<StockTrendPrefsEntity> {
        return DomainResult.Success(
            StockTrendPrefsEntity(
                symbols = localDataSource.getSymbols(),
                config = localDataSource.getConfig()
            )
        )
    }

    override suspend fun addSymbol(symbol: String): DomainResult<List<String>> {
        val merged = (localDataSource.getSymbols() + symbol).distinct().sorted()
        localDataSource.saveSymbols(merged)
        return DomainResult.Success(merged)
    }

    override suspend fun addSymbols(symbols: List<String>): DomainResult<List<String>> {
        val merged = (localDataSource.getSymbols() + symbols).distinct().sorted()
        localDataSource.saveSymbols(merged)
        return DomainResult.Success(merged)
    }

    override suspend fun clearSymbols(): DomainResult<List<String>> {
        localDataSource.saveSymbols(emptyList())
        return DomainResult.Success(emptyList())
    }

    override suspend fun removeSymbol(symbol: String): DomainResult<List<String>> {
        val next = localDataSource.getSymbols().filterNot { it == symbol }.sorted()
        localDataSource.saveSymbols(next)
        return DomainResult.Success(next)
    }

    override suspend fun saveConfig(config: StockTrendConfig): DomainResult<StockTrendConfig> {
        localDataSource.saveConfig(config)
        return DomainResult.Success(config)
    }

    override suspend fun analyzeSymbols(
        symbols: List<String>,
        params: StockApiParams
    ): DomainResult<List<StockTrendEntity>> = supervisorScope {
        try {
            val results = symbols.distinct().sorted().map { symbol ->
                async {
                    val dayDeferred = async { fetchAndAnalyze(symbol, KTimeframe.DAY, params) }
                    StockTrendEntity(
                        symbol = symbol,
                        day = dayDeferred.await(),
                        week = null,
                        min30 = null,
                        min5 = null
                    )
                }
            }.awaitAll()
            DomainResult.Success(results)
        } catch (t: Throwable) {
            DomainResult.Failure(StockTrendError.Unexpected(t.message ?: "unexpected_error"))
        }
    }

    override suspend fun loadSymbolDetails(
        symbol: String,
        params: StockApiParams
    ): DomainResult<StockTrendDetailEntity> = supervisorScope {
        try {
            val weekDeferred = async { fetchAndAnalyze(symbol, KTimeframe.WEEK, params) }
            val min30Deferred = async { fetchAndAnalyze(symbol, KTimeframe.MIN_30, params) }
            val min5Deferred = async { fetchAndAnalyze(symbol, KTimeframe.MIN_5, params) }
            DomainResult.Success(
                StockTrendDetailEntity(
                    week = weekDeferred.await(),
                    min30 = min30Deferred.await(),
                    min5 = min5Deferred.await()
                )
            )
        } catch (t: Throwable) {
            DomainResult.Failure(StockTrendError.Unexpected(t.message ?: "unexpected_error"))
        }
    }

    override suspend fun loadMainBoardSymbolsByPriceRange(
        minPrice: Double,
        maxPrice: Double,
        params: StockApiParams
    ): DomainResult<List<String>> = supervisorScope {
        try {
            val symbolResult = remoteDataSource.fetchAllSymbols(params)
            val mainBoardCodes = when (symbolResult) {
                is DomainResult.Success -> symbolResult.value.asSequence()
                    .filter { isEligibleMainBoardSymbol(it) }
                    .map { it.symbol.substringBefore('.') }
                    .distinct()
                    .toList()

                is DomainResult.Failure -> return@supervisorScope symbolResult
            }

            val matched = mainBoardCodes
                .chunked(20)
                .map { codes ->
                    async { remoteDataSource.fetchRealtimeBatch(codes, params) }
                }
                .awaitAll()
                .flatMap { result ->
                    when (result) {
                        is DomainResult.Success -> result.value
                        is DomainResult.Failure -> emptyList()
                    }
                }
                .filter { it.price in minPrice..maxPrice }
                .mapNotNull { normalizeMainBoardSymbol(it.symbol) }
                .distinct()
                .sorted()

            DomainResult.Success(matched)
        } catch (t: Throwable) {
            DomainResult.Failure(StockTrendError.Unexpected(t.message ?: "unexpected_error"))
        }
    }

    private suspend fun fetchAndAnalyze(
        symbol: String,
        timeframe: KTimeframe,
        params: StockApiParams
    ): TimeframeTrendEntity {
        return when (val response = remoteDataSource.fetchKLines(symbol, timeframe, params)) {
            is DomainResult.Success -> {
                TimeframeTrendEntity(
                    timeframe = timeframe,
                    analysis = analyzer(response.value),
                    errorMessage = null
                )
            }

            is DomainResult.Failure -> {
                TimeframeTrendEntity(
                    timeframe = timeframe,
                    analysis = null,
                    errorMessage = response.error.toReadableMessage()
                )
            }
        }
    }
}

private fun isEligibleMainBoardSymbol(dto: MairuiSymbolDto): Boolean {
    val code = dto.symbol.substringBefore('.').trim().uppercase()
    return isMainBoardCode(code) && !dto.name.contains("ST")
}

private fun StockTrendError.toReadableMessage(): String {
    return when (this) {
        StockTrendError.EmptySymbolList -> "empty_symbol_list"
        StockTrendError.EmptySymbolInput -> "empty_symbol_input"
        StockTrendError.EmptyToken -> "empty_token"
        StockTrendError.InvalidSymbol -> "invalid_symbol"
        StockTrendError.InvalidPriceRange -> "invalid_price_range"
        is StockTrendError.Network -> "network:${message}"
        is StockTrendError.Unexpected -> "unexpected:${message}"
    }
}
