package com.example.ui.state

import android.content.SharedPreferences
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import com.example.ui.theme.ArtyAlertBrush
import com.example.ui.theme.ArtyCoral
import com.example.ui.theme.ArtyCyan
import com.example.ui.theme.ArtyError
import com.example.ui.theme.ArtyGold
import com.example.ui.theme.ArtyIce
import com.example.ui.theme.ArtyIceBrush
import com.example.ui.theme.ArtyLime
import com.example.ui.theme.ArtyNeonBrush
import com.example.ui.theme.ArtyOrbRingBrush
import com.example.ui.theme.ArtyPink
import com.example.ui.theme.ArtySolarBrush
import com.example.ui.theme.ArtySuccess
import com.example.ui.theme.ArtyViolet
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

enum class SnapEdge(val label: String) {
    LEFT("LEFT"),
    RIGHT("RIGHT")
}

enum class AuraPreset(
    val label: String,
    val primary: Color,
    val secondary: Color,
    val tertiary: Color
) {
    AURORA("AURORA", ArtyCyan, ArtyViolet, ArtyLime),
    CYBER_NEON("NEON", ArtyPink, ArtyCyan, ArtyLime),
    SOLAR_PULSE("SOLAR", ArtyGold, ArtyCoral, ArtyPink),
    STELLAR_ICE("ICE", ArtyIce, ArtyCyan, ArtyViolet);

    fun sweepBrush(): Brush = when (this) {
        AURORA -> ArtyOrbRingBrush
        CYBER_NEON -> ArtyNeonBrush
        SOLAR_PULSE -> ArtySolarBrush
        STELLAR_ICE -> ArtyIceBrush
    }

    fun linearBrush(): Brush = Brush.horizontalGradient(listOf(primary, secondary, tertiary))
}

enum class AiPersona(
    val label: String,
    val shortCode: String,
    val directive: String,
    val accent: Color
) {
    ARCHITECT(
        label = "ARCHITECT",
        shortCode = "ARCH",
        directive = "Respond as a Principal Full-Stack Architect focused on clean modular design, scalability, and strict TypeScript contracts.",
        accent = ArtyCyan
    ),
    DEBUGGER(
        label = "DEBUGGER",
        shortCode = "DBG",
        directive = "Respond as a Root-Cause Debugger. Pinpoint the exact bug immediately, explain why it happens in 2 lines, and return a minimal safe fix.",
        accent = ArtyError
    ),
    UI_ARTIST(
        label = "UI ARTIST",
        shortCode = "UI",
        directive = "Respond as an Ultra-Modern UI Engineer. Craft luminous Aurora Cyber-Glass layouts with balanced spacing, micro-interactions, and high contrast.",
        accent = ArtyPink
    ),
    SECURITY(
        label = "SECURITY",
        shortCode = "SEC",
        directive = "Respond as an AppSec Auditor. Harden guards, input validation, secret hygiene, XSS/injection safety, and defensive error handling.",
        accent = ArtySuccess
    );

    fun wrapPrompt(userPrompt: String): String =
        "[COPILOT MODE: $label]\n$directive\n\nREQUEST:\n$userPrompt"
}

enum class FloatingAiServiceStatus(val label: String) {
    PAUSED("PAUSED"),
    READY("READY"),
    THINKING("THINKING"),
    STREAMING("STREAMING"),
    PATCH_READY("PATCH"),
    ALERT("ALERT");

    fun statusColor(defaultColor: Color): Color = when (this) {
        PAUSED -> Color(0xFF6B7B99)
        READY -> defaultColor
        THINKING -> ArtyViolet
        STREAMING -> ArtyLime
        PATCH_READY -> ArtySuccess
        ALERT -> ArtyError
    }

    fun statusBrush(preset: AuraPreset): Brush = when (this) {
        ALERT -> ArtyAlertBrush
        else -> preset.sweepBrush()
    }
}

enum class FloatingDockTab(val label: String) {
    COPILOT("COPILOT"),
    LIVE("LIVE"),
    SERVICE("SERVICE")
}

data class FloatingAiServiceState(
    val serviceEnabled: Boolean = true,
    val snapToEdgeEnabled: Boolean = true,
    val snappedEdge: SnapEdge = SnapEdge.RIGHT,
    val yFraction: Float = 0.72f,
    val isEdgeDocked: Boolean = false,
    val isExpanded: Boolean = false,
    val activeDockTab: FloatingDockTab = FloatingDockTab.COPILOT,
    val auraPreset: AuraPreset = AuraPreset.AURORA,
    val waveformEnabled: Boolean = true,
    val auraGlowEnabled: Boolean = true,
    val auraIntensity: Float = 0.85f,
    val activePersona: AiPersona = AiPersona.ARCHITECT,
    val promptHistory: List<String> = emptyList(),
    val requestsCompleted: Int = 0,
    val lastLatencyMs: Long = 0L,
    val lastStreamChars: Int = 0
)

