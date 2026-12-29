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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DeleteOutline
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.core.formatPrice
import com.example.domain.model.AiSignal
import com.example.domain.model.MarketAsset
import com.example.domain.model.SignalAction
import com.example.ui.components.VolatilityBadge
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberRisk
import com.example.ui.theme.CrimsonBear
import com.example.ui.theme.CrimsonContainer
import com.example.ui.theme.CyanAi
import com.example.ui.theme.CyanContainer
import com.example.ui.theme.EmeraldBull
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.NumericSmallStyle
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateCard
import com.example.ui.theme.SlateElevated
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.viewmodel.AiSignalState
import com.example.ui.viewmodel.ChatMessage

@Composable
fun AiAnalystScreen(
    assets: List<MarketAsset>,
    savedSignals: List<AiSignal>,
    aiSignalState: AiSignalState,
    chatMessages: List<ChatMessage>,
    isChatBusy: Boolean,
    chatError: String?,
    onAnalyzeAsset: (MarketAsset) -> Unit,
    onDeleteSignal: (String) -> Unit,
    onOpenAsset: (MarketAsset) -> Unit,
    onSendChat: (String) -> Unit,
) {
    var selectedAssetId by remember(assets) { mutableStateOf(assets.firstOrNull()?.id ?: "") }
    var promptText by remember { mutableStateOf("") }
    val previewBanner = if (LocalInspectionMode.current) painterResource(R.drawable.img_ai_banner) else null

    val quickPrompts = listOf(
        "قيّم مخاطر محفظتي الحالية",
        "كيف أضبط وقف الخسارة عند التقلب المرتفع؟",
        "خطة تداول حذرة لبيتكوين اليوم",
        "اشرح مؤشر ATR عملياً",
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg),
    ) {
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 7f)
                        .clip(RoundedCornerShape(20.dp))
                        .border(1.dp, SlateBorder, RoundedCornerShape(20.dp)),
                ) {
                    AsyncImage(
                        model = R.drawable.img_ai_banner,
                        contentDescription = "المحلل الذكي",
                        placeholder = previewBanner,
                        error = previewBanner,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop,
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.horizontalGradient(
                                    listOf(ObsidianBg.copy(alpha = 0.88f), Color.Transparent),
                                )
                            ),
                    )
                    Column(
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .padding(16.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = CyanAi, modifier = Modifier.size(18.dp))
                            Text("المحلل الذكي", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "إشارات فنية مبنية على تقلبات السوق وإدارة المخاطر",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                        )
                    }
                }
            }

            if (assets.isNotEmpty()) {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(SlateCard)
                            .border(1.dp, SlateBorder, RoundedCornerShape(18.dp))
                            .padding(14.dp),
                    ) {
                        Text(
                            text = "توليد إشارة تحليل فوري",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary,
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            assets.take(8).forEach { asset ->
                                val active = selectedAssetId == asset.id
                                FilterChip(
                                    selected = active,
                                    onClick = { selectedAssetId = asset.id },
                                    label = { Text(asset.symbol, style = NumericSmallStyle) },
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
                        val chosen = assets.firstOrNull { it.id == selectedAssetId } ?: assets.first()
                        Button(
                            onClick = { onAnalyzeAsset(chosen) },
                            enabled = aiSignalState !is AiSignalState.Loading,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = CyanAi,
                                contentColor = ObsidianBg,
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("generate_ai_signal_button"),
                        ) {
                            if (aiSignalState is AiSignalState.Loading) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = ObsidianBg)
                                Spacer(Modifier.width(8.dp))
                                Text("جاري تحليل ${aiSignalState.symbol}...", fontWeight = FontWeight.Bold)
                            } else {
                                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("تحليل ${chosen.nameAr} (${chosen.symbol})", fontWeight = FontWeight.Bold)
                            }
                        }
                        if (aiSignalState is AiSignalState.Error) {
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = aiSignalState.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = CrimsonBear,
                            )
                        }
                    }
                }
            }

            if (savedSignals.isNotEmpty()) {
                item {
                    Text(
                        text = "أحدث إشارات الذكاء المحفوظة",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary,
                    )
                }
                items(savedSignals.take(5), key = { it.id.ifBlank { it.symbol + it.suggestedEntry } }) { signal ->
                    val matchingAsset = assets.firstOrNull { it.id == signal.assetId }
                    AiSignalCard(
                        signal = signal,
                        onOpenTrade = { if (matchingAsset != null) onOpenAsset(matchingAsset) },
                        onDelete = { if (signal.id.isNotBlank()) onDeleteSignal(signal.id) },
                    )
                }
            }

            item {
                Text(
                    text = "محادثة مستشار المخاطر",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                )
            }

            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    quickPrompts.forEach { q ->
                        Surface(
                            color = SlateCard,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .border(1.dp, SlateBorder, RoundedCornerShape(10.dp))
                                .clickable(enabled = !isChatBusy) { onSendChat(q) },
                        ) {
                            Text(
                                text = q,
                                style = MaterialTheme.typography.labelSmall,
                                color = CyanAi,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            )
                        }
                    }
                }
            }

            items(chatMessages, key = { it.id }) { msg ->
                ChatBubble(message = msg)
            }

            if (chatError != null) {
                item {
                    Surface(color = CrimsonContainer, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = chatError,
                            style = MaterialTheme.typography.bodySmall,
                            color = CrimsonBear,
                            modifier = Modifier.padding(12.dp),
                        )
                    }
                }
            }
        }

        // Chat composer bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(SlateCard)
                .border(1.dp, SlateBorder)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedTextField(
                value = promptText,
                onValueChange = { promptText = it },
                placeholder = { Text("اسأل المحلل الذكي...", color = TextMuted) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = ObsidianBg,
                    unfocusedContainerColor = ObsidianBg,
                    focusedBorderColor = CyanAi,
                    unfocusedBorderColor = SlateBorder,
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary,
                ),
                modifier = Modifier
                    .weight(1f)
                    .testTag("ai_chat_input"),
            )
            IconButton(
                onClick = {
                    val toSend = promptText
                    promptText = ""
                    onSendChat(toSend)
                },
                enabled = promptText.isNotBlank() && !isChatBusy,
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (promptText.isNotBlank() && !isChatBusy) CyanAi else SlateElevated)
                    .testTag("ai_chat_send_button"),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Send,
                    contentDescription = "إرسال",
                    tint = if (promptText.isNotBlank() && !isChatBusy) ObsidianBg else TextMuted,
                )
            }
        }
    }
}

