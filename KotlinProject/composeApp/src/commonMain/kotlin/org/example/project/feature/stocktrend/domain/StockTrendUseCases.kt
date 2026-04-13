package org.example.project.feature.stocktrend.domain

class LoadSavedSymbolsUseCase(private val repository: StockTrendRepository) {
    suspend operator fun invoke(): DomainResult<StockTrendPrefsEntity> = repository.getSavedPrefs()
}

class AddStockSymbolUseCase(private val repository: StockTrendRepository) {
    suspend operator fun invoke(rawSymbol: String): DomainResult<List<String>> {
        val normalized = normalizeSymbol(rawSymbol) ?: return DomainResult.Failure(StockTrendError.InvalidSymbol)
        return repository.addSymbol(normalized)
    }
}

class RemoveStockSymbolUseCase(private val repository: StockTrendRepository) {
    suspend operator fun invoke(symbol: String): DomainResult<List<String>> {
        return repository.removeSymbol(symbol.trim().uppercase())
    }
}

class AnalyzeStockTrendsUseCase(private val repository: StockTrendRepository) {
    suspend operator fun invoke(
        symbols: List<String>,
        params: StockApiParams
    ): DomainResult<List<StockTrendEntity>> {
        if (symbols.isEmpty()) {
            return DomainResult.Failure(StockTrendError.EmptySymbolList)
        }
        if (params.token.isBlank()) {
            return DomainResult.Failure(StockTrendError.EmptyToken)
        }
        return repository.analyzeSymbols(symbols = symbols, params = params)
    }
}

class LoadStockTrendDetailsUseCase(private val repository: StockTrendRepository) {
    suspend operator fun invoke(
        symbol: String,
        params: StockApiParams
    ): DomainResult<StockTrendDetailEntity> {
        if (symbol.isBlank()) {
            return DomainResult.Failure(StockTrendError.InvalidSymbol)
        }
        if (params.token.isBlank()) {
            return DomainResult.Failure(StockTrendError.EmptyToken)
        }
        return repository.loadSymbolDetails(symbol = symbol.trim().uppercase(), params = params)
    }
}

class SaveStockTrendConfigUseCase(private val repository: StockTrendRepository) {
    suspend operator fun invoke(config: StockTrendConfig): DomainResult<StockTrendConfig> {
        if (config.token.isBlank()) {
            return DomainResult.Failure(StockTrendError.EmptyToken)
        }
        return repository.saveConfig(config)
    }
}

private fun normalizeSymbol(raw: String): String? {
    val candidate = raw.trim().uppercase()
    if (!Regex("^[0-9]{6}\\.(SZ|SH)$").matches(candidate)) {
        return null
    }
    return candidate
}
