package org.example.project

import kotlinx.coroutines.test.runTest
import org.example.project.feature.stocktrend.domain.AddStockSymbolUseCase
import org.example.project.feature.stocktrend.domain.DomainResult
import org.example.project.feature.stocktrend.domain.LoadStockTrendDetailsUseCase
import org.example.project.feature.stocktrend.domain.ParseTemporarySymbolsUseCase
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

        override suspend fun removeSymbol(symbol: String): DomainResult<List<String>> {
            symbols.remove(symbol)
            return DomainResult.Success(symbols.toList())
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
    }
}
