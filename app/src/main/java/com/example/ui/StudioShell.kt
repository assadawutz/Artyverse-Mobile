package com.example.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Api
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Http
import androidx.compose.material.icons.filled.OfflinePin
import androidx.compose.material.icons.filled.PictureInPictureAlt
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SnippetFolder
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material.icons.filled.Workspaces
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.StudioBackdropMode
import com.example.data.StudioOverlay
import com.example.data.StudioTab
import com.example.engine.CollabMode
import com.example.ui.components.ChatPanel
import com.example.ui.components.CodeEditorPanel
import com.example.ui.components.FloatingAiAssistantOverlay
import com.example.ui.components.GlassToastOverlay
import com.example.ui.components.GitPanel
import com.example.ui.components.HeadlessJsTestHost
import com.example.ui.components.InspectPanel
import com.example.ui.components.PreviewPanel
import com.example.ui.components.SandboxWebView
import com.example.ui.components.StudioOverlayHost
import com.example.ui.components.TestsPanel
import com.example.ui.theme.ArtyAuroraBrush
import com.example.ui.theme.ArtyBg
import com.example.ui.theme.ArtyCyan
import com.example.ui.theme.ArtyError
import com.example.ui.theme.ArtyGlass
import com.example.ui.theme.ArtyGlassBorder
import com.example.ui.theme.ArtyGold
import com.example.ui.theme.ArtyHairline
import com.example.ui.theme.ArtyHairlineBright
import com.example.ui.theme.ArtyLime
import com.example.ui.theme.ArtyMuted
import com.example.ui.theme.ArtySuccess
import com.example.ui.theme.ArtySurface
import com.example.ui.theme.ArtySurfaceAlt
import com.example.ui.theme.ArtyText
import com.example.ui.theme.ArtyViolet
import com.example.ui.theme.ArtyWarn
import com.example.ui.theme.JetBrainsMono

