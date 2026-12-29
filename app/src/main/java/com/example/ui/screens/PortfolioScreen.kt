package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.core.formatPct
import com.example.core.formatPrice
import com.example.core.formatQty
import com.example.core.formatRatio
import com.example.core.formatSignedPct
import com.example.core.formatSignedUsd
import com.example.core.formatUsd
import com.example.domain.model.MarketAsset
import com.example.domain.model.PositionStatus
import com.example.domain.model.TradePosition
import com.example.domain.model.TradeSide
import com.example.domain.model.UserProfile
import com.example.ui.components.RiskRangeProgressBar
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberRisk
import com.example.ui.theme.CrimsonBear
import com.example.ui.theme.CrimsonContainer
import com.example.ui.theme.CyanAi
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
import com.example.ui.viewmodel.PortfolioSummary
import java.util.Locale

@Composable
fun PortfolioScreen(
    profile: UserProfile,
    summary: PortfolioSummary,
    assets: List<MarketAsset>,
    onClosePosition: (TradePosition) -> Unit,
    onUpdateSlTp: (TradePosition, Double, Double) -> Unit,
    onNavigateMarkets: () -> Unit,
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var editingPosition by remember { mutableStateOf<TradePosition?>(null) }
    val priceMap = remember(assets) { assets.associateBy { it.id } }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            PortfolioEquityCard(profile = profile, summary = summary)
        }

        item {
            TabRow(
                selectedTabIndex = selectedTab,
                containerColor = SlateCard,
                contentColor = EmeraldBull,
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .border(1.dp, SlateBorder, RoundedCornerShape(14.dp)),
            ) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("المفتوحة (${summary.openPositions.size})", fontWeight = FontWeight.SemiBold) },
                    modifier = Modifier.testTag("tab_open_positions"),
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("السجل (${summary.closedPositions.size})", fontWeight = FontWeight.SemiBold) },
                    modifier = Modifier.testTag("tab_closed_positions"),
                )
            }
        }

        if (selectedTab == 0) {
            if (summary.openPositions.isEmpty()) {
                item {
                    EmptyPortfolioCard(
                        title = "لا توجد صفقات مفتوحة حالياً",
                        subtitle = "استعرض الأسواق المباشرة وافتح أول صفقة تجريبية محمية بوقف خسارة وجني أرباح تلقائي.",
                        cta = "استكشاف الأسواق",
                        onClick = onNavigateMarkets,
                    )
                }
            } else {
                items(summary.openPositions, key = { it.id.ifBlank { it.symbol + it.entryPrice } }) { pos ->
                    val livePrice = priceMap[pos.assetId]?.currentPrice ?: pos.entryPrice
                    OpenPositionCard(
                        position = pos,
                        livePrice = livePrice,
                        onEdit = { editingPosition = pos },
                        onClose = { onClosePosition(pos) },
                    )
                }
            }
        } else {
            if (summary.closedPositions.isEmpty()) {
                item {
                    EmptyPortfolioCard(
                        title = "سجل الصفقات فارغ",
                        subtitle = "ستظهر هنا كل الصفقات المغلقة يدوياً أو عبر أوامر وقف الخسارة وجني الأرباح.",
                        cta = "الذهاب إلى الأسواق",
                        onClick = onNavigateMarkets,
                    )
                }
            } else {
                items(summary.closedPositions, key = { it.id.ifBlank { it.symbol + (it.exitPrice ?: 0.0) } }) { pos ->
                    ClosedPositionCard(position = pos)
                }
            }
        }

        item { Spacer(Modifier.height(12.dp)) }
    }

    editingPosition?.let { pos ->
        AdjustSlTpDialog(
            position = pos,
            onDismiss = { editingPosition = null },
            onSave = { sl, tp ->
                onUpdateSlTp(pos, sl, tp)
                editingPosition = null
            },
        )
    }
}

