package org.example.project.feature.stocktrend.domain

class LoadLeaderPoolSnapshotUseCase(private val repository: LeaderPoolRepository) {
    suspend operator fun invoke(): DomainResult<LeaderPoolSnapshotEntity> = repository.loadSnapshot()
}

class RefreshLeaderPoolUseCase(private val repository: LeaderPoolRepository) {
    suspend operator fun invoke(
        params: StockApiParams,
        generatedAt: Long
    ): DomainResult<LeaderPoolEntity> {
        if (params.token.isBlank()) {
            return DomainResult.Failure(StockTrendError.EmptyToken)
        }
        return repository.refreshLeaderPool(params = params, generatedAt = generatedAt)
    }
}
