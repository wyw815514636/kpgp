package org.example.project.feature.stocktrend.data

import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.supervisorScope
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import org.example.project.feature.stocktrend.domain.DomainResult
import org.example.project.feature.stocktrend.domain.LeaderPoolEntity
import org.example.project.feature.stocktrend.domain.LeaderPoolRepository
import org.example.project.feature.stocktrend.domain.LeaderPoolSnapshotEntity
import org.example.project.feature.stocktrend.domain.LeaderPoolStockEntity
import org.example.project.feature.stocktrend.domain.LeaderPoolStockStatus
import org.example.project.feature.stocktrend.domain.StockApiParams
import org.example.project.feature.stocktrend.domain.StockTrendError
import org.example.project.feature.stocktrend.domain.isMainBoardCode
import org.example.project.feature.stocktrend.domain.normalizeMainBoardSymbol

internal class LeaderPoolRepositoryImpl(
    private val remoteDataSource: LeaderPoolRemoteDataSource = MairuiLeaderPoolRemoteDataSource(),
    private val localDataSource: LeaderPoolLocalDataSource = LeaderPoolPrefsLocalDataSource(),
    private val recentDateProvider: (Long) -> List<String> = ::defaultRecentDateCandidates,
    private val windowDays: Int = 5,
    private val themeSeedSize: Int = 30
) : LeaderPoolRepository {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    override suspend fun loadSnapshot(): DomainResult<LeaderPoolSnapshotEntity> {
        val raw = localDataSource.loadSnapshotJson().orEmpty()
        if (raw.isBlank()) {
            return DomainResult.Success(LeaderPoolSnapshotEntity())
        }

        return try {
            val dto = json.decodeFromString<LeaderPoolSnapshotDto>(raw)
            if (dto.version != CACHE_VERSION) {
                DomainResult.Success(LeaderPoolSnapshotEntity())
            } else {
                DomainResult.Success(dto.toEntity())
            }
        } catch (_: Throwable) {
            DomainResult.Success(LeaderPoolSnapshotEntity())
        }
    }

    override suspend fun refreshLeaderPool(
        params: StockApiParams,
        generatedAt: Long
    ): DomainResult<LeaderPoolEntity> = supervisorScope {
        try {
            val collectResult = collectDailyCandidates(
                candidateDates = recentDateProvider(generatedAt),
                params = params
            )
            val dailyCandidates = collectResult.candidates
            if (dailyCandidates.isEmpty()) {
                return@supervisorScope if (collectResult.successfulFetchCount == 0) {
                    DomainResult.Failure(StockTrendError.Network("leader_pool_fetch_failed"))
                } else {
                    DomainResult.Failure(StockTrendError.Unexpected("leader_pool_no_candidates"))
                }
            }

            val ranked = rankCandidates(dailyCandidates, params)
            if (ranked.isEmpty()) {
                return@supervisorScope DomainResult.Failure(
                    StockTrendError.Unexpected("leader_pool_no_candidates")
                )
            }
            val entity = LeaderPoolEntity(
                windowDays = windowDays,
                generatedAt = generatedAt,
                items = ranked
            )
            localDataSource.saveSnapshotJson(json.encodeToString(LeaderPoolSnapshotDto.from(entity)))
            DomainResult.Success(entity)
        } catch (t: Throwable) {
            DomainResult.Failure(StockTrendError.Unexpected(t.message ?: "unexpected_error"))
        }
    }

    private suspend fun collectDailyCandidates(
        candidateDates: List<String>,
        params: StockApiParams
    ): DailyCollectResult = supervisorScope {
        val allResults = candidateDates
            .map { date ->
                async { fetchDailyCandidates(date = date, params = params) }
            }
            .awaitAll()
        DailyCollectResult(
            candidates = allResults
                .filter { it.hasAnyCandidate() }
                .take(windowDays),
            successfulFetchCount = allResults.count { it.hasSuccessfulResponse }
        )
    }

    private suspend fun fetchDailyCandidates(
        date: String,
        params: StockApiParams
    ): DailyLeaderCandidates = supervisorScope {
        val limitUpDeferred = async { remoteDataSource.fetchLimitUpPool(date, params) }
        val strongDeferred = async { remoteDataSource.fetchStrongPool(date, params) }
        val blastDeferred = async { remoteDataSource.fetchBlastPool(date, params) }
        val limitUpResult = limitUpDeferred.await()
        val strongResult = strongDeferred.await()
        val blastResult = blastDeferred.await()

        DailyLeaderCandidates(
            date = date,
            limitUp = limitUpResult.orEmptyMainBoardCandidates(),
            strong = strongResult.orEmptyMainBoardCandidates(),
            blast = blastResult.orEmptyMainBoardCandidates(),
            hasSuccessfulResponse = listOf(
                limitUpResult,
                strongResult,
                blastResult
            ).any { it is DomainResult.Success }
        )
    }

    private suspend fun rankCandidates(
        days: List<DailyLeaderCandidates>,
        params: StockApiParams
    ): List<LeaderPoolStockEntity> = supervisorScope {
        val aggregates = linkedMapOf<String, CandidateAggregate>()
        days.forEachIndexed { index, day ->
            val weight = recencyWeight(index)
            day.limitUp.forEach { dto ->
                aggregates.getOrPut(dto.code) {
                    CandidateAggregate(
                        code = dto.code,
                        symbol = normalizeMainBoardSymbol(dto.code) ?: dto.code,
                        name = dto.name
                    )
                }.record(
                    status = LeaderPoolStockStatus.LIMIT_UP,
                    weight = weight,
                    limitBoardCount = (dto.limitBoardCount ?: 0).coerceAtLeast(1),
                    industry = dto.industry
                )
            }
            day.strong.forEach { dto ->
                aggregates.getOrPut(dto.code) {
                    CandidateAggregate(
                        code = dto.code,
                        symbol = normalizeMainBoardSymbol(dto.code) ?: dto.code,
                        name = dto.name
                    )
                }.record(
                    status = LeaderPoolStockStatus.STRONG,
                    weight = weight,
                    limitBoardCount = dto.limitBoardCount ?: 0,
                    industry = dto.industry
                )
            }
            day.blast.forEach { dto ->
                aggregates.getOrPut(dto.code) {
                    CandidateAggregate(
                        code = dto.code,
                        symbol = normalizeMainBoardSymbol(dto.code) ?: dto.code,
                        name = dto.name
                    )
                }.record(
                    status = LeaderPoolStockStatus.BLAST,
                    weight = weight,
                    limitBoardCount = dto.limitBoardCount ?: 0,
                    industry = dto.industry
                )
            }
        }

        val seedCandidates = aggregates.values
            .filterNot { it.isRiskyName() }
            .sortedWith(
                compareByDescending<CandidateAggregate> { it.baseScore() }
                    .thenByDescending { it.highestLimitBoard }
                    .thenBy { it.code }
            )
            .take(themeSeedSize)

        val themeResults = seedCandidates.map { aggregate ->
            async {
                aggregate.code to remoteDataSource.fetchThemes(aggregate.code, params)
            }
        }.awaitAll().toMap()

        val themeHotness = mutableMapOf<String, Int>()
        seedCandidates.forEach { aggregate ->
            val themes = themeResults[aggregate.code]
                ?.orEmptyThemes()
                .orEmpty()
            aggregate.primaryTheme = selectPrimaryTheme(themes, aggregate.industry)
            aggregate.primaryTheme?.let { theme ->
                themeHotness[theme] = (themeHotness[theme] ?: 0) + 1
            }
        }

        return@supervisorScope seedCandidates
            .map { aggregate ->
                val themeBonus = aggregate.primaryTheme
                    ?.let { ((themeHotness[it] ?: 0) - 1).coerceAtLeast(0) * 2.5 }
                    ?: 0.0
                val score = aggregate.baseScore() + themeBonus
                LeaderPoolStockEntity(
                    symbol = aggregate.symbol,
                    name = aggregate.name,
                    leaderScore = roundScore(score),
                    primaryTheme = aggregate.primaryTheme ?: aggregate.industry,
                    appearanceCount5d = aggregate.appearanceCount,
                    limitUpCount5d = aggregate.limitUpCount,
                    strongCount5d = aggregate.strongCount,
                    blastCount5d = aggregate.blastCount,
                    highestLimitBoard = aggregate.highestLimitBoard,
                    latestStatus = aggregate.latestStatus,
                    reasonSummary = aggregate.buildReasonSummary(themeBonus)
                )
            }
            .sortedWith(
                compareByDescending<LeaderPoolStockEntity> { it.leaderScore }
                    .thenByDescending { it.highestLimitBoard }
                    .thenByDescending { it.limitUpCount5d }
                    .thenBy { it.symbol }
            )
    }

    private fun selectPrimaryTheme(themes: List<LeaderPoolThemeDto>, fallbackIndustry: String?): String? {
        val preferred = themes.firstOrNull {
            it.name.contains("热门概念") || it.name.contains("概念板块")
        } ?: themes.firstOrNull {
            it.name.contains("申万行业")
        }
        return preferred?.name?.substringAfterLast("-")?.takeIf { it.isNotBlank() } ?: fallbackIndustry
    }

    private fun recencyWeight(index: Int): Double {
        return when (index) {
            0 -> 1.6
            1 -> 1.3
            2 -> 1.0
            3 -> 0.8
            else -> 0.6
        }
    }

    private fun roundScore(value: Double): Double = ((value * 10).toInt()) / 10.0

    private fun DomainResult<List<LeaderPoolCandidateDto>>.orEmptyMainBoardCandidates(): List<LeaderPoolCandidateDto> {
        return when (this) {
            is DomainResult.Success -> value.filter {
                isMainBoardCode(it.code) && !it.name.contains("ST")
            }
            is DomainResult.Failure -> emptyList()
        }
    }

    private fun DomainResult<List<LeaderPoolThemeDto>>.orEmptyThemes(): List<LeaderPoolThemeDto> {
        return when (this) {
            is DomainResult.Success -> value
            is DomainResult.Failure -> emptyList()
        }
    }

    private data class DailyLeaderCandidates(
        val date: String,
        val limitUp: List<LeaderPoolCandidateDto>,
        val strong: List<LeaderPoolCandidateDto>,
        val blast: List<LeaderPoolCandidateDto>,
        val hasSuccessfulResponse: Boolean
    ) {
        fun hasAnyCandidate(): Boolean = limitUp.isNotEmpty() || strong.isNotEmpty() || blast.isNotEmpty()
    }

    private data class DailyCollectResult(
        val candidates: List<DailyLeaderCandidates>,
        val successfulFetchCount: Int
    )

    private data class CandidateAggregate(
        val code: String,
        val symbol: String,
        val name: String,
        var primaryTheme: String? = null,
        var industry: String? = null,
        var appearanceCount: Int = 0,
        var limitUpCount: Int = 0,
        var strongCount: Int = 0,
        var blastCount: Int = 0,
        var highestLimitBoard: Int = 0,
        var latestStatus: LeaderPoolStockStatus = LeaderPoolStockStatus.UNKNOWN,
        private var weightedScore: Double = 0.0
    ) {
        fun record(
            status: LeaderPoolStockStatus,
            weight: Double,
            limitBoardCount: Int,
            industry: String?
        ) {
            appearanceCount += 1
            this.industry = this.industry ?: industry
            highestLimitBoard = maxOf(highestLimitBoard, limitBoardCount)
            if (latestStatus == LeaderPoolStockStatus.UNKNOWN) {
                latestStatus = status
            }
            weightedScore += status.basePoints * weight
            weightedScore += limitBoardCount * 3.0 * weight
            when (status) {
                LeaderPoolStockStatus.LIMIT_UP -> limitUpCount += 1
                LeaderPoolStockStatus.STRONG -> strongCount += 1
                LeaderPoolStockStatus.BLAST -> blastCount += 1
                LeaderPoolStockStatus.UNKNOWN -> Unit
            }
        }

        fun baseScore(): Double {
            val stabilityBonus = appearanceCount * 2.0 + limitUpCount * 4.0 + strongCount * 1.5 - blastCount * 1.2
            return weightedScore + stabilityBonus
        }

        fun buildReasonSummary(themeBonus: Double): String {
            val themePart = if (themeBonus > 0) {
                "题材集中度加分${((themeBonus * 10).toInt()) / 10.0}"
            } else {
                "题材加分0.0"
            }
            return "5日上榜${appearanceCount}次, 涨停${limitUpCount}次, 强势${strongCount}次, 炸板${blastCount}次, 最高${highestLimitBoard}板, $themePart"
        }

        fun isRiskyName(): Boolean = name.contains("ST")
    }

    @Serializable
    private data class LeaderPoolSnapshotDto(
        val version: Int,
        val windowDays: Int,
        val generatedAt: Long,
        val items: List<LeaderPoolStockDto>
    ) {
        fun toEntity(): LeaderPoolSnapshotEntity {
            val pool = LeaderPoolEntity(
                windowDays = windowDays,
                generatedAt = generatedAt,
                items = items.map { it.toEntity() }
            )
            return LeaderPoolSnapshotEntity(
                pool = pool,
                lastUpdatedAt = generatedAt
            )
        }

        companion object {
            fun from(entity: LeaderPoolEntity): LeaderPoolSnapshotDto {
                return LeaderPoolSnapshotDto(
                    version = CACHE_VERSION,
                    windowDays = entity.windowDays,
                    generatedAt = entity.generatedAt,
                    items = entity.items.map(LeaderPoolStockDto::from)
                )
            }
        }
    }

    @Serializable
    private data class LeaderPoolStockDto(
        val symbol: String,
        val name: String,
        val leaderScore: Double,
        val primaryTheme: String? = null,
        val appearanceCount5d: Int,
        val limitUpCount5d: Int,
        val strongCount5d: Int,
        val blastCount5d: Int,
        val highestLimitBoard: Int,
        val latestStatus: String,
        val reasonSummary: String
    ) {
        fun toEntity(): LeaderPoolStockEntity {
            return LeaderPoolStockEntity(
                symbol = symbol,
                name = name,
                leaderScore = leaderScore,
                primaryTheme = primaryTheme,
                appearanceCount5d = appearanceCount5d,
                limitUpCount5d = limitUpCount5d,
                strongCount5d = strongCount5d,
                blastCount5d = blastCount5d,
                highestLimitBoard = highestLimitBoard,
                latestStatus = runCatching { LeaderPoolStockStatus.valueOf(latestStatus) }
                    .getOrDefault(LeaderPoolStockStatus.UNKNOWN),
                reasonSummary = reasonSummary
            )
        }

        companion object {
            fun from(entity: LeaderPoolStockEntity): LeaderPoolStockDto {
                return LeaderPoolStockDto(
                    symbol = entity.symbol,
                    name = entity.name,
                    leaderScore = entity.leaderScore,
                    primaryTheme = entity.primaryTheme,
                    appearanceCount5d = entity.appearanceCount5d,
                    limitUpCount5d = entity.limitUpCount5d,
                    strongCount5d = entity.strongCount5d,
                    blastCount5d = entity.blastCount5d,
                    highestLimitBoard = entity.highestLimitBoard,
                    latestStatus = entity.latestStatus.name,
                    reasonSummary = entity.reasonSummary
                )
            }
        }
    }

    private companion object {
        const val CACHE_VERSION = 1
    }
}

