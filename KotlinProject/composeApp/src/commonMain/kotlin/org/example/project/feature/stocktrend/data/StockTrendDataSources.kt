package org.example.project.feature.stocktrend.data

import com.russhwolf.settings.Settings
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.get
import io.ktor.http.URLBuilder
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import org.example.project.feature.stocktrend.domain.DomainResult
import org.example.project.feature.stocktrend.domain.KTimeframe
import org.example.project.feature.stocktrend.domain.StockApiParams
import org.example.project.feature.stocktrend.domain.StockTrendConfig
import org.example.project.feature.stocktrend.domain.StockTrendError
import org.example.project.trend.KLine

internal interface StockTrendRemoteDataSource {
    suspend fun fetchKLines(
        symbol: String,
        timeframe: KTimeframe,
        params: StockApiParams
    ): DomainResult<List<KLine>>

    suspend fun fetchAllSymbols(params: StockApiParams): DomainResult<List<MairuiSymbolDto>>

    suspend fun fetchRealtimeBatch(
        codes: List<String>,
        params: StockApiParams
    ): DomainResult<List<MairuiRealtimeDto>>
}

internal interface StockTrendLocalDataSource {
    fun getSymbols(): List<String>
    fun saveSymbols(symbols: List<String>)
    fun getConfig(): StockTrendConfig
    fun saveConfig(config: StockTrendConfig)
}

@Serializable
internal data class MairuiDailyKLineDto(
    @SerialName("t") val time: String,
    @SerialName("o") val open: Double,
    @SerialName("h") val high: Double,
    @SerialName("l") val low: Double,
    @SerialName("c") val close: Double,
    @SerialName("v") val volume: Double
)

@Serializable
internal data class MairuiSymbolDto(
    @SerialName("dm") val symbol: String,
    @SerialName("mc") val name: String,
    @SerialName("jys") val market: String? = null
)

@Serializable
internal data class MairuiRealtimeDto(
    @SerialName("dm") val symbol: String,
    @SerialName("p") val price: Double
)

internal class MairuiRemoteDataSource(
    private val baseUrl: String = "https://api.mairuiapi.com"
) : StockTrendRemoteDataSource {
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

    override suspend fun fetchKLines(
        symbol: String,
        timeframe: KTimeframe,
        params: StockApiParams
    ): DomainResult<List<KLine>> {
        return try {
            val url = URLBuilder(
                "${baseUrl.trimEnd('/')}/hsstock/history/$symbol/${timeframe.value}/${params.adjust}/${params.token}"
            ).apply {
                parameters.append("lt", params.limit.toString())
            }.buildString()
            val dto: List<MairuiDailyKLineDto> = client.get(url).body()
            DomainResult.Success(dto.toKLines())
        } catch (t: Throwable) {
            DomainResult.Failure(StockTrendError.Network(t.message ?: "network_error"))
        }
    }

    override suspend fun fetchAllSymbols(params: StockApiParams): DomainResult<List<MairuiSymbolDto>> {
        return try {
            val url = "${baseUrl.trimEnd('/')}/hslt/list/${params.token}"
            DomainResult.Success(client.get(url).body())
        } catch (t: Throwable) {
            DomainResult.Failure(StockTrendError.Network(t.message ?: "network_error"))
        }
    }

    override suspend fun fetchRealtimeBatch(
        codes: List<String>,
        params: StockApiParams
    ): DomainResult<List<MairuiRealtimeDto>> {
        return try {
            val url = URLBuilder(
                "${baseUrl.trimEnd('/')}/hsrl/ssjy_more/${params.token}"
            ).apply {
                parameters.append("stock_codes", codes.joinToString(","))
            }.buildString()
            DomainResult.Success(client.get(url).body())
        } catch (t: Throwable) {
            DomainResult.Failure(StockTrendError.Network(t.message ?: "network_error"))
        }
    }
}

internal class StockPrefsLocalDataSource(
    private val settings: Settings = Settings()
) : StockTrendLocalDataSource {
    private val symbolsKey = "saved_stock_symbols"
    private val tokenKey = "stock_token"
    private val limitKey = "stock_limit"

    override fun getSymbols(): List<String> {
        return settings.getStringOrNull(symbolsKey)
            ?.split(",")
            ?.map { it.trim() }
            ?.filter { it.isNotBlank() }
            ?.distinct()
            ?: emptyList()
    }

    override fun saveSymbols(symbols: List<String>) {
        settings.putString(symbolsKey, symbols.distinct().joinToString(","))
    }

    override fun getConfig(): StockTrendConfig {
        return StockTrendConfig(
            token = settings.getString(tokenKey, ""),
            limit = settings.getInt(limitKey, 100)
        )
    }

    override fun saveConfig(config: StockTrendConfig) {
        settings.putString(tokenKey, config.token)
        settings.putInt(limitKey, config.limit)
    }
}

internal fun List<MairuiDailyKLineDto>.toKLines(): List<KLine> {
    return sortedBy { it.time }.map {
        KLine(
            open = it.open,
            high = it.high,
            low = it.low,
            close = it.close,
            volume = it.volume,
            label = it.time
        )
    }
}
