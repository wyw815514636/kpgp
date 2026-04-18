package org.example.project

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.example.project.feature.stocktrend.domain.AddStockSymbolUseCase
import org.example.project.feature.stocktrend.domain.AddSymbolsByPriceRangeUseCase
import org.example.project.feature.stocktrend.domain.AnalyzeStockTrendsUseCase
import org.example.project.feature.stocktrend.domain.ClearStockSymbolsUseCase
import org.example.project.feature.stocktrend.domain.DomainResult
import org.example.project.feature.stocktrend.domain.LeaderPoolEntity
import org.example.project.feature.stocktrend.domain.LeaderPoolRepository
import org.example.project.feature.stocktrend.domain.LeaderPoolSnapshotEntity
import org.example.project.feature.stocktrend.domain.LeaderPoolStockEntity
import org.example.project.feature.stocktrend.domain.LeaderPoolStockStatus
import org.example.project.feature.stocktrend.domain.LoadLeaderPoolSnapshotUseCase
import org.example.project.feature.stocktrend.domain.LoadSavedSymbolsUseCase
import org.example.project.feature.stocktrend.domain.LoadStockTrendDetailsUseCase
import org.example.project.feature.stocktrend.domain.ParseTemporarySymbolsUseCase
import org.example.project.feature.stocktrend.domain.RefreshLeaderPoolUseCase
import org.example.project.feature.stocktrend.domain.RemoveStockSymbolUseCase
import org.example.project.feature.stocktrend.domain.SaveStockTrendConfigUseCase
import org.example.project.feature.stocktrend.domain.KTimeframe
import org.example.project.feature.stocktrend.domain.StockApiParams
import org.example.project.feature.stocktrend.domain.StockTrendConfig
import org.example.project.feature.stocktrend.domain.StockTrendDetailEntity
import org.example.project.feature.stocktrend.domain.StockTrendEntity
import org.example.project.feature.stocktrend.domain.StockTrendError
import org.example.project.feature.stocktrend.domain.StockTrendPrefsEntity
import org.example.project.feature.stocktrend.domain.StockTrendRepository
import org.example.project.feature.stocktrend.domain.TimeframeTrendEntity
import org.example.project.feature.stocktrend.presentation.StockTrendEffect
import org.example.project.feature.stocktrend.presentation.StockTrendIntent
import org.example.project.feature.stocktrend.presentation.StockTrendViewModel
import org.example.project.feature.stocktrend.presentation.SignalFilter
import org.example.project.feature.stocktrend.presentation.filteredStatusCards
import org.example.project.trend.TrendAnalysisResult
import org.example.project.trend.TrendSignal
import org.example.project.trend.TrendState
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class StockTrendViewModelTest {
    @Test
    fun initializeAndAddSymbol_updatesState() = runTest {
        val repository = FakeRepository()
        val viewModel = buildViewModel(repository, this)

        viewModel.onIntent(StockTrendIntent.Initialize)
        advanceUntilIdle()
        viewModel.onIntent(StockTrendIntent.UpdateInputSymbol("600149"))
        viewModel.onIntent(StockTrendIntent.AddSymbol)
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertTrue(state.symbols.contains("600149.SH"))
        assertEquals("", state.inputSymbol)
    }

    @Test
    fun saveConfig_successUpdatesLimitAndEmitsEffect() = runTest {
        val repository = FakeRepository()
        val viewModel = buildViewModel(repository, this)
        val effectDeferred = CompletableDeferred<StockTrendEffect>()

        launch {
            effectDeferred.complete(viewModel.effectFirst())
        }

        viewModel.onIntent(StockTrendIntent.Initialize)
        advanceUntilIdle()
        viewModel.onIntent(StockTrendIntent.UpdateToken(" token "))
        viewModel.onIntent(StockTrendIntent.UpdateLimit("0"))
        viewModel.onIntent(StockTrendIntent.SaveConfig)
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals("1", state.limit)
        assertEquals(" token ", state.token)
        assertEquals("token", repository.savedConfig?.token)
        assertEquals(1, repository.savedConfig?.limit)
        val effect = assertIs<StockTrendEffect.ShowMessage>(effectDeferred.await())
        assertEquals("配置已保存", effect.message)
    }

    @Test
    fun analyzeAll_failureUpdatesErrorAndEmitsEffect() = runTest {
        val repository = FakeRepository(
            analyzeResult = DomainResult.Failure(StockTrendError.EmptyToken)
        )
        val viewModel = buildViewModel(repository, this)
        val effectDeferred = CompletableDeferred<StockTrendEffect>()

        launch {
            effectDeferred.complete(viewModel.effectFirst())
        }

        viewModel.onIntent(StockTrendIntent.Initialize)
        advanceUntilIdle()
        viewModel.onIntent(StockTrendIntent.UpdateInputSymbol("600149.SH"))
        viewModel.onIntent(StockTrendIntent.AddSymbol)
        advanceUntilIdle()
        viewModel.onIntent(StockTrendIntent.AnalyzeAll)
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals("请先输入 Token", state.errorMessage)
        assertTrue(!state.isLoading)
        val effect = assertIs<StockTrendEffect.ShowMessage>(effectDeferred.await())
        assertEquals("请先输入 Token", effect.message)
    }

    @Test
    fun analyzeAll_successStoresResultsAndTimestamp() = runTest {
        val trends = listOf(sampleTrendEntity(withDetails = false))
        val repository = FakeRepository(
            initialSymbols = listOf("600149.SH"),
            initialConfig = StockTrendConfig(token = "saved-token", limit = 60),
            analyzeResult = DomainResult.Success(trends)
        )
        val viewModel = buildViewModel(repository, this, nowProvider = { 1234L })

        viewModel.onIntent(StockTrendIntent.Initialize)
        advanceUntilIdle()
        viewModel.onIntent(StockTrendIntent.AnalyzeAll)
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(trends, state.resultItems)
        assertEquals(1234L, state.lastUpdatedAt)
        assertNull(state.errorMessage)
        assertTrue(!state.isLoading)
        assertEquals(listOf("600149.SH"), repository.analyzeRequest?.symbols)
        assertEquals("saved-token", repository.analyzeRequest?.params?.token)
        assertEquals(60, repository.analyzeRequest?.params?.limit)
        assertNull(state.resultItems.first().week)
    }

    @Test
    fun addSymbolsByPriceRange_successUpdatesSavedSymbols() = runTest {
        val repository = FakeRepository(
            initialSymbols = listOf("600000.SH"),
            initialConfig = StockTrendConfig(token = "saved-token", limit = 60),
            batchAddResult = DomainResult.Success(listOf("600000.SH", "000001.SZ", "002415.SZ"))
        )
        val viewModel = buildViewModel(repository, this)

        viewModel.onIntent(StockTrendIntent.Initialize)
        advanceUntilIdle()
        viewModel.onIntent(StockTrendIntent.UpdateMinPriceInput("5"))
        viewModel.onIntent(StockTrendIntent.UpdateMaxPriceInput("30"))
        viewModel.onIntent(StockTrendIntent.AddSymbolsByPriceRange)
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(listOf("600000.SH", "000001.SZ", "002415.SZ"), state.symbols)
        assertTrue(!state.symbolBatchIsLoading)
        assertEquals(5.0, repository.batchAddRequest?.minPrice)
        assertEquals(30.0, repository.batchAddRequest?.maxPrice)
    }

    @Test
    fun clearAllSymbols_successClearsSavedAndLoadedResults() = runTest {
        val repository = FakeRepository(
            initialSymbols = listOf("600149.SH", "000001.SZ"),
            analyzeResult = DomainResult.Success(listOf(sampleTrendEntity()))
        )
        val viewModel = buildViewModel(repository, this)

        viewModel.onIntent(StockTrendIntent.Initialize)
        advanceUntilIdle()
        viewModel.onIntent(StockTrendIntent.AnalyzeAll)
        advanceUntilIdle()
        viewModel.onIntent(StockTrendIntent.ClearAllSymbols)
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(emptyList(), state.symbols)
        assertEquals(emptyList(), state.resultItems)
        assertTrue(state.expandedSymbols.isEmpty())
    }

    @Test
    fun removeSymbol_updatesSymbolsAndExpandedState() = runTest {
        val repository = FakeRepository(
            initialSymbols = listOf("000001.SZ", "600149.SH")
        )
        val viewModel = buildViewModel(repository, this)

        viewModel.onIntent(StockTrendIntent.Initialize)
        advanceUntilIdle()
        viewModel.onIntent(StockTrendIntent.ToggleExpand("600149.SH"))
        viewModel.onIntent(StockTrendIntent.RemoveSymbol("600149.SH"))
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(listOf("000001.SZ"), state.symbols)
        assertTrue("600149.SH" !in state.expandedSymbols)
    }

    @Test
    fun toggleExpand_loadsDetailsOnlyOnce() = runTest {
        val trends = listOf(sampleTrendEntity(withDetails = false))
        val details = sampleDetailEntity()
        val repository = FakeRepository(
            initialSymbols = listOf("600149.SH"),
            initialConfig = StockTrendConfig(token = "saved-token", limit = 60),
            analyzeResult = DomainResult.Success(trends),
            detailResult = DomainResult.Success(details)
        )
        val viewModel = buildViewModel(repository, this)

        viewModel.onIntent(StockTrendIntent.Initialize)
        advanceUntilIdle()
        viewModel.onIntent(StockTrendIntent.AnalyzeAll)
        advanceUntilIdle()

        viewModel.onIntent(StockTrendIntent.ToggleExpand("600149.SH"))
        advanceUntilIdle()
        viewModel.onIntent(StockTrendIntent.ToggleExpand("600149.SH"))
        advanceUntilIdle()
        viewModel.onIntent(StockTrendIntent.ToggleExpand("600149.SH"))
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(1, repository.detailRequests.size)
        assertEquals("600149.SH", repository.detailRequests.single().symbol)
        assertEquals(details.week, state.resultItems.first().week)
        assertTrue("600149.SH" in state.expandedSymbols)
        assertTrue("600149.SH" !in state.detailLoadingSymbols)
    }

    @Test
    fun analyzeTemporarySymbols_successStoresTemporaryResultsWithoutTouchingSavedSymbols() = runTest {
        val trends = listOf(sampleTrendEntity(withDetails = false))
        val repository = FakeRepository(
            initialSymbols = listOf("000001.SZ"),
            initialConfig = StockTrendConfig(token = "saved-token", limit = 60),
            analyzeResult = DomainResult.Success(trends)
        )
        val viewModel = buildViewModel(repository, this, nowProvider = { 5678L })

        viewModel.onIntent(StockTrendIntent.Initialize)
        advanceUntilIdle()
        viewModel.onIntent(StockTrendIntent.UpdateTempInputSymbols("600149, 002565"))
        viewModel.onIntent(StockTrendIntent.AnalyzeTemporarySymbols)
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(listOf("000001.SZ"), state.symbols)
        assertEquals(trends, state.tempResultItems)
        assertEquals(5678L, state.tempLastUpdatedAt)
        assertTrue(!state.tempIsLoading)
        assertEquals(listOf("600149.SH", "002565.SZ"), repository.analyzeRequest?.symbols)
    }

    @Test
    fun toggleTempExpand_loadsDetailsOnlyOnceForTemporaryResults() = runTest {
        val trends = listOf(sampleTrendEntity(withDetails = false))
        val details = sampleDetailEntity()
        val repository = FakeRepository(
            initialConfig = StockTrendConfig(token = "saved-token", limit = 60),
            analyzeResult = DomainResult.Success(trends),
            detailResult = DomainResult.Success(details)
        )
        val viewModel = buildViewModel(repository, this)

        viewModel.onIntent(StockTrendIntent.Initialize)
        advanceUntilIdle()
        viewModel.onIntent(StockTrendIntent.UpdateTempInputSymbols("600149.SH"))
        viewModel.onIntent(StockTrendIntent.AnalyzeTemporarySymbols)
        advanceUntilIdle()

        viewModel.onIntent(StockTrendIntent.ToggleTempExpand("600149.SH"))
        advanceUntilIdle()
        viewModel.onIntent(StockTrendIntent.ToggleTempExpand("600149.SH"))
        advanceUntilIdle()
        viewModel.onIntent(StockTrendIntent.ToggleTempExpand("600149.SH"))
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(1, repository.detailRequests.size)
        assertEquals(details.week, state.tempResultItems.first().week)
        assertTrue("600149.SH" in state.tempExpandedSymbols)
        assertTrue("600149.SH" !in state.tempDetailLoadingSymbols)
    }

    @Test
    fun filteredStatusCards_mapsAndFiltersForPresentation() = runTest {
        val upItem = sampleTrendEntity()
        val downItem = sampleTrendEntity(
            symbol = "000001.SZ",
            signal = TrendSignal.BREAKDOWN_DOWN,
            trendState = TrendState.DOWN
        )

        val state = org.example.project.feature.stocktrend.presentation.StockTrendUiState(
            resultItems = listOf(upItem, downItem),
            signalFilter = SignalFilter.BREAKDOWN,
            expandedSymbols = setOf("000001.SZ")
        )

        val cards = state.filteredStatusCards

        assertEquals(1, cards.size)
        assertEquals("000001.SZ", cards.first().symbol)
        assertEquals("下降", cards.first().trendLabel)
        assertTrue(cards.first().dayText.contains("向下跌破"))
        assertTrue(cards.first().isExpanded)
    }

    @Test
    fun filteredStatusCards_showLazyLoadHintWhenDetailsMissing() = runTest {
        val state = org.example.project.feature.stocktrend.presentation.StockTrendUiState(
            resultItems = listOf(sampleTrendEntity(withDetails = false))
        )

        val card = state.filteredStatusCards.first()

        assertEquals("点击展开后加载", card.weekText)
        assertTrue(!card.isDetailLoading)
    }

    @Test
    fun initialize_loadsCachedLeaderPoolSnapshot() = runTest {
        val repository = FakeRepository()
        val leaderPoolRepository = FakeLeaderPoolRepository(
            snapshot = LeaderPoolSnapshotEntity(
                pool = LeaderPoolEntity(
                    windowDays = 5,
                    generatedAt = 99L,
                    items = listOf(sampleLeaderPoolEntity())
                ),
                lastUpdatedAt = 99L
            )
        )
        val viewModel = buildViewModel(repository, this, leaderPoolRepository)

        viewModel.onIntent(StockTrendIntent.Initialize)
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(1, state.leaderPoolItems.size)
        assertEquals("600000.SH", state.leaderPoolItems.first().symbol)
        assertEquals(99L, state.leaderPoolLastUpdatedAt)
    }

    @Test
    fun refreshLeaderPool_failurePreservesCachedItems() = runTest {
        val repository = FakeRepository(initialConfig = StockTrendConfig(token = "saved-token", limit = 60))
        val cached = LeaderPoolSnapshotEntity(
            pool = LeaderPoolEntity(
                windowDays = 5,
                generatedAt = 11L,
                items = listOf(sampleLeaderPoolEntity())
            ),
            lastUpdatedAt = 11L
        )
        val leaderPoolRepository = FakeLeaderPoolRepository(
            snapshot = cached,
            refreshResult = DomainResult.Failure(StockTrendError.Network("timeout"))
        )
        val viewModel = buildViewModel(repository, this, leaderPoolRepository)

        viewModel.onIntent(StockTrendIntent.Initialize)
        advanceUntilIdle()
        viewModel.onIntent(StockTrendIntent.RefreshLeaderPool)
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(1, state.leaderPoolItems.size)
        assertEquals("网络错误: timeout", state.leaderPoolErrorMessage)
        assertTrue(!state.leaderPoolIsLoading)
    }

    @Test
    fun refreshLeaderPool_successUpdatesItemsAndTimestamp() = runTest {
        val repository = FakeRepository(initialConfig = StockTrendConfig(token = "saved-token", limit = 60))
        val refreshedPool = LeaderPoolEntity(
            windowDays = 5,
            generatedAt = 1234L,
            items = listOf(sampleLeaderPoolEntity(symbol = "000001.SZ", name = "平安银行"))
        )
        val leaderPoolRepository = FakeLeaderPoolRepository(
            refreshResult = DomainResult.Success(refreshedPool)
        )
        val viewModel = buildViewModel(repository, this, leaderPoolRepository)

        viewModel.onIntent(StockTrendIntent.Initialize)
        advanceUntilIdle()
        viewModel.onIntent(StockTrendIntent.RefreshLeaderPool)
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(1, state.leaderPoolItems.size)
        assertEquals("000001.SZ", state.leaderPoolItems.first().symbol)
        assertEquals(1234L, state.leaderPoolLastUpdatedAt)
        assertEquals("saved-token", leaderPoolRepository.lastRefreshRequest?.token)
        assertTrue(!state.leaderPoolIsLoading)
    }

    private suspend fun StockTrendViewModel.effectFirst(): StockTrendEffect {
        return effect.first()
    }

    private fun buildViewModel(
        repository: FakeRepository,
        scope: CoroutineScope,
        leaderPoolRepository: FakeLeaderPoolRepository = FakeLeaderPoolRepository(),
        nowProvider: () -> Long = { 0L }
    ): StockTrendViewModel {
        return StockTrendViewModel(
            loadSavedSymbolsUseCase = LoadSavedSymbolsUseCase(repository),
            loadLeaderPoolSnapshotUseCase = LoadLeaderPoolSnapshotUseCase(leaderPoolRepository),
            addStockSymbolUseCase = AddStockSymbolUseCase(repository),
            addSymbolsByPriceRangeUseCase = AddSymbolsByPriceRangeUseCase(repository),
            clearStockSymbolsUseCase = ClearStockSymbolsUseCase(repository),
            removeStockSymbolUseCase = RemoveStockSymbolUseCase(repository),
            analyzeStockTrendsUseCase = AnalyzeStockTrendsUseCase(repository),
            refreshLeaderPoolUseCase = RefreshLeaderPoolUseCase(leaderPoolRepository),
            loadStockTrendDetailsUseCase = LoadStockTrendDetailsUseCase(repository),
            parseTemporarySymbolsUseCase = ParseTemporarySymbolsUseCase(),
            saveStockTrendConfigUseCase = SaveStockTrendConfigUseCase(repository),
            scope = scope,
            nowProvider = nowProvider
        )
    }

    private fun sampleTrendEntity(
        symbol: String = "600149.SH",
        signal: TrendSignal = TrendSignal.BREAKOUT_UP,
        trendState: TrendState = TrendState.UP,
        withDetails: Boolean = true
    ): StockTrendEntity {
        val analysis = TrendAnalysisResult(
            trendState = trendState,
            signal = signal,
            lineType = null,
            line = null,
            previousLineValue = null,
            latestLineValue = null,
            confidence = 0.9,
            reason = "test",
            usedBars = 42
        )
        val frame = TimeframeTrendEntity(
            timeframe = KTimeframe.DAY,
            analysis = analysis
        )
        return StockTrendEntity(
            symbol = symbol,
            day = frame,
            week = if (withDetails) frame.copy(timeframe = KTimeframe.WEEK) else null,
            min30 = if (withDetails) frame.copy(timeframe = KTimeframe.MIN_30) else null,
            min5 = if (withDetails) frame.copy(timeframe = KTimeframe.MIN_5) else null
        )
    }

    private fun sampleDetailEntity(): StockTrendDetailEntity {
        val analysis = TrendAnalysisResult(
            trendState = TrendState.UP,
            signal = TrendSignal.NONE,
            lineType = null,
            line = null,
            previousLineValue = null,
            latestLineValue = null,
            confidence = 0.8,
            reason = "detail",
            usedBars = 24
        )
        return StockTrendDetailEntity(
            week = TimeframeTrendEntity(KTimeframe.WEEK, analysis = analysis),
            min30 = TimeframeTrendEntity(KTimeframe.MIN_30, analysis = analysis),
            min5 = TimeframeTrendEntity(KTimeframe.MIN_5, analysis = analysis)
        )
    }

    private fun sampleLeaderPoolEntity(
        symbol: String = "600000.SH",
        name: String = "浦发银行"
    ): LeaderPoolStockEntity {
        return LeaderPoolStockEntity(
            symbol = symbol,
            name = name,
            leaderScore = 88.0,
            primaryTheme = "银行",
            appearanceCount5d = 4,
            limitUpCount5d = 2,
            strongCount5d = 1,
            blastCount5d = 0,
            highestLimitBoard = 2,
            latestStatus = LeaderPoolStockStatus.LIMIT_UP,
            reasonSummary = "5日上榜4次"
        )
    }

    private class FakeRepository(
        initialSymbols: List<String> = emptyList(),
        initialConfig: StockTrendConfig = StockTrendConfig(),
        private val analyzeResult: DomainResult<List<StockTrendEntity>> = DomainResult.Success(emptyList()),
        private val batchAddResult: DomainResult<List<String>> = DomainResult.Success(emptyList()),
        private val detailResult: DomainResult<StockTrendDetailEntity> = DomainResult.Failure(
            StockTrendError.Unexpected("missing_detail_stub")
        )
    ) : StockTrendRepository {
        private val symbols = initialSymbols.toMutableList()
        private var config = initialConfig
        var savedConfig: StockTrendConfig? = null
            private set
        var analyzeRequest: AnalyzeRequest? = null
            private set
        var batchAddRequest: BatchAddRequest? = null
            private set
        val detailRequests = mutableListOf<DetailRequest>()

        override suspend fun getSavedPrefs(): DomainResult<StockTrendPrefsEntity> {
            return DomainResult.Success(
                StockTrendPrefsEntity(
                    symbols = symbols.toList(),
                    config = config
                )
            )
        }

        override suspend fun addSymbol(symbol: String): DomainResult<List<String>> {
            symbols += symbol
            return DomainResult.Success(symbols.distinct())
        }

        override suspend fun addSymbols(symbols: List<String>): DomainResult<List<String>> {
            return when (batchAddResult) {
                is DomainResult.Success -> {
                    val merged = (this.symbols + symbols).distinct()
                    this.symbols.clear()
                    this.symbols.addAll(merged)
                    DomainResult.Success(merged)
                }

                is DomainResult.Failure -> batchAddResult
            }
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
            analyzeRequest = AnalyzeRequest(symbols = symbols, params = params)
            return analyzeResult
        }

        override suspend fun loadSymbolDetails(
            symbol: String,
            params: StockApiParams
        ): DomainResult<StockTrendDetailEntity> {
            detailRequests += DetailRequest(symbol = symbol, params = params)
            return detailResult
        }

        override suspend fun saveConfig(config: StockTrendConfig): DomainResult<StockTrendConfig> {
            this.config = config
            this.savedConfig = config
            return DomainResult.Success(config)
        }

        override suspend fun loadMainBoardSymbolsByPriceRange(
            minPrice: Double,
            maxPrice: Double,
            params: StockApiParams
        ): DomainResult<List<String>> {
            batchAddRequest = BatchAddRequest(minPrice = minPrice, maxPrice = maxPrice, params = params)
            return batchAddResult
        }
    }

    private data class AnalyzeRequest(
        val symbols: List<String>,
        val params: StockApiParams
    )

    private data class DetailRequest(
        val symbol: String,
        val params: StockApiParams
    )

    private data class BatchAddRequest(
        val minPrice: Double,
        val maxPrice: Double,
        val params: StockApiParams
    )

    private class FakeLeaderPoolRepository(
        private val snapshot: LeaderPoolSnapshotEntity = LeaderPoolSnapshotEntity(),
        private val refreshResult: DomainResult<LeaderPoolEntity> = DomainResult.Success(
            LeaderPoolEntity(windowDays = 5, generatedAt = 0L, items = emptyList())
        )
    ) : LeaderPoolRepository {
        var lastRefreshRequest: StockApiParams? = null
            private set

        override suspend fun loadSnapshot(): DomainResult<LeaderPoolSnapshotEntity> {
            return DomainResult.Success(snapshot)
        }

        override suspend fun refreshLeaderPool(
            params: StockApiParams,
            generatedAt: Long
        ): DomainResult<LeaderPoolEntity> {
            lastRefreshRequest = params
            return refreshResult
        }
    }
}