@Composable
private fun AiSignalCard(
    signal: AiSignal,
    onOpenTrade: () -> Unit,
    onDelete: () -> Unit,
) {
    val (bg, fg) = when (signal.parsedAction) {
        SignalAction.BUY -> EmeraldContainer to EmeraldBull
        SignalAction.SELL -> CrimsonContainer to CrimsonBear
        SignalAction.HOLD -> AmberContainer to AmberRisk
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(SlateCard)
            .border(1.dp, SlateBorder, RoundedCornerShape(16.dp))
            .clickable(onClick = onOpenTrade)
            .padding(14.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(signal.symbol, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                Surface(color = bg, shape = RoundedCornerShape(6.dp)) {
                    Text(
                        text = signal.parsedAction.labelAr,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = fg,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }
                VolatilityBadge(level = signal.parsedVolatility)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("${signal.confidence}%", style = NumericSmallStyle, color = CyanAi)
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "حذف الإشارة",
                        tint = TextMuted,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
        Text(signal.summary, style = MaterialTheme.typography.bodySmall, color = TextPrimary)
        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text("دخول ${formatPrice(signal.suggestedEntry)}", style = NumericSmallStyle, color = TextSecondary)
            Text("SL ${formatPrice(signal.suggestedStopLoss)}", style = NumericSmallStyle, color = CrimsonBear)
            Text("TP ${formatPrice(signal.suggestedTakeProfit)}", style = NumericSmallStyle, color = EmeraldBull)
        }
        Spacer(Modifier.height(6.dp))
        Text(signal.riskNote, style = MaterialTheme.typography.labelSmall, color = AmberRisk)
    }
}

@Composable
private fun ChatBubble(message: ChatMessage) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (message.fromUser) Arrangement.End else Arrangement.Start,
    ) {
        Surface(
            color = if (message.fromUser) EmeraldContainer else SlateCard,
            shape = RoundedCornerShape(
                topStart = 16.dp,
                topEnd = 16.dp,
                bottomStart = if (message.fromUser) 16.dp else 4.dp,
                bottomEnd = if (message.fromUser) 4.dp else 16.dp,
            ),
            modifier = Modifier
                .border(
                    1.dp,
                    if (message.fromUser) EmeraldBull.copy(alpha = 0.4f) else SlateBorder,
                    RoundedCornerShape(
                        topStart = 16.dp,
                        topEnd = 16.dp,
                        bottomStart = if (message.fromUser) 16.dp else 4.dp,
                        bottomEnd = if (message.fromUser) 4.dp else 16.dp,
                    ),
                )
                .fillMaxWidth(0.9f),
        ) {
            if (message.isStreaming && message.text.isBlank()) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), color = CyanAi, strokeWidth = 2.dp)
                    Text("جاري التفكير وتحليل المخاطر...", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                }
            } else {
                Text(
                    text = message.text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextPrimary,
                    modifier = Modifier.padding(12.dp),
                )
            }
        }
    }
}
