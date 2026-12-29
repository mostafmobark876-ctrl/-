package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.unit.dp
import com.example.core.formatPct
import com.example.core.formatPrice
import com.example.core.formatQty
import com.example.core.formatRatio
import com.example.core.formatUsd
import com.example.domain.model.MarketAsset
import com.example.domain.model.RiskCalculator
import com.example.domain.model.RiskProfile
import com.example.domain.model.TradeSide
import com.example.domain.model.UserProfile
import com.example.ui.components.VolatilityBadge
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberRisk
import com.example.ui.theme.CrimsonBear
import com.example.ui.theme.CyanAi
import com.example.ui.theme.CyanContainer
import com.example.ui.theme.EmeraldBull
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.NumericMediumStyle
import com.example.ui.theme.NumericSmallStyle
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateCard
import com.example.ui.theme.SlateElevated
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.viewmodel.PortfolioSummary

@Composable
fun RiskManagerScreen(
    profile: UserProfile,
    summary: PortfolioSummary,
    assets: List<MarketAsset>,
    onSaveRiskSettings: (
        maxRiskPerTradePct: Double,
        maxDailyLossPct: Double,
        defaultRiskRewardRatio: Double,
        atrStopMultiplier: Double,
        riskProfile: RiskProfile,
    ) -> Unit,
    onResetBalance: () -> Unit,
    onSignOut: () -> Unit,
) {
    var selectedPreset by remember(profile.riskProfile) { mutableStateOf(profile.parsedRiskProfile) }
    var maxRiskPerTrade by remember(profile.maxRiskPerTradePct) { mutableDoubleStateOf(profile.maxRiskPerTradePct) }
    var maxDailyLoss by remember(profile.maxDailyLossPct) { mutableDoubleStateOf(profile.maxDailyLossPct) }
    var targetRr by remember(profile.defaultRiskRewardRatio) { mutableDoubleStateOf(profile.defaultRiskRewardRatio) }
    var atrMult by remember(profile.atrStopMultiplier) { mutableDoubleStateOf(profile.atrStopMultiplier) }
    var simAssetId by remember(assets) { mutableStateOf(assets.firstOrNull()?.id ?: "") }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Column {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Icons.Rounded.Shield, contentDescription = null, tint = AmberRisk, modifier = Modifier.size(24.dp))
                    Text(
                        text = "نظام إدارة المخاطر الذكي",
                        style = MaterialTheme.typography.headlineSmall,
                        color = TextPrimary,
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "حدد نسب المخاطرة المقبولة ليقترح التطبيق تلقائياً وقف الخسارة وجني الأرباح وحجم الصفقة حسب تقلبات السوق الفعلية (ATR).",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                )
            }
        }

        // Risk Profile Presets
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(SlateCard)
                    .border(1.dp, SlateBorder, RoundedCornerShape(18.dp))
                    .padding(14.dp),
            ) {
                Text("نمط المخاطرة العام", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    RiskProfile.entries.forEach { preset ->
                        val active = selectedPreset == preset
                        val tint = when (preset) {
                            RiskProfile.CONSERVATIVE -> EmeraldBull
                            RiskProfile.BALANCED -> AmberRisk
                            RiskProfile.AGGRESSIVE -> CrimsonBear
                        }
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (active) tint.copy(alpha = 0.16f) else SlateElevated)
                                .border(1.dp, if (active) tint else SlateBorder, RoundedCornerShape(12.dp))
                                .clickable {
                                    selectedPreset = preset
                                    maxRiskPerTrade = preset.defaultMaxRiskPerTradePct
                                    maxDailyLoss = preset.defaultMaxDailyLossPct
                                    targetRr = preset.defaultRiskRewardRatio
                                    atrMult = preset.defaultAtrStopMultiplier
                                }
                                .padding(vertical = 12.dp, horizontal = 8.dp)
                                .testTag("preset_${preset.name.lowercase()}"),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(
                                text = preset.labelAr,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = if (active) tint else TextPrimary,
                            )
                            Text(
                                text = formatPct(preset.defaultMaxRiskPerTradePct),
                                style = NumericSmallStyle,
                                color = TextSecondary,
                            )
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = selectedPreset.descriptionAr,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted,
                )
            }
        }

        // Sliders Card
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(SlateCard)
                    .border(1.dp, SlateBorder, RoundedCornerShape(18.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                RiskSliderRow(
                    title = "أقصى مخاطرة لكل صفقة",
                    subtitle = "الحد الأقصى للخسارة من رأس المال عند ضرب وقف الخسارة",
                    valueText = formatPct(maxRiskPerTrade),
                    valueColor = AmberRisk,
                    value = maxRiskPerTrade.toFloat(),
                    range = 0.25f..10.0f,
                    onValueChange = { maxRiskPerTrade = kotlin.math.round(it * 4f) / 4.0 },
                    testTag = "slider_max_risk",
                )
                RiskSliderRow(
                    title = "الحد الأقصى للخسارة اليومية",
                    subtitle = "ينبهك النظام عند اقتراب خسائر اليوم أو المخاطرة المفتوحة من هذا السقف",
                    valueText = formatPct(maxDailyLoss),
                    valueColor = CrimsonBear,
                    value = maxDailyLoss.toFloat(),
                    range = 1.0f..25.0f,
                    onValueChange = { maxDailyLoss = kotlin.math.round(it * 2f) / 2.0 },
                    testTag = "slider_daily_loss",
                )
                RiskSliderRow(
                    title = "نسبة العائد إلى المخاطرة (R:R)",
                    subtitle = "يُضرب بها بُعد وقف الخسارة لاقتراح جني الأرباح تلقائياً",
                    valueText = formatRatio(targetRr),
                    valueColor = EmeraldBull,
                    value = targetRr.toFloat(),
                    range = 1.0f..5.0f,
                    onValueChange = { targetRr = kotlin.math.round(it * 10f) / 10.0 },
                    testTag = "slider_rr_ratio",
                )
                RiskSliderRow(
                    title = "معامل تقلب السوق (ATR Multiplier)",
                    subtitle = "يوسّع وقف الخسارة في الأسواق شديدة التقلب لتجنب الإغلاق العشوائي",
                    valueText = "\u2066${String.format("%.1f", atrMult)}x\u2069",
                    valueColor = CyanAi,
                    value = atrMult.toFloat(),
                    range = 0.5f..4.0f,
                    onValueChange = { atrMult = kotlin.math.round(it * 10f) / 10.0 },
                    testTag = "slider_atr_mult",
                )

                Spacer(Modifier.height(4.dp))
                Button(
                    onClick = {
                        onSaveRiskSettings(maxRiskPerTrade, maxDailyLoss, targetRr, atrMult, selectedPreset)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = AmberRisk, contentColor = ObsidianBg),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("save_risk_settings_button"),
                ) {
                    Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("حفظ إعدادات إدارة المخاطر", fontWeight = FontWeight.Bold)
                }
            }
        }

        // Live Volatility-Based SL/TP Preview Simulator
        if (assets.isNotEmpty()) {
            item {
                val simAsset = assets.firstOrNull { it.id == simAssetId } ?: assets.first()
                val simPlan = RiskCalculator.evaluatePlan(
                    entryPrice = simAsset.currentPrice,
                    side = TradeSide.LONG,
                    equityUsd = summary.totalEquity,
                    cashBalanceUsd = profile.cashBalance,
                    maxRiskPerTradePct = maxRiskPerTrade,
                    maxDailyLossPct = maxDailyLoss,
                    currentOpenRiskUsd = summary.openRiskUsd,
                    todayRealizedLossUsd = summary.todayRealizedLossUsd,
                    atrValue = simAsset.atrEstimate,
                    atrStopMultiplier = atrMult,
                    targetRiskRewardRatio = targetRr,
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(SlateCard)
                        .border(1.dp, CyanAi.copy(alpha = 0.45f), RoundedCornerShape(18.dp))
                        .padding(16.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Rounded.AutoFixHigh, contentDescription = null, tint = CyanAi, modifier = Modifier.size(18.dp))
                            Text("معاينة فورية للاقتراح التلقائي", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        }
                        VolatilityBadge(level = simPlan.volatilityLevel)
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        assets.take(6).forEach { a ->
                            val active = simAsset.id == a.id
                            FilterChip(
                                selected = active,
                                onClick = { simAssetId = a.id },
                                label = { Text(a.symbol, style = NumericSmallStyle) },
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = SlateElevated,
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
                    }

                    Spacer(Modifier.height(10.dp))
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(SlateElevated)
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        SimRow("سعر الدخول (${simAsset.symbol})", formatPrice(simPlan.entryPrice), TextPrimary)
                        SimRow("مؤشر التقلب (ATR)", "${formatPrice(simPlan.atrValue)} (${formatPct(simPlan.volatilityPct)})", AmberRisk)
                        SimRow("وقف الخسارة المقترح (SL)", "${formatPrice(simPlan.suggestedStopLoss)} (-${formatPct(simPlan.stopLossDistancePct)})", CrimsonBear)
                        SimRow("جني الأرباح المقترح (TP)", "${formatPrice(simPlan.suggestedTakeProfit)} (+${formatPct(simPlan.takeProfitDistancePct)})", EmeraldBull)
                        SimRow("حجم الصفقة الموصى به", "${formatQty(simPlan.recommendedQuantity)} ${simAsset.symbol} (${formatUsd(simPlan.recommendedNotionalUsd)})", TextPrimary)
                        SimRow("أقصى خسارة / ربح متوقع", "${formatUsd(simPlan.riskAmountUsd)} / ${formatUsd(simPlan.expectedProfitUsd)}", CyanAi)
                    }
                }
            }
        }

        // Account controls
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(SlateCard)
                    .border(1.dp, SlateBorder, RoundedCornerShape(18.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text("حساب المتداول: ${profile.displayName}", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedButton(
                        onClick = onResetBalance,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("reset_balance_button"),
                    ) {
                        Icon(Icons.Rounded.RestartAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("إعادة الرصيد")
                    }
                    OutlinedButton(
                        onClick = onSignOut,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = CrimsonBear),
                        border = androidx.compose.foundation.BorderStroke(1.dp, CrimsonBear.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("sign_out_button"),
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("خروج")
                    }
                }
            }
        }

        item { Spacer(Modifier.height(12.dp)) }
    }
}

@Composable
private fun RiskSliderRow(
    title: String,
    subtitle: String,
    valueText: String,
    valueColor: Color,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
    testTag: String,
) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
            Text(valueText, style = NumericMediumStyle, color = valueColor)
        }
        Text(subtitle, style = MaterialTheme.typography.bodySmall, color = TextMuted)
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onValueChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = valueColor,
                activeTrackColor = valueColor,
                inactiveTrackColor = SlateElevated,
            ),
            modifier = Modifier.testTag(testTag),
        )
    }
}

@Composable
private fun SimRow(label: String, value: String, color: Color) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        Text(value, style = NumericSmallStyle, color = color)
    }
}
