package org.example.project.feature.stocktrend.domain

class LoadSavedSymbolsUseCase(private val repository: StockTrendRepository) {
    suspend operator fun invoke(): DomainResult<StockTrendPrefsEntity> = repository.getSavedPrefs()
}

class AddStockSymbolUseCase(private val repository: StockTrendRepository) {
    suspend operator fun invoke(rawSymbol: String): DomainResult<List<String>> {
        val normalized = normalizeStockSymbol(rawSymbol) ?: return DomainResult.Failure(StockTrendError.InvalidSymbol)
        return repository.addSymbol(normalized)
    }
}

class RemoveStockSymbolUseCase(private val repository: StockTrendRepository) {
    suspend operator fun invoke(symbol: String): DomainResult<List<String>> {
        return repository.removeSymbol(symbol.trim().uppercase())
    }
}

class ClearStockSymbolsUseCase(private val repository: StockTrendRepository) {
    suspend operator fun invoke(): DomainResult<List<String>> = repository.clearSymbols()
}

class AddSymbolsByPriceRangeUseCase(private val repository: StockTrendRepository) {
    suspend operator fun invoke(
        minPriceInput: String,
        maxPriceInput: String,
        params: StockApiParams
    ): DomainResult<PriceRangeBatchAddResultEntity> {
        val minPrice = minPriceInput.trim().toDoubleOrNull()
        val maxPrice = maxPriceInput.trim().toDoubleOrNull()
        if (minPrice == null || maxPrice == null || minPrice < 0 || maxPrice < 0 || minPrice > maxPrice) {
            return DomainResult.Failure(StockTrendError.InvalidPriceRange)
        }
        if (params.token.isBlank()) {
            return DomainResult.Failure(StockTrendError.EmptyToken)
        }

        return when (val loaded = repository.loadMainBoardSymbolsByPriceRange(minPrice, maxPrice, params)) {
            is DomainResult.Success -> when (val saved = repository.addSymbols(loaded.value)) {
                is DomainResult.Success -> DomainResult.Success(
                    PriceRangeBatchAddResultEntity(
                        savedSymbols = saved.value,
                        matchedSymbols = loaded.value
                    )
                )

                is DomainResult.Failure -> saved
            }

            is DomainResult.Failure -> loaded
        }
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

class ParseTemporarySymbolsUseCase {
    suspend operator fun invoke(rawInput: String): DomainResult<List<String>> {
        val candidates = rawInput
            .split(Regex("[\\s,，、;；]+"))
            .map { it.trim() }
            .filter { it.isNotEmpty() }
        if (candidates.isEmpty()) {
            return DomainResult.Failure(StockTrendError.EmptySymbolInput)
        }

        val normalized = mutableListOf<String>()
        for (candidate in candidates) {
            val symbol = normalizeStockSymbol(candidate)
                ?: return DomainResult.Failure(StockTrendError.InvalidSymbol)
            normalized += symbol
        }
        return DomainResult.Success(normalized.distinct())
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

internal fun normalizeStockSymbol(raw: String): String? {
    val candidate = raw.trim().uppercase()
    val digitsOnly = Regex("^\\d{6}$")
    if (digitsOnly.matches(candidate)) {
        return inferMainBoardMarketSuffix(candidate)?.let { "$candidate.$it" }
    }

    val match = Regex("^(\\d{6})\\.(SZ|SH)$").matchEntire(candidate) ?: return null
    val code = match.groupValues[1]
    val suffix = match.groupValues[2]
    val inferredSuffix = inferMainBoardMarketSuffix(code) ?: return null
    return if (suffix == inferredSuffix) candidate else null
}

internal fun normalizeMainBoardSymbol(code: String): String? {
    return inferMainBoardMarketSuffix(code)?.let { "${code.trim().uppercase()}.$it" }
}

internal fun isMainBoardCode(code: String): Boolean {
    return inferMainBoardMarketSuffix(code.trim().uppercase()) != null
}

private fun inferMainBoardMarketSuffix(code: String): String? {
    return when {
        code.startsWith("600") || code.startsWith("601") || code.startsWith("603") || code.startsWith("605") -> "SH"
        code.startsWith("000") -> "SZ"
        code.startsWith("001") -> {
            if (code in "001200".."001999") "SZ" else null
        }
        code.startsWith("002") || code.startsWith("003") || code.startsWith("004") -> "SZ"
        else -> null
    }
}
