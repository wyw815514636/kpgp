package org.example.project.feature.stocktrend.di

import io.ktor.util.date.getTimeMillis
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import org.example.project.feature.stocktrend.data.StockTrendRepositoryImpl
import org.example.project.feature.stocktrend.domain.AddStockSymbolUseCase
import org.example.project.feature.stocktrend.domain.AnalyzeStockTrendsUseCase
import org.example.project.feature.stocktrend.domain.LoadSavedSymbolsUseCase
import org.example.project.feature.stocktrend.domain.LoadStockTrendDetailsUseCase
import org.example.project.feature.stocktrend.domain.ParseTemporarySymbolsUseCase
import org.example.project.feature.stocktrend.domain.RemoveStockSymbolUseCase
import org.example.project.feature.stocktrend.domain.SaveStockTrendConfigUseCase
import org.example.project.feature.stocktrend.presentation.StockTrendIntent
import org.example.project.feature.stocktrend.presentation.StockTrendViewModel

object StockTrendModule {
    fun provideViewModel(): StockTrendViewModel {
        val repository = StockTrendRepositoryImpl()
        return StockTrendViewModel(
            loadSavedSymbolsUseCase = LoadSavedSymbolsUseCase(repository),
            addStockSymbolUseCase = AddStockSymbolUseCase(repository),
            removeStockSymbolUseCase = RemoveStockSymbolUseCase(repository),
            analyzeStockTrendsUseCase = AnalyzeStockTrendsUseCase(repository),
            loadStockTrendDetailsUseCase = LoadStockTrendDetailsUseCase(repository),
            parseTemporarySymbolsUseCase = ParseTemporarySymbolsUseCase(),
            saveStockTrendConfigUseCase = SaveStockTrendConfigUseCase(repository),
            scope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
            nowProvider = ::getTimeMillis
        ).apply {
            onIntent(StockTrendIntent.Initialize)
        }
    }
}
