package org.example.project.feature.stocktrend.data

import com.russhwolf.settings.Settings
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.get
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import org.example.project.feature.stocktrend.domain.DomainResult
import org.example.project.feature.stocktrend.domain.StockApiParams
import org.example.project.feature.stocktrend.domain.StockTrendError

internal interface LeaderPoolRemoteDataSource {
    suspend fun fetchLimitUpPool(date: String, params: StockApiParams): DomainResult<List<LeaderPoolCandidateDto>>
    suspend fun fetchStrongPool(date: String, params: StockApiParams): DomainResult<List<LeaderPoolCandidateDto>>
    suspend fun fetchBlastPool(date: String, params: StockApiParams): DomainResult<List<LeaderPoolCandidateDto>>
    suspend fun fetchThemes(symbolCode: String, params: StockApiParams): DomainResult<List<LeaderPoolThemeDto>>
}

internal interface LeaderPoolLocalDataSource {
    fun loadSnapshotJson(): String?
    fun saveSnapshotJson(value: String)
}

@Serializable
internal data class LeaderPoolCandidateDto(
    @SerialName("dm") val code: String,
    @SerialName("mc") val name: String,
    @SerialName("lbc") val limitBoardCount: Int? = null,
    @SerialName("hy") val industry: String? = null
)

@Serializable
internal data class LeaderPoolThemeDto(
    val code: String,
    val name: String
)

internal class MairuiLeaderPoolRemoteDataSource(
    private val baseUrl: String = "https://api.mairuiapi.com"
) : LeaderPoolRemoteDataSource {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    private val client = HttpClient {
        install(HttpTimeout) {
            requestTimeoutMillis = 10_000
            connectTimeoutMillis = 10_000
            socketTimeoutMillis = 10_000
        }
        install(ContentNegotiation) {
            json(json)
        }
    }

    override suspend fun fetchLimitUpPool(
        date: String,
        params: StockApiParams
    ): DomainResult<List<LeaderPoolCandidateDto>> = fetchList("hslt/ztgc/$date/${params.token}")

    override suspend fun fetchStrongPool(
        date: String,
        params: StockApiParams
    ): DomainResult<List<LeaderPoolCandidateDto>> = fetchList("hslt/qsgc/$date/${params.token}")

    override suspend fun fetchBlastPool(
        date: String,
        params: StockApiParams
    ): DomainResult<List<LeaderPoolCandidateDto>> = fetchList("hslt/zbgc/$date/${params.token}")

    override suspend fun fetchThemes(
        symbolCode: String,
        params: StockApiParams
    ): DomainResult<List<LeaderPoolThemeDto>> = fetchList("hszg/zg/$symbolCode/${params.token}")

    private suspend inline fun <reified T> fetchList(path: String): DomainResult<List<T>> {
        return try {
            val url = "${baseUrl.trimEnd('/')}/$path"
            DomainResult.Success(client.get(url).body())
        } catch (t: Throwable) {
            DomainResult.Failure(StockTrendError.Network(t.message ?: "network_error"))
        }
    }
}

internal class LeaderPoolPrefsLocalDataSource(
    private val settings: Settings = Settings()
) : LeaderPoolLocalDataSource {
    private val snapshotKey = "leader_pool_snapshot_json"

    override fun loadSnapshotJson(): String? = settings.getStringOrNull(snapshotKey)

    override fun saveSnapshotJson(value: String) {
        settings.putString(snapshotKey, value)
    }
}
