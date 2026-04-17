package org.example.project.feature.stocktrend.presentation.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.example.project.feature.stocktrend.presentation.StockTrendIntent
import org.example.project.feature.stocktrend.presentation.StockTrendUiState

@Composable
internal fun LeaderPoolPage(state: StockTrendUiState, onIntent: (StockTrendIntent) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("短线 5 天龙头池", style = MaterialTheme.typography.titleMedium)
        Text(
            text = "当前共 ${state.leaderPoolItems.size} 只",
            style = MaterialTheme.typography.bodySmall
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Button(
                onClick = { onIntent(StockTrendIntent.RefreshLeaderPool) },
                enabled = !state.leaderPoolIsLoading
            ) {
                Text(if (state.leaderPoolIsLoading) "刷新中..." else "刷新龙头池")
            }
            Text(
                text = "更新时间: ${state.leaderPoolLastUpdatedAt?.toString() ?: "未刷新"}",
                style = MaterialTheme.typography.bodySmall
            )
        }

        Text(
            text = "结果会缓存在本地。刷新失败时保留上次成功结果，避免空白页。",
            style = MaterialTheme.typography.bodySmall
        )

        if (state.leaderPoolItems.isEmpty()) {
            Text("暂无龙头池结果。请先配置 Token，再点击“刷新龙头池”。")
        } else {
            state.leaderPoolItems.forEach { item ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${item.name} ${item.symbol}",
                                style = MaterialTheme.typography.titleSmall
                            )
                            TrendBadge(item.statusText, item.statusColorKey)
                        }
                        Text(item.scoreText)
                        Text("题材: ${item.themeText}")
                        Text(item.statsText, style = MaterialTheme.typography.bodySmall)
                        SelectionContainer {
                            Text("入池原因: ${item.reasonSummary}", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }
    }
}
