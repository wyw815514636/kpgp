package org.example.project.feature.stocktrend.domain

interface StockTrendRepository {
    suspend fun getSavedPrefs(): DomainResult<StockTrendPrefsEntity>
    suspend fun addSymbol(symbol: String): DomainResult<List<String>>
    suspend fun addSymbols(symbols: List<String>): DomainResult<List<String>>
    suspend fun clearSymbols(): DomainResult<List<String>>
    suspend fun removeSymbol(symbol: String): DomainResult<List<String>>
    suspend fun saveConfig(config: StockTrendConfig): DomainResult<StockTrendConfig>
    suspend fun analyzeSymbols(symbols: List<String>, params: StockApiParams): DomainResult<List<StockTrendEntity>>
    suspend fun loadSymbolDetails(symbol: String, params: StockApiParams): DomainResult<StockTrendDetailEntity>
    suspend fun loadMainBoardSymbolsByPriceRange(
        minPrice: Double,
        maxPrice: Double,
        params: StockApiParams
    ): DomainResult<List<String>>
}
