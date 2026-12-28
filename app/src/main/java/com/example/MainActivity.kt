package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.arrowescape.navigation.ArrowEscapeNavHost
import com.example.arrowescape.presentation.GameViewModel
import com.example.ui.theme.ArrowEscapeTheme

class MainActivity : ComponentActivity() {

    private val gameViewModel: GameViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val settings by gameViewModel.settings.collectAsStateWithLifecycle()
            ArrowEscapeTheme(
                darkTheme = settings.darkMode,
                languageCode = settings.languageCode
            ) {
                ArrowEscapeNavHost(viewModel = gameViewModel)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        gameViewModel.onAppResume()
    }

    override fun onPause() {
        gameViewModel.onAppPause()
        super.onPause()
    }
}
