package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.core.formatCompactUsd
import com.example.core.formatPct
import com.example.core.formatPrice
import com.example.core.formatSignedPct
import com.example.core.formatSignedUsd
import com.example.core.formatUsd
import com.example.domain.model.MarketAsset
import com.example.domain.model.UserProfile
import com.example.domain.model.VolatilityLevel
import com.example.ui.components.SparklineChart
import com.example.ui.components.VolatilityBadge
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
import com.example.ui.viewmodel.MarketsUiState
import com.example.ui.viewmodel.PortfolioSummary

private enum class MarketFilter(val labelAr: String) {
    ALL("الكل"),
    WATCHLIST("المفضلة"),
    GAINERS("صاعدة"),
    HIGH_VOL("عالية التقلب"),
}

@Composable
fun MarketsScreen(
    marketsState: MarketsUiState,
    profile: UserProfile,
    summary: PortfolioSummary,
    onRefresh: () -> Unit,
    onSelectAsset: (MarketAsset) -> Unit,
    onToggleWatchlist: (String) -> Unit,
    onOpenRiskManager: () -> Unit,
) {
    var selectedFilter by remember { mutableStateOf(MarketFilter.ALL) }
    var searchQuery by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            HeroPortfolioHeader(
                profile = profile,
                summary = summary,
                isRefreshing = (marketsState as? MarketsUiState.Success)?.isRefreshing == true,
                onRefresh = onRefresh,
                onOpenRiskManager = onOpenRiskManager,
            )
        }

        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = {
                    Text(
                        text = "ابحث عن عملة (BTC، إيثريوم، سولانا...)",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextMuted,
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = "بحث",
                        tint = TextSecondary,
                    )
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = SlateCard,
                    unfocusedContainerColor = SlateCard,
                    focusedBorderColor = EmeraldBull,
                    unfocusedBorderColor = SlateBorder,
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("market_search_input"),
            )
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                MarketFilter.entries.forEach { filter ->
                    val active = selectedFilter == filter
                    FilterChip(
                        selected = active,
                        onClick = { selectedFilter = filter },
                        label = {
                            Text(
                                text = filter.labelAr,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = SlateCard,
                            labelColor = TextSecondary,
                            selectedContainerColor = EmeraldContainer,
                            selectedLabelColor = EmeraldBull,
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = active,
                            borderColor = SlateBorder,
                            selectedBorderColor = EmeraldBull.copy(alpha = 0.6f),
                        ),
                        modifier = Modifier.testTag("filter_${filter.name.lowercase()}"),
                    )
                }
            }
        }

        when (marketsState) {
            is MarketsUiState.Loading -> {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 48.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            CircularProgressIndicator(color = EmeraldBull, strokeWidth = 3.dp)
                            Spacer(Modifier.height(12.dp))
                            Text(
                                text = "جاري جلب الأسعار المباشرة وحساب التقلبات...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary,
                            )
                        }
                    }
                }
            }

            is MarketsUiState.Error -> {
                item {
                    Surface(
                        color = CrimsonContainer,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.WarningAmber,
                                contentDescription = null,
                                tint = CrimsonBear,
                                modifier = Modifier.size(32.dp),
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = marketsState.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextPrimary,
                                textAlign = TextAlign.Center,
                            )
                            Spacer(Modifier.height(14.dp))
                            Button(
                                onClick = onRefresh,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = EmeraldBull,
                                    contentColor = ObsidianBg,
                                ),
                                modifier = Modifier.testTag("retry_markets_button"),
                            ) {
                                Text("إعادة المحاولة", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            is MarketsUiState.Success -> {
                val query = searchQuery.trim().lowercase()
                val filtered = marketsState.assets.filter { asset ->
                    val matchesFilter = when (selectedFilter) {
                        MarketFilter.ALL -> true
                        MarketFilter.WATCHLIST -> asset.id in profile.watchlistIds
                        MarketFilter.GAINERS -> asset.priceChangePct24h > 0.0
                        MarketFilter.HIGH_VOL -> asset.volatilityLevel == VolatilityLevel.HIGH ||
                            asset.volatilityLevel == VolatilityLevel.EXTREME
                    }
                    val matchesQuery = query.isEmpty() ||
                        asset.symbol.lowercase().contains(query) ||
                        asset.name.lowercase().contains(query) ||
                        asset.nameAr.contains(query)
                    matchesFilter && matchesQuery
                }

                if (filtered.isEmpty()) {
                    item {
                        Surface(
                            color = SlateCard,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, SlateBorder, RoundedCornerShape(16.dp)),
                        ) {
                            Text(
                                text = "لا توجد أصول مطابقة للتصفية الحالية.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(24.dp),
                            )
                        }
                    }
                } else {
                    items(filtered, key = { it.id }) { asset ->
                        AssetMarketRow(
                            asset = asset,
                            isStarred = asset.id in profile.watchlistIds,
                            onClick = { onSelectAsset(asset) },
                            onToggleStar = { onToggleWatchlist(asset.id) },
                        )
                    }
                }
            }
        }

        item { Spacer(Modifier.height(12.dp)) }
    }
}