@Composable
fun StudioShell(
    viewModel: StudioViewModel,
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val collabState by viewModel.collabState.collectAsStateWithLifecycle()
    val floatingAiState by viewModel.floatingAiState.collectAsStateWithLifecycle()

    val restoreLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.restoreWorkspaceFromJsonUri(uri)
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = ArtyBg,
        contentWindowInsets = WindowInsets(0, 0, 0, 0)
    ) { _ ->
        val scrimAlpha by animateFloatAsState(
            targetValue = state.backdropMode.scrimAlpha,
            animationSpec = tween(320),
            label = "scrim_alpha"
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(ArtyBg)
                .statusBarsPadding()
                .imePadding()
        ) {
            // Full-bleed Ambient Cosmic Aurora Artwork (user-attached asset)
            Image(
                painter = painterResource(id = R.drawable.artyverse_cosmic_bg),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            // Dynamic Deep Sapphire Readability Scrim
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color(0xFF060914).copy(alpha = (scrimAlpha + 0.08f).coerceAtMost(0.98f)),
                                Color(0xFF050811).copy(alpha = scrimAlpha),
                                Color(0xFF04060D).copy(alpha = (scrimAlpha + 0.12f).coerceAtMost(0.99f))
                            )
                        )
                    )
            )

            // Dynamic Ambient Aura Horizon Light Beam (syncs with Floating AI Aura Preset)
            val aura = floatingAiState.auraPreset
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (state.isStreaming) 3.dp else 2.dp)
                    .background(aura.linearBrush())
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (state.isStreaming) 72.dp else 44.dp)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                aura.primary.copy(alpha = if (state.isStreaming) 0.24f else 0.11f),
                                aura.secondary.copy(alpha = if (state.isStreaming) 0.10f else 0.04f),
                                Color.Transparent
                            )
                        )
                    )
            )

            Column(modifier = Modifier.fillMaxSize()) {
                // Top Frosted Aurora Command Header
                StudioTopBar(
                    projectName = state.project.name,
                    testFailCount = state.testSummary.failedCount,
                    testPassCount = state.testSummary.passedCount,
                    testTotalCount = state.testSummary.totalCount,
                    usingFallback = state.usingDbFallback,
                    auraPrimary = aura.primary,
                    auraSecondary = aura.secondary,
                    onOpenProjects = { viewModel.setOverlay(StudioOverlay.PROJECTS) },
                    onGlobalSearch = { viewModel.setOverlay(StudioOverlay.GLOBAL_SEARCH) },
                    onCommandPalette = { viewModel.setOverlay(StudioOverlay.COMMAND_PALETTE) },
                    onOpenExport = { viewModel.setOverlay(StudioOverlay.EXPORT) },
                    onOpenSettings = { viewModel.setOverlay(StudioOverlay.SETTINGS) }
                )

                // Interactive Aurora Micro-Pills Telemetry Strip
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val healthColor = when {
                        state.healthReport.score >= 85 -> ArtySuccess
                        state.healthReport.score >= 65 -> ArtyWarn
                        else -> ArtyError
                    }
                    TelemetryMicroPill(
                        label = when {
                            !floatingAiState.serviceEnabled -> "ASTRA OFF"
                            state.isStreaming -> "STREAMING"
                            floatingAiState.isEdgeDocked -> "EDGE DOCK"
                            else -> "ASTRA ON"
                        },
                        icon = Icons.Filled.AutoAwesome,
                        accent = if (floatingAiState.serviceEnabled) aura.primary else ArtyMuted,
                        onClick = {
                            if (!floatingAiState.serviceEnabled) {
                                viewModel.setFloatingAiEnabled(true)
                            } else if (floatingAiState.isEdgeDocked) {
                                viewModel.toggleFloatingAiEdgeDock()
                            } else {
                                viewModel.toggleFloatingAi()
                            }
                        },
                        testTag = "pill_floating_service"
                    )
                    TelemetryMicroPill(
                        label = "AURA ${aura.label}",
                        icon = Icons.Filled.Wallpaper,
                        accent = aura.secondary,
                        onClick = viewModel::cycleFloatingAiAura,
                        testTag = "pill_aura_preset"
                    )
                    TelemetryMicroPill(
                        label = "SCORE ${state.healthReport.score}",
                        icon = Icons.Filled.Analytics,
                        accent = healthColor,
                        onClick = { viewModel.setOverlay(StudioOverlay.METRICS) },
                        testTag = "pill_health_metrics"
                    )
                    TelemetryMicroPill(
                        label = "SNIPPETS",
                        icon = Icons.Filled.SnippetFolder,
                        accent = ArtyViolet,
                        onClick = { viewModel.setOverlay(StudioOverlay.SNIPPETS) },
                        testTag = "pill_snippets"
                    )
                    TelemetryMicroPill(
                        label = state.backdropMode.label,
                        icon = Icons.Filled.Wallpaper,
                        accent = if (state.backdropMode == StudioBackdropMode.AURORA_GLASS) ArtyViolet else ArtyMuted,
                        onClick = viewModel::cycleBackdropMode,
                        testTag = "pill_backdrop_mode"
                    )
                    TelemetryMicroPill(
                        label = if (collabState.peers.isNotEmpty()) "COLLAB ${collabState.peers.size}" else "COLLAB",
                        icon = Icons.Filled.Group,
                        accent = when (collabState.mode) {
                            CollabMode.LIVE_WEBSOCKET -> ArtySuccess
                            CollabMode.SIMULATED_PEERS -> ArtyWarn
                            else -> ArtyCyan
                        },
                        onClick = { viewModel.setOverlay(StudioOverlay.COLLAB) },
                        testTag = "pill_collab"
                    )
                    TelemetryMicroPill(
                        label = "NET:${state.networkRequests.size}",
                        icon = Icons.Filled.Http,
                        accent = ArtyCyan,
                        onClick = viewModel::openNetworkRecorder
                    )
                    TelemetryMicroPill(
                        label = "CACHE ${state.cacheStatus.cachedCount}/${state.cacheStatus.totalCount}",
                        icon = Icons.Filled.OfflinePin,
                        accent = if (state.cacheStatus.isFullyCached) ArtySuccess else ArtyGold,
                        onClick = { viewModel.prefetchSandboxCache(true) }
                    )
                    TelemetryMicroPill(
                        label = if (state.autoFixLoopEnabled) "AUTO-FIX ON" else "AUTO-FIX",
                        icon = Icons.Filled.AutoFixHigh,
                        accent = if (state.autoFixLoopEnabled) ArtyLime else ArtyMuted,
                        onClick = viewModel::toggleAutoFixLoop
                    )
                    TelemetryMicroPill(
                        label = (if (state.usingDbFallback) "MEM" else "ROOM:v4") + " · ${state.files.size}F",
                        icon = null,
                        accent = ArtyMuted,
                        onClick = { viewModel.setOverlay(StudioOverlay.PROJECTS) }
                    )
                }

                // Adaptive Workspace Body
                BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    val isDesktop = maxWidth >= 1024.dp
                    if (isDesktop) {
                        DesktopThreeColumnWorkspace(
                            state = state,
                            collabState = collabState,
                            viewModel = viewModel
                        )
                    } else {
                        MobilePortraitWorkspace(
                            state = state,
                            collabState = collabState,
                            auraPrimary = aura.primary,
                            auraSecondary = aura.secondary,
                            auraTertiary = aura.tertiary,
                            viewModel = viewModel
                        )
                    }

                    // Collapsible Floating Liquid Glass PiP Live Preview Peek (bottom-start so never collides with AI Orb)
                    if (!isDesktop && state.activeTab != StudioTab.PREVIEW) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(start = 10.dp, bottom = 84.dp)
                        ) {
                            Column(horizontalAlignment = Alignment.Start) {
                                AnimatedVisibility(visible = state.showPipPeek) {
                                    Column(
                                        modifier = Modifier
                                            .width(210.dp)
                                            .height(270.dp)
                                            .shadow(20.dp, RoundedCornerShape(14.dp))
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(ArtyGlass)
                                            .border(1.dp, ArtyCyan.copy(alpha = 0.7f), RoundedCornerShape(14.dp))
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .background(ArtySurface)
                                                .padding(horizontal = 8.dp, vertical = 2.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text("LIVE PEEK", style = MaterialTheme.typography.labelSmall, color = ArtyCyan)
                                            IconButton(onClick = { viewModel.togglePipPeek() }) {
                                                Icon(Icons.Filled.Close, "Close PiP peek", tint = ArtyMuted, modifier = Modifier.size(14.dp))
                                            }
                                        }
                                        SandboxWebView(
                                            htmlContent = state.sandboxHtml,
                                            versionKey = state.sandboxVersion,
                                            offlineCacheEnabled = state.offlineCacheEnabled,
                                            onBridgeMessage = viewModel::onWebViewBridgeMessage,
                                            runtimeCache = viewModel.sandboxRuntimeCache,
                                            modifier = Modifier.weight(1f).fillMaxWidth()
                                        )
                                    }
                                }
                                if (!state.showPipPeek) {
                                    Surface(
                                        color = ArtyGlass,
                                        shape = RoundedCornerShape(20.dp),
                                        border = BorderStroke(1.dp, ArtyCyan.copy(alpha = 0.65f)),
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("pip_peek_toggle")
                                            .clickable { viewModel.togglePipPeek() }
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(Icons.Filled.PictureInPictureAlt, "Live preview peek", tint = ArtyCyan, modifier = Modifier.size(14.dp))
                                            Spacer(Modifier.width(5.dp))
                                            Text("PEEK", style = MaterialTheme.typography.labelSmall, color = ArtyCyan)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Floating AI Service (Snap-to-Edge + Waveform Pulse Ring + Lighting Aura Gradient)
            FloatingAiAssistantOverlay(
                state = state,
                serviceState = floatingAiState,
                onToggleExpanded = viewModel::toggleFloatingAi,
                onSetServiceEnabled = viewModel::setFloatingAiEnabled,
                onUpdateOrbPosition = viewModel.floatingAiService::updateOrbPosition,
                onToggleSnapToEdge = viewModel.floatingAiService::toggleSnapToEdge,
                onSetEdgeDocked = { docked ->
                    viewModel.floatingAiService.setEdgeDocked(docked)
                    if (docked) viewModel.showToast("DOCKED TO ${viewModel.floatingAiState.value.snappedEdge.label} EDGE")
                },
                onSetDockTab = viewModel::setFloatingAiDockTab,
                onSetAuraPreset = viewModel::setFloatingAiAura,
                onSetAuraIntensity = viewModel.floatingAiService::setAuraIntensity,
                onToggleWaveform = viewModel.floatingAiService::toggleWaveform,
                onToggleAuraGlow = viewModel.floatingAiService::toggleAuraGlow,
                onSetPersona = viewModel::setFloatingAiPersona,
                onClearHistory = viewModel.floatingAiService::clearHistory,
                onSelectFile = { path ->
                    viewModel.selectFile(path)
                    viewModel.selectTab(StudioTab.CODE)
                },
                onSendPrompt = viewModel::sendPrompt,
                onCancelStream = viewModel::cancelStreaming,
                onToggleAutoFix = viewModel::toggleAutoFixLoop,
                onOpenFullChat = {
                    viewModel.setFloatingAiExpanded(false)
                    viewModel.selectTab(StudioTab.CHAT)
                },
                onOpenMetrics = {
                    viewModel.setFloatingAiExpanded(false)
                    viewModel.setOverlay(StudioOverlay.METRICS)
                },
                onApplyPatch = viewModel::applyPatch,
                onFixLatestIssue = viewModel::fixLatestIssueWithAssistant,
                modifier = Modifier.navigationBarsPadding()
            )

            // Invisible Headless Chromium Host for real JS runtime & React mount tests
            HeadlessJsTestHost(
                runToken = state.jsTestRunToken,
                harnessHtml = state.jsTestHarnessHtml,
                runtimeCache = viewModel.sandboxRuntimeCache,
                onResults = viewModel::onHeadlessJsTestResults,
                modifier = Modifier.align(Alignment.BottomStart)
            )

            // Liquid Glass Toast Overlay
            GlassToastOverlay(
                toast = state.toast,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 66.dp)
            )

            // Floating Glass Modals (Projects, Metrics, Snippets, Global Search, Command Palette, Settings, Collab, Export, Diff, New File)
            StudioOverlayHost(
                state = state,
                collabState = collabState,
                onDismiss = { viewModel.setOverlay(StudioOverlay.NONE) },
                onSelectTab = viewModel::selectTab,
                onSetViewport = viewModel::setViewport,
                onClearConsole = viewModel::clearConsole,
                onRunTests = { viewModel.runAutomatedTests(true) },
                onOpenOverlay = viewModel::setOverlay,
                onCreateFile = { path -> viewModel.createFile(path) },
                onSaveSecrets = viewModel::saveSecrets,
                onClearSecrets = viewModel::clearAllSecrets,
                onConnectCollab = viewModel::connectCollabRelay,
                onStartCollabSim = viewModel::startCollabSimulation,
                onDisconnectCollab = viewModel::disconnectCollab,
                onExportHtml = viewModel::exportStandaloneHtml,
                onExportZip = viewModel::exportProjectZip,
                onExportJson = viewModel::exportWorkspaceJson,
                onTriggerJsonRestore = {
                    restoreLauncher.launch(arrayOf("application/json", "text/*"))
                },
                onResetSeed = viewModel::resetWorkspaceToSeed,
                onSwitchProject = viewModel::switchProject,
                onCreateProject = viewModel::createProject,
                onRenameProject = viewModel::renameProject,
                onDeleteProject = viewModel::deleteProject,
                onOpenNetworkRecorder = viewModel::openNetworkRecorder,
                onPrefetchCache = { viewModel.prefetchSandboxCache(true) },
                onToggleAutoFixLoop = viewModel::toggleAutoFixLoop,
                onClearNetwork = viewModel::clearNetworkRequests,
                onSetBackdropMode = viewModel::setBackdropMode,
                onCycleBackdropMode = viewModel::cycleBackdropMode,
                onToggleFloatingAi = viewModel::toggleFloatingAi,
                onCycleAura = viewModel::cycleFloatingAiAura,
                onToggleEdgeDock = viewModel::toggleFloatingAiEdgeDock,
                onToggleFloatingAiService = {
                    viewModel.setFloatingAiEnabled(!floatingAiState.serviceEnabled)
                },
                onGlobalSearchChange = viewModel::updateGlobalSearch,
                onJumpToFile = viewModel::jumpToSearchHit,
                onInsertSnippet = viewModel::insertSnippet,
                onFixIssueWithAi = viewModel::fixErrorWithAi
            )
        }
    }
}

