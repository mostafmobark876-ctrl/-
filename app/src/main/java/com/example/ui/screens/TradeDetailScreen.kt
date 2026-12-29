package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.formatPct
import com.example.core.formatPrice
import com.example.core.formatQty
import com.example.core.formatRatio
import com.example.core.formatSignedPct
import com.example.core.formatUsd
import com.example.domain.model.MarketAsset
import com.example.domain.model.OhlcCandle
import com.example.domain.model.RiskCalculator
import com.example.domain.model.SignalAction
import com.example.domain.model.TradeSide
import com.example.domain.model.UserProfile
import com.example.ui.components.InteractiveCandleRiskChart
import com.example.ui.components.VolatilityBadge
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberRisk
import com.example.ui.theme.CrimsonBear
import com.example.ui.theme.CrimsonContainer
import com.example.ui.theme.CyanAi
import com.example.ui.theme.CyanContainer
import com.example.ui.theme.EmeraldBull
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.NumericLargeStyle
import com.example.ui.theme.NumericMediumStyle
import com.example.ui.theme.NumericSmallStyle
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateCard
import com.example.ui.theme.SlateElevated
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.viewmodel.AiSignalState
import com.example.ui.viewmodel.PortfolioSummary
import java.util.Locale

@Composable
fun TradeDetailScreen(
    asset: MarketAsset,
    candles: List<OhlcCandle>,
    ohlcDays: Int,
    ohlcLoading: Boolean,
    profile: UserProfile,
    summary: PortfolioSummary,
    atrValue: Double,
    aiSignalState: AiSignalState,
    isSavingTrade: Boolean,
    onChangeDays: (Int) -> Unit,
    onAnalyzeWithAi: () -> Unit,
    onExecuteTrade: (
        side: TradeSide,
        quantity: Double,
        sl: Double,
        tp: Double,
        riskUsd: Double,
        riskPct: Double,
        rr: Double,
        notes: String?,
    ) -> Unit,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)

    var side by remember(asset.id) { mutableStateOf(TradeSide.LONG) }
    var riskPct by remember(asset.id, profile.maxRiskPerTradePct) {
        mutableDoubleStateOf(profile.maxRiskPerTradePct)
    }

    val autoLevels = remember(asset.currentPrice, side, atrValue, profile.atrStopMultiplier, profile.defaultRiskRewardRatio) {
        RiskCalculator.suggestLevels(
            entryPrice = asset.currentPrice,
            side = side,
            atrValue = atrValue,
            atrStopMultiplier = profile.atrStopMultiplier,
            targetRiskRewardRatio = profile.defaultRiskRewardRatio,
        )
    }

    var slInput by remember(asset.id, side) {
        mutableStateOf(formatInputNumber(autoLevels.first))
    }
    var tpInput by remember(asset.id, side) {
        mutableStateOf(formatInputNumber(autoLevels.second))
    }
    var usingCustomLevels by remember(asset.id, side) { mutableStateOf(false) }
    var noteInput by remember(asset.id) { mutableStateOf("") }

    // Keep SL/TP synchronized with live volatility if the user hasn't manually overridden them
    LaunchedEffect(autoLevels, usingCustomLevels) {
        if (!usingCustomLevels) {
            slInput = formatInputNumber(autoLevels.first)
            tpInput = formatInputNumber(autoLevels.second)
        }
    }

    val parsedSl = slInput.toDoubleOrNull()
    val parsedTp = tpInput.toDoubleOrNull()

    val riskPlan = remember(
        asset.currentPrice,
        side,
        summary.totalEquity,
        profile.cashBalance,
        profile.maxRiskPerTradePct,
        profile.maxDailyLossPct,
        summary.openRiskUsd,
        summary.todayRealizedLossUsd,
        atrValue,
        profile.atrStopMultiplier,
        profile.defaultRiskRewardRatio,
        parsedSl,
        parsedTp,
        riskPct,
    ) {
        RiskCalculator.evaluatePlan(
            entryPrice = asset.currentPrice,
            side = side,
            equityUsd = summary.totalEquity,
            cashBalanceUsd = profile.cashBalance,
            maxRiskPerTradePct = profile.maxRiskPerTradePct,
            maxDailyLossPct = profile.maxDailyLossPct,
            currentOpenRiskUsd = summary.openRiskUsd,
            todayRealizedLossUsd = summary.todayRealizedLossUsd,
            atrValue = atrValue,
            atrStopMultiplier = profile.atrStopMultiplier,
            targetRiskRewardRatio = profile.defaultRiskRewardRatio,
            customStopLoss = parsedSl,
            customTakeProfit = parsedTp,
            customRiskPct = riskPct,
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 10.dp),
    ) {
        // Header bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("trade_back_button")) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "رجوع",
                        tint = TextPrimary,
                    )
                }
                Column {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(asset.nameAr, style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                        Text(asset.symbol, style = NumericSmallStyle, color = TextMuted)
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(formatPrice(asset.currentPrice), style = NumericLargeStyle, color = TextPrimary)
                        val positive = asset.priceChangePct24h >= 0.0
                        Surface(
                            color = if (positive) EmeraldContainer else CrimsonContainer,
                            shape = RoundedCornerShape(6.dp),
                        ) {
                            Text(
                                text = formatSignedPct(asset.priceChangePct24h),
                                style = NumericSmallStyle,
                                color = if (positive) EmeraldBull else CrimsonBear,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                    }
                }
            }
            VolatilityBadge(level = riskPlan.volatilityLevel)
        }

        Spacer(Modifier.height(12.dp))

        // Timeframe selector
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            listOf(1 to "1 يوم", 7 to "7 أيام", 30 to "30 يوم").forEach { (days, label) ->
                val active = ohlcDays == days
                FilterChip(
                    selected = active,
                    onClick = { onChangeDays(days) },
                    label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = SlateCard,
                        labelColor = TextSecondary,
                        selectedContainerColor = CyanContainer,
                        selectedLabelColor = CyanAi,
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = active,
                        borderColor = SlateBorder,
                        selectedBorderColor = CyanAi,
                    ),
                )
            }
            Spacer(Modifier.weight(1f))
            if (ohlcLoading) {
                CircularProgressIndicator(modifier = Modifier.size(18.dp), color = CyanAi, strokeWidth = 2.dp)
            }
        }

        Spacer(Modifier.height(8.dp))

        InteractiveCandleRiskChart(
            candles = candles,
            sparklineFallback = asset.sparkline7d,
            currentPrice = asset.currentPrice,
            entryPrice = asset.currentPrice,
            stopLossPrice = riskPlan.suggestedStopLoss,
            takeProfitPrice = riskPlan.suggestedTakeProfit,
        )

        Spacer(Modifier.height(14.dp))

        // AI Analysis trigger + inline result
        OutlinedButton(
            onClick = onAnalyzeWithAi,
            enabled = aiSignalState !is AiSignalState.Loading,
            shape = RoundedCornerShape(14.dp),
            border = androidx.compose.foundation.BorderStroke(1.dp, CyanAi.copy(alpha = 0.6f)),
            colors = ButtonDefaults.outlinedButtonColors(
                containerColor = CyanContainer.copy(alpha = 0.45f),
                contentColor = CyanAi,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("ai_analyze_asset_button"),
        ) {
            if (aiSignalState is AiSignalState.Loading) {
                CircularProgressIndicator(modifier = Modifier.size(18.dp), color = CyanAi, strokeWidth = 2.dp)
                Spacer(Modifier.width(8.dp))
                Text("جاري تحليل تقلبات ${asset.symbol} بالذكاء الاصطناعي...")
            } else {
                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("تحليل الذكاء الاصطناعي واقتراح مستويات الصفقة", fontWeight = FontWeight.SemiBold)
            }
        }

        when (aiSignalState) {
            is AiSignalState.Success -> {
                val sig = aiSignalState.signal
                Spacer(Modifier.height(10.dp))
                val (badgeBg, badgeFg) = when (sig.parsedAction) {
                    SignalAction.BUY -> EmeraldContainer to EmeraldBull
                    SignalAction.SELL -> CrimsonContainer to CrimsonBear
                    SignalAction.HOLD -> AmberContainer to AmberRisk
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(SlateCard)
                        .border(1.dp, CyanAi.copy(alpha = 0.4f), RoundedCornerShape(16.dp))
                        .padding(14.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Surface(color = badgeBg, shape = RoundedCornerShape(8.dp)) {
                            Text(
                                text = "توصية الذكاء: ${sig.parsedAction.labelAr}",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = badgeFg,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            )
                        }
                        Text(
                            text = "الثقة ${sig.confidence}%",
                            style = NumericSmallStyle,
                            color = CyanAi,
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(sig.summary, style = MaterialTheme.typography.bodySmall, color = TextPrimary)
                    Spacer(Modifier.height(6.dp))
                    Text(sig.riskNote, style = MaterialTheme.typography.bodySmall, color = AmberRisk)
                    if (sig.parsedAction != SignalAction.HOLD) {
                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = {
                                side = if (sig.parsedAction == SignalAction.SELL) TradeSide.SHORT else TradeSide.LONG
                                usingCustomLevels = true
                                slInput = formatInputNumber(sig.suggestedStopLoss)
                                tpInput = formatInputNumber(sig.suggestedTakeProfit)
                            },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text("تطبيق مستويات SL/TP المقترحة من الذكاء")
                        }
                    }
                }
            }

            is AiSignalState.Error -> {
                Spacer(Modifier.height(8.dp))
                Surface(color = CrimsonContainer, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = aiSignalState.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = CrimsonBear,
                        modifier = Modifier.padding(12.dp),
                    )
                }
            }

            else -> Unit
        }

        Spacer(Modifier.height(16.dp))

        // Smart Volatility & Risk Control Ticket
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(SlateCard)
                .border(1.dp, SlateBorder, RoundedCornerShape(20.dp))
                .padding(16.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Rounded.Shield, contentDescription = null, tint = AmberRisk, modifier = Modifier.size(18.dp))
                    Text("إدارة الصفقة حسب التقلب", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                }
                Text(
                    text = "ATR ${formatPct(riskPlan.volatilityPct)}",
                    style = NumericSmallStyle,
                    color = AmberRisk,
                )
            }

            Spacer(Modifier.height(12.dp))

            // Side toggle (Long / Short)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                SideToggleButton(
                    label = "شراء (Long)",
                    selected = side == TradeSide.LONG,
                    activeColor = EmeraldBull,
                    activeBg = EmeraldContainer,
                    onClick = {
                        side = TradeSide.LONG
                        usingCustomLevels = false
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("side_long_button"),
                )
                SideToggleButton(
                    label = "بيع (Short)",
                    selected = side == TradeSide.SHORT,
                    activeColor = CrimsonBear,
                    activeBg = CrimsonContainer,
                    onClick = {
                        side = TradeSide.SHORT
                        usingCustomLevels = false
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("side_short_button"),
                )
            }

            Spacer(Modifier.height(14.dp))

            // Risk percentage slider
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text("نسبة المخاطرة لهذه الصفقة", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                Text(formatPct(riskPct), style = NumericMediumStyle, color = AmberRisk)
            }
            Slider(
                value = riskPct.toFloat(),
                onValueChange = { riskPct = kotlin.math.round(it * 4f) / 4.0 },
                valueRange = 0.25f..10.0f,
                colors = SliderDefaults.colors(
                    thumbColor = AmberRisk,
                    activeTrackColor = AmberRisk,
                    inactiveTrackColor = SlateElevated,
                ),
                modifier = Modifier.testTag("trade_risk_slider"),
            )

            // Auto-suggest SL/TP trigger
            OutlinedButton(
                onClick = {
                    usingCustomLevels = false
                    slInput = formatInputNumber(autoLevels.first)
                    tpInput = formatInputNumber(autoLevels.second)
                },
                shape = RoundedCornerShape(10.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, AmberRisk.copy(alpha = 0.5f)),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = AmberRisk),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("auto_suggest_sl_tp_button"),
            ) {
                Icon(Icons.Rounded.AutoFixHigh, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "اقتراح تلقائي لوقف الخسارة وجني الأرباح (${profile.atrStopMultiplier}x ATR)",
                    style = MaterialTheme.typography.labelMedium,
                )
            }

            Spacer(Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(
                    value = slInput,
                    onValueChange = {
                        usingCustomLevels = true
                        slInput = it
                    },
                    label = { Text("وقف الخسارة SL", style = MaterialTheme.typography.labelSmall) },
                    supportingText = {
                        Text(
                            text = "-${formatPct(riskPlan.stopLossDistancePct)}",
                            style = NumericSmallStyle,
                            color = CrimsonBear,
                        )
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = CrimsonBear,
                        unfocusedBorderColor = CrimsonBear.copy(alpha = 0.45f),
                        focusedLabelColor = CrimsonBear,
                        unfocusedLabelColor = CrimsonBear.copy(alpha = 0.8f),
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary,
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("sl_price_input"),
                )
                OutlinedTextField(
                    value = tpInput,
                    onValueChange = {
                        usingCustomLevels = true
                        tpInput = it
                    },
                    label = { Text("جني الأرباح TP", style = MaterialTheme.typography.labelSmall) },
                    supportingText = {
                        Text(
                            text = "+${formatPct(riskPlan.takeProfitDistancePct)}",
                            style = NumericSmallStyle,
                            color = EmeraldBull,
                        )
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = EmeraldBull,
                        unfocusedBorderColor = EmeraldBull.copy(alpha = 0.45f),
                        focusedLabelColor = EmeraldBull,
                        unfocusedLabelColor = EmeraldBull.copy(alpha = 0.8f),
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary,
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("tp_price_input"),
                )
            }

            Spacer(Modifier.height(10.dp))

            // Calculated Risk Summary Box
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(SlateElevated)
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                SummaryRow("حجم الصفقة الموصى به", "${formatQty(riskPlan.recommendedQuantity)} ${asset.symbol} (${formatUsd(riskPlan.recommendedNotionalUsd)})", TextPrimary)
                SummaryRow("أقصى خسارة متوقعة", "${formatUsd(riskPlan.riskAmountUsd)} (${formatPct(riskPlan.riskPctOfEquity)})", CrimsonBear)
                SummaryRow("الربح المستهدف", formatUsd(riskPlan.expectedProfitUsd), EmeraldBull)
                SummaryRow("نسبة العائد للمخاطرة (R:R)", formatRatio(riskPlan.riskRewardRatio), CyanAi)
            }

            if (riskPlan.warnings.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    riskPlan.warnings.forEach { warning ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(AmberContainer)
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.WarningAmber,
                                contentDescription = null,
                                tint = AmberRisk,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(warning, style = MaterialTheme.typography.labelSmall, color = AmberRisk)
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = noteInput,
                onValueChange = { if (it.length <= 250) noteInput = it },
                label = { Text("سبب الدخول أو ملاحظة (اختياري)", style = MaterialTheme.typography.labelSmall) },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = SlateBorder,
                    unfocusedBorderColor = SlateBorder,
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary,
                ),
                modifier = Modifier.fillMaxWidth(),
            )

            Spacer(Modifier.height(14.dp))
            Button(
                onClick = {
                    onExecuteTrade(
                        side,
                        riskPlan.recommendedQuantity,
                        riskPlan.suggestedStopLoss,
                        riskPlan.suggestedTakeProfit,
                        riskPlan.riskAmountUsd,
                        riskPlan.riskPctOfEquity,
                        riskPlan.riskRewardRatio,
                        noteInput.ifBlank { null },
                    )
                },
                enabled = !isSavingTrade && riskPlan.recommendedQuantity > 0.0,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (side == TradeSide.LONG) EmeraldBull else CrimsonBear,
                    contentColor = if (side == TradeSide.LONG) ObsidianBg else TextPrimary,
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("execute_trade_button"),
            ) {
                if (isSavingTrade) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = ObsidianBg)
                } else {
                    Text(
                        text = if (side == TradeSide.LONG) "تنفيذ صفقة شراء تجريبية" else "تنفيذ صفقة بيع تجريبية",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
        Spacer(Modifier.height(20.dp))
    }
}

@Composable
private fun SideToggleButton(
    label: String,
    selected: Boolean,
    activeColor: Color,
    activeBg: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) activeBg else SlateElevated)
            .border(
                width = 1.dp,
                color = if (selected) activeColor else SlateBorder,
                shape = RoundedCornerShape(12.dp),
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = if (selected) activeColor else TextSecondary,
        )
    }
}

@Composable
private fun SummaryRow(label: String, value: String, valueColor: Color) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        Text(value, style = NumericSmallStyle, color = valueColor)
    }
}

private fun formatInputNumber(value: Double): String {
    return when {
        value >= 100 -> String.format(Locale.US, "%.2f", value)
        value >= 1 -> String.format(Locale.US, "%.3f", value)
        else -> String.format(Locale.US, "%.5f", value)
    }
}
