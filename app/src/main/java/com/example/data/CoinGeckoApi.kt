package com.example.data

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query

@JsonClass(generateAdapter = true)
data class SparklineDto(
    @Json(name = "price") val price: List<Double> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class CoinMarketDto(
    @Json(name = "id") val id: String,
    @Json(name = "symbol") val symbol: String,
    @Json(name = "name") val name: String,
    @Json(name = "image") val image: String? = null,
    @Json(name = "current_price") val currentPrice: Double? = null,
    @Json(name = "market_cap") val marketCap: Double? = null,
    @Json(name = "total_volume") val totalVolume: Double? = null,
    @Json(name = "high_24h") val high24h: Double? = null,
    @Json(name = "low_24h") val low24h: Double? = null,
    @Json(name = "price_change_percentage_24h") val priceChangePct24h: Double? = null,
    @Json(name = "sparkline_in_7d") val sparkline7d: SparklineDto? = null,
)

interface CoinGeckoApi {
    @GET("coins/markets")
    suspend fun getMarkets(
        @Query("vs_currency") vsCurrency: String = "usd",
        @Query("ids") ids: String = DEFAULT_ASSET_IDS,
        @Query("order") order: String = "market_cap_desc",
        @Query("per_page") perPage: Int = 20,
        @Query("page") page: Int = 1,
        @Query("sparkline") sparkline: Boolean = true,
        @Query("price_change_percentage") priceChangePercentage: String = "24h",
    ): List<CoinMarketDto>

    @GET("coins/{id}/ohlc")
    suspend fun getOhlc(
        @Path("id") coinId: String,
        @Query("vs_currency") vsCurrency: String = "usd",
        @Query("days") days: Int = 7,
    ): List<List<Double>>

    companion object {
        const val BASE_URL = "https://api.coingecko.com/api/v3/"
        const val DEFAULT_ASSET_IDS =
            "bitcoin,ethereum,solana,binancecoin,ripple,cardano,avalanche-2,chainlink,polkadot,dogecoin,sui,near"
    }
}
