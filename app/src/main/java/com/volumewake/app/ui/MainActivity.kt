package com.volumewake.app.ui

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.volumewake.app.container
import com.volumewake.app.service.ServiceController
import com.volumewake.app.ui.theme.VolumeWakeTheme
import com.volumewake.app.ui.theme.isAppDark
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        // Shows the branded splash (same logo as the launcher icon), then switches to Theme.VolumeWake.
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            val settings by container.settings.collectAsStateWithLifecycle()
            val dark = isAppDark(settings.theme)

            // Keep status/navigation bar icon colours readable for the chosen theme.
            DisposableEffect(dark) {
                val style = if (dark) {
                    SystemBarStyle.dark(Color.TRANSPARENT)
                } else {
                    SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                }
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
                onDispose { }
            }

            VolumeWakeTheme(mode = settings.theme, dynamicColor = settings.dynamicColor) {
                AppNav()
            }
        }
    }

    override fun onStart() {
        super.onStart()
        // Self-heal: if the user wants VolumeWake on but the service is not running (killed by the
        // system, or blocked at boot), start it as soon as the app is opened.
        val c = container
        lifecycleScope.launch {
            val enabled = c.settingsRepo.settings.first().serviceEnabled
            if (enabled && !c.runtime.serviceRunning.value) ServiceController.start(applicationContext)
        }
    }
}
