package org.example.project.feature.stocktrend.presentation

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.example.project.feature.stocktrend.domain.AddStockSymbolUseCase
import org.example.project.feature.stocktrend.domain.AnalyzeStockTrendsUseCase
import org.example.project.feature.stocktrend.domain.DomainResult
import org.example.project.feature.stocktrend.domain.LoadSavedSymbolsUseCase
import org.example.project.feature.stocktrend.domain.LoadStockTrendDetailsUseCase
import org.example.project.feature.stocktrend.domain.ParseTemporarySymbolsUseCase
import org.example.project.feature.stocktrend.domain.RemoveStockSymbolUseCase
import org.example.project.feature.stocktrend.domain.SaveStockTrendConfigUseCase
import org.example.project.feature.stocktrend.domain.StockApiParams
import org.example.project.feature.stocktrend.domain.StockTrendConfig
import org.example.project.feature.stocktrend.domain.StockTrendError

class StockTrendViewModel(
    private val loadSavedSymbolsUseCase: LoadSavedSymbolsUseCase,
    private val addStockSymbolUseCase: AddStockSymbolUseCase,
    private val removeStockSymbolUseCase: RemoveStockSymbolUseCase,
    private val analyzeStockTrendsUseCase: AnalyzeStockTrendsUseCase,
    private val loadStockTrendDetailsUseCase: LoadStockTrendDetailsUseCase,
    private val parseTemporarySymbolsUseCase: ParseTemporarySymbolsUseCase,
    private val saveStockTrendConfigUseCase: SaveStockTrendConfigUseCase,
    private val scope: CoroutineScope,
    private val nowProvider: () -> Long
) {
    private val _uiState = MutableStateFlow(StockTrendUiState())
    val uiState: StateFlow<StockTrendUiState> = _uiState.asStateFlow()

    private val _effect = MutableSharedFlow<StockTrendEffect>()
    val effect: SharedFlow<StockTrendEffect> = _effect.asSharedFlow()

    fun onIntent(intent: StockTrendIntent) {
        when (intent) {
            StockTrendIntent.Initialize -> loadPrefs()
            is StockTrendIntent.SwitchPage -> _uiState.update { it.copy(page = intent.page) }
            is StockTrendIntent.ToggleExpand -> toggleExpand(intent.symbol)
            is StockTrendIntent.ToggleTempExpand -> toggleTempExpand(intent.symbol)
            is StockTrendIntent.UpdateSignalFilter -> _uiState.update { it.copy(signalFilter = intent.filter) }
            is StockTrendIntent.UpdateInputSymbol -> _uiState.update { it.copy(inputSymbol = intent.value) }
            is StockTrendIntent.UpdateTempInputSymbols -> _uiState.update { it.copy(tempInputSymbols = intent.value) }
            is StockTrendIntent.UpdateToken -> _uiState.update { it.copy(token = intent.value) }
            is StockTrendIntent.UpdateLimit -> _uiState.update { it.copy(limit = intent.value) }
            StockTrendIntent.SaveConfig -> saveConfig()
            StockTrendIntent.AddSymbol -> addSymbol()
            is StockTrendIntent.RemoveSymbol -> removeSymbol(intent.symbol)
            StockTrendIntent.AnalyzeAll -> analyzeAll()
            StockTrendIntent.AnalyzeTemporarySymbols -> analyzeTemporarySymbols()
        }
    }

    private fun loadPrefs() {
        scope.launch {
            when (val result = loadSavedSymbolsUseCase()) {
                is DomainResult.Success -> {
                    _uiState.update {
                        it.copy(
                            symbols = result.value.symbols,
                            token = result.value.config.token,
                            limit = result.value.config.limit.toString()
                        )
                    }
                }

                is DomainResult.Failure -> emitError(result.error)
            }
        }
    }

    private fun addSymbol() {
        val input = _uiState.value.inputSymbol
        scope.launch {
            when (val result = addStockSymbolUseCase(input)) {
                is DomainResult.Success -> _uiState.update { it.copy(symbols = result.value, inputSymbol = "") }
                is DomainResult.Failure -> emitError(result.error)
            }
        }
    }

    private fun removeSymbol(symbol: String) {
        scope.launch {
            when (val result = removeStockSymbolUseCase(symbol)) {
                is DomainResult.Success -> _uiState.update {
                    it.copy(
                        symbols = result.value,
                        expandedSymbols = it.expandedSymbols - symbol,
                        detailLoadingSymbols = it.detailLoadingSymbols - symbol,
                        resultItems = it.resultItems.filterNot { item -> item.symbol == symbol }
                    )
                }

                is DomainResult.Failure -> emitError(result.error)
            }
        }
    }

    private fun saveConfig() {
        val snapshot = _uiState.value
        val config = StockTrendConfig(
            token = snapshot.token.trim(),
            limit = (snapshot.limit.toIntOrNull() ?: 100).coerceAtLeast(1)
        )
        scope.launch {
            when (val result = saveStockTrendConfigUseCase(config)) {
                is DomainResult.Success -> {
                    _uiState.update { it.copy(limit = result.value.limit.toString()) }
                    _effect.emit(StockTrendEffect.ShowMessage("配置已保存"))
                }

                is DomainResult.Failure -> emitError(result.error)
            }
        }
    }

    private fun analyzeAll() {
        val snapshot = _uiState.value
        val params = snapshot.toApiParams()
        _uiState.update { it.copy(isLoading = true, errorMessage = null) }
        scope.launch {
            when (val result = analyzeStockTrendsUseCase(snapshot.symbols, params)) {
                is DomainResult.Success -> _uiState.update {
                    it.copy(
                        isLoading = false,
                        resultItems = result.value,
                        lastUpdatedAt = nowProvider(),
                        errorMessage = null
                    )
                }

                is DomainResult.Failure -> {
                    _uiState.update { it.copy(isLoading = false) }
                    emitError(result.error)
                }
            }
        }
    }

    private fun analyzeTemporarySymbols() {
        val snapshot = _uiState.value
        _uiState.update { it.copy(tempIsLoading = true, errorMessage = null) }
        scope.launch {
            when (val parseResult = parseTemporarySymbolsUseCase(snapshot.tempInputSymbols)) {
                is DomainResult.Success -> {
                    when (val result = analyzeStockTrendsUseCase(parseResult.value, snapshot.toApiParams())) {
                        is DomainResult.Success -> _uiState.update {
                            it.copy(
                                tempIsLoading = false,
                                tempResultItems = result.value,
                                tempExpandedSymbols = emptySet(),
                                tempDetailLoadingSymbols = emptySet(),
                                tempLastUpdatedAt = nowProvider(),
                                errorMessage = null
                            )
                        }

                        is DomainResult.Failure -> {
                            _uiState.update { it.copy(tempIsLoading = false) }
                            emitError(result.error)
                        }
                    }
                }

                is DomainResult.Failure -> {
                    _uiState.update { it.copy(tempIsLoading = false) }
                    emitError(parseResult.error)
                }
            }
        }
    }

    private fun toggleExpand(symbol: String) {
        val shouldLoadDetails = _uiState.value.run {
            !expandedSymbols.contains(symbol) &&
                !detailLoadingSymbols.contains(symbol) &&
                resultItems.any { item ->
                    item.symbol == symbol &&
                        item.week == null &&
                        item.min30 == null &&
                        item.min5 == null
                }
        }

        _uiState.update {
            val nextExpanded = if (it.expandedSymbols.contains(symbol)) {
                it.expandedSymbols - symbol
            } else {
                it.expandedSymbols + symbol
            }
            it.copy(expandedSymbols = nextExpanded)
        }

        if (shouldLoadDetails) {
            loadDetails(symbol)
        }
    }

    private fun loadDetails(symbol: String) {
        val snapshot = _uiState.value
        val params = snapshot.toApiParams()
        _uiState.update { it.copy(detailLoadingSymbols = it.detailLoadingSymbols + symbol) }
        scope.launch {
            when (val result = loadStockTrendDetailsUseCase(symbol, params)) {
                is DomainResult.Success -> _uiState.update { state ->
                    state.copy(
                        detailLoadingSymbols = state.detailLoadingSymbols - symbol,
                        resultItems = state.resultItems.map { item ->
                            if (item.symbol != symbol) {
                                item
                            } else {
                                item.copy(
                                    week = result.value.week,
                                    min30 = result.value.min30,
                                    min5 = result.value.min5
                                )
                            }
                        }
                    )
                }

                is DomainResult.Failure -> {
                    _uiState.update {
                        it.copy(detailLoadingSymbols = it.detailLoadingSymbols - symbol)
                    }
                    emitError(result.error)
                }
            }
        }
    }

    private fun toggleTempExpand(symbol: String) {
        val shouldLoadDetails = _uiState.value.run {
            !tempExpandedSymbols.contains(symbol) &&
                !tempDetailLoadingSymbols.contains(symbol) &&
                tempResultItems.any { item ->
                    item.symbol == symbol &&
                        item.week == null &&
                        item.min30 == null &&
                        item.min5 == null
                }
        }

        _uiState.update {
            val nextExpanded = if (it.tempExpandedSymbols.contains(symbol)) {
                it.tempExpandedSymbols - symbol
            } else {
                it.tempExpandedSymbols + symbol
            }
            it.copy(tempExpandedSymbols = nextExpanded)
        }

        if (shouldLoadDetails) {
            loadTempDetails(symbol)
        }
    }

    private fun loadTempDetails(symbol: String) {
        val snapshot = _uiState.value
        _uiState.update { it.copy(tempDetailLoadingSymbols = it.tempDetailLoadingSymbols + symbol) }
        scope.launch {
            when (val result = loadStockTrendDetailsUseCase(symbol, snapshot.toApiParams())) {
                is DomainResult.Success -> _uiState.update { state ->
                    state.copy(
                        tempDetailLoadingSymbols = state.tempDetailLoadingSymbols - symbol,
                        tempResultItems = state.tempResultItems.map { item ->
                            if (item.symbol != symbol) {
                                item
                            } else {
                                item.copy(
                                    week = result.value.week,
                                    min30 = result.value.min30,
                                    min5 = result.value.min5
                                )
                            }
                        }
                    )
                }

                is DomainResult.Failure -> {
                    _uiState.update {
                        it.copy(tempDetailLoadingSymbols = it.tempDetailLoadingSymbols - symbol)
                    }
                    emitError(result.error)
                }
            }
        }
    }

    private suspend fun emitError(error: StockTrendError) {
        val msg = when (error) {
            StockTrendError.EmptySymbolList -> "请先添加股票代码"
            StockTrendError.EmptySymbolInput -> "请先输入股票代码"
            StockTrendError.EmptyToken -> "请先输入 Token"
            StockTrendError.InvalidSymbol -> "股票代码格式应为 600149.SH 或 002565.SZ"
            is StockTrendError.Network -> "网络错误: ${error.message}"
            is StockTrendError.Unexpected -> "未知错误: ${error.message}"
        }
        _uiState.update { it.copy(errorMessage = msg) }
        _effect.emit(StockTrendEffect.ShowMessage(msg))
    }

    private fun StockTrendUiState.toApiParams(): StockApiParams {
        return StockApiParams(
            token = token.trim(),
            limit = (limit.toIntOrNull() ?: 100).coerceAtLeast(1)
        )
    }
}
