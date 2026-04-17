package org.example.project

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import org.example.project.feature.stocktrend.data.LeaderPoolCandidateDto
import org.example.project.feature.stocktrend.data.LeaderPoolLocalDataSource
import org.example.project.feature.stocktrend.data.LeaderPoolRemoteDataSource
import org.example.project.feature.stocktrend.data.LeaderPoolRepositoryImpl
import org.example.project.feature.stocktrend.data.LeaderPoolThemeDto
import org.example.project.feature.stocktrend.domain.DomainResult
import org.example.project.feature.stocktrend.domain.LeaderPoolSnapshotEntity
import org.example.project.feature.stocktrend.domain.StockApiParams
import org.example.project.feature.stocktrend.domain.StockTrendError
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class LeaderPoolRepositoryTest {
    @Test
    fun refreshLeaderPool_successRanksMainBoardStocksAndPersistsSnapshot() = runTest {
        val remote = FakeLeaderPoolRemoteDataSource(
            limitUpByDate = mapOf(
                "2026-04-17" to DomainResult.Success(
                    listOf(
                        LeaderPoolCandidateDto(code = "600000", name = "浦发银行", limitBoardCount = 2, industry = "银行"),
                        LeaderPoolCandidateDto(code = "300750", name = "宁德时代", limitBoardCount = 2, industry = "电池")
                    )
                ),
                "2026-04-16" to DomainResult.Success(
                    listOf(LeaderPoolCandidateDto(code = "600000", name = "浦发银行", limitBoardCount = 1, industry = "银行"))
                )
            ),
            strongByDate = mapOf(
                "2026-04-17" to DomainResult.Success(
                    listOf(LeaderPoolCandidateDto(code = "000001", name = "平安银行", industry = "银行"))
                ),
                "2026-04-16" to DomainResult.Success(
                    listOf(LeaderPoolCandidateDto(code = "000001", name = "平安银行", industry = "银行"))
                )
            ),
            blastByDate = mapOf(
                "2026-04-17" to DomainResult.Success(
                    listOf(LeaderPoolCandidateDto(code = "600000", name = "浦发银行", industry = "银行"))
                )
            ),
            themesByCode = mapOf(
                "600000" to DomainResult.Success(listOf(LeaderPoolThemeDto(code = "gn_bank", name = "A股-概念板块-银行"))),
                "000001" to DomainResult.Success(listOf(LeaderPoolThemeDto(code = "gn_bank", name = "A股-概念板块-银行")))
            )
        )
        val local = FakeLeaderPoolLocalDataSource()
        val repository = LeaderPoolRepositoryImpl(
            remoteDataSource = remote,
            localDataSource = local,
            recentDateProvider = { listOf("2026-04-17", "2026-04-16", "2026-04-15") }
        )

        val result = repository.refreshLeaderPool(
            params = StockApiParams(token = "token", limit = 100),
            generatedAt = 123L
        )

        val success = assertIs<DomainResult.Success<org.example.project.feature.stocktrend.domain.LeaderPoolEntity>>(result)
        assertEquals(2, success.value.items.size)
        assertEquals("600000.SH", success.value.items.first().symbol)
        assertTrue(success.value.items.none { it.symbol.startsWith("300") })
        assertTrue(local.snapshotJson?.contains("600000.SH") == true)
    }

    @Test
    fun loadSnapshot_malformedCacheFallsBackToEmptySnapshot() = runTest {
        val repository = LeaderPoolRepositoryImpl(
            remoteDataSource = FakeLeaderPoolRemoteDataSource(),
            localDataSource = FakeLeaderPoolLocalDataSource(snapshotJson = "{bad-json}")
        )

        val result = repository.loadSnapshot()

        val success = assertIs<DomainResult.Success<LeaderPoolSnapshotEntity>>(result)
        assertNull(success.value.pool)
        assertNull(success.value.lastUpdatedAt)
    }

    @Test
    fun refreshLeaderPool_mapsUnexpectedRemoteFailure() = runTest {
        val repository = LeaderPoolRepositoryImpl(
            remoteDataSource = object : LeaderPoolRemoteDataSource {
                override suspend fun fetchLimitUpPool(
                    date: String,
                    params: StockApiParams
                ): DomainResult<List<LeaderPoolCandidateDto>> = error("boom")

                override suspend fun fetchStrongPool(
                    date: String,
                    params: StockApiParams
                ): DomainResult<List<LeaderPoolCandidateDto>> = DomainResult.Success(emptyList())

                override suspend fun fetchBlastPool(
                    date: String,
                    params: StockApiParams
                ): DomainResult<List<LeaderPoolCandidateDto>> = DomainResult.Success(emptyList())

                override suspend fun fetchThemes(
                    symbolCode: String,
                    params: StockApiParams
                ): DomainResult<List<LeaderPoolThemeDto>> = DomainResult.Success(emptyList())
            },
            localDataSource = FakeLeaderPoolLocalDataSource(),
            recentDateProvider = { listOf("2026-04-17") }
        )

        val result = repository.refreshLeaderPool(StockApiParams(token = "token", limit = 100), generatedAt = 1L)

        val failure = assertIs<DomainResult.Failure>(result)
        assertEquals(StockTrendError.Unexpected("boom"), failure.error)
    }

    private class FakeLeaderPoolRemoteDataSource(
        private val limitUpByDate: Map<String, DomainResult<List<LeaderPoolCandidateDto>>> = emptyMap(),
        private val strongByDate: Map<String, DomainResult<List<LeaderPoolCandidateDto>>> = emptyMap(),
        private val blastByDate: Map<String, DomainResult<List<LeaderPoolCandidateDto>>> = emptyMap(),
        private val themesByCode: Map<String, DomainResult<List<LeaderPoolThemeDto>>> = emptyMap()
    ) : LeaderPoolRemoteDataSource {
        override suspend fun fetchLimitUpPool(
            date: String,
            params: StockApiParams
        ): DomainResult<List<LeaderPoolCandidateDto>> {
            return limitUpByDate[date] ?: DomainResult.Success(emptyList())
        }

        override suspend fun fetchStrongPool(
            date: String,
            params: StockApiParams
        ): DomainResult<List<LeaderPoolCandidateDto>> {
            return strongByDate[date] ?: DomainResult.Success(emptyList())
        }

        override suspend fun fetchBlastPool(
            date: String,
            params: StockApiParams
        ): DomainResult<List<LeaderPoolCandidateDto>> {
            return blastByDate[date] ?: DomainResult.Success(emptyList())
        }

        override suspend fun fetchThemes(
            symbolCode: String,
            params: StockApiParams
        ): DomainResult<List<LeaderPoolThemeDto>> {
            return themesByCode[symbolCode] ?: DomainResult.Success(emptyList())
        }
    }

    private class FakeLeaderPoolLocalDataSource(
        var snapshotJson: String? = null
    ) : LeaderPoolLocalDataSource {
        override fun loadSnapshotJson(): String? = snapshotJson

        override fun saveSnapshotJson(value: String) {
            snapshotJson = value
        }
    }
}