/**
 * Persistent in-app Floating AI Service state controller.
 * Provides magnetic snap-to-edge positioning, edge peek docking, aura lighting presets,
 * waveform animation toggles, persona directives, and prompt history without requiring
 * restricted SYSTEM_ALERT_WINDOW permissions (Google Play policy compliant).
 */
class FloatingAiServiceController(private val prefs: SharedPreferences?) {
    private val _state = MutableStateFlow(loadInitialState())
    val state: StateFlow<FloatingAiServiceState> = _state.asStateFlow()

    private fun loadInitialState(): FloatingAiServiceState {
        val p = prefs ?: return FloatingAiServiceState()
        val edge = runCatching {
            SnapEdge.valueOf(p.getString(KEY_EDGE, SnapEdge.RIGHT.name) ?: SnapEdge.RIGHT.name)
        }.getOrDefault(SnapEdge.RIGHT)
        val aura = runCatching {
            AuraPreset.valueOf(p.getString(KEY_AURA, AuraPreset.AURORA.name) ?: AuraPreset.AURORA.name)
        }.getOrDefault(AuraPreset.AURORA)
        val persona = runCatching {
            AiPersona.valueOf(p.getString(KEY_PERSONA, AiPersona.ARCHITECT.name) ?: AiPersona.ARCHITECT.name)
        }.getOrDefault(AiPersona.ARCHITECT)
        val history = p.getString(KEY_HISTORY, "")
            .orEmpty()
            .split(HISTORY_DELIMITER)
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .take(MAX_HISTORY)

        return FloatingAiServiceState(
            serviceEnabled = p.getBoolean(KEY_ENABLED, true),
            snapToEdgeEnabled = p.getBoolean(KEY_SNAP, true),
            snappedEdge = edge,
            yFraction = p.getFloat(KEY_Y_FRACTION, 0.72f).coerceIn(0.12f, 0.86f),
            isEdgeDocked = p.getBoolean(KEY_DOCKED, false),
            auraPreset = aura,
            waveformEnabled = p.getBoolean(KEY_WAVEFORM, true),
            auraGlowEnabled = p.getBoolean(KEY_AURA_GLOW, true),
            auraIntensity = p.getFloat(KEY_INTENSITY, 0.85f).coerceIn(0.35f, 1.0f),
            activePersona = persona,
            promptHistory = history,
            requestsCompleted = p.getInt(KEY_REQUESTS, 0),
            lastLatencyMs = p.getLong(KEY_LAST_LATENCY, 0L)
        )
    }

    private fun persist(next: FloatingAiServiceState) {
        val p = prefs ?: return
        p.edit()
            .putBoolean(KEY_ENABLED, next.serviceEnabled)
            .putBoolean(KEY_SNAP, next.snapToEdgeEnabled)
            .putString(KEY_EDGE, next.snappedEdge.name)
            .putFloat(KEY_Y_FRACTION, next.yFraction)
            .putBoolean(KEY_DOCKED, next.isEdgeDocked)
            .putString(KEY_AURA, next.auraPreset.name)
            .putBoolean(KEY_WAVEFORM, next.waveformEnabled)
            .putBoolean(KEY_AURA_GLOW, next.auraGlowEnabled)
            .putFloat(KEY_INTENSITY, next.auraIntensity)
            .putString(KEY_PERSONA, next.activePersona.name)
            .putString(KEY_HISTORY, next.promptHistory.joinToString(HISTORY_DELIMITER))
            .putInt(KEY_REQUESTS, next.requestsCompleted)
            .putLong(KEY_LAST_LATENCY, next.lastLatencyMs)
            .apply()
    }

    private fun updateAndPersist(transform: (FloatingAiServiceState) -> FloatingAiServiceState) {
        _state.update { current ->
            val next = transform(current)
            persist(next)
            next
        }
    }

    fun setServiceEnabled(enabled: Boolean) {
        updateAndPersist {
            it.copy(
                serviceEnabled = enabled,
                isExpanded = if (!enabled) false else it.isExpanded,
                isEdgeDocked = if (!enabled) false else it.isEdgeDocked
            )
        }
    }

    fun toggleExpanded() {
        updateAndPersist {
            it.copy(
                serviceEnabled = true,
                isEdgeDocked = false,
                isExpanded = !it.isExpanded
            )
        }
    }

    fun setExpanded(expanded: Boolean) {
        updateAndPersist {
            it.copy(
                serviceEnabled = if (expanded) true else it.serviceEnabled,
                isEdgeDocked = if (expanded) false else it.isEdgeDocked,
                isExpanded = expanded
            )
        }
    }