@Composable
private fun TelemetryMicroPill(
    label: String,
    icon: ImageVector?,
    accent: Color,
    onClick: () -> Unit,
    testTag: String? = null
) {
    Surface(
        color = ArtySurface.copy(alpha = 0.88f),
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.42f)),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (icon != null) {
                Icon(icon, null, tint = accent, modifier = Modifier.size(12.dp))
            }
            Text(
                text = label,
                fontFamily = JetBrainsMono,
                fontSize = 9.sp,
                fontWeight = FontWeight.SemiBold,
                color = accent,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun StudioTopBar(
    projectName: String,
    testFailCount: Int,
    testPassCount: Int,
    testTotalCount: Int,
    usingFallback: Boolean,
    auraPrimary: Color,
    auraSecondary: Color,
    onOpenProjects: () -> Unit,
    onGlobalSearch: () -> Unit,
    onCommandPalette: () -> Unit,
    onOpenExport: () -> Unit,
    onOpenSettings: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 4.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(ArtyGlass)
            .border(
                width = 1.dp,
                brush = Brush.horizontalGradient(
                    listOf(
                        auraPrimary.copy(alpha = 0.55f),
                        ArtyGlassBorder,
                        auraSecondary.copy(alpha = 0.45f)
                    )
                ),
                shape = RoundedCornerShape(18.dp)
            )
            .padding(start = 10.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .weight(1f)
                .minimumInteractiveComponentSize()
                .testTag("header_projects_button")
                .clickable(onClick = onOpenProjects)
        ) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(ArtyAuroraBrush)
            )
            Spacer(Modifier.width(8.dp))
            Column {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = projectName.take(16),
                        fontFamily = JetBrainsMono,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        color = ArtyText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Icon(Icons.Filled.Workspaces, "Switch workspace", tint = ArtyCyan, modifier = Modifier.size(12.dp))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (testTotalCount > 0) {
                        Text(
                            text = "TESTS $testPassCount/$testTotalCount",
                            fontFamily = JetBrainsMono,
                            fontSize = 9.sp,
                            color = if (testFailCount > 0) ArtyError else ArtySuccess
                        )
                    }
                    if (usingFallback) {
                        Text("MEM", fontFamily = JetBrainsMono, fontSize = 9.sp, color = ArtyWarn)
                    }
                }
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onGlobalSearch, modifier = Modifier.testTag("header_search_button")) {
                Icon(Icons.Filled.Search, contentDescription = "Global search", tint = ArtyCyan, modifier = Modifier.size(18.dp))
            }
            IconButton(onClick = onCommandPalette, modifier = Modifier.testTag("command_palette_button")) {
                Icon(Icons.Filled.Terminal, contentDescription = "Command palette", tint = ArtyLime, modifier = Modifier.size(18.dp))
            }
            IconButton(onClick = onOpenExport, modifier = Modifier.testTag("header_export_button")) {
                Icon(Icons.Filled.Download, contentDescription = "Export and backup", tint = ArtyCyan, modifier = Modifier.size(18.dp))
            }
            IconButton(onClick = onOpenSettings, modifier = Modifier.testTag("header_settings_button")) {
                Icon(Icons.Filled.Settings, contentDescription = "Settings and theme", tint = ArtyMuted, modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
private fun MobilePortraitWorkspace(
    state: StudioUiState,
    collabState: com.example.engine.CollabState,
    auraPrimary: Color,
    auraSecondary: Color,
    auraTertiary: Color,
    viewModel: StudioViewModel
) {
    Column(modifier = Modifier.fillMaxSize()) {
        // Active Pane
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when (state.activeTab) {
                StudioTab.CHAT -> ChatPanel(
                    state = state,
                    onSendPrompt = viewModel::sendPrompt,
                    onCancelStream = viewModel::cancelStreaming,
                    onRetryLast = viewModel::retryLastPrompt,
                    onClearChat = viewModel::clearChatHistory,
                    onSwitchModel = viewModel::setSelectedModel,
                    onSwitchProvider = viewModel::setAiProvider,
                    onApplyPatch = viewModel::applyPatch,
                    onRevertPatch = viewModel::revertPatch,
                    onViewDiff = viewModel::openDiffViewer,
                    onRestoreSnapshot = viewModel::restoreSnapshot,
                    onToggleAutoFixLoop = viewModel::toggleAutoFixLoop,
                    onStopAutoFixLoop = viewModel::stopAutoFixLoop
                )
                StudioTab.CODE -> CodeEditorPanel(
                    state = state,
                    collabState = collabState,
                    onSelectFile = viewModel::selectFile,
                    onTextChange = viewModel::onEditorTextChanged,
                    onSaveFile = viewModel::saveActiveFile,
                    onOpenNewFile = { viewModel.setOverlay(StudioOverlay.NEW_FILE) },
                    onDeleteFile = viewModel::deleteFile,
                    onOpenCollab = { viewModel.setOverlay(StudioOverlay.COLLAB) }
                )
                StudioTab.PREVIEW -> PreviewPanel(
                    state = state,
                    onSelectViewport = viewModel::setViewport,
                    onToggleFlip = viewModel::toggleLandscapeFlip,
                    onReload = viewModel::reloadSandbox,
                    onOpenExternal = viewModel::openPreviewInExternalBrowser,
                    onToggleOfflineCache = viewModel::toggleOfflineCache,
                    onBridgeMessage = viewModel::onWebViewBridgeMessage,
                    onConsoleFilter = viewModel::setConsoleFilter,
                    onClearConsole = viewModel::clearConsole,
                    onFixErrorWithAi = viewModel::fixErrorWithAi,
                    runtimeCache = viewModel.sandboxRuntimeCache,
                    onPrefetchCache = { viewModel.prefetchSandboxCache(true) },
                    onOpenNetworkRecorder = viewModel::openNetworkRecorder
                )
                StudioTab.INSPECT -> InspectPanel(
                    state = state,
                    onSelectRoute = viewModel::selectRoute,
                    onToggleAuth = viewModel::toggleInspectAuth,
                    onUpdateBearer = viewModel::updateInspectBearer,
                    onUpdatePayload = viewModel::updateInspectPayload,
                    onExecuteRoute = viewModel::executeSelectedRoute,
                    onResetMockDb = viewModel::resetMockDb,
                    onSetSubTab = viewModel::setInspectSubTab,
                    onReplayRequest = viewModel::replayNetworkRequest,
                    onConvertToSpec = viewModel::convertNetworkToSpec,
                    onClearNetwork = viewModel::clearNetworkRequests
                )
                StudioTab.TESTS -> TestsPanel(
                    state = state,
                    onRunAll = { viewModel.runAutomatedTests(true) },
                    onSetFilter = viewModel::setTestFilter,
                    onToggleAutoRun = viewModel::toggleAutoRunTests,
                    onCreateSpec = viewModel::createStarterSpecFile,
                    onGenerateAiTests = viewModel::generateAiTestSuite,
                    onFixFailureWithAi = viewModel::fixErrorWithAi,
                    onJumpToFile = { path ->
                        viewModel.selectFile(path)
                        viewModel.selectTab(StudioTab.CODE)
                    },
                    onToggleAutoFixLoop = viewModel::toggleAutoFixLoop
                )
                StudioTab.GIT -> GitPanel(
                    state = state,
                    onUpdateConfig = viewModel::updateGitConfig,
                    onPull = viewModel::pullFromGitHub,
                    onPush = viewModel::pushToGitHub,
                    onCreateBranch = viewModel::createFeatureBranch,
                    onGenerateCommitMsg = viewModel::generateAiCommitMessage,
                    onOpenSettings = { viewModel.setOverlay(StudioOverlay.SETTINGS) }
                )
            }
        }

        // Floating Frosted Glass Pill Navigation Dock
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 10.dp, vertical = 6.dp)
        ) {
            val dockShape = RoundedCornerShape(22.dp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .shadow(20.dp, dockShape)
                    .clip(dockShape)
                    .background(ArtyGlass)
                    .border(
                        width = 1.dp,
                        brush = Brush.horizontalGradient(
                            listOf(
                                auraPrimary.copy(alpha = 0.58f),
                                auraSecondary.copy(alpha = 0.45f),
                                auraTertiary.copy(alpha = 0.45f)
                            )
                        ),
                        shape = dockShape
                    )
                    .padding(horizontal = 4.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                MobileNavItem(StudioTab.CHAT, Icons.Filled.AutoAwesome, state.activeTab == StudioTab.CHAT, 0, auraPrimary) { viewModel.selectTab(StudioTab.CHAT) }
                MobileNavItem(StudioTab.CODE, Icons.Filled.Code, state.activeTab == StudioTab.CODE, collabState.peers.size, auraPrimary) { viewModel.selectTab(StudioTab.CODE) }
                MobileNavItem(StudioTab.PREVIEW, Icons.Filled.PlayArrow, state.activeTab == StudioTab.PREVIEW, state.consoleEntries.count { it.level.name == "ERR" }, auraPrimary) { viewModel.selectTab(StudioTab.PREVIEW) }
                MobileNavItem(StudioTab.INSPECT, Icons.Filled.Api, state.activeTab == StudioTab.INSPECT, 0, auraPrimary) { viewModel.selectTab(StudioTab.INSPECT) }
                MobileNavItem(StudioTab.TESTS, Icons.Filled.Science, state.activeTab == StudioTab.TESTS, state.testSummary.failedCount, auraPrimary) { viewModel.selectTab(StudioTab.TESTS) }
                MobileNavItem(StudioTab.GIT, Icons.Filled.AccountTree, state.activeTab == StudioTab.GIT, 0, auraPrimary) { viewModel.selectTab(StudioTab.GIT) }
            }
        }
    }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.MobileNavItem(
    tab: StudioTab,
    icon: ImageVector,
    selected: Boolean,
    badgeCount: Int,
    auraPrimary: Color,
    onClick: () -> Unit
) {
    val fg = if (selected) auraPrimary else ArtyMuted
    val pillShape = RoundedCornerShape(16.dp)
    Box(
        modifier = Modifier
            .weight(1f)
            .minimumInteractiveComponentSize()
            .clip(pillShape)
            .background(if (selected) auraPrimary.copy(alpha = 0.16f) else Color.Transparent)
            .border(
                width = if (selected) 1.dp else 0.dp,
                color = if (selected) auraPrimary.copy(alpha = 0.58f) else Color.Transparent,
                shape = pillShape
            )
            .testTag("nav_${tab.name}")
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box {
                Icon(icon, contentDescription = tab.label, tint = fg, modifier = Modifier.size(18.dp))
                if (badgeCount > 0) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(if (tab == StudioTab.CODE) ArtyCyan else ArtyError)
                    )
                }
            }
            Spacer(Modifier.height(2.dp))
            Text(
                text = tab.label,
                fontFamily = JetBrainsMono,
                fontSize = 8.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                color = fg,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun DesktopThreeColumnWorkspace(
    state: StudioUiState,
    collabState: com.example.engine.CollabState,
    viewModel: StudioViewModel
) {
    var leftWeight by remember { mutableFloatStateOf(0.30f) }
    var midWeight by remember { mutableFloatStateOf(0.34f) }
    val rightWeight = (1f - leftWeight - midWeight).coerceIn(0.22f, 0.55f)

    BoxWithConstraints(modifier = Modifier.fillMaxSize().navigationBarsPadding()) {
        val totalPx = constraints.maxWidth.toFloat().coerceAtLeast(1f)

        Row(modifier = Modifier.fillMaxSize()) {
            // Column 1: AI Chat / Automated Tests / Git Sync
            Column(modifier = Modifier.weight(leftWeight).fillMaxHeight()) {
                Row(
                    modifier = Modifier.fillMaxWidth().background(ArtySurfaceAlt).border(1.dp, ArtyHairline)
                ) {
                    listOf(StudioTab.CHAT, StudioTab.TESTS, StudioTab.GIT).forEach { mode ->
                        val active = state.desktopLeftMode == mode
                        Surface(
                            color = if (active) ArtySurface else ArtySurfaceAlt,
                            border = BorderStroke(1.dp, if (active) ArtyLime else ArtyHairline),
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .clickable { viewModel.selectDesktopLeftMode(mode) }
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(vertical = 8.dp)) {
                                Text(mode.label, style = MaterialTheme.typography.labelMedium, color = if (active) ArtyLime else ArtyMuted)
                            }
                        }
                    }
                }
                Box(modifier = Modifier.weight(1f)) {
                    when (state.desktopLeftMode) {
                        StudioTab.TESTS -> TestsPanel(
                            state = state,
                            onRunAll = { viewModel.runAutomatedTests(true) },
                            onSetFilter = viewModel::setTestFilter,
                            onToggleAutoRun = viewModel::toggleAutoRunTests,
                            onCreateSpec = viewModel::createStarterSpecFile,
                            onGenerateAiTests = viewModel::generateAiTestSuite,
                            onFixFailureWithAi = viewModel::fixErrorWithAi,
                            onJumpToFile = { viewModel.selectFile(it) },
                            onToggleAutoFixLoop = viewModel::toggleAutoFixLoop
                        )
                        StudioTab.GIT -> GitPanel(
                            state = state,
                            onUpdateConfig = viewModel::updateGitConfig,
                            onPull = viewModel::pullFromGitHub,
                            onPush = viewModel::pushToGitHub,
                            onCreateBranch = viewModel::createFeatureBranch,
                            onGenerateCommitMsg = viewModel::generateAiCommitMessage,
                            onOpenSettings = { viewModel.setOverlay(StudioOverlay.SETTINGS) }
                        )
                        else -> ChatPanel(
                            state = state,
                            onSendPrompt = viewModel::sendPrompt,
                            onCancelStream = viewModel::cancelStreaming,
                            onRetryLast = viewModel::retryLastPrompt,
                            onClearChat = viewModel::clearChatHistory,
                            onSwitchModel = viewModel::setSelectedModel,
                            onSwitchProvider = viewModel::setAiProvider,
                            onApplyPatch = viewModel::applyPatch,
                            onRevertPatch = viewModel::revertPatch,
                            onViewDiff = viewModel::openDiffViewer,
                            onRestoreSnapshot = viewModel::restoreSnapshot,
                            onToggleAutoFixLoop = viewModel::toggleAutoFixLoop,
                            onStopAutoFixLoop = viewModel::stopAutoFixLoop
                        )
                    }
                }
            }

            // Draggable Hairline Split Handle 1
            Box(
                modifier = Modifier
                    .width(6.dp)
                    .fillMaxHeight()
                    .background(ArtyHairline)
                    .pointerInput(Unit) {
                        detectHorizontalDragGestures { change, dragAmount ->
                            change.consume()
                            val delta = dragAmount / totalPx
                            leftWeight = (leftWeight + delta).coerceIn(0.20f, 0.48f)
                        }
                    }
            )

            // Column 2: Virtual FS + Code Editor + Real-time Collaboration Cursors
            Box(modifier = Modifier.weight(midWeight).fillMaxHeight()) {
                CodeEditorPanel(
                    state = state,
                    collabState = collabState,
                    onSelectFile = viewModel::selectFile,
                    onTextChange = viewModel::onEditorTextChanged,
                    onSaveFile = viewModel::saveActiveFile,
                    onOpenNewFile = { viewModel.setOverlay(StudioOverlay.NEW_FILE) },
                    onDeleteFile = viewModel::deleteFile,
                    onOpenCollab = { viewModel.setOverlay(StudioOverlay.COLLAB) }
                )
            }

            // Draggable Hairline Split Handle 2
            Box(
                modifier = Modifier
                    .width(6.dp)
                    .fillMaxHeight()
                    .background(ArtyHairline)
                    .pointerInput(Unit) {
                        detectHorizontalDragGestures { change, dragAmount ->
                            change.consume()
                            val delta = dragAmount / totalPx
                            midWeight = (midWeight + delta).coerceIn(0.22f, 0.50f)
                        }
                    }
            )

            // Column 3: Live Preview + Console / NestJS Inspector
            Column(modifier = Modifier.weight(rightWeight).fillMaxHeight()) {
                Row(
                    modifier = Modifier.fillMaxWidth().background(ArtySurfaceAlt).border(1.dp, ArtyHairline)
                ) {
                    listOf(StudioTab.PREVIEW, StudioTab.INSPECT).forEach { mode ->
                        val active = state.desktopRightMode == mode
                        Surface(
                            color = if (active) ArtySurface else ArtySurfaceAlt,
                            border = BorderStroke(1.dp, if (active) ArtyCyan else ArtyHairline),
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .clickable { viewModel.selectDesktopRightMode(mode) }
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(vertical = 8.dp)) {
                                Text(mode.label, style = MaterialTheme.typography.labelMedium, color = if (active) ArtyCyan else ArtyMuted)
                            }
                        }
                    }
                }
                Box(modifier = Modifier.weight(1f)) {
                    if (state.desktopRightMode == StudioTab.INSPECT) {
                        InspectPanel(
                            state = state,
                            onSelectRoute = viewModel::selectRoute,
                            onToggleAuth = viewModel::toggleInspectAuth,
                            onUpdateBearer = viewModel::updateInspectBearer,
                            onUpdatePayload = viewModel::updateInspectPayload,
                            onExecuteRoute = viewModel::executeSelectedRoute,
                            onResetMockDb = viewModel::resetMockDb,
                            onSetSubTab = viewModel::setInspectSubTab,
                            onReplayRequest = viewModel::replayNetworkRequest,
                            onConvertToSpec = viewModel::convertNetworkToSpec,
                            onClearNetwork = viewModel::clearNetworkRequests
                        )
                    } else {
                        PreviewPanel(
                            state = state,
                            onSelectViewport = viewModel::setViewport,
                            onToggleFlip = viewModel::toggleLandscapeFlip,
                            onReload = viewModel::reloadSandbox,
                            onOpenExternal = viewModel::openPreviewInExternalBrowser,
                            onToggleOfflineCache = viewModel::toggleOfflineCache,
                            onBridgeMessage = viewModel::onWebViewBridgeMessage,
                            onConsoleFilter = viewModel::setConsoleFilter,
                            onClearConsole = viewModel::clearConsole,
                            onFixErrorWithAi = viewModel::fixErrorWithAi,
                            runtimeCache = viewModel.sandboxRuntimeCache,
                            onPrefetchCache = { viewModel.prefetchSandboxCache(true) },
                            onOpenNetworkRecorder = viewModel::openNetworkRecorder
                        )
                    }
                }
            }
        }
    }
}
