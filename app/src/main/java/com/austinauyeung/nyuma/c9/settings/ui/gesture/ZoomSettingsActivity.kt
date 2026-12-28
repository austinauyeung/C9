package com.austinauyeung.nyuma.c9.settings.ui.gesture

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.austinauyeung.nyuma.c9.settings.ui.SettingsContent
import com.austinauyeung.nyuma.c9.settings.ui.obtainSettings

/**
 * Zoom settings screen.
 */
class ZoomSettingsActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val settingsState = obtainSettings()

        setContent {
            SettingsContent(settingsState) {
                ZoomSettingsScreen(
                    settingsState = settingsState,
                    onNavigateBack = {
                        finish()
                    },
                )
            }
        }
    }
}
