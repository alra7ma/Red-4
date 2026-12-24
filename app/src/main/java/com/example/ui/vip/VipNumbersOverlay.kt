package com.example.ui.vip

import com.example.ui.icons.AppIcons
import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.view.ViewGroup
import android.webkit.ConsoleMessage
import android.webkit.JsResult
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.web.WebResourceBlocker
import com.example.data.web.applyHardenedDefaults
import com.example.data.web.disposeSafely
import com.example.data.web.ensureWebViewCacheDirs
import com.example.model.MonitorTarget
import com.example.vip.AnalyzedNumber
import com.example.vip.VipNumbersViewModel
import com.example.vip.VipTab
import com.example.vip.normalizeVipSourceUrl

@SuppressLint("SetJavaScriptEnabled")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VipNumbersOverlay(
    initialUrl: String,
    counterTitle: String,
    autoStartOnOpen: Boolean,
    launchNonce: Long,
    expectedTargetCount: Long? = null,
    redTargetCount: Long? = null,
    flexTargetCount: Long? = null,
    isEmbeddedTab: Boolean = false,
    onClose: () -> Unit = {},
    onReserveNumber: (number: String, sourceUrl: String) -> Unit = { _, _ -> },
    vipViewModel: VipNumbersViewModel = viewModel(),
) {
    val context = LocalContext.current
    val uiState by vipViewModel.uiState.collectAsStateWithLifecycle()

    var webViewGeneration by remember { mutableIntStateOf(0) }
    val pageHost = remember(uiState.targetUrl) {
        runCatching { Uri.parse(uiState.targetUrl).host?.lowercase() }.getOrNull()
    }
    val starredNumbers = remember(uiState.vaultEntries) {
        uiState.vaultEntries.map { it.number }.toSet()
    }
    val toggleStar: (AnalyzedNumber) -> Unit = remember(vipViewModel) {
        { item ->
            vipViewModel.toggleVaultItem(item)
        }
    }

    val webViewAliveRef = remember(webViewGeneration) { java.util.concurrent.atomic.AtomicBoolean(true) }

    val backgroundWebView = remember(context, webViewGeneration) {
        createVipBackgroundWebView(
            context = context,
            vipViewModel = vipViewModel,
            webViewAliveRef = webViewAliveRef,
            pageHostProvider = { pageHost },
            onRenderProcessRecovered = {
                if (webViewGeneration < 3) {
                    webViewGeneration += 1
                }
            },
        )
    }

    DisposableEffect(backgroundWebView) {
        webViewAliveRef.set(true)
        vipViewModel.attachWebView(backgroundWebView)
        onDispose {
            webViewAliveRef.set(false)
            vipViewModel.detachWebView(backgroundWebView)
            backgroundWebView.disposeSafely(jsInterfaceNames = listOf("VipExtractorBridge"))
        }
    }

    LaunchedEffect(launchNonce, initialUrl) {
        val normalizedInitial = normalizeVipSourceUrl(initialUrl)
        val resolvedTarget = when (normalizedInitial) {
            MonitorTarget.RED_URL -> redTargetCount ?: expectedTargetCount
            MonitorTarget.FLEX_URL -> flexTargetCount ?: expectedTargetCount
            else -> expectedTargetCount
        }
        if (launchNonce > 0L && normalizeVipSourceUrl(uiState.targetUrl) == normalizedInitial) {
            vipViewModel.prepareLaunchIfNeeded(
                launchNonce = launchNonce,
                initialUrl = normalizedInitial,
                autoStartOnOpen = autoStartOnOpen,
                targetCount = resolvedTarget,
            )
        } else if (normalizeVipSourceUrl(uiState.targetUrl) != normalizedInitial) {
            vipViewModel.prepareLaunch(
                initialUrl = normalizedInitial,
                autoStartOnOpen = autoStartOnOpen,
                targetCount = resolvedTarget,
            )
        } else {
            vipViewModel.prepareLaunchIfNeeded(
                launchNonce = launchNonce,
                initialUrl = normalizedInitial,
                autoStartOnOpen = autoStartOnOpen,
                targetCount = resolvedTarget,
            )
        }
    }

    LaunchedEffect(expectedTargetCount, redTargetCount, flexTargetCount, uiState.targetUrl) {
        val resolvedTarget = when (uiState.targetUrl) {
            MonitorTarget.RED_URL -> redTargetCount ?: expectedTargetCount
            MonitorTarget.FLEX_URL -> flexTargetCount ?: expectedTargetCount
            else -> expectedTargetCount
        }
        vipViewModel.updateExpectedTargetCount(resolvedTarget)
    }

    LaunchedEffect(uiState.targetUrl, uiState.webReloadToken, webViewGeneration) {
        if (uiState.targetUrl.startsWith("https://")) {
            backgroundWebView.onResume()
            backgroundWebView.loadUrl(uiState.targetUrl)
        }
    }

    BackHandler(enabled = !isEmbeddedTab || uiState.activeTab != VipTab.EXTRACT) {
        if (uiState.activeTab != VipTab.EXTRACT) {
            vipViewModel.setActiveTab(VipTab.EXTRACT)
        } else {
            onClose()
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = !isEmbeddedTab && maxWidth >= 680.dp
        val vaultBadge = uiState.vaultEntries.size

        Scaffold(
            modifier = Modifier
                .fillMaxSize()
                .testTag("vip_numbers_overlay_screen"),
            contentWindowInsets = if (isEmbeddedTab) WindowInsets(0.dp) else WindowInsets.safeDrawing,
            topBar = {
                if (isEmbeddedTab) {
                    VipEmbeddedTopHeader(
                        activeTab = uiState.activeTab,
                        vaultBadge = vaultBadge,
                        onSelectTab = vipViewModel::setActiveTab,
                    )
                } else {
                    val resolvedTitle = when (uiState.targetUrl) {
                        MonitorTarget.FLEX_URL -> "فودافون فليكس"
                        MonitorTarget.RED_URL -> "فودافون ريد"
                        else -> counterTitle
                    }
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 1.dp,
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            CenterAlignedTopAppBar(
                                title = {
                                    Text(
                                        text = resolvedTitle,
                                        fontWeight = FontWeight.Bold,
                                        style = MaterialTheme.typography.titleMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                },
                                navigationIcon = {
                                    IconButton(
                                        onClick = onClose,
                                        modifier = Modifier.testTag("vip_close_button"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                            contentDescription = "رجوع",
                                        )
                                    }
                                },
                                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                                    containerColor = MaterialTheme.colorScheme.surface,
                                ),
                            )
                            HorizontalDivider(
                                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f),
                            )
                        }
                    }
                }
            },
            bottomBar = {
                if (!isEmbeddedTab && !useRail) {
                    NavigationBar(tonalElevation = 2.dp) {
                        VipTab.entries.forEach { tab ->
                            val badgeCount = when (tab) {
                                VipTab.VAULT -> vaultBadge
                                else -> 0
                            }
                            NavigationBarItem(
                                selected = uiState.activeTab == tab,
                                onClick = { vipViewModel.setActiveTab(tab) },
                                icon = {
                                    if (badgeCount > 0) {
                                        BadgedBox(
                                            badge = {
                                                Badge {
                                                    Text(text = if (badgeCount > 999) "999+" else badgeCount.toString())
                                                }
                                            },
                                        ) {
                                            Icon(
                                                imageVector = tab.iconVector(),
                                                contentDescription = tab.arabicTitle,
                                            )
                                        }
                                    } else {
                                        Icon(
                                            imageVector = tab.iconVector(),
                                            contentDescription = tab.arabicTitle,
                                        )
                                    }
                                },
                                label = {
                                    Text(
                                        text = tab.arabicTitle,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                },
                                modifier = Modifier.testTag("vip_tab_${tab.name}"),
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
                if (!isEmbeddedTab && useRail) {
                    NavigationRail(modifier = Modifier.fillMaxHeight()) {
                        VipTab.entries.forEach { tab ->
                            val badgeCount = when (tab) {
                                VipTab.VAULT -> vaultBadge
                                else -> 0
                            }
                            NavigationRailItem(
                                selected = uiState.activeTab == tab,
                                onClick = { vipViewModel.setActiveTab(tab) },
                                icon = {
                                    if (badgeCount > 0) {
                                        BadgedBox(
                                            badge = {
                                                Badge {
                                                    Text(text = if (badgeCount > 999) "999+" else badgeCount.toString())
                                                }
                                            },
                                        ) {
                                            Icon(
                                                imageVector = tab.iconVector(),
                                                contentDescription = tab.arabicTitle,
                                            )
                                        }
                                    } else {
                                        Icon(
                                            imageVector = tab.iconVector(),
                                            contentDescription = tab.arabicTitle,
                                        )
                                    }
                                },
                                label = { Text(tab.arabicTitle, maxLines = 1) },
                                modifier = Modifier.testTag("vip_tab_${tab.name}"),
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    // Keep active WebView non-zero opacity behind opaque UI so Chromium runs IntersectionObserver & JS timers at full speed
                    key(webViewGeneration) {
                        AndroidView(
                            factory = { backgroundWebView },
                            modifier = Modifier
                                .fillMaxSize()
                                .alpha(0.01f),
                        )
                    }

                    Surface(
                        modifier = Modifier.fillMaxSize(),
                        color = MaterialTheme.colorScheme.background,
                    ) {
                        key(normalizeVipSourceUrl(uiState.targetUrl)) {
                            AnimatedContent(
                                targetState = uiState.activeTab,
                                transitionSpec = {
                                    fadeIn(tween(60)) togetherWith fadeOut(tween(45))
                                },
                                label = "vip_tab_transition",
                            ) { current ->
                                when (current) {
                                    VipTab.EXTRACT -> ExtractTabScreen(
                                        uiState = uiState,
                                        viewModel = vipViewModel,
                                    )

                                    VipTab.REGISTRY -> RegistryTabScreen(
                                        analysisResult = uiState.analysisResult,
                                        newlyArrivedNumbers = uiState.newlyArrivedNumbers,
                                        baselineRunTimestampMs = uiState.baselineRunTimestampMs,
                                        baselineRunTitle = uiState.baselineRunTitle,
                                        isFirstRunAfterIncrease = uiState.isActiveRunFirstAfterIncrease,
                                        allAddedAfterIncreaseNumbers = uiState.allAddedAfterIncreaseNumbers,
                                        previousRunHasAllUnique = uiState.previousRunForDiffHasAllUnique,
                                        starredNumbers = starredNumbers,
                                        onToggleStar = toggleStar,
                                        onAddAllToVault = { items ->
                                            vipViewModel.addAllAcceptedToVault(items)
                                        },
                                        onReserveNumber = { number ->
                                            onReserveNumber(number, uiState.targetUrl)
                                        },
                                        onCopied = {},
                                    )

                                    VipTab.FAMILIES -> FamiliesTabScreen(
                                        analysisResult = uiState.analysisResult,
                                        newlyArrivedNumbers = uiState.newlyArrivedNumbers,
                                        starredNumbers = starredNumbers,
                                        onToggleStar = toggleStar,
                                        onReserveNumber = { number ->
                                            onReserveNumber(number, uiState.targetUrl)
                                        },
                                        onCopied = {},
                                    )

                                    VipTab.STATS -> StatsTabScreen(
                                        analysisResult = uiState.analysisResult,
                                        newlyArrivedNumbers = uiState.newlyArrivedNumbers,
                                        starredNumbers = starredNumbers,
                                        onToggleStar = toggleStar,
                                        onReserveNumber = { number ->
                                            onReserveNumber(number, uiState.targetUrl)
                                        },
                                        onCopiedReport = {},
                                    )

                                    VipTab.VAULT -> VaultTabScreen(
                                        vaultEntries = uiState.vaultEntries,
                                        analysisResult = uiState.analysisResult,
                                        onUpdateNote = vipViewModel::updateVaultNote,
                                        onRemoveEntry = { number ->
                                            vipViewModel.removeFromVault(number)
                                        },
                                        onClearVault = vipViewModel::clearVault,
                                        onReserveNumber = { number, sourceUrl ->
                                            onReserveNumber(number, sourceUrl)
                                        },
                                        onCopied = {},
                                    )
                                    }
                                }
                            }
                        }
                    }
                }
        }
    }
}

