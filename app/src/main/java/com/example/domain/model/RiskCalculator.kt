package com.example.domain.model

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

data class TradeRiskPlan(
    val side: TradeSide,
    val entryPrice: Double,
    val atrValue: Double,
    val volatilityPct: Double,
    val volatilityLevel: VolatilityLevel,
    val suggestedStopLoss: Double,
    val suggestedTakeProfit: Double,
    val stopLossDistancePct: Double,
    val takeProfitDistancePct: Double,
    val recommendedQuantity: Double,
    val recommendedNotionalUsd: Double,
    val riskAmountUsd: Double,
    val riskPctOfEquity: Double,
    val expectedProfitUsd: Double,
    val riskRewardRatio: Double,
    val warnings: List<String>,
)

object RiskCalculator {

    /**
     * Computes Average True Range (ATR) over OHLC candles (period default 14).
     * Falls back cleanly to intraday high-low range when fewer than 2 candles exist.
     */
    fun computeAtr(
        candles: List<OhlcCandle>,
        fallbackPrice: Double,
        fallbackHigh24h: Double,
        fallbackLow24h: Double,
        period: Int = 14,
    ): Double {
        if (candles.size >= 2) {
            val trueRanges = mutableListOf<Double>()
            for (i in 1 until candles.size) {
                val curr = candles[i]
                val prevClose = candles[i - 1].close
                val tr = max(
                    curr.high - curr.low,
                    max(
                        abs(curr.high - prevClose),
                        abs(curr.low - prevClose)
                    )
                )
                if (tr > 0.0) trueRanges.add(tr)
            }
            if (trueRanges.isNotEmpty()) {
                val slice = trueRanges.takeLast(min(period, trueRanges.size))
                return slice.average()
            }
        }
        val intradayRange = (fallbackHigh24h - fallbackLow24h).coerceAtLeast(0.0)
        return if (intradayRange > 0.0) intradayRange * 0.72 else fallbackPrice * 0.025
    }

    /**
     * Suggests volatility-adaptive Stop-Loss and Take-Profit levels based on ATR and
     * the trader's configured risk multiplier and target Reward-to-Risk ratio.
     */
    fun suggestLevels(
        entryPrice: Double,
        side: TradeSide,
        atrValue: Double,
        atrStopMultiplier: Double,
        targetRiskRewardRatio: Double,
    ): Pair<Double, Double> {
        val safeEntry = entryPrice.coerceAtLeast(0.000001)
        val rawDistance = max(atrValue * atrStopMultiplier, safeEntry * 0.008)
        // Clamp stop distance to avoid negative prices or absurd stops on extreme spikes
        val stopDistance = rawDistance.coerceAtMost(safeEntry * 0.25)
        val tpDistance = stopDistance * targetRiskRewardRatio.coerceIn(1.0, 10.0)

        return if (side == TradeSide.LONG) {
            val sl = (safeEntry - stopDistance).coerceAtLeast(safeEntry * 0.5)
            val tp = safeEntry + tpDistance
            sl to tp
        } else {
            val sl = safeEntry + stopDistance
            val tp = (safeEntry - tpDistance).coerceAtLeast(safeEntry * 0.05)
            sl to tp
        }
    }

