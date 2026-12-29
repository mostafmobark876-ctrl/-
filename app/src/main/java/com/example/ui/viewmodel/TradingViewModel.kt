package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.formatPrice
import com.example.core.formatUsd
import com.example.data.AiTradingRepository
import com.example.data.MarketRepository
import com.example.data.TradingRepository
import com.example.domain.model.AiSignal
import com.example.domain.model.MarketAsset
import com.example.domain.model.OhlcCandle
import com.example.domain.model.PositionStatus
import com.example.domain.model.RiskCalculator
import com.example.domain.model.RiskProfile
import com.example.domain.model.TradePosition
import com.example.domain.model.TradeSide
import com.example.domain.model.UserProfile
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.content
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.Calendar

private const val TAG = "TradingViewModel"

sealed interface MarketsUiState {
    data object Loading : MarketsUiState
    data class Success(val assets: List<MarketAsset>, val isRefreshing: Boolean = false) : MarketsUiState
    data class Error(val message: String) : MarketsUiState
}

sealed interface AiSignalState {
    data object Idle : AiSignalState
    data class Loading(val symbol: String) : AiSignalState
    data class Success(val signal: AiSignal) : AiSignalState
    data class Error(val message: String) : AiSignalState
}

data class ChatMessage(
    val id: String,
    val fromUser: Boolean,
    val text: String,
    val isStreaming: Boolean = false,
)

data class PortfolioSummary(
    val cashBalance: Double = 10_000.0,
    val investedNotional: Double = 0.0,
    val unrealizedPnl: Double = 0.0,
    val totalEquity: Double = 10_000.0,
    val totalReturnPct: Double = 0.0,
    val openRiskUsd: Double = 0.0,
    val openRiskPct: Double = 0.0,
    val todayRealizedLossUsd: Double = 0.0,
    val dailyLossLimitUsd: Double = 500.0,
    val dailyLossUsedPct: Double = 0.0,
    val openPositions: List<TradePosition> = emptyList(),
    val closedPositions: List<TradePosition> = emptyList(),
)

data class BannerMessage(
    val text: String,
    val isError: Boolean = false,
    val id: Long = System.nanoTime(),
)

