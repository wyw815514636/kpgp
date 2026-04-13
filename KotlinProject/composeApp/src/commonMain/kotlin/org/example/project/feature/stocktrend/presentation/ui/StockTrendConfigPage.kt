package org.example.project.feature.stocktrend.presentation.ui

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import org.example.project.feature.stocktrend.presentation.StockTrendIntent
import org.example.project.feature.stocktrend.presentation.StockTrendUiState

@Composable
internal fun ConfigPage(state: StockTrendUiState, onIntent: (StockTrendIntent) -> Unit) {
    OutlinedTextField(
        value = state.token,
        onValueChange = { onIntent(StockTrendIntent.UpdateToken(it)) },
        modifier = Modifier.fillMaxWidth(),
        label = { Text("API Token") },
        singleLine = true
    )
    OutlinedTextField(
        value = state.limit,
        onValueChange = { onIntent(StockTrendIntent.UpdateLimit(it)) },
        modifier = Modifier.fillMaxWidth(),
        label = { Text("最大条数") },
        singleLine = true
    )
    Button(onClick = { onIntent(StockTrendIntent.SaveConfig) }) {
        Text("保存配置")
    }
}
