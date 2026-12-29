package com.example.domain.model

enum class VolatilityLevel(val labelAr: String) {
    LOW("منخفض"),
    MEDIUM("متوسط"),
    HIGH("مرتفع"),
    EXTREME("شديد"),
    ;

    companion object {
        fun fromString(raw: String?): VolatilityLevel =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: MEDIUM

        fun fromVolatilityPct(pct: Double): VolatilityLevel = when {
            pct < 2.0 -> LOW
            pct < 4.0 -> MEDIUM
            pct < 7.0 -> HIGH
            else -> EXTREME
        }
    }
}

data class OhlcCandle(
    val timestampMs: Long,
    val open: Double,
    val high: Double,
    val low: Double,
    val close: Double,
)

data class MarketAsset(
    val id: String,
    val symbol: String,
    val name: String,
    val nameAr: String,
    val imageUrl: String,
    val currentPrice: Double,
    val priceChangePct24h: Double,
    val high24h: Double,
    val low24h: Double,
    val marketCapUsd: Double,
    val volume24hUsd: Double,
    val sparkline7d: List<Double>,
    val atrEstimate: Double,
    val volatilityPct: Double,
    val volatilityLevel: VolatilityLevel,
)
