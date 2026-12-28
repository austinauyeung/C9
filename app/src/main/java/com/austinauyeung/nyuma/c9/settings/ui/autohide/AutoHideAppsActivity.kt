package com.austinauyeung.nyuma.c9.settings.ui.autohide

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.austinauyeung.nyuma.c9.settings.ui.SettingsContent
import com.austinauyeung.nyuma.c9.settings.ui.obtainSettings

/**
 * Auto-hide apps screen.
 */
class AutoHideAppsActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val settingsState = obtainSettings()

        setContent {
            SettingsContent(settingsState) {
                AutoHideAppsScreen(
                    settingsState = settingsState,
                    onNavigateBack = {
                        finish()
                    }
                )
            }
        }
    }
}
