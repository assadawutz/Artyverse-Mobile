package com.example.ui.components

import android.content.ClipData
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.BugReport
import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Dock
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.ai.PatchParser
import com.example.data.CodePatch
import com.example.data.ConsoleLevel
import com.example.data.PatchStatus
import com.example.service.FloatingAiOverlayService
import com.example.ui.StudioUiState
import com.example.ui.state.AiPersona
import com.example.ui.state.AuraPreset
import com.example.ui.state.FloatingAiServiceController
import com.example.ui.state.FloatingAiServiceState
import com.example.ui.state.FloatingAiServiceStatus
import com.example.ui.state.FloatingDockTab
import com.example.ui.state.SnapEdge
import com.example.ui.theme.ArtyBg
import com.example.ui.theme.ArtyCyan
import com.example.ui.theme.ArtyError
import com.example.ui.theme.ArtyGlass
import com.example.ui.theme.ArtyGold
import com.example.ui.theme.ArtyHairline
import com.example.ui.theme.ArtyHairlineBright
import com.example.ui.theme.ArtyLime
import com.example.ui.theme.ArtyMuted
import com.example.ui.theme.ArtySuccess
import com.example.ui.theme.ArtySurfaceAlt
import com.example.ui.theme.ArtyText
import com.example.ui.theme.ArtyViolet
import com.example.ui.theme.ArtyWarn
import com.example.ui.theme.JetBrainsMono
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Floating AI Service overlay featuring:
 * - Magnetic snap-to-edge physics (LEFT / RIGHT) with spring recoil & live snap guide beam
 * - Collapsible Edge Peek handle for unobstructed coding
 * - Custom Canvas harmonic Waveform Pulse Ring & expanding sonar ripples
 * - Dynamic multi-stop Lighting Aura Effect Gradient reacting to AI state & Aura presets
 * - 3-tab Ultra-Modern Glass Command Dock (COPILOT | LIVE | SERVICE)
 */
