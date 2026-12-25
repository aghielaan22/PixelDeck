package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.toArgb
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.prefs.StudioSettings
import com.example.di.AppContainer
import com.example.ui.PixelDeckApp
import com.example.ui.theme.PixelDeckTheme
import com.example.ui.theme.paletteFor

class MainActivity : ComponentActivity() {
    private lateinit var appContainer: AppContainer

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure Firebase App Check with launch intent before UI, ViewModels, or Firebase calls.
        configureAppCheck(this, intent)

        // STEP 2: Enable edge-to-edge immediately before composing.
        enableEdgeToEdge()

        appContainer = AppContainer(applicationContext)

        setContent {
            val settings by appContainer.settingsRepository.settings
                .collectAsStateWithLifecycle(initialValue = StudioSettings())
            val palette = paletteFor(settings.themePreset, settings.accentChoice)
            val barColor = palette.surface.toArgb()

            LaunchedEffect(palette.isDark, barColor) {
                if (palette.isDark) {
                    enableEdgeToEdge(
                        statusBarStyle = SystemBarStyle.dark(barColor),
                        navigationBarStyle = SystemBarStyle.dark(barColor)
                    )
                } else {
                    enableEdgeToEdge(
                        statusBarStyle = SystemBarStyle.light(barColor, barColor),
                        navigationBarStyle = SystemBarStyle.light(barColor, barColor)
                    )
                }
            }

            PixelDeckTheme(settings = settings) {
                PixelDeckApp(container = appContainer, settings = settings)
            }
        }
    }

    override fun onDestroy() {
        if (::appContainer.isInitialized) {
            appContainer.release()
        }
        super.onDestroy()
    }
}
