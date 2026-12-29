package com.example

import com.example.domain.model.OhlcCandle
import com.example.domain.model.RiskCalculator
import com.example.domain.model.TradeSide
import com.example.domain.model.VolatilityLevel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RiskCalculatorTest {

    @Test
    fun computeAtr_usesTrueRangeFromCandles() {
        val candles = listOf(
            OhlcCandle(1L, 100.0, 104.0, 98.0, 102.0),
            OhlcCandle(2L, 102.0, 108.0, 101.0, 107.0), // TR = 7.0
            OhlcCandle(3L, 107.0, 110.0, 104.0, 105.0), // TR = 6.0
        )
        val atr = RiskCalculator.computeAtr(candles, 105.0, 110.0, 104.0)
        assertEquals(6.5, atr, 0.01)
    }

    @Test
    fun suggestLevels_longAndShortRespectDirectionAndRatio() {
        val (longSl, longTp) = RiskCalculator.suggestLevels(
            entryPrice = 100.0,
            side = TradeSide.LONG,
            atrValue = 2.0,
            atrStopMultiplier = 1.5,
            targetRiskRewardRatio = 2.0,
        )
        assertEquals(97.0, longSl, 0.01)
        assertEquals(106.0, longTp, 0.01)

        val (shortSl, shortTp) = RiskCalculator.suggestLevels(
            entryPrice = 100.0,
            side = TradeSide.SHORT,
            atrValue = 2.0,
            atrStopMultiplier = 1.5,
            targetRiskRewardRatio = 2.0,
        )
        assertEquals(103.0, shortSl, 0.01)
        assertEquals(94.0, shortTp, 0.01)
    }

    @Test
    fun evaluatePlan_sizesPositionAndWarnsOnHighVolatility() {
        val plan = RiskCalculator.evaluatePlan(
            entryPrice = 100.0,
            side = TradeSide.LONG,
            equityUsd = 10_000.0,
            cashBalanceUsd = 10_000.0,
            maxRiskPerTradePct = 1.5,
            maxDailyLossPct = 5.0,
            currentOpenRiskUsd = 0.0,
            todayRealizedLossUsd = 0.0,
            atrValue = 5.0, // 5% volatility -> HIGH
            atrStopMultiplier = 1.0,
            targetRiskRewardRatio = 2.0,
        )
        assertEquals(VolatilityLevel.HIGH, plan.volatilityLevel)
        assertEquals(150.0, plan.riskAmountUsd, 0.5)
        assertEquals(30.0, plan.recommendedQuantity, 0.1)
        assertTrue(plan.warnings.isNotEmpty())
    }
}