@Composable
fun FloatingAiAssistantOverlay(
    state: StudioUiState,
    serviceState: FloatingAiServiceState,
    onToggleExpanded: () -> Unit,
    onSetServiceEnabled: (Boolean) -> Unit,
    onUpdateOrbPosition: (SnapEdge, Float) -> Unit,
    onToggleSnapToEdge: () -> Unit,
    onSetEdgeDocked: (Boolean) -> Unit,
    onSetDockTab: (FloatingDockTab) -> Unit,
    onSetAuraPreset: (AuraPreset) -> Unit,
    onSetAuraIntensity: (Float) -> Unit,
    onToggleWaveform: () -> Unit,
    onToggleAuraGlow: () -> Unit,
    onSetPersona: (AiPersona) -> Unit,
    onClearHistory: () -> Unit,
    onSelectFile: (String) -> Unit,
    onSendPrompt: (String) -> Unit,
    onCancelStream: () -> Unit,
    onToggleAutoFix: () -> Unit,
    onOpenFullChat: () -> Unit,
    onOpenMetrics: () -> Unit,
    onApplyPatch: (messageId: String, patch: CodePatch) -> Unit,
    onFixLatestIssue: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (!serviceState.serviceEnabled) return

    val haptic = LocalHapticFeedback.current
    val errCount = state.consoleEntries.count { it.level == ConsoleLevel.ERR }
    val failCount = state.testSummary.failedCount
    val alertCount = errCount + failCount

    val latestAssistant = state.messages.lastOrNull { it.role == "assistant" }
    val latestPatches = remember(latestAssistant?.patchesJson) {
        latestAssistant?.let { PatchParser.patchesFromJson(it.patchesJson) }.orEmpty()
    }
    val pendingPatch = latestPatches.firstOrNull { it.status == PatchStatus.PENDING }

    val serviceStatus = FloatingAiServiceController.resolveServiceStatus(
        serviceEnabled = serviceState.serviceEnabled,
        isStreaming = state.isStreaming,
        hasStreamingContent = state.streamingBuffer.isNotBlank(),
        hasPendingPatch = pendingPatch != null,
        alertCount = alertCount
    )

    val aura = serviceState.auraPreset
    val primaryGlow = serviceStatus.statusColor(aura.primary)
    val secondaryGlow = when (serviceStatus) {
        FloatingAiServiceStatus.ALERT -> Color(0xFFFF6B4A)
        FloatingAiServiceStatus.STREAMING -> aura.tertiary
        FloatingAiServiceStatus.THINKING -> ArtyViolet
        else -> aura.secondary
    }

    val infinite = rememberInfiniteTransition(label = "astra_aura_wave")
    val ringRotation by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when (serviceStatus) {
                    FloatingAiServiceStatus.STREAMING -> 1600
                    FloatingAiServiceStatus.THINKING -> 2200
                    FloatingAiServiceStatus.ALERT -> 2800
                    else -> 6800
                },
                easing = LinearEasing
            ),
            repeatMode = RepeatMode.Restart
        ),
        label = "ring_rot"
    )
    val wavePhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = if (state.isStreaming) 950 else if (alertCount > 0) 1400 else 2800,
                easing = LinearEasing
            ),
            repeatMode = RepeatMode.Restart
        ),
        label = "wave_phase"
    )
    val sonarProgress by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = if (state.isStreaming) 1250 else 2400,
                easing = LinearEasing
            ),
            repeatMode = RepeatMode.Restart
        ),
        label = "sonar_pulse"
    )

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val density = LocalDensity.current
        val orbFrameSizeDp = 96.dp // includes breathing waveform & aura halo room
        val orbFramePx = with(density) { orbFrameSizeDp.toPx() }
        val maxW = with(density) { maxWidth.toPx() }
        val maxH = with(density) { maxHeight.toPx() }
        val edgeMarginPx = with(density) { 4.dp.toPx() }
        val minYPx = with(density) { 78.dp.toPx() }
        val maxYPx = (maxH - orbFramePx - with(density) { 80.dp.toPx() }).coerceAtLeast(minYPx)

        var isDragging by remember { mutableStateOf(false) }
        var dragX by remember { mutableFloatStateOf(0f) }
        var dragY by remember { mutableFloatStateOf(0f) }
        var previewEdge by remember { mutableStateOf(serviceState.snappedEdge) }

        val targetX = if (serviceState.snappedEdge == SnapEdge.LEFT) {
            edgeMarginPx
        } else {
            (maxW - orbFramePx - edgeMarginPx).coerceAtLeast(edgeMarginPx)
        }
        val targetY = (minYPx + (maxYPx - minYPx) * serviceState.yFraction).coerceIn(minYPx, maxYPx)

        val animatedX by animateFloatAsState(
            targetValue = if (isDragging) dragX else targetX,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessMediumLow
            ),
            label = "snap_x"
        )
        val animatedY by animateFloatAsState(
            targetValue = if (isDragging) dragY else targetY,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioNoBouncy,
                stiffness = Spring.StiffnessMedium
            ),
            label = "snap_y"
        )

        // Magnetic Snap Edge Guide Beam while dragging
        AnimatedVisibility(
            visible = isDragging && serviceState.snapToEdgeEnabled && !serviceState.isExpanded,
            enter = fadeIn(tween(120)),
            exit = fadeOut(tween(160)),
            modifier = Modifier
                .align(if (previewEdge == SnapEdge.LEFT) Alignment.CenterStart else Alignment.CenterEnd)
                .padding(vertical = 86.dp)
        ) {
            Box(
                modifier = Modifier
                    .width(5.dp)
                    .height(220.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Transparent, aura.primary, aura.tertiary, Color.Transparent)
                        )
                    )
            )
        }

        // Edge Peek Handle (when docked tightly against LEFT or RIGHT screen edge)
        AnimatedVisibility(
            visible = !serviceState.isExpanded && serviceState.isEdgeDocked,
            enter = slideInHorizontally { if (serviceState.snappedEdge == SnapEdge.LEFT) -it else it } + fadeIn(),
            exit = slideOutHorizontally { if (serviceState.snappedEdge == SnapEdge.LEFT) -it else it } + fadeOut(),
            modifier = Modifier
                .offset {
                    val xPos = if (serviceState.snappedEdge == SnapEdge.LEFT) 0 else (maxW - with(density) { 48.dp.toPx() }).roundToInt()
                    val yPos = (targetY + with(density) { 18.dp.toPx() }).roundToInt()
                    IntOffset(xPos, yPos)
                }
        ) {
            val isLeft = serviceState.snappedEdge == SnapEdge.LEFT
            val tabShape = if (isLeft) {
                RoundedCornerShape(topEnd = 18.dp, bottomEnd = 18.dp)
            } else {
                RoundedCornerShape(topStart = 18.dp, bottomStart = 18.dp)
            }
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .width(48.dp)
                    .height(64.dp)
                    .shadow(16.dp, tabShape)
                    .clip(tabShape)
                    .background(ArtyGlass)
                    .border(1.2.dp, aura.linearBrush(), tabShape)
                    .testTag("floating_ai_edge_handle")
                    .clickable {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSetEdgeDocked(false)
                    },
                contentAlignment = Alignment.Center
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    if (!isLeft) {
                        Icon(
                            Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                            contentDescription = "Undock Floating AI",
                            tint = primaryGlow,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    // Breathing Aura Bar
                    Box(
                        modifier = Modifier
                            .width(4.dp)
                            .height((22 + sin(wavePhase) * 8).dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(Brush.verticalGradient(listOf(primaryGlow, secondaryGlow, aura.tertiary)))
                    )
                    if (isLeft) {
                        Icon(
                            Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = "Undock Floating AI",
                            tint = primaryGlow,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
                if (alertCount > 0) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(6.dp)
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(ArtyError)
                    )
                }
            }
        }

        // Draggable Magnetic Floating AI Orb with Waveform Pulse Ring + Lighting Aura Gradient
        AnimatedVisibility(
            visible = !serviceState.isExpanded && !serviceState.isEdgeDocked,
            enter = scaleIn(spring(dampingRatio = Spring.DampingRatioMediumBouncy)) + fadeIn(),
            exit = scaleOut(spring()) + fadeOut(),
            modifier = Modifier
                .offset { IntOffset(animatedX.roundToInt(), animatedY.roundToInt()) }
                .pointerInput(maxW, maxH, serviceState.snapToEdgeEnabled) {
                    detectDragGestures(
                        onDragStart = {
                            isDragging = true
                            dragX = animatedX
                            dragY = animatedY
                            previewEdge = serviceState.snappedEdge
                        },
                        onDragCancel = {
                            isDragging = false
                        },
                        onDragEnd = {
                            val centerX = dragX + orbFramePx / 2f
                            val snapped = if (serviceState.snapToEdgeEnabled) {
                                FloatingAiServiceController.resolveSnapEdge(centerX, maxW)
                            } else {
                                serviceState.snappedEdge
                            }
                            val frac = ((dragY - minYPx) / (maxYPx - minYPx).coerceAtLeast(1f)).coerceIn(0f, 1f)
                            val draggedPastEdge = (dragX < -with(density) { 10.dp.toPx() }) || (dragX + orbFramePx > maxW + with(density) { 10.dp.toPx() })
                            isDragging = false
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onUpdateOrbPosition(snapped, frac)
                            if (draggedPastEdge) {
                                onSetEdgeDocked(true)
                            }
                        },
                        onDrag = { change, dragAmount ->
                            change.consume()
                            dragX = (dragX + dragAmount.x).coerceIn(-with(density) { 24.dp.toPx() }, maxW - orbFramePx + with(density) { 24.dp.toPx() })
                            dragY = (dragY + dragAmount.y).coerceIn(minYPx, maxYPx)
                            previewEdge = FloatingAiServiceController.resolveSnapEdge(dragX + orbFramePx / 2f, maxW)
                        }
                    )
                }
        ) {
            Box(
                modifier = Modifier
                    .size(orbFrameSizeDp)
                    .testTag("floating_ai_orb")
                    .clickable {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onToggleExpanded()
                    },
                contentAlignment = Alignment.Center
            ) {
                // Multi-layer Lighting Aura Gradient + Harmonic Waveform Pulse Ring + Sonar Ripples
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val center = Offset(size.width / 2f, size.height / 2f)
                    val baseOrbRadius = 26.dp.toPx()
                    val intensity = serviceState.auraIntensity

                    // 1. Dynamic Lighting Aura Effect Gradient Halo
                    if (serviceState.auraGlowEnabled) {
                        val pulseBoost = if (state.isStreaming) 0.18f else 0.08f
                        val breathingAlpha = (0.34f + sin(wavePhase) * pulseBoost) * intensity
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    primaryGlow.copy(alpha = breathingAlpha.coerceIn(0f, 0.72f)),
                                    secondaryGlow.copy(alpha = (breathingAlpha * 0.6f).coerceIn(0f, 0.45f)),
                                    aura.tertiary.copy(alpha = (breathingAlpha * 0.25f).coerceIn(0f, 0.22f)),
                                    Color.Transparent
                                ),
                                center = center,
                                radius = size.minDimension * 0.50f
                            ),
                            radius = size.minDimension * 0.50f,
                            center = center
                        )
                    }

                    // 2. Staggered Concentric Sonar Pulse Rings
                    if (serviceState.waveformEnabled) {
                        val isEnergetic = state.isStreaming || alertCount > 0
                        val rippleCount = if (isEnergetic) 2 else 1
                        for (r in 0 until rippleCount) {
                            val p = (sonarProgress + r * 0.5f) % 1f
                            val radius = baseOrbRadius + 4.dp.toPx() + p * 18.dp.toPx()
                            val alpha = (1f - p) * (if (isEnergetic) 0.55f else 0.28f) * intensity
                            drawCircle(
                                color = (if (r == 0) primaryGlow else secondaryGlow).copy(alpha = alpha),
                                radius = radius,
                                center = center,
                                style = Stroke(width = if (isEnergetic) 1.8.dp.toPx() else 1.2.dp.toPx())
                            )
                        }

                        // 3. 36-Bar Radial Harmonic Waveform Pulse Ring
                        val barCount = 36
                        val innerRing = baseOrbRadius + 3.5.dp.toPx()
                        val minLen = 2.dp.toPx()
                        val maxAmp = if (state.isStreaming) 11.dp.toPx() else if (alertCount > 0) 8.dp.toPx() else 5.2.dp.toPx()
                        for (i in 0 until barCount) {
                            val angleRad = (i.toFloat() / barCount) * (2.0 * PI) - PI / 2.0
                            val h1 = sin(angleRad * 3.0 + wavePhase * 2.0).toFloat()
                            val h2 = cos(angleRad * 5.0 - wavePhase).toFloat()
                            val normalized = ((h1 * 0.65f + h2 * 0.35f) + 1f) / 2f
                            val barLen = minLen + normalized * maxAmp * intensity
                            val start = Offset(
                                x = center.x + (cos(angleRad) * innerRing).toFloat(),
                                y = center.y + (sin(angleRad) * innerRing).toFloat()
                            )
                            val end = Offset(
                                x = center.x + (cos(angleRad) * (innerRing + barLen)).toFloat(),
                                y = center.y + (sin(angleRad) * (innerRing + barLen)).toFloat()
                            )
                            val barColor = when {
                                i % 3 == 0 -> primaryGlow
                                i % 3 == 1 -> secondaryGlow
                                else -> aura.tertiary
                            }.copy(alpha = (0.48f + normalized * 0.48f) * intensity)
                            drawLine(
                                color = barColor,
                                start = start,
                                end = end,
                                strokeWidth = 1.9.dp.toPx(),
                                cap = StrokeCap.Round
                            )
                        }
                    }
                }

                // Rotating Sweep-Gradient Aura Ring
                Box(
                    modifier = Modifier
                        .size(54.dp)
                        .rotate(ringRotation)
                        .clip(CircleShape)
                        .background(serviceStatus.statusBrush(aura))
                )

                // User Artwork Avatar Core
                Image(
                    painter = painterResource(id = R.drawable.artyverse_cosmic_bg),
                    contentDescription = "Open Floating AI Service",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .border(1.5.dp, ArtyBg, CircleShape)
                )

                // Streaming Spinner Core Overlay
                if (state.isStreaming) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(Color(0x7805070D)),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            color = primaryGlow,
                            strokeWidth = 2.2.dp
                        )
                    }
                }

                // Status / Alert Badge
                Box(
                    modifier = Modifier
                        .offset(x = 18.dp, y = (-18).dp)
                        .size(if (alertCount > 0) 20.dp else 16.dp)
                        .clip(CircleShape)
                        .background(if (alertCount > 0) ArtyError else if (pendingPatch != null) ArtySuccess else aura.primary)
                        .border(1.5.dp, ArtyBg, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    if (alertCount > 0) {
                        Text(
                            text = if (alertCount > 9) "9+" else "$alertCount",
                            fontFamily = JetBrainsMono,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    } else {
                        Icon(
                            imageVector = if (pendingPatch != null) Icons.Filled.Check else Icons.Filled.AutoAwesome,
                            contentDescription = null,
                            tint = ArtyBg,
                            modifier = Modifier.size(10.dp)
                        )
                    }
                }
            }
        }

        // Expanded Ultra-Modern Glass AI Command Dock
        AnimatedVisibility(
            visible = serviceState.isExpanded,
            enter = fadeIn(tween(180)) + scaleIn(initialScale = 0.91f, animationSpec = spring(dampingRatio = Spring.DampingRatioLowBouncy)),
            exit = fadeOut(tween(130)) + scaleOut(targetScale = 0.93f),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(start = 10.dp, end = 10.dp, bottom = 78.dp)
        ) {
            FloatingAiDockPanel(
                state = state,
                serviceState = serviceState,
                serviceStatus = serviceStatus,
                wavePhase = wavePhase,
                errCount = errCount,
                failCount = failCount,
                latestAssistant = latestAssistant,
                pendingPatch = pendingPatch,
                onDismiss = onToggleExpanded,
                onDockToEdge = { onSetEdgeDocked(true) },
                onSetDockTab = onSetDockTab,
                onSetPersona = onSetPersona,
                onSetAuraPreset = onSetAuraPreset,
                onSetAuraIntensity = onSetAuraIntensity,
                onToggleWaveform = onToggleWaveform,
                onToggleAuraGlow = onToggleAuraGlow,
                onToggleSnapToEdge = onToggleSnapToEdge,
                onSetEdge = { edge -> onUpdateOrbPosition(edge, serviceState.yFraction) },
                onSetServiceEnabled = onSetServiceEnabled,
                onClearHistory = onClearHistory,
                onSelectFile = onSelectFile,
                onSendPrompt = onSendPrompt,
                onCancelStream = onCancelStream,
                onToggleAutoFix = onToggleAutoFix,
                onOpenFullChat = onOpenFullChat,
                onOpenMetrics = onOpenMetrics,
                onApplyPatch = onApplyPatch,
                onFixLatestIssue = onFixLatestIssue
            )
        }
    }
}

