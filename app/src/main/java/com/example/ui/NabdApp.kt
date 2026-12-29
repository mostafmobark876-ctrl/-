package com.example.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CandlestickChart
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CandlestickChart
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.core.signOutUser
import com.example.data.TradingRepository
import com.example.ui.screens.AiAnalystScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.MarketsScreen
import com.example.ui.screens.PortfolioScreen
import com.example.ui.screens.RiskManagerScreen
import com.example.ui.screens.TradeDetailScreen
import com.example.ui.theme.CrimsonContainer
import com.example.ui.theme.EmeraldBull
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.viewmodel.MarketsUiState
import com.example.ui.viewmodel.TradingViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth

private enum class MainTab(
    val route: String,
    val labelAr: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
) {
    MARKETS("markets", "الأسواق", Icons.Rounded.CandlestickChart, Icons.Outlined.CandlestickChart),
    PORTFOLIO("portfolio", "المحفظة", Icons.Rounded.AccountBalanceWallet, Icons.Outlined.AccountBalanceWallet),
    AI("ai", "الذكاء", Icons.Rounded.AutoAwesome, Icons.Outlined.AutoAwesome),
    RISK("risk", "المخاطر", Icons.Rounded.Shield, Icons.Outlined.Shield),
}

@Composable
fun NabdApp() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
    } else {
        key(user.uid) {
            AuthenticatedTradingShell(
                uid = user.uid,
                displayName = user.displayName ?: "متداول نبض",
            )
        }
    }
}

