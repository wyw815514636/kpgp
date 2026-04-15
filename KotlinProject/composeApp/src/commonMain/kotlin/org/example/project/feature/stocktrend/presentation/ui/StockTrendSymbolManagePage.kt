package org.example.project.feature.stocktrend.presentation.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.example.project.feature.stocktrend.presentation.StockTrendIntent
import org.example.project.feature.stocktrend.presentation.StockTrendUiState

@Composable
internal fun SymbolManagePage(state: StockTrendUiState, onIntent: (StockTrendIntent) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        OutlinedTextField(
            value = state.inputSymbol,
            onValueChange = { onIntent(StockTrendIntent.UpdateInputSymbol(it)) },
            modifier = Modifier.weight(1f),
            label = { Text("股票代码") },
            placeholder = { Text("600000 / 000001") },
            singleLine = true
        )
        Spacer(Modifier.width(8.dp))
        Button(onClick = { onIntent(StockTrendIntent.AddSymbol) }) {
            Text("添加")
        }
    }

    if (state.symbols.isEmpty()) {
        Text("当前没有已保存股票。")
        return
    }
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        state.symbols.chunked(3).forEach { rowSymbols ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                rowSymbols.forEach { symbol ->
                    Surface(
                        tonalElevation = 2.dp,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier
                            .weight(1f)
                            .clickable { onIntent(StockTrendIntent.RemoveSymbol(symbol)) }
                    ) {
                        Text(
                            text = "$symbol  ×",
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
                repeat(3 - rowSymbols.size) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
    Text("支持直接输入 6 位沪深主板代码，确认后自动补 .SH / .SZ；点击代码可删除", style = MaterialTheme.typography.bodySmall)
}