@Composable
private fun FloatingAiDockPanel(
    state: StudioUiState,
    serviceState: FloatingAiServiceState,
    serviceStatus: FloatingAiServiceStatus,
    wavePhase: Float,
    errCount: Int,
    failCount: Int,
    latestAssistant: com.example.data.ChatMessageEntity?,
    pendingPatch: CodePatch?,
    onDismiss: () -> Unit,
    onDockToEdge: () -> Unit,
    onSetDockTab: (FloatingDockTab) -> Unit,
    onSetPersona: (AiPersona) -> Unit,
    onSetAuraPreset: (AuraPreset) -> Unit,
    onSetAuraIntensity: (Float) -> Unit,
    onToggleWaveform: () -> Unit,
    onToggleAuraGlow: () -> Unit,
    onToggleSnapToEdge: () -> Unit,
    onSetEdge: (SnapEdge) -> Unit,
    onSetServiceEnabled: (Boolean) -> Unit,
    onClearHistory: () -> Unit,
    onSelectFile: (String) -> Unit,
    onSendPrompt: (String) -> Unit,
    onCancelStream: () -> Unit,
    onToggleAutoFix: () -> Unit,
    onOpenFullChat: () -> Unit,
    onOpenMetrics: () -> Unit,
    onApplyPatch: (messageId: String, patch: CodePatch) -> Unit,
    onFixLatestIssue: () -> Unit
) {
    val ctx = LocalContext.current
    var quickInput by remember { mutableStateOf("") }
    val aura = serviceState.auraPreset
    val statusColor = serviceStatus.statusColor(aura.primary)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 468.dp)
            .shadow(28.dp, RoundedCornerShape(22.dp))
            .clip(RoundedCornerShape(22.dp))
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xF0101A33),
                        Color(0xEE080D1C)
                    )
                )
            )
            .border(
                width = 1.2.dp,
                brush = Brush.linearGradient(
                    colors = listOf(
                        aura.primary.copy(alpha = 0.78f),
                        aura.secondary.copy(alpha = 0.58f),
                        aura.tertiary.copy(alpha = 0.52f)
                    )
                ),
                shape = RoundedCornerShape(22.dp)
            )
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Header with Live Waveform Equalizer Strip
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Box(contentAlignment = Alignment.Center) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(aura.sweepBrush())
                    )
                    Image(
                        painter = painterResource(id = R.drawable.artyverse_cosmic_bg),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(33.dp)
                            .clip(CircleShape)
                            .border(1.dp, ArtyBg, CircleShape)
                    )
                }
                Spacer(Modifier.width(9.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "ASTRA AI",
                            fontFamily = JetBrainsMono,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = ArtyText
                        )
                        StatusChip(serviceStatus.label, statusColor)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (serviceState.waveformEnabled && state.isStreaming) {
                            MiniWaveformBar(phase = wavePhase, primary = aura.primary, secondary = aura.tertiary)
                        }
                        Text(
                            text = "${serviceState.activePersona.label} · ${state.activeFilePath}",
                            fontFamily = JetBrainsMono,
                            fontSize = 9.sp,
                            color = aura.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onDockToEdge, modifier = Modifier.testTag("floating_ai_dock_edge")) {
                    Icon(Icons.Filled.Dock, "Dock to screen edge", tint = aura.secondary, modifier = Modifier.size(18.dp))
                }
                IconButton(onClick = onOpenFullChat, modifier = Modifier.testTag("floating_ai_open_chat")) {
                    Icon(Icons.AutoMirrored.Filled.OpenInNew, "Open full chat", tint = aura.primary, modifier = Modifier.size(18.dp))
                }
                IconButton(onClick = onDismiss, modifier = Modifier.testTag("floating_ai_close")) {
                    Icon(Icons.Filled.Close, "Close AI dock", tint = ArtyMuted, modifier = Modifier.size(18.dp))
                }
            }
        }

        // 3-Tab Segmented Dock Switcher (COPILOT | LIVE | SERVICE)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(ArtyBg.copy(alpha = 0.72f))
                .border(1.dp, ArtyHairline, RoundedCornerShape(14.dp))
                .padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            FloatingDockTab.entries.forEach { tab ->
                val selected = serviceState.activeDockTab == tab
                Surface(
                    color = if (selected) aura.primary.copy(alpha = 0.2f) else Color.Transparent,
                    shape = RoundedCornerShape(11.dp),
                    border = if (selected) BorderStroke(1.dp, aura.primary.copy(alpha = 0.65f)) else null,
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("floating_dock_tab_${tab.name}")
                        .clickable { onSetDockTab(tab) }
                ) {
                    Row(
                        modifier = Modifier.padding(vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        val icon = when (tab) {
                            FloatingDockTab.COPILOT -> Icons.Filled.AutoAwesome
                            FloatingDockTab.LIVE -> Icons.Filled.History
                            FloatingDockTab.SERVICE -> Icons.Filled.Tune
                        }
                        Icon(icon, null, tint = if (selected) aura.primary else ArtyMuted, modifier = Modifier.size(12.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = tab.label,
                            fontFamily = JetBrainsMono,
                            fontSize = 10.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                            color = if (selected) ArtyText else ArtyMuted
                        )
                    }
                }
            }
        }

        when (serviceState.activeDockTab) {
            FloatingDockTab.COPILOT -> {
                // AI Persona Mode Selector
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AiPersona.entries.forEach { persona ->
                        val active = serviceState.activePersona == persona
                        Surface(
                            color = if (active) persona.accent.copy(alpha = 0.22f) else ArtySurfaceAlt,
                            shape = RoundedCornerShape(20.dp),
                            border = BorderStroke(1.dp, if (active) persona.accent else ArtyHairline),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("floating_persona_${persona.name}")
                                .clickable { onSetPersona(persona) }
                        ) {
                            Text(
                                text = persona.shortCode,
                                fontFamily = JetBrainsMono,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (active) persona.accent else ArtyMuted,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                    Surface(
                        color = if (state.autoFixLoopEnabled) ArtyLime.copy(alpha = 0.2f) else ArtySurfaceAlt,
                        shape = RoundedCornerShape(20.dp),
                        border = BorderStroke(1.dp, if (state.autoFixLoopEnabled) ArtyLime else ArtyHairline),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clickable { onToggleAutoFix() }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Filled.AutoFixHigh, null, tint = if (state.autoFixLoopEnabled) ArtyLime else ArtyMuted, modifier = Modifier.size(11.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = if (state.autoFixLoopEnabled) "AUTO ON" else "AUTO",
                                fontFamily = JetBrainsMono,
                                fontSize = 9.sp,
                                color = if (state.autoFixLoopEnabled) ArtyLime else ArtyMuted
                            )
                        }
                    }
                }

                // 1-Tap Smart Actions
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (errCount > 0 || failCount > 0) {
                        QuickDockAction("FIX (${errCount + failCount})", Icons.Filled.BugReport, ArtyError, onFixLatestIssue)
                    }
                    QuickDockAction("EXPLAIN", Icons.Filled.Code, aura.primary) {
                        onSendPrompt("Explain ${state.activeFilePath} concisely and highlight any potential bugs or performance improvements.")
                    }
                    QuickDockAction("HARDEN", Icons.Filled.AutoAwesome, aura.tertiary) {
                        onSendPrompt("Refactor and harden ${state.activeFilePath} with strict TypeScript types, try/catch error banners, and Array.isArray guards. Output ```tsx file=${state.activeFilePath} or ```ts file=${state.activeFilePath}.")
                    }
                    QuickDockAction("GEN SPEC", Icons.Filled.Science, aura.secondary) {
                        onSendPrompt("Generate automated tests in app.spec.ts covering ${state.activeFilePath} and our NestJS routes.")
                    }
                    QuickDockAction("METRICS", Icons.Filled.Analytics, ArtyGold, onOpenMetrics)
                }

                // Response Stream Preview Card
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .heightIn(min = 78.dp, max = 148.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(ArtyBg.copy(alpha = 0.88f))
                        .border(1.dp, ArtyHairlineBright, RoundedCornerShape(14.dp))
                        .verticalScroll(rememberScrollState())
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (state.isStreaming) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                CircularProgressIndicator(modifier = Modifier.size(12.dp), color = aura.tertiary, strokeWidth = 2.dp)
                                Text("STREAMING · ${serviceState.activePersona.shortCode}", fontFamily = JetBrainsMono, fontSize = 9.sp, color = aura.tertiary)
                            }
                            if (serviceState.waveformEnabled) {
                                MiniWaveformBar(phase = wavePhase, primary = aura.primary, secondary = aura.tertiary)
                            }
                        }
                        Text(
                            text = state.streamingBuffer.ifBlank { "Synthesizing response..." }.takeLast(900),
                            style = MaterialTheme.typography.bodySmall,
                            color = ArtyText
                        )
                    } else if (latestAssistant != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = latestAssistant.modelTag.ifBlank { "ASTRA" },
                                fontFamily = JetBrainsMono,
                                fontSize = 8.sp,
                                color = aura.primary
                            )
                            Surface(
                                color = Color.Transparent,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clickable {
                                        val cm = ctx.getSystemService(android.content.ClipboardManager::class.java)
                                        cm?.setPrimaryClip(ClipData.newPlainText("astra_response", latestAssistant.content))
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Filled.ContentCopy, "Copy response", tint = ArtyMuted, modifier = Modifier.size(12.dp))
                                    Spacer(Modifier.width(3.dp))
                                    Text("COPY", fontFamily = JetBrainsMono, fontSize = 8.sp, color = ArtyMuted)
                                }
                            }
                        }
                        MarkdownProseView(raw = latestAssistant.content.take(520), textColor = ArtyText)
                    } else {
                        Text(
                            text = "Switch persona modes, drag the orb to snap left/right, or dock it to the screen edge while coding.",
                            style = MaterialTheme.typography.bodySmall,
                            color = ArtyMuted
                        )
                    }
                }

                // 1-Tap Patch Apply Banner
                if (pendingPatch != null && latestAssistant != null && !state.isStreaming) {
                    Surface(
                        color = ArtySuccess.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, ArtySuccess),
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .testTag("floating_ai_apply_patch")
                            .clickable { onApplyPatch(latestAssistant.id, pendingPatch) }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "PATCH READY: ${pendingPatch.filePath}",
                                fontFamily = JetBrainsMono,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = ArtySuccess,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.Check, null, tint = ArtySuccess, modifier = Modifier.size(14.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("APPLY", fontFamily = JetBrainsMono, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = ArtySuccess)
                            }
                        }
                    }
                }

                // Quick Composer
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = quickInput,
                        onValueChange = { quickInput = it },
                        placeholder = {
                            Text("Ask ${serviceState.activePersona.label}...", style = MaterialTheme.typography.bodySmall, color = ArtyMuted)
                        },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodySmall.copy(color = ArtyText),
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = aura.primary,
                            unfocusedBorderColor = ArtyHairlineBright,
                            focusedContainerColor = ArtyBg.copy(alpha = 0.88f),
                            unfocusedContainerColor = ArtyBg.copy(alpha = 0.72f),
                            cursorColor = aura.tertiary
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("floating_ai_input")
                    )
                    Surface(
                        color = if (state.isStreaming) ArtyError else aura.primary,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(48.dp)
                            .testTag("floating_ai_send")
                            .clickable {
                                if (state.isStreaming) {
                                    onCancelStream()
                                } else if (quickInput.isNotBlank()) {
                                    val p = quickInput
                                    quickInput = ""
                                    onSendPrompt(p)
                                }
                            }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (state.isStreaming) Icons.Filled.Stop else Icons.AutoMirrored.Filled.Send,
                                contentDescription = if (state.isStreaming) "Stop streaming" else "Send prompt",
                                tint = ArtyBg,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            FloatingDockTab.LIVE -> {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 290.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Live Telemetry Tiles
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        MetricCell("SCORE", "${state.healthReport.score}", if (state.healthReport.score >= 80) ArtySuccess else ArtyWarn, Modifier.weight(1f))
                        MetricCell("ERR", "$errCount", if (errCount > 0) ArtyError else ArtySuccess, Modifier.weight(1f))
                        MetricCell("FAIL", "$failCount", if (failCount > 0) ArtyWarn else ArtySuccess, Modifier.weight(1f))
                        MetricCell("FILES", "${state.files.size}", aura.primary, Modifier.weight(1f))
                    }

                    Text("QUICK FILE JUMP", fontFamily = JetBrainsMono, fontSize = 9.sp, color = ArtyMuted)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        state.files.take(10).forEach { file ->
                            val isCurrent = file.path == state.activeFilePath
                            Surface(
                                color = if (isCurrent) aura.primary.copy(alpha = 0.2f) else ArtySurfaceAlt,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, if (isCurrent) aura.primary else ArtyHairline),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clickable {
                                        onSelectFile(file.path)
                                        onDismiss()
                                    }
                            ) {
                                Text(
                                    text = file.path,
                                    fontFamily = JetBrainsMono,
                                    fontSize = 9.sp,
                                    color = if (isCurrent) aura.primary else ArtyText,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("RECENT PROMPTS (${serviceState.promptHistory.size})", fontFamily = JetBrainsMono, fontSize = 9.sp, color = ArtyMuted)
                        if (serviceState.promptHistory.isNotEmpty()) {
                            IconButton(onClick = onClearHistory) {
                                Icon(Icons.Filled.DeleteSweep, "Clear prompt history", tint = ArtyMuted, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                    if (serviceState.promptHistory.isEmpty()) {
                        Text(
                            text = "Prompts you send appear here for 1-tap replay.",
                            style = MaterialTheme.typography.bodySmall,
                            color = ArtyMuted
                        )
                    } else {
                        serviceState.promptHistory.forEach { entry ->
                            Surface(
                                color = ArtyBg.copy(alpha = 0.8f),
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, ArtyHairline),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize()
                                    .clickable(enabled = !state.isStreaming) {
                                        onSetDockTab(FloatingDockTab.COPILOT)
                                        onSendPrompt(entry)
                                    }
                            ) {
                                Text(
                                    text = entry,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ArtyText,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                                )
                            }
                        }
                    }
                }
            }

            FloatingDockTab.SERVICE -> {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 310.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Real Cross-App System Overlay Floating Bubble Launcher
                    CrossAppOverlayControlCard(aura = aura)

                    // Service Metrics
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        MetricCell("REQS", "${serviceState.requestsCompleted}", aura.primary, Modifier.weight(1f))
                        MetricCell(
                            "LATENCY",
                            if (serviceState.lastLatencyMs > 0) "${serviceState.lastLatencyMs}ms" else "—",
                            aura.tertiary,
                            Modifier.weight(1f)
                        )
                        MetricCell("EDGE", serviceState.snappedEdge.label, aura.secondary, Modifier.weight(1f))
                    }

                    // Aura Lighting Gradient Presets
                    Text("LIGHTING AURA GRADIENT", fontFamily = JetBrainsMono, fontSize = 9.sp, color = ArtyMuted)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        AuraPreset.entries.forEach { preset ->
                            val selected = serviceState.auraPreset == preset
                            Surface(
                                color = if (selected) preset.primary.copy(alpha = 0.22f) else ArtyBg.copy(alpha = 0.8f),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(
                                    width = if (selected) 1.5.dp else 1.dp,
                                    brush = if (selected) preset.linearBrush() else Brush.horizontalGradient(listOf(ArtyHairline, ArtyHairline))
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .testTag("aura_preset_${preset.name}")
                                    .clickable { onSetAuraPreset(preset) }
                            ) {
                                Column(
                                    modifier = Modifier.padding(vertical = 8.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(16.dp)
                                            .clip(CircleShape)
                                            .background(preset.sweepBrush())
                                    )
                                    Text(
                                        text = preset.label,
                                        fontFamily = JetBrainsMono,
                                        fontSize = 9.sp,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                        color = if (selected) preset.primary else ArtyMuted
                                    )
                                }
                            }
                        }
                    }

                    // Aura Intensity Slider
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("INTENSITY", fontFamily = JetBrainsMono, fontSize = 9.sp, color = ArtyMuted)
                        Slider(
                            value = serviceState.auraIntensity,
                            onValueChange = onSetAuraIntensity,
                            valueRange = 0.35f..1.0f,
                            colors = SliderDefaults.colors(
                                thumbColor = aura.primary,
                                activeTrackColor = aura.primary,
                                inactiveTrackColor = ArtyHairline
                            ),
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            "${(serviceState.auraIntensity * 100).roundToInt()}%",
                            fontFamily = JetBrainsMono,
                            fontSize = 9.sp,
                            color = aura.primary
                        )
                    }

                    // Toggles: Snap-to-Edge, Waveform Pulse Ring, Aura Glow
                    ServiceToggleRow("MAGNETIC SNAP TO EDGE", serviceState.snapToEdgeEnabled, aura.primary, onToggleSnapToEdge, "toggle_snap_edge")
                    ServiceToggleRow("WAVEFORM PULSE RING", serviceState.waveformEnabled, aura.tertiary, onToggleWaveform, "toggle_waveform_ring")
                    ServiceToggleRow("LIGHTING AURA GLOW", serviceState.auraGlowEnabled, aura.secondary, onToggleAuraGlow, "toggle_aura_glow")

                    // Quick Edge Controls + Pause Service
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        SnapEdge.entries.forEach { edge ->
                            val selected = serviceState.snappedEdge == edge
                            Surface(
                                color = if (selected) aura.primary.copy(alpha = 0.22f) else ArtySurfaceAlt,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, if (selected) aura.primary else ArtyHairline),
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .clickable { onSetEdge(edge) }
                            ) {
                                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(vertical = 8.dp)) {
                                    Text(
                                        "SNAP ${edge.label}",
                                        fontFamily = JetBrainsMono,
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (selected) aura.primary else ArtyMuted
                                    )
                                }
                            }
                        }
                        Surface(
                            color = ArtyError.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, ArtyError.copy(alpha = 0.55f)),
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .testTag("floating_ai_pause_service")
                                .clickable { onSetServiceEnabled(false) }
                        ) {
                            Row(
                                modifier = Modifier.padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(Icons.Filled.PowerSettingsNew, null, tint = ArtyError, modifier = Modifier.size(13.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("PAUSE", fontFamily = JetBrainsMono, fontSize = 9.sp, fontWeight = FontWeight.Bold, color = ArtyError)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MiniWaveformBar(
    phase: Float,
    primary: Color,
    secondary: Color
) {
    Canvas(modifier = Modifier.width(38.dp).height(12.dp)) {
        val bars = 8
        val step = size.width / bars
        for (i in 0 until bars) {
            val wave = ((sin(phase * 2.2f + i * 0.78f) + 1f) / 2f).coerceIn(0.18f, 1f)
            val barH = size.height * wave
            drawRoundRect(
                color = if (i % 2 == 0) primary else secondary,
                topLeft = Offset(i * step + 1.dp.toPx(), (size.height - barH) / 2f),
                size = Size((step * 0.58f).coerceAtLeast(2.dp.toPx()), barH),
                cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
            )
        }
    }
}

@Composable
private fun ServiceToggleRow(
    label: String,
    checked: Boolean,
    accent: Color,
    onToggle: () -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(ArtyBg.copy(alpha = 0.72f))
            .border(1.dp, ArtyHairline, RoundedCornerShape(12.dp))
            .clickable { onToggle() }
            .padding(horizontal = 12.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            fontFamily = JetBrainsMono,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (checked) ArtyText else ArtyMuted
        )
        Switch(
            checked = checked,
            onCheckedChange = { onToggle() },
            colors = SwitchDefaults.colors(
                checkedThumbColor = ArtyBg,
                checkedTrackColor = accent,
                uncheckedThumbColor = ArtyMuted,
                uncheckedTrackColor = ArtySurfaceAlt
            ),
            modifier = Modifier.testTag(testTag)
        )
    }
}

@Composable
private fun StatusChip(label: String, color: Color) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .background(color.copy(alpha = 0.16f))
            .border(1.dp, color.copy(alpha = 0.6f), RoundedCornerShape(20.dp))
            .padding(horizontal = 6.dp, vertical = 2.dp)
    ) {
        Text(
            text = label,
            fontFamily = JetBrainsMono,
            fontSize = 8.sp,
            fontWeight = FontWeight.Bold,
            color = color
        )
    }
}

@Composable
private fun CrossAppOverlayControlCard(aura: AuraPreset) {
    val ctx = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val overlayRunning by FloatingAiOverlayService.isRunning.collectAsState()
    var hasOverlayPerm by remember { mutableStateOf(Settings.canDrawOverlays(ctx)) }
    var hasNotifPerm by remember {
        mutableStateOf(
            Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        )
    }

    val notifLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotifPerm = granted
        if (hasOverlayPerm && !overlayRunning) {
            FloatingAiOverlayService.start(ctx)
        }
    }

    DisposableEffect(lifecycleOwner, ctx) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasOverlayPerm = Settings.canDrawOverlays(ctx)
                hasNotifPerm = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                    ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val accent = when {
        overlayRunning -> ArtySuccess
        hasOverlayPerm -> aura.primary
        else -> ArtyWarn
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(ArtyBg.copy(alpha = 0.85f))
            .border(1.dp, accent.copy(alpha = 0.65f), RoundedCornerShape(14.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Filled.Layers, null, tint = accent, modifier = Modifier.size(16.dp))
                Text(
                    text = "FLOAT OVER OTHER APPS",
                    fontFamily = JetBrainsMono,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = ArtyText
                )
            }
            StatusChip(
                label = when {
                    overlayRunning -> "LIVE"
                    hasOverlayPerm -> "READY"
                    else -> "PERM"
                },
                color = accent
            )
        }
        Text(
            text = when {
                overlayRunning -> "Bubble active across Chrome, LINE, YouTube & all apps. Tap STOP anytime."
                hasOverlayPerm -> "Launch system floating bubble with Aura & Waveform to chat over any app."
                else -> "Grant 'Display over other apps' permission to chat over other apps."
            },
            style = MaterialTheme.typography.bodySmall,
            color = ArtyMuted,
            fontSize = 10.sp
        )
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            if (!hasOverlayPerm) {
                Surface(
                    color = ArtyWarn.copy(alpha = 0.2f),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, ArtyWarn),
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("grant_overlay_permission_btn")
                        .clickable {
                            val intent = Intent(
                                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                Uri.parse("package:${ctx.packageName}")
                            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            runCatching { ctx.startActivity(intent) }
                        }
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(vertical = 8.dp)) {
                        Text(
                            text = "GRANT OVERLAY",
                            fontFamily = JetBrainsMono,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            color = ArtyWarn
                        )
                    }
                }
            } else {
                Surface(
                    color = if (overlayRunning) ArtyError.copy(alpha = 0.18f) else ArtySuccess.copy(alpha = 0.22f),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, if (overlayRunning) ArtyError else ArtySuccess),
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("toggle_system_overlay_btn")
                        .clickable {
                            if (overlayRunning) {
                                FloatingAiOverlayService.stop(ctx)
                            } else if (!hasNotifPerm && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                FloatingAiOverlayService.start(ctx)
                            }
                        }
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(vertical = 8.dp)) {
                        Text(
                            text = if (overlayRunning) "STOP OVERLAY" else "START OVER APPS",
                            fontFamily = JetBrainsMono,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (overlayRunning) ArtyError else ArtySuccess
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickDockAction(
    label: String,
    icon: ImageVector,
    accent: Color,
    onClick: () -> Unit
) {
    Surface(
        color = ArtySurfaceAlt,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.55f)),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, null, tint = accent, modifier = Modifier.size(13.dp))
            Spacer(Modifier.width(5.dp))
            Text(
                text = label,
                fontFamily = JetBrainsMono,
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                color = ArtyText
            )
        }
    }
}