    /**
     * Evaluates a complete trade setup given account equity, available cash, market volatility,
     * and either auto-suggested or user-customized Stop-Loss / Take-Profit prices.
     */
    fun evaluatePlan(
        entryPrice: Double,
        side: TradeSide,
        equityUsd: Double,
        cashBalanceUsd: Double,
        maxRiskPerTradePct: Double,
        maxDailyLossPct: Double,
        currentOpenRiskUsd: Double,
        todayRealizedLossUsd: Double,
        atrValue: Double,
        atrStopMultiplier: Double,
        targetRiskRewardRatio: Double,
        customStopLoss: Double? = null,
        customTakeProfit: Double? = null,
        customRiskPct: Double? = null,
    ): TradeRiskPlan {
        val safeEntry = entryPrice.coerceAtLeast(0.000001)
        val safeEquity = equityUsd.coerceAtLeast(100.0)
        val volatilityPct = ((atrValue / safeEntry) * 100.0).coerceIn(0.1, 100.0)
        val volLevel = VolatilityLevel.fromVolatilityPct(volatilityPct)

        val (autoSl, autoTp) = suggestLevels(
            entryPrice = safeEntry,
            side = side,
            atrValue = atrValue,
            atrStopMultiplier = atrStopMultiplier,
            targetRiskRewardRatio = targetRiskRewardRatio,
        )

        val sl = customStopLoss?.takeIf { it > 0.0 } ?: autoSl
        val tp = customTakeProfit?.takeIf { it > 0.0 } ?: autoTp

        val slDistance = abs(safeEntry - sl).coerceAtLeast(safeEntry * 0.002)
        val tpDistance = abs(tp - safeEntry).coerceAtLeast(safeEntry * 0.002)

        val slDistancePct = (slDistance / safeEntry) * 100.0
        val tpDistancePct = (tpDistance / safeEntry) * 100.0

        val effectiveRiskPct = (customRiskPct ?: maxRiskPerTradePct).coerceIn(0.25, 10.0)
        val targetRiskUsd = safeEquity * (effectiveRiskPct / 100.0)

        val idealQuantity = targetRiskUsd / slDistance
        val maxAffordableQuantity = (cashBalanceUsd * 0.98) / safeEntry
        val quantity = min(idealQuantity, maxAffordableQuantity).coerceAtLeast(0.0)
        val notionalUsd = quantity * safeEntry

        val actualRiskUsd = quantity * slDistance
        val actualRiskPct = (actualRiskUsd / safeEquity) * 100.0
        val expectedProfitUsd = quantity * tpDistance
        val rrRatio = if (slDistance > 0.0) tpDistance / slDistance else 0.0

        val warnings = mutableListOf<String>()

        val validDirection = if (side == TradeSide.LONG) {
            sl < safeEntry && tp > safeEntry
        } else {
            sl > safeEntry && tp < safeEntry
        }
        if (!validDirection) {
            warnings.add(
                if (side == TradeSide.LONG) {
                    "في صفقة الشراء يجب أن يكون وقف الخسارة أقل من الدخول وجني الأرباح أعلى منه."
                } else {
                    "في صفقة البيع يجب أن يكون وقف الخسارة أعلى من الدخول وجني الأرباح أقل منه."
                }
            )
        }

        if (actualRiskPct > maxRiskPerTradePct + 0.05) {
            warnings.add("نسبة المخاطرة تتجاوز الحد المسموح للصفقة الواحدة (${String.format("%.1f", maxRiskPerTradePct)}%).")
        }

        val dailyLimitUsd = safeEquity * (maxDailyLossPct / 100.0)
        val projectedExposure = todayRealizedLossUsd + currentOpenRiskUsd + actualRiskUsd
        if (projectedExposure > dailyLimitUsd) {
            warnings.add("إجمالي المخاطرة المفتوحة والخسائر اليومية قد يتجاوز حد الخسارة اليومي المسموح.")
        }

        if (rrRatio < 1.2) {
            warnings.add("نسبة العائد للمخاطرة منخفضة؛ يُنصح برفع هدف جني الأرباح أو تقليص وقف الخسارة.")
        }

        if (volLevel == VolatilityLevel.HIGH || volLevel == VolatilityLevel.EXTREME) {
            warnings.add("تقلب السوق مرتفع حالياً؛ تم توسيع وقف الخسارة وتقليل الحجم تلقائياً لحماية المحفظة.")
        }

        return TradeRiskPlan(
            side = side,
            entryPrice = safeEntry,
            atrValue = atrValue,
            volatilityPct = volatilityPct,
            volatilityLevel = volLevel,
            suggestedStopLoss = sl,
            suggestedTakeProfit = tp,
            stopLossDistancePct = slDistancePct,
            takeProfitDistancePct = tpDistancePct,
            recommendedQuantity = quantity,
            recommendedNotionalUsd = notionalUsd,
            riskAmountUsd = actualRiskUsd,
            riskPctOfEquity = actualRiskPct,
            expectedProfitUsd = expectedProfitUsd,
            riskRewardRatio = rrRatio,
            warnings = warnings,
        )
    }
}
