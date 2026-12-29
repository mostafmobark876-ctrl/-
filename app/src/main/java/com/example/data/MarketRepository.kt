package com.example.data

import android.util.Log
import com.example.domain.model.MarketAsset
import com.example.domain.model.OhlcCandle
import com.example.domain.model.RiskCalculator
import com.example.domain.model.VolatilityLevel
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.CancellationException
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.HttpException
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import java.util.concurrent.TimeUnit

private const val TAG = "MarketRepository"

class MarketRepository {
    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val okHttpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .addInterceptor { chain ->
            val req = chain.request().newBuilder()
                .header("Accept", "application/json")
                .build()
            chain.proceed(req)
        }
        .addInterceptor(
            HttpLoggingInterceptor().apply {
                level = HttpLoggingInterceptor.Level.BASIC
            }
        )
        .build()

    private val api: CoinGeckoApi = Retrofit.Builder()
        .baseUrl(CoinGeckoApi.BASE_URL)
        .client(okHttpClient)
        .addConverterFactory(MoshiConverterFactory.create(moshi))
        .build()
        .create(CoinGeckoApi::class.java)

    private val arabicNames = mapOf(
        "bitcoin" to "بيتكوين",
        "ethereum" to "إيثريوم",
        "solana" to "سولانا",
        "binancecoin" to "بينانس كوين",
        "ripple" to "ريبل",
        "cardano" to "كاردانو",
        "avalanche-2" to "أفالانش",
        "chainlink" to "تشين لينك",
        "polkadot" to "بولكادوت",
        "dogecoin" to "دوجكوين",
        "sui" to "سوي",
        "near" to "نير بروتوكول",
    )

    private val ohlcCache = mutableMapOf<Pair<String, Int>, Pair<Long, List<OhlcCandle>>>()

    suspend fun fetchMarkets(): Result<List<MarketAsset>> {
        return try {
            val dtos = api.getMarkets()
            val mapped = dtos.mapNotNull { dto ->
                val price = dto.currentPrice?.takeIf { it > 0.0 } ?: return@mapNotNull null
                val high24 = dto.high24h?.takeIf { it > 0.0 } ?: price * 1.02
                val low24 = dto.low24h?.takeIf { it > 0.0 } ?: price * 0.98
                val spark = dto.sparkline7d?.price.orEmpty().filter { it > 0.0 }

                val atr = RiskCalculator.computeAtr(
                    candles = emptyList(),
                    fallbackPrice = price,
                    fallbackHigh24h = high24,
                    fallbackLow24h = low24,
                )
                val volPct = ((atr / price) * 100.0).coerceIn(0.2, 80.0)
                MarketAsset(
                    id = dto.id,
                    symbol = dto.symbol.uppercase(),
                    name = dto.name,
                    nameAr = arabicNames[dto.id] ?: dto.name,
                    imageUrl = dto.image.orEmpty(),
                    currentPrice = price,
                    priceChangePct24h = dto.priceChangePct24h ?: 0.0,
                    high24h = high24,
                    low24h = low24,
                    marketCapUsd = dto.marketCap ?: 0.0,
                    volume24hUsd = dto.totalVolume ?: 0.0,
                    sparkline7d = spark,
                    atrEstimate = atr,
                    volatilityPct = volPct,
                    volatilityLevel = VolatilityLevel.fromVolatilityPct(volPct),
                )
            }
            if (mapped.isEmpty()) {
                Result.failure(IllegalStateException("لم يتم العثور على بيانات سوق متاحة حالياً."))
            } else {
                Result.success(mapped)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: HttpException) {
            Log.e(TAG, "CoinGecko HTTP ${e.code()}", e)
            val msg = if (e.code() == 429) {
                "تم تجاوز حد الطلبات المؤقت لمصدر الأسعار. يرجى المحاولة بعد قليل."
            } else {
                "تعذر تحميل الأسعار المباشرة (رمز ${e.code()})."
            }
            Result.failure(IllegalStateException(msg, e))
        } catch (e: Exception) {
            Log.e(TAG, "Failed to fetch live markets", e)
            Result.failure(IllegalStateException("تعذر الاتصال بمصدر الأسعار المباشرة. تحقق من الإنترنت.", e))
        }
    }

    suspend fun fetchOhlc(coinId: String, days: Int): Result<List<OhlcCandle>> {
        val cacheKey = coinId to days
        val cached = ohlcCache[cacheKey]
        val now = System.currentTimeMillis()
        if (cached != null && now - cached.first < 90_000L && cached.second.isNotEmpty()) {
            return Result.success(cached.second)
        }
        return try {
            val raw = api.getOhlc(coinId = coinId, days = days)
            val candles = raw.mapNotNull { row ->
                if (row.size < 5) return@mapNotNull null
                OhlcCandle(
                    timestampMs = row[0].toLong(),
                    open = row[1],
                    high = row[2],
                    low = row[3],
                    close = row[4],
                )
            }
            if (candles.isNotEmpty()) {
                ohlcCache[cacheKey] = now to candles
            }
            Result.success(candles)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed to fetch OHLC for $coinId ($days d)", e)
            if (cached != null && cached.second.isNotEmpty()) {
                Result.success(cached.second)
            } else {
                Result.failure(e)
            }
        }
    }
}
