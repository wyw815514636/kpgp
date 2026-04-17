package org.example.project.feature.stocktrend.domain

interface LeaderPoolRepository {
    suspend fun loadSnapshot(): DomainResult<LeaderPoolSnapshotEntity>
    suspend fun refreshLeaderPool(
        params: StockApiParams,
        generatedAt: Long
    ): DomainResult<LeaderPoolEntity>
}