class TradingViewModel(
    private val userId: String,
    private val displayName: String,
    private val tradingRepo: TradingRepository,
    private val marketRepo: MarketRepository = MarketRepository(),
    private val aiRepo: AiTradingRepository = AiTradingRepository(),
) : ViewModel() {

    private val _marketsState = MutableStateFlow<MarketsUiState>(MarketsUiState.Loading)
    val marketsState: StateFlow<MarketsUiState> = _marketsState.asStateFlow()

    private val _ohlcMap = MutableStateFlow<Map<String, List<OhlcCandle>>>(emptyMap())
    val ohlcMap: StateFlow<Map<String, List<OhlcCandle>>> = _ohlcMap.asStateFlow()

    private val _ohlcLoading = MutableStateFlow(false)
    val ohlcLoading: StateFlow<Boolean> = _ohlcLoading.asStateFlow()

    private val _ohlcDays = MutableStateFlow(7)
    val ohlcDays: StateFlow<Int> = _ohlcDays.asStateFlow()

    private val _selectedAssetId = MutableStateFlow<String?>(null)
    val selectedAssetId: StateFlow<String?> = _selectedAssetId.asStateFlow()

    private val _aiSignalState = MutableStateFlow<AiSignalState>(AiSignalState.Idle)
    val aiSignalState: StateFlow<AiSignalState> = _aiSignalState.asStateFlow()

    private val _chatMessages = MutableStateFlow<List<ChatMessage>>(
        listOf(
            ChatMessage(
                id = "welcome",
                fromUser = false,
                text = "أهلاً بك في نبض التداول! أنا مساعدك الذكي لتحليل الأسواق وإدارة المخاطر. اسألني عن أي عملة، أو كيفية ضبط وقف الخسارة (SL) وجني الأرباح (TP) حسب تقلبات السوق.",
            )
        )
    )
    val chatMessages: StateFlow<List<ChatMessage>> = _chatMessages.asStateFlow()

    private val _isChatBusy = MutableStateFlow(false)
    val isChatBusy: StateFlow<Boolean> = _isChatBusy.asStateFlow()

    private val _chatError = MutableStateFlow<String?>(null)
    val chatError: StateFlow<String?> = _chatError.asStateFlow()

    private val _bannerMessage = MutableStateFlow<BannerMessage?>(null)
    val bannerMessage: StateFlow<BannerMessage?> = _bannerMessage.asStateFlow()

    private val _isSavingTrade = MutableStateFlow(false)
    val isSavingTrade: StateFlow<Boolean> = _isSavingTrade.asStateFlow()

    private val _dataError = MutableStateFlow<String?>(null)
    val dataError: StateFlow<String?> = _dataError.asStateFlow()

    private val chatHistory = mutableListOf<Content>()
    private val autoClosingIds = mutableSetOf<String>()

    val profileState: StateFlow<UserProfile> = tradingRepo.observeProfile(userId)
        .map { it ?: UserProfile(userId = userId, displayName = displayName) }
        .catch { error ->
            val fsError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsError == null && error is CancellationException) throw error
            _dataError.value = fsError?.message ?: error.message ?: "تعذر مزامنة ملف المحفظة."
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = UserProfile(userId = userId, displayName = displayName),
        )

    val positionsState: StateFlow<List<TradePosition>> = tradingRepo.observePositions(userId)
        .catch { error ->
            val fsError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsError == null && error is CancellationException) throw error
            _dataError.value = fsError?.message ?: error.message ?: "تعذر مزامنة الصفقات."
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = emptyList(),
        )

    val aiSignalsState: StateFlow<List<AiSignal>> = tradingRepo.observeAiSignals(userId)
        .catch { error ->
            val fsError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsError == null && error is CancellationException) throw error
            _dataError.value = fsError?.message ?: error.message ?: "تعذر تحميل إشارات الذكاء الاصطناعي."
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = emptyList(),
        )

    init {
        viewModelScope.launch {
            val result = tradingRepo.ensureProfileExists(displayName)
            result.onFailure { e ->
                _bannerMessage.value = BannerMessage(
                    text = e.localizedMessage ?: "تعذر تهيئة حساب المحفظة.",
                    isError = true,
                )
            }
        }
        refreshMarkets(initial = true)
        startPeriodicMarketRefresh()
    }

    private fun startPeriodicMarketRefresh() {
        viewModelScope.launch {
            while (isActive) {
                delay(45_000L)
                refreshMarkets(initial = false)
            }
        }
    }

    fun refreshMarkets(initial: Boolean = false) {
        viewModelScope.launch {
            val current = _marketsState.value
            if (initial || current !is MarketsUiState.Success) {
                _marketsState.value = MarketsUiState.Loading
            } else {
                _marketsState.value = current.copy(isRefreshing = true)
            }
            marketRepo.fetchMarkets()
                .onSuccess { list ->
                    _marketsState.value = MarketsUiState.Success(assets = list, isRefreshing = false)
                    checkAutoTriggers(list)
                }
                .onFailure { error ->
                    if (current is MarketsUiState.Success && current.assets.isNotEmpty()) {
                        _marketsState.value = current.copy(isRefreshing = false)
                        _bannerMessage.value = BannerMessage(
                            text = error.message ?: "تعذر تحديث الأسعار حالياً.",
                            isError = true,
                        )
                    } else {
                        _marketsState.value = MarketsUiState.Error(
                            error.message ?: "تعذر تحميل الأسعار المباشرة."
                        )
                    }
                }
        }
    }

    fun selectAsset(assetId: String?) {
        _selectedAssetId.value = assetId
        if (assetId != null) {
            loadOhlc(assetId, _ohlcDays.value)
        }
    }

    fun setOhlcDays(days: Int) {
        _ohlcDays.value = days
        val id = _selectedAssetId.value ?: return
        loadOhlc(id, days)
    }

    fun loadOhlc(coinId: String, days: Int = _ohlcDays.value) {
        viewModelScope.launch {
            _ohlcLoading.value = true
            marketRepo.fetchOhlc(coinId, days)
                .onSuccess { candles ->
                    _ohlcMap.update { it + ("${coinId}_$days" to candles) }
                }
                .onFailure { e ->
                    Log.w(TAG, "OHLC load failed for $coinId: ${e.message}")
                }
            _ohlcLoading.value = false
        }
    }

    fun getCurrentAtr(asset: MarketAsset, days: Int = _ohlcDays.value): Double {
        val candles = _ohlcMap.value["${asset.id}_$days"].orEmpty()
        return RiskCalculator.computeAtr(
            candles = candles,
            fallbackPrice = asset.currentPrice,
            fallbackHigh24h = asset.high24h,
            fallbackLow24h = asset.low24h,
        )
    }

    fun computePortfolioSummary(
        profile: UserProfile,
        positions: List<TradePosition>,
        assets: List<MarketAsset>,
    ): PortfolioSummary {
        val priceMap = assets.associateBy { it.id }
        val open = positions.filter { it.openState }
        val closed = positions.filter { !it.openState }

        val invested = open.sumOf { it.notionalValue }
        val unrealized = open.sumOf { pos ->
            val livePrice = priceMap[pos.assetId]?.currentPrice ?: pos.entryPrice
            pos.unrealizedPnl(livePrice)
        }
        val totalEquity = (profile.cashBalance + invested + unrealized).coerceAtLeast(0.0)
        val returnPct = if (profile.initialBalance > 0.0) {
            ((totalEquity - profile.initialBalance) / profile.initialBalance) * 100.0
        } else 0.0

        val openRiskUsd = open.sumOf { it.riskAmountUsd }
        val openRiskPct = if (totalEquity > 0.0) (openRiskUsd / totalEquity) * 100.0 else 0.0

        val startOfDayMs = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val todayRealizedLossUsd = closed
            .filter { (it.closedAt?.toDate()?.time ?: 0L) >= startOfDayMs }
            .sumOf { pos ->
                val pnl = pos.realizedPnl ?: 0.0
                if (pnl < 0.0) -pnl else 0.0
            }

        val dailyLimitUsd = totalEquity * (profile.maxDailyLossPct / 100.0)
        val dailyUsedPct = if (dailyLimitUsd > 0.0) {
            ((todayRealizedLossUsd / dailyLimitUsd) * 100.0).coerceIn(0.0, 100.0)
        } else 0.0

        return PortfolioSummary(
            cashBalance = profile.cashBalance,
            investedNotional = invested,
            unrealizedPnl = unrealized,
            totalEquity = totalEquity,
            totalReturnPct = returnPct,
            openRiskUsd = openRiskUsd,
            openRiskPct = openRiskPct,
            todayRealizedLossUsd = todayRealizedLossUsd,
            dailyLossLimitUsd = dailyLimitUsd,
            dailyLossUsedPct = dailyUsedPct,
            openPositions = open,
            closedPositions = closed,
        )
    }

    /**
     * Automatically checks live market prices against open positions' Stop-Loss / Take-Profit
     * levels and executes simulated protection closures seamlessly.
     */
    private fun checkAutoTriggers(assets: List<MarketAsset>) {
        val priceMap = assets.associateBy { it.id }
        val openPositions = positionsState.value.filter { it.openState }
        val currentCash = profileState.value.cashBalance

        for (pos in openPositions) {
            if (pos.id.isBlank() || pos.id in autoClosingIds) continue
            val live = priceMap[pos.assetId]?.currentPrice ?: continue
            val triggerStatus = when (pos.parsedSide) {
                TradeSide.LONG -> when {
                    live <= pos.stopLossPrice -> PositionStatus.CLOSED_SL
                    live >= pos.takeProfitPrice -> PositionStatus.CLOSED_TP
                    else -> null
                }
                TradeSide.SHORT -> when {
                    live >= pos.stopLossPrice -> PositionStatus.CLOSED_SL
                    live <= pos.takeProfitPrice -> PositionStatus.CLOSED_TP
                    else -> null
                }
            }
            if (triggerStatus != null) {
                autoClosingIds.add(pos.id)
                viewModelScope.launch {
                    val result = tradingRepo.closePosition(
                        position = pos,
                        exitPrice = live,
                        closeStatus = triggerStatus,
                        currentCashBalance = currentCash,
                    )
                    result.onSuccess {
                        val reason = if (triggerStatus == PositionStatus.CLOSED_TP) "جني الأرباح" else "وقف الخسارة"
                        _bannerMessage.value = BannerMessage(
                            text = "تم تنفيذ $reason تلقائياً لصفقة ${pos.symbol} عند ${formatPrice(live)}",
                            isError = triggerStatus == PositionStatus.CLOSED_SL,
                        )
                    }
                    autoClosingIds.remove(pos.id)
                }
            }
        }
    }

    fun openTrade(
        asset: MarketAsset,
        side: TradeSide,
        quantity: Double,
        stopLossPrice: Double,
        takeProfitPrice: Double,
        riskAmountUsd: Double,
        riskPctOfEquity: Double,
        riskRewardRatio: Double,
        atrValue: Double,
        notes: String?,
        onSuccess: () -> Unit,
    ) {
        val profile = profileState.value
        val notional = quantity * asset.currentPrice
        if (quantity <= 0.0 || notional <= 0.0) {
            _bannerMessage.value = BannerMessage("يرجى إدخال حجم صفقة صالح.", isError = true)
            return
        }
        if (notional > profile.cashBalance) {
            _bannerMessage.value = BannerMessage("الرصيد النقدي المتاح غير كافٍ لهذه الصفقة.", isError = true)
            return
        }
        val validDirection = if (side == TradeSide.LONG) {
            stopLossPrice < asset.currentPrice && takeProfitPrice > asset.currentPrice
        } else {
            stopLossPrice > asset.currentPrice && takeProfitPrice < asset.currentPrice
        }
        if (!validDirection) {
            _bannerMessage.value = BannerMessage("تحقق من اتجاه مستويات وقف الخسارة وجني الأرباح.", isError = true)
            return
        }

        viewModelScope.launch {
            _isSavingTrade.value = true
            val volPct = ((atrValue / asset.currentPrice) * 100.0).coerceIn(0.1, 100.0)
            val result = tradingRepo.openPosition(
                symbol = asset.symbol,
                assetId = asset.id,
                assetName = asset.nameAr,
                side = side,
                entryPrice = asset.currentPrice,
                quantity = quantity,
                notionalValue = notional,
                stopLossPrice = stopLossPrice,
                takeProfitPrice = takeProfitPrice,
                riskAmountUsd = riskAmountUsd,
                riskPctOfEquity = riskPctOfEquity,
                riskRewardRatio = riskRewardRatio,
                volatilityPct = volPct,
                atrValue = atrValue,
                newCashBalance = (profile.cashBalance - notional).coerceAtLeast(0.0),
                notes = notes,
            )
            _isSavingTrade.value = false
            result
                .onSuccess {
                    _bannerMessage.value = BannerMessage(
                        text = "تم فتح صفقة ${asset.symbol} التجريبية بنجاح مع حماية SL/TP",
                    )
                    onSuccess()
                }
                .onFailure { e ->
                    _bannerMessage.value = BannerMessage(
                        text = e.localizedMessage ?: "تعذر حفظ الصفقة.",
                        isError = true,
                    )
                }
        }
    }

    fun updateOpenPositionRiskLevels(
        position: TradePosition,
        newSl: Double,
        newTp: Double,
        equityUsd: Double,
    ) {
        val validDirection = if (position.parsedSide == TradeSide.LONG) {
            newSl > 0.0 && newSl < position.entryPrice && newTp > position.entryPrice
        } else {
            newSl > position.entryPrice && newTp > 0.0 && newTp < position.entryPrice
        }
        if (!validDirection) {
            _bannerMessage.value = BannerMessage("مستويات وقف الخسارة أو جني الأرباح غير متوافقة مع اتجاه الصفقة.", isError = true)
            return
        }
        val slDist = kotlin.math.abs(position.entryPrice - newSl)
        val tpDist = kotlin.math.abs(newTp - position.entryPrice)
        val riskUsd = slDist * position.quantity
        val riskPct = if (equityUsd > 0.0) (riskUsd / equityUsd) * 100.0 else 0.0
        val rr = if (slDist > 0.0) tpDist / slDist else 1.0

        viewModelScope.launch {
            tradingRepo.updatePositionRiskLevels(
                positionId = position.id,
                stopLossPrice = newSl,
                takeProfitPrice = newTp,
                riskAmountUsd = riskUsd,
                riskPctOfEquity = riskPct,
                riskRewardRatio = rr,
            ).onSuccess {
                _bannerMessage.value = BannerMessage("تم تحديث مستويات وقف الخسارة وجني الأرباح بنجاح.")
            }.onFailure { e ->
                _bannerMessage.value = BannerMessage(e.localizedMessage ?: "تعذر تحديث المستويات.", isError = true)
            }
        }
    }

    fun closePositionManually(position: TradePosition) {
        val assets = (marketsState.value as? MarketsUiState.Success)?.assets.orEmpty()
        val exitPrice = assets.firstOrNull { it.id == position.assetId }?.currentPrice ?: position.entryPrice
        val cash = profileState.value.cashBalance

        viewModelScope.launch {
            tradingRepo.closePosition(
                position = position,
                exitPrice = exitPrice,
                closeStatus = PositionStatus.CLOSED_MANUAL,
                currentCashBalance = cash,
            ).onSuccess {
                _bannerMessage.value = BannerMessage("تم إغلاق صفقة ${position.symbol} عند ${formatPrice(exitPrice)}")
            }.onFailure { e ->
                _bannerMessage.value = BannerMessage(e.localizedMessage ?: "تعذر إغلاق الصفقة.", isError = true)
            }
        }
    }

    fun saveRiskSettings(
        maxRiskPerTradePct: Double,
        maxDailyLossPct: Double,
        defaultRiskRewardRatio: Double,
        atrStopMultiplier: Double,
        riskProfile: RiskProfile,
    ) {
        viewModelScope.launch {
            tradingRepo.updateRiskSettings(
                maxRiskPerTradePct = maxRiskPerTradePct,
                maxDailyLossPct = maxDailyLossPct,
                defaultRiskRewardRatio = defaultRiskRewardRatio,
                atrStopMultiplier = atrStopMultiplier,
                riskProfile = riskProfile,
            ).onSuccess {
                _bannerMessage.value = BannerMessage("تم حفظ إعدادات إدارة المخاطر بنجاح.")
            }.onFailure { e ->
                _bannerMessage.value = BannerMessage(e.localizedMessage ?: "تعذر حفظ الإعدادات.", isError = true)
            }
        }
    }

    fun toggleWatchlist(assetId: String) {
        val current = profileState.value.watchlistIds
        val updated = if (assetId in current) current - assetId else (current + assetId).distinct()
        viewModelScope.launch {
            tradingRepo.updateWatchlist(updated).onFailure { e ->
                _bannerMessage.value = BannerMessage(e.localizedMessage ?: "تعذر تحديث المفضلة.", isError = true)
            }
        }
    }

    fun resetVirtualBalance() {
        viewModelScope.launch {
            tradingRepo.resetCashBalance(10_000.0).onSuccess {
                _bannerMessage.value = BannerMessage("تمت إعادة تعيين الرصيد النقدي التجريبي إلى ${formatUsd(10_000.0)}")
            }.onFailure { e ->
                _bannerMessage.value = BannerMessage(e.localizedMessage ?: "تعذرت إعادة التعيين.", isError = true)
            }
        }
    }

    fun analyzeAssetWithAi(asset: MarketAsset) {
        val profile = profileState.value
        val atr = getCurrentAtr(asset)
        val (slLong, tpLong) = RiskCalculator.suggestLevels(
            entryPrice = asset.currentPrice,
            side = TradeSide.LONG,
            atrValue = atr,
            atrStopMultiplier = profile.atrStopMultiplier,
            targetRiskRewardRatio = profile.defaultRiskRewardRatio,
        )
        val (slShort, tpShort) = RiskCalculator.suggestLevels(
            entryPrice = asset.currentPrice,
            side = TradeSide.SHORT,
            atrValue = atr,
            atrStopMultiplier = profile.atrStopMultiplier,
            targetRiskRewardRatio = profile.defaultRiskRewardRatio,
        )

        viewModelScope.launch {
            _aiSignalState.value = AiSignalState.Loading(asset.symbol)
            try {
                val signal = aiRepo.generateStructuredSignal(
                    asset = asset,
                    profile = profile,
                    atrValue = atr,
                    autoSlLong = slLong,
                    autoTpLong = tpLong,
                    autoSlShort = slShort,
                    autoTpShort = tpShort,
                )
                tradingRepo.saveAiSignal(signal)
                _aiSignalState.value = AiSignalState.Success(signal)
                _bannerMessage.value = BannerMessage("تم إصدار تحليل الذكاء الاصطناعي لـ ${asset.symbol}")
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI signal timed out", e)
                _aiSignalState.value = AiSignalState.Error("استغرق التحليل وقتاً طويلاً. يرجى المحاولة مجدداً.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI signal generation failed", e)
                _aiSignalState.value = AiSignalState.Error(
                    e.localizedMessage ?: "تعذر إنشاء تحليل الذكاء الاصطناعي حالياً."
                )
            }
        }
    }

    fun deleteSignal(signalId: String) {
        viewModelScope.launch {
            tradingRepo.deleteAiSignal(signalId).onFailure { e ->
                _bannerMessage.value = BannerMessage(e.localizedMessage ?: "تعذر حذف الإشارة.", isError = true)
            }
        }
    }

    fun sendChatMessage(text: String) {
        val trimmed = text.trim()
        if (trimmed.isBlank() || _isChatBusy.value) return

        val userMsg = ChatMessage(
            id = "u_${System.nanoTime()}",
            fromUser = true,
            text = trimmed,
        )
        val assistantMsgId = "a_${System.nanoTime()}"
        _chatError.value = null
        _isChatBusy.value = true
        _chatMessages.update {
            it + userMsg + ChatMessage(id = assistantMsgId, fromUser = false, text = "", isStreaming = true)
        }

        val assets = (marketsState.value as? MarketsUiState.Success)?.assets.orEmpty()
        val profile = profileState.value
        val summary = computePortfolioSummary(profile, positionsState.value, assets)
        val contextSnapshot = buildString {
            append("إجمالي المحفظة: ${formatUsd(summary.totalEquity)}, النقد المتاح: ${formatUsd(summary.cashBalance)}, ")
            append("أقصى مخاطرة للصفقة: ${profile.maxRiskPerTradePct}%, الحد اليومي للخسارة: ${profile.maxDailyLossPct}%, ")
            append("العائد/المخاطرة: 1:${profile.defaultRiskRewardRatio}, معامل ATR: ${profile.atrStopMultiplier}x, ")
            append("صفقات مفتوحة: ${summary.openPositions.size}, مخاطرة مفتوحة: ${formatUsd(summary.openRiskUsd)}. ")
            if (assets.isNotEmpty()) {
                val top = assets.take(5).joinToString(" | ") {
                    "${it.symbol}: ${formatPrice(it.currentPrice)} (${String.format("%.2f", it.priceChangePct24h)}%, تقلب ${String.format("%.1f", it.volatilityPct)}%)"
                }
                append("الأسعار: $top")
            }
        }

        viewModelScope.launch {
            try {
                val reply = aiRepo.sendChatTurnStream(
                    history = chatHistory.toList(),
                    userMessage = trimmed,
                    contextSnapshot = contextSnapshot,
                    onPartialText = { partial ->
                        _chatMessages.update { list ->
                            list.map { msg ->
                                if (msg.id == assistantMsgId) msg.copy(text = partial, isStreaming = true)
                                else msg
                            }
                        }
                    },
                )
                chatHistory.add(content("user") { text(trimmed) })
                chatHistory.add(content("model") { text(reply) })
                _chatMessages.update { list ->
                    list.map { msg ->
                        if (msg.id == assistantMsgId) msg.copy(text = reply, isStreaming = false)
                        else msg
                    }
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Chat timed out", e)
                _chatMessages.update { list -> list.filterNot { it.id == assistantMsgId } }
                _chatError.value = "انتهت مهلة الرد. يرجى المحاولة مرة أخرى."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI chat failed", e)
                _chatMessages.update { list -> list.filterNot { it.id == assistantMsgId } }
                _chatError.value = e.localizedMessage ?: "تعذر الاتصال بالمساعد الذكي."
            } finally {
                _isChatBusy.value = false
            }
        }
    }

    fun dismissBanner() {
        _bannerMessage.value = null
    }

    fun clearAiSignalState() {
        _aiSignalState.value = AiSignalState.Idle
    }
}
