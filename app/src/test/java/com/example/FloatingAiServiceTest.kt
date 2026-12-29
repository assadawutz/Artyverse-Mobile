package com.example

import com.example.ui.state.AiPersona
import com.example.ui.state.AuraPreset
import com.example.ui.state.FloatingAiServiceController
import com.example.ui.state.FloatingAiServiceStatus
import com.example.ui.state.SnapEdge
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FloatingAiServiceTest {

    @Test
    fun `resolveSnapEdge snaps magnetically to nearest horizontal edge`() {
        assertEquals(SnapEdge.LEFT, FloatingAiServiceController.resolveSnapEdge(120f, 1080f))
        assertEquals(SnapEdge.LEFT, FloatingAiServiceController.resolveSnapEdge(539f, 1080f))
        assertEquals(SnapEdge.RIGHT, FloatingAiServiceController.resolveSnapEdge(540f, 1080f))
        assertEquals(SnapEdge.RIGHT, FloatingAiServiceController.resolveSnapEdge(980f, 1080f))
    }

    @Test
    fun `resolveServiceStatus reflects priority across service states`() {
        assertEquals(
            FloatingAiServiceStatus.PAUSED,
            FloatingAiServiceController.resolveServiceStatus(false, true, true, true, 5)
        )
        assertEquals(
            FloatingAiServiceStatus.STREAMING,
            FloatingAiServiceController.resolveServiceStatus(true, true, true, true, 3)
        )
        assertEquals(
            FloatingAiServiceStatus.THINKING,
            FloatingAiServiceController.resolveServiceStatus(true, true, false, true, 3)
        )
        assertEquals(
            FloatingAiServiceStatus.ALERT,
            FloatingAiServiceController.resolveServiceStatus(true, false, false, true, 2)
        )
        assertEquals(
            FloatingAiServiceStatus.PATCH_READY,
            FloatingAiServiceController.resolveServiceStatus(true, false, false, true, 0)
        )
        assertEquals(
            FloatingAiServiceStatus.READY,
            FloatingAiServiceController.resolveServiceStatus(true, false, false, false, 0)
        )
    }

    @Test
    fun `controller cycles aura presets tracks history and manages edge docking`() {
        val controller = FloatingAiServiceController(prefs = null)
        assertEquals(AuraPreset.AURORA, controller.state.value.auraPreset)
        assertEquals(AuraPreset.CYBER_NEON, controller.cycleAuraPreset())
        assertEquals(AuraPreset.SOLAR_PULSE, controller.cycleAuraPreset())
        assertEquals(AuraPreset.STELLAR_ICE, controller.cycleAuraPreset())
        assertEquals(AuraPreset.AURORA, controller.cycleAuraPreset())

        controller.updateOrbPosition(SnapEdge.LEFT, 0.4f)
        assertEquals(SnapEdge.LEFT, controller.state.value.snappedEdge)
        assertEquals(0.4f, controller.state.value.yFraction, 0.001f)

        controller.setEdgeDocked(true)
        assertTrue(controller.state.value.isEdgeDocked)
        assertFalse(controller.state.value.isExpanded)

        controller.toggleExpanded()
        assertFalse(controller.state.value.isEdgeDocked)
        assertTrue(controller.state.value.isExpanded)

        controller.recordPrompt("Optimize App.tsx")
        controller.recordPrompt("Add auth guard")
        controller.recordPrompt("optimize app.tsx")
        assertEquals(listOf("optimize app.tsx", "Add auth guard"), controller.state.value.promptHistory)

        controller.recordCompletion(420L, 1280)
        assertEquals(1, controller.state.value.requestsCompleted)
        assertEquals(420L, controller.state.value.lastLatencyMs)
        assertEquals(1280, controller.state.value.lastStreamChars)

        val wrapped = AiPersona.DEBUGGER.wrapPrompt("Fix null error")
        assertTrue(wrapped.contains("DEBUGGER"))
        assertTrue(wrapped.contains("Fix null error"))
    }
}
