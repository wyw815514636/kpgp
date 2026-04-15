package org.example.project.feature.stocktrend.presentation.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import org.example.project.feature.stocktrend.presentation.StockTrendIntent
import org.example.project.feature.stocktrend.presentation.StockTrendUiState
import org.example.project.feature.stocktrend.presentation.tempStatusCards

@Composable
internal fun TempAnalyzePage(state: StockTrendUiState, onIntent: (StockTrendIntent) -> Unit) {
    OutlinedTextField(
        value = state.tempInputSymbols,
        onValueChange = { onIntent(StockTrendIntent.UpdateTempInputSymbols(it)) },
        modifier = Modifier.fillMaxWidth(),
        label = { Text("临时股票代码") },
        placeholder = { Text("支持换行、空格、逗号\n如: 600000, 000001") }
    )

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Button(
            onClick = { onIntent(StockTrendIntent.AnalyzeTemporarySymbols) },
            enabled = !state.tempIsLoading
        ) {
            Text(if (state.tempIsLoading) "分析中..." else "临时分析")
        }
        Text(
            text = "更新时间: ${state.tempLastUpdatedAt?.toString() ?: "未分析"}",
            style = MaterialTheme.typography.bodySmall
        )
    }

    Text(
        text = "支持直接输入 6 位沪深主板代码，确认后自动补 .SH / .SZ；输入内容只在本次临时分析中使用，不会保存到“股票增删”列表。",
        style = MaterialTheme.typography.bodySmall
    )

    ResultCardList(
        items = state.tempStatusCards,
        emptyText = "暂无临时分析结果。输入一个或多个股票代码后点击“临时分析”。",
        onToggle = { onIntent(StockTrendIntent.ToggleTempExpand(it)) }
    )
}
