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
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text("手动添加", style = MaterialTheme.typography.titleSmall)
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

        Text("批量按价格添加", style = MaterialTheme.typography.titleSmall)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = state.minPriceInput,
                onValueChange = { onIntent(StockTrendIntent.UpdateMinPriceInput(it)) },
                modifier = Modifier.weight(1f),
                label = { Text("最低价格") },
                singleLine = true
            )
            OutlinedTextField(
                value = state.maxPriceInput,
                onValueChange = { onIntent(StockTrendIntent.UpdateMaxPriceInput(it)) },
                modifier = Modifier.weight(1f),
                label = { Text("最高价格") },
                singleLine = true
            )
        }
        Button(
            onClick = { onIntent(StockTrendIntent.AddSymbolsByPriceRange) },
            enabled = !state.symbolBatchIsLoading
        ) {
            Text(if (state.symbolBatchIsLoading) "查询并添加中..." else "按价格区间批量添加")
        }

        Text(
            "范围只查询沪深主板，排除 ST/*ST；最新价满足区间条件的股票会直接并入已保存列表并自动去重。",
            style = MaterialTheme.typography.bodySmall
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("已保存股票 ${state.symbols.size} 只", style = MaterialTheme.typography.titleSmall)
            if (state.symbols.isNotEmpty()) {
                Button(onClick = { onIntent(StockTrendIntent.ClearAllSymbols) }) {
                    Text("一键删除全部")
                }
            }
        }
        if (state.symbols.isEmpty()) {
            Text("当前没有已保存股票。")
            return
        }

        state.symbols.chunked(4).forEach { rowSymbols ->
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
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                            color = MaterialTheme.colorScheme.onSurface,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
                repeat(4 - rowSymbols.size) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
    Text("支持直接输入 6 位沪深主板代码，确认后自动补 .SH / .SZ；点击代码可删除。", style = MaterialTheme.typography.bodySmall)
}