@Composable
private fun HeroPortfolioHeader(
    profile: UserProfile,
    summary: PortfolioSummary,
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    onOpenRiskManager: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(SlateElevated, SlateCard),
                )
            )
            .border(1.dp, SlateBorder, RoundedCornerShape(22.dp))
            .padding(18.dp),
    ) {
        Column {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = "إجمالي المحفظة التجريبية",
                        style = MaterialTheme.typography.labelMedium,
                        color = TextSecondary,
                    )
                    Text(
                        text = formatUsd(summary.totalEquity),
                        style = NumericLargeStyle,
                        color = TextPrimary,
                    )
                }
                IconButton(
                    onClick = onRefresh,
                    modifier = Modifier.testTag("refresh_markets_button"),
                ) {
                    if (isRefreshing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = EmeraldBull,
                            strokeWidth = 2.dp,
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "تحديث الأسعار",
                            tint = EmeraldBull,
                        )
                    }
                }
            }

            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val pnlPositive = summary.totalReturnPct >= 0.0
                Surface(
                    color = if (pnlPositive) EmeraldContainer else CrimsonContainer,
                    shape = RoundedCornerShape(8.dp),
                ) {
                    Text(
                        text = "${formatSignedPct(summary.totalReturnPct)} (${formatSignedUsd(summary.totalEquity - profile.initialBalance)})",
                        style = NumericSmallStyle,
                        color = if (pnlPositive) EmeraldBull else CrimsonBear,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }

                Surface(
                    color = SlateCard,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .border(1.dp, AmberRisk.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                        .clickable(onClick = onOpenRiskManager)
                        .testTag("hero_risk_chip"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Shield,
                            contentDescription = null,
                            tint = AmberRisk,
                            modifier = Modifier.size(13.dp),
                        )
                        Text(
                            text = "مخاطرة ${formatPct(profile.maxRiskPerTradePct)}",
                            style = NumericSmallStyle,
                            color = AmberRisk,
                        )
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                MiniStat("النقد المتاح", formatUsd(summary.cashBalance))
                MiniStat("مخاطرة مفتوحة", formatPct(summary.openRiskPct))
                MiniStat("صفقات نشطة", "${summary.openPositions.size}")
            }
        }
    }
}

@Composable
private fun MiniStat(label: String, value: String) {
    Column {
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = TextMuted)
        Text(text = value, style = NumericSmallStyle, color = TextPrimary)
    }
}

@Composable
private fun AssetMarketRow(
    asset: MarketAsset,
    isStarred: Boolean,
    onClick: () -> Unit,
    onToggleStar: () -> Unit,
) {
    val positive = asset.priceChangePct24h >= 0.0
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(SlateCard)
            .border(1.dp, SlateBorder, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(start = 12.dp, end = 4.dp, top = 12.dp, bottom = 12.dp)
            .testTag("asset_card_${asset.symbol.lowercase()}"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (asset.imageUrl.isNotBlank()) {
            AsyncImage(
                model = asset.imageUrl,
                contentDescription = asset.nameAr,
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(SlateElevated),
                contentScale = ContentScale.Crop,
            )
        } else {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(SlateElevated),
                contentAlignment = Alignment.Center,
            ) {
                Text(asset.symbol.take(2), style = NumericSmallStyle, color = CyanAi)
            }
        }

        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1.1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = asset.symbol,
                    style = NumericMediumStyle,
                    color = TextPrimary,
                )
                VolatilityBadge(level = asset.volatilityLevel)
            }
            Text(
                text = "${asset.nameAr} • حجم ${formatCompactUsd(asset.volume24hUsd)}",
                style = MaterialTheme.typography.bodySmall,
                color = TextMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        if (asset.sparkline7d.size >= 4) {
            SparklineChart(
                prices = asset.sparkline7d.takeLast(24),
                isPositive = positive,
                modifier = Modifier
                    .width(52.dp)
                    .height(28.dp)
                    .padding(horizontal = 4.dp),
            )
        }

        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = formatPrice(asset.currentPrice),
                style = NumericMediumStyle,
                color = TextPrimary,
            )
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

        IconButton(
            onClick = onToggleStar,
            modifier = Modifier.testTag("star_${asset.symbol.lowercase()}"),
        ) {
            Icon(
                imageVector = if (isStarred) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                contentDescription = if (isStarred) "إزالة من المفضلة" else "إضافة للمفضلة",
                tint = if (isStarred) AmberRisk else TextMuted,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}
