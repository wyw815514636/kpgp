package org.example.project

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeContentPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import org.example.project.feature.stocktrend.di.StockTrendModule
import org.example.project.feature.stocktrend.presentation.StockTrendEffect
import org.example.project.feature.stocktrend.presentation.ui.StockTrendScreen

@Composable
@Preview
fun App() {
    val viewModel = remember { StockTrendModule.provideViewModel() }
    val state by viewModel.uiState.collectAsState()
    var effectMessage by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(viewModel) {
        viewModel.effect.collect { effect ->
            when (effect) {
                is StockTrendEffect.ShowMessage -> effectMessage = effect.message
            }
        }
    }

    MaterialTheme {
        Column(
            modifier = Modifier
                .background(MaterialTheme.colorScheme.primaryContainer)
                .safeContentPadding()
                .fillMaxSize()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("A-Share Trend Console", style = MaterialTheme.typography.titleLarge)
            StockTrendScreen(
                state = state,
                effectMessage = effectMessage,
                onIntent = viewModel::onIntent
            )
        }
    }
}
