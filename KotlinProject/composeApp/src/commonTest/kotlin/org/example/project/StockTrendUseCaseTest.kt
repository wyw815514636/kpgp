package org.example.project

import kotlinx.coroutines.test.runTest
import org.example.project.feature.stocktrend.domain.AddStockSymbolUseCase
import org.example.project.feature.stocktrend.domain.AddSymbolsByPriceRangeUseCase
import org.example.project.feature.stocktrend.domain.ClearStockSymbolsUseCase
import org.example.project.feature.stocktrend.domain.DomainResult
import org.example.project.feature.stocktrend.domain.LeaderPoolEntity
import org.example.project.feature.stocktrend.domain.LeaderPoolRepository
import org.example.project.feature.stocktrend.domain.LeaderPoolSnapshotEntity
import org.example.project.feature.stocktrend.domain.LeaderPoolStockEntity
import org.example.project.feature.stocktrend.domain.LeaderPoolStockStatus
import org.example.project.feature.stocktrend.domain.LoadStockTrendDetailsUseCase
import org.example.project.feature.stocktrend.domain.LoadLeaderPoolSnapshotUseCase
import org.example.project.feature.stocktrend.domain.ParseTemporarySymbolsUseCase
import org.example.project.feature.stocktrend.domain.RefreshLeaderPoolUseCase
import org.example.project.feature.stocktrend.domain.StockApiParams
import org.example.project.feature.stocktrend.domain.StockTrendConfig
import org.example.project.feature.stocktrend.domain.StockTrendDetailEntity
import org.example.project.feature.stocktrend.domain.StockTrendEntity
import org.example.project.feature.stocktrend.domain.StockTrendError
import org.example.project.feature.stocktrend.domain.StockTrendPrefsEntity
import org.example.project.feature.stocktrend.domain.StockTrendRepository
import org.example.project.feature.stocktrend.domain.TimeframeTrendEntity
import org.example.project.feature.stocktrend.domain.KTimeframe
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class StockTrendUseCaseTest {
    @Test
    fun addSymbol_successWithAutoSuffixForShanghaiMainBoard() = runTest {
        val repository = FakeRepository()
        val useCase = AddStockSymbolUseCase(repository)
        val result = useCase("600149")

        val success = assertIs<DomainResult.Success<List<String>>>(result)
        assertEquals(listOf("600149.SH"), success.value)
    }

    @Test
    fun addSymbol_successWithAutoSuffixForShenzhenMainBoard() = runTest {
        val repository = FakeRepository()
        val useCase = AddStockSymbolUseCase(repository)
        val result = useCase("001289")

        val success = assertIs<DomainResult.Success<List<String>>>(result)
        assertEquals(listOf("001289.SZ"), success.value)
    }

    @Test
    fun addSymbol_failWhenSuffixDoesNotMatchBoard() = runTest {
        val repository = FakeRepository()
        val useCase = AddStockSymbolUseCase(repository)
        val result = useCase("600149.SZ")

        val failure = assertIs<DomainResult.Failure>(result)
        assertEquals(StockTrendError.InvalidSymbol, failure.error)
    }

    @Test
    fun addSymbol_failWhenNotMainBoardCode() = runTest {
        val repository = FakeRepository()
        val useCase = AddStockSymbolUseCase(repository)
        val result = useCase("300750")

        val failure = assertIs<DomainResult.Failure>(result)
        assertEquals(StockTrendError.InvalidSymbol, failure.error)
    }

    @Test
    fun addSymbol_failWhenShenzhenDepositaryReceiptRange() = runTest {
        val repository = FakeRepository()
        val useCase = AddStockSymbolUseCase(repository)
        val result = useCase("001050")

        val failure = assertIs<DomainResult.Failure>(result)
        assertEquals(StockTrendError.InvalidSymbol, failure.error)
    }

    @Test
    fun loadDetails_failWhenTokenEmpty() = runTest {
        val repository = FakeRepository()
        val useCase = LoadStockTrendDetailsUseCase(repository)

        val result = useCase("600149.SH", StockApiParams(token = "", limit = 100))

        val failure = assertIs<DomainResult.Failure>(result)
        assertEquals(StockTrendError.EmptyToken, failure.error)
    }

    @Test
    fun parseTemporarySymbols_successWithMultiSeparatorAndDistinct() = runTest {
        val useCase = ParseTemporarySymbolsUseCase()

        val result = useCase("600149, 002565.sz\n600149.SH  000001")

        val success = assertIs<DomainResult.Success<List<String>>>(result)
        assertEquals(listOf("600149.SH", "002565.SZ", "000001.SZ"), success.value)
    }

    @Test
    fun parseTemporarySymbols_failWhenInputEmpty() = runTest {
        val useCase = ParseTemporarySymbolsUseCase()

        val result = useCase("   \n ， ")

        val failure = assertIs<DomainResult.Failure>(result)
        assertEquals(StockTrendError.EmptySymbolInput, failure.error)
    }

    @Test
    fun loadLeaderPoolSnapshot_returnsCachedSnapshot() = runTest {
        val snapshot = LeaderPoolSnapshotEntity(
            pool = LeaderPoolEntity(
                windowDays = 5,
                generatedAt = 123L,
                items = listOf(
                    LeaderPoolStockEntity(
                        symbol = "600000.SH",
                        name = "浦发银行",
                        leaderScore = 88.0,
                        primaryTheme = "银行",
                        appearanceCount5d = 4,
                        limitUpCount5d = 2,
                        strongCount5d = 1,
                        blastCount5d = 0,
                        highestLimitBoard = 2,
                        latestStatus = LeaderPoolStockStatus.LIMIT_UP,
                        reasonSummary = "test"
                    )
                )
            ),
            lastUpdatedAt = 123L
        )
        val useCase = LoadLeaderPoolSnapshotUseCase(FakeLeaderPoolRepository(snapshot = snapshot))

        val result = useCase()

        val success = assertIs<DomainResult.Success<LeaderPoolSnapshotEntity>>(result)
        assertEquals(snapshot, success.value)
    }

    @Test
    fun refreshLeaderPool_failWhenTokenEmpty() = runTest {
        val useCase = RefreshLeaderPoolUseCase(FakeLeaderPoolRepository())

        val result = useCase(StockApiParams(token = "", limit = 100), generatedAt = 1L)

        val failure = assertIs<DomainResult.Failure>(result)
        assertEquals(StockTrendError.EmptyToken, failure.error)
    }

    @Test
    fun addSymbolsByPriceRange_failWhenRangeInvalid() = runTest {
        val useCase = AddSymbolsByPriceRangeUseCase(FakeRepository())

        val result = useCase("30", "10", StockApiParams(token = "token", limit = 100))

        val failure = assertIs<DomainResult.Failure>(result)
        assertEquals(StockTrendError.InvalidPriceRange, failure.error)
    }

    @Test
    fun addSymbolsByPriceRange_successAddsDistinctSymbols() = runTest {
        val useCase = AddSymbolsByPriceRangeUseCase(FakeRepository())

        val result = useCase("5", "30", StockApiParams(token = "token", limit = 100))

        val success = assertIs<DomainResult.Success<org.example.project.feature.stocktrend.domain.PriceRangeBatchAddResultEntity>>(result)
        assertEquals(listOf("600000.SH", "000001.SZ"), success.value.matchedSymbols)
        assertEquals(listOf("600000.SH", "000001.SZ"), success.value.savedSymbols)
    }

    @Test
    fun clearStockSymbols_successReturnsEmptyList() = runTest {
        val useCase = ClearStockSymbolsUseCase(FakeRepository())

        val result = useCase()

        val success = assertIs<DomainResult.Success<List<String>>>(result)
        assertEquals(emptyList(), success.value)
    }

    private class FakeRepository : StockTrendRepository {
        private val symbols = mutableListOf<String>()

        override suspend fun getSavedPrefs(): DomainResult<StockTrendPrefsEntity> {
            return DomainResult.Success(
                StockTrendPrefsEntity(
                    symbols = symbols.toList(),
                    config = StockTrendConfig()
                )
            )
        }

        override suspend fun addSymbol(symbol: String): DomainResult<List<String>> {
            symbols += symbol
            return DomainResult.Success(symbols.distinct())
        }

        override suspend fun addSymbols(symbols: List<String>): DomainResult<List<String>> {
            this.symbols += symbols
            return DomainResult.Success(this.symbols.distinct())
        }

        override suspend fun removeSymbol(symbol: String): DomainResult<List<String>> {
            symbols.remove(symbol)
            return DomainResult.Success(symbols.toList())
        }

        override suspend fun clearSymbols(): DomainResult<List<String>> {
            symbols.clear()
            return DomainResult.Success(emptyList())
        }

        override suspend fun analyzeSymbols(
            symbols: List<String>,
            params: StockApiParams
        ): DomainResult<List<StockTrendEntity>> {
            return DomainResult.Success(emptyList())
        }

        override suspend fun loadSymbolDetails(
            symbol: String,
            params: StockApiParams
        ): DomainResult<StockTrendDetailEntity> {
            return DomainResult.Success(
                StockTrendDetailEntity(
                    week = TimeframeTrendEntity(KTimeframe.WEEK, analysis = null),
                    min30 = TimeframeTrendEntity(KTimeframe.MIN_30, analysis = null),
                    min5 = TimeframeTrendEntity(KTimeframe.MIN_5, analysis = null)
                )
            )
        }

        override suspend fun saveConfig(config: StockTrendConfig): DomainResult<StockTrendConfig> {
            return DomainResult.Success(config)
        }

        override suspend fun loadMainBoardSymbolsByPriceRange(
            minPrice: Double,
            maxPrice: Double,
            params: StockApiParams
        ): DomainResult<List<String>> {
            return DomainResult.Success(listOf("600000.SH", "000001.SZ"))
        }
    }

    private class FakeLeaderPoolRepository(
        private val snapshot: LeaderPoolSnapshotEntity = LeaderPoolSnapshotEntity()
    ) : LeaderPoolRepository {
        override suspend fun loadSnapshot(): DomainResult<LeaderPoolSnapshotEntity> {
            return DomainResult.Success(snapshot)
        }

        override suspend fun refreshLeaderPool(
            params: StockApiParams,
            generatedAt: Long
        ): DomainResult<LeaderPoolEntity> {
            return DomainResult.Success(
                snapshot.pool ?: LeaderPoolEntity(
                    windowDays = 5,
                    generatedAt = generatedAt,
                    items = emptyList()
                )
            )
        }
    }
}
