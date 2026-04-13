package org.example.project

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import org.example.project.feature.stocktrend.data.StockTrendAnalyzer
import org.example.project.feature.stocktrend.data.StockTrendLocalDataSource
import org.example.project.feature.stocktrend.data.StockTrendRemoteDataSource
import org.example.project.feature.stocktrend.data.StockTrendRepositoryImpl
import org.example.project.feature.stocktrend.domain.DomainResult
import org.example.project.feature.stocktrend.domain.KTimeframe
import org.example.project.feature.stocktrend.domain.StockApiParams
import org.example.project.feature.stocktrend.domain.StockTrendConfig
import org.example.project.feature.stocktrend.domain.StockTrendError
import org.example.project.feature.stocktrend.domain.TimeframeTrendEntity
import org.example.project.trend.KLine
import org.example.project.trend.TrendAnalysisResult
import org.example.project.trend.TrendSignal
import org.example.project.trend.TrendState
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class StockTrendRepositoryTest {
    @Test
    fun analyzeSymbols_successOrchestratesAllTimeframes() = runTest {
        val remote = FakeRemoteDataSource(
            barsByRequest = KTimeframe.entries.associateWith {
                DomainResult.Success(listOf(KLine(open = 1.0, high = 2.0, low = 0.5, close = 1.5)))
            }
        )
        val repository = StockTrendRepositoryImpl(
            remoteDataSource = remote,
            localDataSource = FakeLocalDataSource(),
            analyzer = fakeAnalyzer()
        )

        val result = repository.analyzeSymbols(
            symbols = listOf("600149.SH"),
            params = StockApiParams(token = "token", limit = 100)
        )

        val success = assertIs<DomainResult.Success<List<org.example.project.feature.stocktrend.domain.StockTrendEntity>>>(result)
        assertEquals(1, success.value.size)
        assertEquals(1, remote.requests.size)
        assertEquals(setOf(KTimeframe.DAY), remote.requests.map { it.timeframe }.toSet())
        assertTrue(success.value.first().day.analysis != null)
        assertNull(success.value.first().day.errorMessage)
        assertNull(success.value.first().week)
    }

    @Test
    fun analyzeSymbols_mapsRemoteFailureIntoDayError() = runTest {
        val remote = FakeRemoteDataSource(
            barsByRequest = mapOf(
                KTimeframe.DAY to DomainResult.Failure(StockTrendError.Network("timeout"))
            )
        )
        val repository = StockTrendRepositoryImpl(
            remoteDataSource = remote,
            localDataSource = FakeLocalDataSource(),
            analyzer = fakeAnalyzer()
        )

        val result = repository.analyzeSymbols(
            symbols = listOf("600149.SH"),
            params = StockApiParams(token = "token", limit = 100)
        )

        val success = assertIs<DomainResult.Success<List<org.example.project.feature.stocktrend.domain.StockTrendEntity>>>(result)
        assertEquals("network:timeout", success.value.first().day.errorMessage)
        assertNull(success.value.first().day.analysis)
        assertNull(success.value.first().week)
    }

    @Test
    fun loadSymbolDetails_successOrchestratesOnlyDetailTimeframes() = runTest {
        val remote = FakeRemoteDataSource(
            barsByRequest = mapOf(
                KTimeframe.WEEK to DomainResult.Success(listOf(KLine(open = 1.0, high = 2.0, low = 0.5, close = 1.5))),
                KTimeframe.MIN_30 to DomainResult.Success(listOf(KLine(open = 1.0, high = 2.0, low = 0.5, close = 1.5))),
                KTimeframe.MIN_5 to DomainResult.Success(listOf(KLine(open = 1.0, high = 2.0, low = 0.5, close = 1.5)))
            )
        )
        val repository = StockTrendRepositoryImpl(
            remoteDataSource = remote,
            localDataSource = FakeLocalDataSource(),
            analyzer = fakeAnalyzer()
        )

        val result = repository.loadSymbolDetails(
            symbol = "600149.SH",
            params = StockApiParams(token = "token", limit = 100)
        )

        val success = assertIs<DomainResult.Success<org.example.project.feature.stocktrend.domain.StockTrendDetailEntity>>(result)
        assertEquals(3, remote.requests.size)
        assertEquals(
            setOf(KTimeframe.WEEK, KTimeframe.MIN_30, KTimeframe.MIN_5),
            remote.requests.map { it.timeframe }.toSet()
        )
        assertTrue(success.value.week.analysis != null)
        assertTrue(success.value.min30.analysis != null)
        assertTrue(success.value.min5.analysis != null)
    }

    @Test
    fun analyzeSymbols_mapsUnexpectedAnalyzerException() = runTest {
        val remote = FakeRemoteDataSource(
            barsByRequest = KTimeframe.entries.associateWith {
                DomainResult.Success(listOf(KLine(open = 1.0, high = 2.0, low = 0.5, close = 1.5)))
            }
        )
        val repository = StockTrendRepositoryImpl(
            remoteDataSource = remote,
            localDataSource = FakeLocalDataSource(),
            analyzer = { error("boom") }
        )

        val result = repository.analyzeSymbols(
            symbols = listOf("600149.SH"),
            params = StockApiParams(token = "token", limit = 100)
        )

        val failure = assertIs<DomainResult.Failure>(result)
        assertEquals(StockTrendError.Unexpected("boom"), failure.error)
    }

    @Test
    fun saveAndRemoveSymbol_usesLocalSourceAsSingleSourceOfTruth() = runTest {
        val local = FakeLocalDataSource(storedSymbols = mutableListOf("000001.SZ"))
        val repository = StockTrendRepositoryImpl(
            remoteDataSource = FakeRemoteDataSource(emptyMap()),
            localDataSource = local,
            analyzer = fakeAnalyzer()
        )

        val addResult = repository.addSymbol("600149.SH")
        val removeResult = repository.removeSymbol("000001.SZ")

        assertEquals(
            listOf("000001.SZ", "600149.SH"),
            assertIs<DomainResult.Success<List<String>>>(addResult).value
        )
        assertEquals(
            listOf("600149.SH"),
            assertIs<DomainResult.Success<List<String>>>(removeResult).value
        )
        assertEquals(listOf("600149.SH"), local.storedSymbols)
    }

    private fun fakeAnalyzer(): StockTrendAnalyzer = {
        TrendAnalysisResult(
            trendState = TrendState.UP,
            signal = TrendSignal.NONE,
            lineType = null,
            line = null,
            previousLineValue = null,
            latestLineValue = null,
            confidence = 0.8,
            reason = "ok",
            usedBars = it.size
        )
    }

    private class FakeRemoteDataSource(
        private val barsByRequest: Map<KTimeframe, DomainResult<List<KLine>>>
    ) : StockTrendRemoteDataSource {
        val requests = mutableListOf<Request>()

        override suspend fun fetchKLines(
            symbol: String,
            timeframe: KTimeframe,
            params: StockApiParams
        ): DomainResult<List<KLine>> {
            requests += Request(symbol, timeframe, params)
            return barsByRequest.getValue(timeframe)
        }
    }

    private class FakeLocalDataSource(
        val storedSymbols: MutableList<String> = mutableListOf(),
        private var config: StockTrendConfig = StockTrendConfig()
    ) : StockTrendLocalDataSource {
        override fun getSymbols(): List<String> = storedSymbols.toList()

        override fun saveSymbols(symbols: List<String>) {
            this.storedSymbols.clear()
            this.storedSymbols.addAll(symbols)
        }

        override fun getConfig(): StockTrendConfig = config

        override fun saveConfig(config: StockTrendConfig) {
            this.config = config
        }
    }

    private data class Request(
        val symbol: String,
        val timeframe: KTimeframe,
        val params: StockApiParams
    )
}