    fun setDockTab(tab: FloatingDockTab) {
        updateAndPersist { it.copy(activeDockTab = tab) }
    }

    fun toggleSnapToEdge() {
        updateAndPersist { it.copy(snapToEdgeEnabled = !it.snapToEdgeEnabled) }
    }

    fun setSnappedEdge(edge: SnapEdge) {
        updateAndPersist { it.copy(snappedEdge = edge) }
    }

    fun setEdgeDocked(docked: Boolean) {
        updateAndPersist {
            it.copy(
                isEdgeDocked = docked,
                isExpanded = if (docked) false else it.isExpanded
            )
        }
    }

    fun updateOrbPosition(edge: SnapEdge, yFraction: Float) {
        updateAndPersist {
            it.copy(
                snappedEdge = edge,
                yFraction = yFraction.coerceIn(0.10f, 0.88f)
            )
        }
    }

    fun setAuraPreset(preset: AuraPreset) {
        updateAndPersist { it.copy(auraPreset = preset) }
    }

    fun cycleAuraPreset(): AuraPreset {
        val all = AuraPreset.entries
        var chosen = AuraPreset.AURORA
        updateAndPersist {
            chosen = all[(all.indexOf(it.auraPreset) + 1) % all.size]
            it.copy(auraPreset = chosen)
        }
        return chosen
    }

    fun toggleWaveform() {
        updateAndPersist { it.copy(waveformEnabled = !it.waveformEnabled) }
    }

    fun toggleAuraGlow() {
        updateAndPersist { it.copy(auraGlowEnabled = !it.auraGlowEnabled) }
    }

    fun setAuraIntensity(intensity: Float) {
        updateAndPersist { it.copy(auraIntensity = intensity.coerceIn(0.35f, 1.0f)) }
    }

    fun setPersona(persona: AiPersona) {
        updateAndPersist { it.copy(activePersona = persona) }
    }

    fun recordPrompt(rawPrompt: String) {
        val clean = rawPrompt.trim().take(160)
        if (clean.isBlank()) return
        updateAndPersist {
            val deduped = listOf(clean) + it.promptHistory.filterNot { h -> h.equals(clean, ignoreCase = true) }
            it.copy(promptHistory = deduped.take(MAX_HISTORY))
        }
    }

    fun recordCompletion(latencyMs: Long, charCount: Int) {
        updateAndPersist {
            it.copy(
                requestsCompleted = it.requestsCompleted + 1,
                lastLatencyMs = latencyMs.coerceAtLeast(1L),
                lastStreamChars = charCount
            )
        }
    }

    fun clearHistory() {
        updateAndPersist { it.copy(promptHistory = emptyList()) }
    }

    companion object {
        private const val KEY_ENABLED = "ai_svc_enabled"
        private const val KEY_SNAP = "ai_svc_snap"
        private const val KEY_EDGE = "ai_svc_edge"
        private const val KEY_Y_FRACTION = "ai_svc_y_frac"
        private const val KEY_DOCKED = "ai_svc_docked"
        private const val KEY_AURA = "ai_svc_aura"
        private const val KEY_WAVEFORM = "ai_svc_waveform"
        private const val KEY_AURA_GLOW = "ai_svc_aura_glow"
        private const val KEY_INTENSITY = "ai_svc_intensity"
        private const val KEY_PERSONA = "ai_svc_persona"
        private const val KEY_HISTORY = "ai_svc_history"
        private const val KEY_REQUESTS = "ai_svc_requests"
        private const val KEY_LAST_LATENCY = "ai_svc_last_latency"
        private const val HISTORY_DELIMITER = "\u001F"
        private const val MAX_HISTORY = 8

        /**
         * Pure helper for magnetic horizontal edge snapping.
         */
        fun resolveSnapEdge(centerX: Float, containerWidth: Float): SnapEdge =
            if (centerX < containerWidth / 2f) SnapEdge.LEFT else SnapEdge.RIGHT

        fun resolveServiceStatus(
            serviceEnabled: Boolean,
            isStreaming: Boolean,
            hasStreamingContent: Boolean,
            hasPendingPatch: Boolean,
            alertCount: Int
        ): FloatingAiServiceStatus = when {
            !serviceEnabled -> FloatingAiServiceStatus.PAUSED
            isStreaming && hasStreamingContent -> FloatingAiServiceStatus.STREAMING
            isStreaming -> FloatingAiServiceStatus.THINKING
            alertCount > 0 -> FloatingAiServiceStatus.ALERT
            hasPendingPatch -> FloatingAiServiceStatus.PATCH_READY
            else -> FloatingAiServiceStatus.READY
        }
    }
}
