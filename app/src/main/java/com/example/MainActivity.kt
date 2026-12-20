package com.example

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ai.configureAppCheck
import com.example.ui.screens.PinLockScreen
import com.example.ui.screens.StudioScreen
import com.example.ui.theme.KineticLabTheme
import com.example.viewmodel.StudioViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Initialize Firebase App Check with launch intent before any UI, ViewModel, or AI calls
        configureAppCheck(this, intent)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        setContent {
            KineticLabTheme {
                val vm: StudioViewModel = viewModel()
                val state by vm.uiState.collectAsStateWithLifecycle()

                if (state.isLocked) {
                    PinLockScreen(
                        mode = state.lockMode,
                        error = state.pinError,
                        shakeNonce = state.pinShakeNonce,
                        onSubmitPin = vm::submitPin,
                        onCancelChange = vm::cancelPinChange
                    )
                } else {
                    StudioScreen(state = state, vm = vm)
                }
            }
        }
    }
}
