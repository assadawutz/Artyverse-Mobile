package com.example

import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.example.ai.configureAppCheck
import com.example.data.StudioOverlay
import com.example.ui.StudioShell
import com.example.ui.StudioViewModel
import com.example.ui.theme.ArtyverseTheme

class MainActivity : ComponentActivity() {
    private val studioViewModel: StudioViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Configure Firebase App Check with launch intent before any UI or Firebase operations
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        setContent {
            ArtyverseTheme {
                StudioShell(viewModel = studioViewModel)
            }
        }
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.action == KeyEvent.ACTION_DOWN &&
            event.keyCode == KeyEvent.KEYCODE_K &&
            (event.isCtrlPressed || event.isMetaPressed)
        ) {
            val current = studioViewModel.uiState.value.overlay
            studioViewModel.setOverlay(
                if (current == StudioOverlay.COMMAND_PALETTE) StudioOverlay.NONE else StudioOverlay.COMMAND_PALETTE
            )
            return true
        }
        return super.dispatchKeyEvent(event)
    }
}
