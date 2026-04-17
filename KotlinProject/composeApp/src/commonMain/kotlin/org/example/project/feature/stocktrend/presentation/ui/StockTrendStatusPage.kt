package org.example.project.feature.stocktrend.presentation.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import org.example.project.feature.stocktrend.presentation.SignalFilter
import org.example.project.feature.stocktrend.presentation.StockTrendIntent
import org.example.project.feature.stocktrend.presentation.StockTrendStatusCardUi
import org.example.project.feature.stocktrend.presentation.StockTrendUiState
import org.example.project.feature.stocktrend.presentation.TrendColorKey
import org.example.project.feature.stocktrend.presentation.filteredStatusCards

@Composable
internal fun StatusPage(state: StockTrendUiState, onIntent: (StockTrendIntent) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Button(
            onClick = { onIntent(StockTrendIntent.AnalyzeAll) },
            enabled = !state.isLoading
        ) {
            Text(if (state.isLoading) "刷新中..." else "一键刷新")
        }
        Text(
            text = "更新时间: ${state.lastUpdatedAt?.toString() ?: "未刷新"}",
            style = MaterialTheme.typography.bodySmall
        )
    }

    SignalFilterBar(selected = state.signalFilter, onIntent = onIntent)
    val filteredItems = state.filteredStatusCards

    ResultCardList(
        items = filteredItems,
        emptyText = "暂无计算结果。请先到“股票增删”页添加股票，再点击计算。",
        onToggle = { onIntent(StockTrendIntent.ToggleExpand(it)) }
    )
}

@Composable
private fun SignalFilterBar(selected: SignalFilter, onIntent: (StockTrendIntent) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        FilterButton("全部", selected == SignalFilter.ALL) {
            onIntent(StockTrendIntent.UpdateSignalFilter(SignalFilter.ALL))
        }
        FilterButton("仅向上突破", selected == SignalFilter.BREAKOUT) {
            onIntent(StockTrendIntent.UpdateSignalFilter(SignalFilter.BREAKOUT))
        }
        FilterButton("仅向下跌破", selected == SignalFilter.BREAKDOWN) {
            onIntent(StockTrendIntent.UpdateSignalFilter(SignalFilter.BREAKDOWN))
        }
    }
}

@Composable
private fun FilterButton(label: String, active: Boolean, onClick: () -> Unit) {
    val bg = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface
    val fg = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
    Surface(
        color = bg,
        shape = MaterialTheme.shapes.small,
        modifier = Modifier.clickable { onClick() }
    ) {
        Text(
            text = label,
            color = fg,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            style = MaterialTheme.typography.bodySmall
        )
    }
}

@Composable
internal fun ResultCardList(
    items: List<StockTrendStatusCardUi>,
    emptyText: String,
    onToggle: (String) -> Unit
) {
    if (items.isEmpty()) {
        Text(emptyText)
        return
    }
    items.forEach { item ->
        StockTrendCard(
            item = item,
            onToggle = { onToggle(item.symbol) }
        )
    }
}

@Composable
internal fun StockTrendCard(item: StockTrendStatusCardUi, onToggle: () -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onToggle() },
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("股票: ${item.symbol}", style = MaterialTheme.typography.titleMedium)
                TrendBadge(item.trendLabel, item.trendColorKey)
            }
            SelectionContainer { Text("日K: ${item.dayText}") }
            Text(
                if (item.isExpanded) {
                    if (item.isDetailLoading) "详情加载中，点击可收起" else "点击收起详情"
                } else {
                    "点击展开查看 周K/30分K/5分K"
                }
            )
            if (item.isExpanded) {
                SelectionContainer { Text("周K: ${item.weekText}") }
                SelectionContainer { Text("30分K: ${item.min30Text}") }
                SelectionContainer { Text("5分K: ${item.min5Text}") }
            }
        }
    }
}

@Composable
internal fun TrendBadge(label: String, colorKey: TrendColorKey) {
    val color = when (colorKey) {
        TrendColorKey.UP -> Color(0xFF1B8F3A)
        TrendColorKey.DOWN -> Color(0xFFC62828)
        TrendColorKey.SIDEWAYS -> Color(0xFFEF6C00)
        TrendColorKey.UNKNOWN -> Color(0xFF616161)
    }
    Surface(color = color.copy(alpha = 0.15f), shape = MaterialTheme.shapes.small) {
        Text(
            text = label,
            color = color,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            style = MaterialTheme.typography.labelSmall
        )
    }
}