@Composable
private fun AuthenticatedTradingShell(
    uid: String,
    displayName: String,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: TradingViewModel = viewModel(
        key = uid,
        factory = viewModelFactory {
            initializer {
                TradingViewModel(
                    userId = uid,
                    displayName = displayName,
                    tradingRepo = TradingRepository(context),
                )
            }
        },
    )

    val marketsState by viewModel.marketsState.collectAsStateWithLifecycle()
    val profile by viewModel.profileState.collectAsStateWithLifecycle()
    val positions by viewModel.positionsState.collectAsStateWithLifecycle()
    val savedSignals by viewModel.aiSignalsState.collectAsStateWithLifecycle()
    val ohlcMap by viewModel.ohlcMap.collectAsStateWithLifecycle()
    val ohlcDays by viewModel.ohlcDays.collectAsStateWithLifecycle()
    val ohlcLoading by viewModel.ohlcLoading.collectAsStateWithLifecycle()
    val selectedAssetId by viewModel.selectedAssetId.collectAsStateWithLifecycle()
    val aiSignalState by viewModel.aiSignalState.collectAsStateWithLifecycle()
    val chatMessages by viewModel.chatMessages.collectAsStateWithLifecycle()
    val isChatBusy by viewModel.isChatBusy.collectAsStateWithLifecycle()
    val chatError by viewModel.chatError.collectAsStateWithLifecycle()
    val bannerMessage by viewModel.bannerMessage.collectAsStateWithLifecycle()
    val isSavingTrade by viewModel.isSavingTrade.collectAsStateWithLifecycle()

    val assets = remember(marketsState) {
        (marketsState as? MarketsUiState.Success)?.assets.orEmpty()
    }
    val summary = remember(profile, positions, assets) {
        viewModel.computePortfolioSummary(profile, positions, assets)
    }

    var activeTab by remember { mutableStateOf(MainTab.MARKETS) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(bannerMessage?.id) {
        val msg = bannerMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(
            message = msg.text,
            duration = SnackbarDuration.Short,
        )
        viewModel.dismissBanner()
    }

    val selectedAsset = remember(selectedAssetId, assets) {
        selectedAssetId?.let { id -> assets.firstOrNull { it.id == id } }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg),
    ) {
        val useRail = maxWidth >= 700.dp

        Scaffold(
            containerColor = ObsidianBg,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = {
                SnackbarHost(hostState = snackbarHostState) { data ->
                    val isErr = bannerMessage?.isError == true
                    Snackbar(
                        snackbarData = data,
                        containerColor = if (isErr) CrimsonContainer else EmeraldContainer,
                        contentColor = TextPrimary,
                    )
                }
            },
            bottomBar = {
                if (!useRail && selectedAsset == null) {
                    NavigationBar(containerColor = ObsidianSurface) {
                        MainTab.entries.forEach { tab ->
                            val selected = activeTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { activeTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.labelAr,
                                    )
                                },
                                label = { Text(tab.labelAr) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = EmeraldBull,
                                    selectedTextColor = EmeraldBull,
                                    indicatorColor = EmeraldContainer,
                                    unselectedIconColor = TextMuted,
                                    unselectedTextColor = TextMuted,
                                ),
                                modifier = Modifier.testTag("nav_${tab.route}"),
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (useRail && selectedAsset == null) {
                    NavigationRail(
                        containerColor = ObsidianSurface,
                        modifier = Modifier
                            .fillMaxHeight()
                            .windowInsetsPadding(WindowInsets(0, 0, 0, 0)),
                    ) {
                        MainTab.entries.forEach { tab ->
                            val selected = activeTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { activeTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.labelAr,
                                    )
                                },
                                label = { Text(tab.labelAr) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = EmeraldBull,
                                    selectedTextColor = EmeraldBull,
                                    indicatorColor = EmeraldContainer,
                                    unselectedIconColor = TextMuted,
                                    unselectedTextColor = TextMuted,
                                ),
                                modifier = Modifier.testTag("rail_${tab.route}"),
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    if (selectedAsset != null) {
                        val candles = ohlcMap["${selectedAsset.id}_$ohlcDays"].orEmpty()
                        val atr = viewModel.getCurrentAtr(selectedAsset, ohlcDays)
                        TradeDetailScreen(
                            asset = selectedAsset,
                            candles = candles,
                            ohlcDays = ohlcDays,
                            ohlcLoading = ohlcLoading,
                            profile = profile,
                            summary = summary,
                            atrValue = atr,
                            aiSignalState = aiSignalState,
                            isSavingTrade = isSavingTrade,
                            onChangeDays = { viewModel.setOhlcDays(it) },
                            onAnalyzeWithAi = { viewModel.analyzeAssetWithAi(selectedAsset) },
                            onExecuteTrade = { side, qty, sl, tp, riskUsd, riskPct, rr, notes ->
                                viewModel.openTrade(
                                    asset = selectedAsset,
                                    side = side,
                                    quantity = qty,
                                    stopLossPrice = sl,
                                    takeProfitPrice = tp,
                                    riskAmountUsd = riskUsd,
                                    riskPctOfEquity = riskPct,
                                    riskRewardRatio = rr,
                                    atrValue = atr,
                                    notes = notes,
                                    onSuccess = {
                                        viewModel.selectAsset(null)
                                        viewModel.clearAiSignalState()
                                        activeTab = MainTab.PORTFOLIO
                                    },
                                )
                            },
                            onBack = {
                                viewModel.selectAsset(null)
                                viewModel.clearAiSignalState()
                            },
                        )
                    } else {
                        when (activeTab) {
                            MainTab.MARKETS -> MarketsScreen(
                                marketsState = marketsState,
                                profile = profile,
                                summary = summary,
                                onRefresh = { viewModel.refreshMarkets(initial = false) },
                                onSelectAsset = { asset -> viewModel.selectAsset(asset.id) },
                                onToggleWatchlist = { id -> viewModel.toggleWatchlist(id) },
                                onOpenRiskManager = { activeTab = MainTab.RISK },
                            )

                            MainTab.PORTFOLIO -> PortfolioScreen(
                                profile = profile,
                                summary = summary,
                                assets = assets,
                                onClosePosition = { pos -> viewModel.closePositionManually(pos) },
                                onUpdateSlTp = { pos, sl, tp ->
                                    viewModel.updateOpenPositionRiskLevels(pos, sl, tp, summary.totalEquity)
                                },
                                onNavigateMarkets = { activeTab = MainTab.MARKETS },
                            )

                            MainTab.AI -> AiAnalystScreen(
                                assets = assets,
                                savedSignals = savedSignals,
                                aiSignalState = aiSignalState,
                                chatMessages = chatMessages,
                                isChatBusy = isChatBusy,
                                chatError = chatError,
                                onAnalyzeAsset = { asset -> viewModel.analyzeAssetWithAi(asset) },
                                onDeleteSignal = { id -> viewModel.deleteSignal(id) },
                                onOpenAsset = { asset -> viewModel.selectAsset(asset.id) },
                                onSendChat = { msg -> viewModel.sendChatMessage(msg) },
                            )

                            MainTab.RISK -> RiskManagerScreen(
                                profile = profile,
                                summary = summary,
                                assets = assets,
                                onSaveRiskSettings = { maxRisk, maxDaily, rr, atrMult, preset ->
                                    viewModel.saveRiskSettings(maxRisk, maxDaily, rr, atrMult, preset)
                                },
                                onResetBalance = { viewModel.resetVirtualBalance() },
                                onSignOut = {
                                    signOutUser(
                                        credentialManager = credentialManager,
                                        scope = scope,
                                    )
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}