@Composable
private fun PortfolioEquityCard(profile: UserProfile, summary: PortfolioSummary) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(Brush.linearGradient(listOf(SlateElevated, SlateCard)))
            .border(1.dp, SlateBorder, RoundedCornerShape(22.dp))
            .padding(18.dp),
    ) {
        Text("صافي قيمة المحفظة", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
        Spacer(Modifier.height(2.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(formatUsd(summary.totalEquity), style = NumericLargeStyle, color = TextPrimary)
            val pos = summary.unrealizedPnl >= 0.0
            Surface(
                color = if (pos) EmeraldContainer else CrimsonContainer,
                shape = RoundedCornerShape(8.dp),
            ) {
                Text(
                    text = formatSignedUsd(summary.unrealizedPnl),
                    style = NumericSmallStyle,
                    color = if (pos) EmeraldBull else CrimsonBear,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }
        }

        Spacer(Modifier.height(14.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column {
                Text("الرصيد النقدي", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                Text(formatUsd(summary.cashBalance), style = NumericMediumStyle, color = TextPrimary)
            }
            Column {
                Text("قيمة الصفقات", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                Text(formatUsd(summary.investedNotional), style = NumericMediumStyle, color = TextPrimary)
            }
            Column(horizontalAlignment = Alignment.End) {
                Text("المخاطرة المفتوحة", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                Text(
                    text = "${formatUsd(summary.openRiskUsd)} (${formatPct(summary.openRiskPct)})",
                    style = NumericSmallStyle,
                    color = AmberRisk,
                )
            }
        }

        Spacer(Modifier.height(14.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                Icon(Icons.Rounded.Shield, contentDescription = null, tint = AmberRisk, modifier = Modifier.size(15.dp))
                Text(
                    text = "استهلاك حد الخسارة اليومي (${formatPct(profile.maxDailyLossPct)})",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary,
                )
            }
            Text(
                text = formatPct(summary.dailyLossUsedPct),
                style = NumericSmallStyle,
                color = if (summary.dailyLossUsedPct >= 75.0) CrimsonBear else AmberRisk,
            )
        }
        Spacer(Modifier.height(6.dp))
        LinearProgressIndicator(
            progress = { (summary.dailyLossUsedPct / 100.0).toFloat().coerceIn(0f, 1f) },
            color = if (summary.dailyLossUsedPct >= 75.0) CrimsonBear else AmberRisk,
            trackColor = ObsidianBg,
            strokeCap = StrokeCap.Round,
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(4.dp)),
        )
    }
}

@Composable
private fun OpenPositionCard(
    position: TradePosition,
    livePrice: Double,
    onEdit: () -> Unit,
    onClose: () -> Unit,
) {
    val pnl = position.unrealizedPnl(livePrice)
    val pnlPct = position.unrealizedPnlPct(livePrice)
    val isProfit = pnl >= 0.0
    val isLong = position.parsedSide == TradeSide.LONG

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(SlateCard)
            .border(1.dp, SlateBorder, RoundedCornerShape(18.dp))
            .padding(14.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(
                    color = if (isLong) EmeraldContainer else CrimsonContainer,
                    shape = RoundedCornerShape(8.dp),
                ) {
                    Text(
                        text = if (isLong) "شراء" else "بيع",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (isLong) EmeraldBull else CrimsonBear,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
                Column {
                    Text("${position.symbol} • ${position.assetName}", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    Text(
                        text = "الكمية ${formatQty(position.quantity)} • الدخول ${formatPrice(position.entryPrice)}",
                        style = NumericSmallStyle,
                        color = TextMuted,
                    )
                }
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = formatSignedUsd(pnl),
                    style = NumericMediumStyle,
                    color = if (isProfit) EmeraldBull else CrimsonBear,
                )
                Text(
                    text = formatSignedPct(pnlPct),
                    style = NumericSmallStyle,
                    color = if (isProfit) EmeraldBull else CrimsonBear,
                )
            }
        }

        Spacer(Modifier.height(10.dp))
        RiskRangeProgressBar(
            stopLossPrice = position.stopLossPrice,
            currentPrice = livePrice,
            takeProfitPrice = position.takeProfitPrice,
        )

        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text("السعر الحالي ${formatPrice(livePrice)}", style = NumericSmallStyle, color = TextPrimary)
            Text("R:R ${formatRatio(position.riskRewardRatio)}", style = NumericSmallStyle, color = CyanAi)
            Text("مخاطرة ${formatUsd(position.riskAmountUsd)}", style = NumericSmallStyle, color = AmberRisk)
        }

        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedButton(
                onClick = onEdit,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("edit_sltp_${position.symbol.lowercase()}"),
            ) {
                Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("تعديل SL/TP")
            }
            Button(
                onClick = onClose,
                colors = ButtonDefaults.buttonColors(
                    containerColor = CrimsonContainer,
                    contentColor = CrimsonBear,
                ),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("close_pos_${position.symbol.lowercase()}"),
            ) {
                Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("إغلاق الآن", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun ClosedPositionCard(position: TradePosition) {
    val pnl = position.realizedPnl ?: 0.0
    val isProfit = pnl >= 0.0
    val (statusBg, statusFg) = when (position.parsedStatus) {
        PositionStatus.CLOSED_TP -> EmeraldContainer to EmeraldBull
        PositionStatus.CLOSED_SL -> CrimsonContainer to CrimsonBear
        else -> AmberContainer to AmberRisk
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(SlateCard)
            .border(1.dp, SlateBorder, RoundedCornerShape(16.dp))
            .padding(14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("${position.symbol} • ${position.assetName}", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                Surface(color = statusBg, shape = RoundedCornerShape(6.dp)) {
                    Text(
                        text = position.parsedStatus.labelAr,
                        style = MaterialTheme.typography.labelSmall,
                        color = statusFg,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }
            }
            Text(
                text = "دخول ${formatPrice(position.entryPrice)} → خروج ${formatPrice(position.exitPrice ?: position.entryPrice)}",
                style = NumericSmallStyle,
                color = TextMuted,
            )
        }
        Text(
            text = formatSignedUsd(pnl),
            style = NumericMediumStyle,
            color = if (isProfit) EmeraldBull else CrimsonBear,
        )
    }
}

@Composable
private fun EmptyPortfolioCard(
    title: String,
    subtitle: String,
    cta: String,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(SlateCard)
            .border(1.dp, SlateBorder, RoundedCornerShape(20.dp))
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(54.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(EmeraldContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Rounded.AccountBalanceWallet, contentDescription = null, tint = EmeraldBull, modifier = Modifier.size(28.dp))
        }
        Spacer(Modifier.height(12.dp))
        Text(title, style = MaterialTheme.typography.titleMedium, color = TextPrimary, textAlign = TextAlign.Center)
        Spacer(Modifier.height(6.dp))
        Text(subtitle, style = MaterialTheme.typography.bodySmall, color = TextSecondary, textAlign = TextAlign.Center)
        Spacer(Modifier.height(14.dp))
        Button(
            onClick = onClick,
            colors = ButtonDefaults.buttonColors(containerColor = EmeraldBull, contentColor = ObsidianBg),
            shape = RoundedCornerShape(12.dp),
        ) {
            Text(cta, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun AdjustSlTpDialog(
    position: TradePosition,
    onDismiss: () -> Unit,
    onSave: (Double, Double) -> Unit,
) {
    var slText by remember { mutableStateOf(String.format(Locale.US, "%.4f", position.stopLossPrice).trimEnd('0').trimEnd('.')) }
    var tpText by remember { mutableStateOf(String.format(Locale.US, "%.4f", position.takeProfitPrice).trimEnd('0').trimEnd('.')) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SlateElevated,
        title = {
            Text("تعديل حماية صفقة ${position.symbol}", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "سعر الدخول: ${formatPrice(position.entryPrice)} (${position.parsedSide.labelAr})",
                    style = NumericSmallStyle,
                    color = TextSecondary,
                )
                OutlinedTextField(
                    value = slText,
                    onValueChange = { slText = it },
                    label = { Text("وقف الخسارة (SL)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = CrimsonBear,
                        unfocusedBorderColor = SlateBorder,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary,
                    ),
                )
                OutlinedTextField(
                    value = tpText,
                    onValueChange = { tpText = it },
                    label = { Text("جني الأرباح (TP)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = EmeraldBull,
                        unfocusedBorderColor = SlateBorder,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary,
                    ),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val sl = slText.toDoubleOrNull() ?: return@Button
                    val tp = tpText.toDoubleOrNull() ?: return@Button
                    onSave(sl, tp)
                },
                colors = ButtonDefaults.buttonColors(containerColor = EmeraldBull, contentColor = ObsidianBg),
            ) {
                Text("حفظ التعديل", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("إلغاء", color = TextSecondary)
            }
        },
    )
}