private val LeaderPoolStockStatus.basePoints: Double
    get() = when (this) {
        LeaderPoolStockStatus.LIMIT_UP -> 12.0
        LeaderPoolStockStatus.STRONG -> 6.0
        LeaderPoolStockStatus.BLAST -> 3.0
        LeaderPoolStockStatus.UNKNOWN -> 0.0
    }

internal fun defaultRecentDateCandidates(nowMillis: Long): List<String> {
    val currentDay = floorDiv(nowMillis, MILLIS_PER_DAY)
    return (0..20).map { offset ->
        epochDayToDateString(currentDay - offset)
    }
}

private fun floorDiv(value: Long, divisor: Long): Long {
    val quotient = value / divisor
    val remainder = value % divisor
    return if ((remainder != 0L) && ((value xor divisor) < 0)) quotient - 1 else quotient
}

private fun epochDayToDateString(epochDay: Long): String {
    var zeroDay = epochDay + DAYS_0000_TO_1970
    zeroDay -= 60
    var adjust = 0L
    if (zeroDay < 0) {
        val adjustCycles = (zeroDay + 1).floorDiv(DAYS_PER_CYCLE) - 1
        adjust = adjustCycles * 400
        zeroDay += -adjustCycles * DAYS_PER_CYCLE
    }
    var yearEst = (400 * zeroDay + 591) / DAYS_PER_CYCLE
    var doyEst = zeroDay - (365 * yearEst + yearEst / 4 - yearEst / 100 + yearEst / 400)
    if (doyEst < 0) {
        yearEst--
        doyEst = zeroDay - (365 * yearEst + yearEst / 4 - yearEst / 100 + yearEst / 400)
    }
    yearEst += adjust
    val marchDoy0 = doyEst.toInt()
    val marchMonth0 = (marchDoy0 * 5 + 2) / 153
    val month = (marchMonth0 + 2) % 12 + 1
    val day = marchDoy0 - (marchMonth0 * 306 + 5) / 10 + 1
    val year = yearEst + marchMonth0 / 10
    return buildString {
        append(year.toString().padStart(4, '0'))
        append('-')
        append(month.toString().padStart(2, '0'))
        append('-')
        append(day.toString().padStart(2, '0'))
    }
}

private const val MILLIS_PER_DAY = 86_400_000L
private const val DAYS_PER_CYCLE = 146097L
private const val DAYS_0000_TO_1970 = 719528L
