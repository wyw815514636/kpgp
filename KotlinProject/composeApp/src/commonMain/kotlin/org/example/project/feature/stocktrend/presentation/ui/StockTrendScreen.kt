package org.example.project.feature.stocktrend.presentation.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.example.project.feature.stocktrend.presentation.StockTrendIntent
import org.example.project.feature.stocktrend.presentation.StockTrendPage
import org.example.project.feature.stocktrend.presentation.StockTrendUiState

@Composable
fun ColumnScope.StockTrendScreen(
    state: StockTrendUiState,
    effectMessage: String?,
    onIntent: (StockTrendIntent) -> Unit
) {
    val scroll = rememberScrollState()
    Column(
        modifier = Modifier
            .weight(1f)
            .fillMaxWidth()
            .verticalScroll(scroll),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        when (state.page) {
            StockTrendPage.STATUS -> StatusPage(state = state, onIntent = onIntent)
            StockTrendPage.LEADERS -> LeaderPoolPage(state = state, onIntent = onIntent)
            StockTrendPage.TEMP -> TempAnalyzePage(state = state, onIntent = onIntent)
            StockTrendPage.SYMBOLS -> SymbolManagePage(state = state, onIntent = onIntent)
            StockTrendPage.CONFIG -> ConfigPage(state = state, onIntent = onIntent)
        }

        val errorText = state.leaderPoolErrorMessage ?: state.errorMessage ?: effectMessage
        if (errorText != null) {
            SelectionContainer {
                Text(
                    text = "消息: $errorText",
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.error
                )
            }
        }
    }

    BottomPageNav(page = state.page, onIntent = onIntent)
}

@Composable
private fun BottomPageNav(page: StockTrendPage, onIntent: (StockTrendIntent) -> Unit) {
    val pages = listOf(
        StockTrendPage.STATUS to "股票状态",
        StockTrendPage.LEADERS to "龙头池",
        StockTrendPage.TEMP to "临时分析",
        StockTrendPage.SYMBOLS to "股票增删",
        StockTrendPage.CONFIG to "配置"
    )
    NavigationBar(modifier = Modifier.fillMaxWidth()) {
        pages.forEach { item ->
            NavigationBarItem(
                selected = page == item.first,
                onClick = { onIntent(StockTrendIntent.SwitchPage(item.first)) },
                icon = {},
                label = { Text(item.second) }
            )
        }
    }
}
