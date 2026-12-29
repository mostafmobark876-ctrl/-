package com.example.domain.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class RiskProfile(
    val labelAr: String,
    val descriptionAr: String,
    val defaultMaxRiskPerTradePct: Double,
    val defaultMaxDailyLossPct: Double,
    val defaultRiskRewardRatio: Double,
    val defaultAtrStopMultiplier: Double,
) {
    CONSERVATIVE(
        labelAr = "متحفظ",
        descriptionAr = "حماية عالية لرأس المال مع وقف خسارة ضيق",
        defaultMaxRiskPerTradePct = 1.0,
        defaultMaxDailyLossPct = 3.0,
        defaultRiskRewardRatio = 2.5,
        defaultAtrStopMultiplier = 1.2,
    ),
    BALANCED(
        labelAr = "متوازن",
        descriptionAr = "توازن مثالي بين العائد وحماية المحفظة",
        defaultMaxRiskPerTradePct = 1.5,
        defaultMaxDailyLossPct = 5.0,
        defaultRiskRewardRatio = 2.0,
        defaultAtrStopMultiplier = 1.5,
    ),
    AGGRESSIVE(
        labelAr = "جريء",
        descriptionAr = "مرونة أكبر مع تقلبات السوق لتحقيق عوائد أعلى",
        defaultMaxRiskPerTradePct = 3.0,
        defaultMaxDailyLossPct = 8.0,
        defaultRiskRewardRatio = 1.8,
        defaultAtrStopMultiplier = 2.0,
    ),
    ;

    companion object {
        fun fromString(raw: String?): RiskProfile =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: BALANCED
    }
}

enum class TradeSide(val labelAr: String) {
    LONG("شراء (Long)"),
    SHORT("بيع (Short)"),
    ;

    companion object {
        fun fromString(raw: String?): TradeSide =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: LONG
    }
}

enum class PositionStatus(val labelAr: String) {
    OPEN("مفتوحة"),
    CLOSED_MANUAL("إغلاق يدوي"),
    CLOSED_SL("وقف خسارة"),
    CLOSED_TP("جني أرباح"),
    ;

    companion object {
        fun fromString(raw: String?): PositionStatus =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: OPEN
    }
}

enum class SignalAction(val labelAr: String) {
    BUY("شراء"),
    SELL("بيع"),
    HOLD("انتظار"),
    ;

    companion object {
        fun fromString(raw: String?): SignalAction =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: HOLD
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    val userId: String = "",
    val displayName: String = "متداول نبض",
    val cashBalance: Double = 10_000.0,
    val initialBalance: Double = 10_000.0,
    val maxRiskPerTradePct: Double = 1.5,
    val maxDailyLossPct: Double = 5.0,
    val defaultRiskRewardRatio: Double = 2.0,
    val atrStopMultiplier: Double = 1.5,
    val riskProfile: String = RiskProfile.BALANCED.name,
    val watchlistIds: List<String> = listOf("bitcoin", "ethereum", "solana"),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val parsedRiskProfile: RiskProfile
        get() = RiskProfile.fromString(riskProfile)
}

@Keep
@IgnoreExtraProperties
data class TradePosition(
    @DocumentId val id: String = "",
    val symbol: String = "",
    val assetId: String = "",
    val assetName: String = "",
    val side: String = TradeSide.LONG.name,
    val status: String = PositionStatus.OPEN.name,
    val entryPrice: Double = 0.0,
    val quantity: Double = 0.0,
    val notionalValue: Double = 0.0,
    val stopLossPrice: Double = 0.0,
    val takeProfitPrice: Double = 0.0,
    val riskAmountUsd: Double = 0.0,
    val riskPctOfEquity: Double = 0.0,
    val riskRewardRatio: Double = 2.0,
    val volatilityPct: Double = 0.0,
    val atrValue: Double = 0.0,
    val exitPrice: Double? = null,
    val realizedPnl: Double? = null,
    val notes: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
    val closedAt: Timestamp? = null,
) {
    val parsedSide: TradeSide get() = TradeSide.fromString(side)
    val parsedStatus: PositionStatus get() = PositionStatus.fromString(status)
    val openState: Boolean get() = parsedStatus == PositionStatus.OPEN

    fun unrealizedPnl(currentPrice: Double): Double {
        if (currentPrice <= 0.0 || entryPrice <= 0.0) return 0.0
        val diff = if (parsedSide == TradeSide.LONG) {
            currentPrice - entryPrice
        } else {
            entryPrice - currentPrice
        }
        return diff * quantity
    }

    fun unrealizedPnlPct(currentPrice: Double): Double {
        if (notionalValue <= 0.0) return 0.0
        return (unrealizedPnl(currentPrice) / notionalValue) * 100.0
    }
}

@Keep
@IgnoreExtraProperties
data class AiSignal(
    @DocumentId val id: String = "",
    val assetId: String = "",
    val symbol: String = "",
    val action: String = SignalAction.HOLD.name,
    val confidence: Long = 50L,
    val summary: String = "",
    val suggestedEntry: Double = 0.0,
    val suggestedStopLoss: Double = 0.0,
    val suggestedTakeProfit: Double = 0.0,
    val volatilityLevel: String = VolatilityLevel.MEDIUM.name,
    val riskNote: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
) {
    val parsedAction: SignalAction get() = SignalAction.fromString(action)
    val parsedVolatility: VolatilityLevel get() = VolatilityLevel.fromString(volatilityLevel)
}
