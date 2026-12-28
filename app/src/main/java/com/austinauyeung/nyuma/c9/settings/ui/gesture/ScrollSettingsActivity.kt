package com.austinauyeung.nyuma.c9.settings.ui.gesture

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.austinauyeung.nyuma.c9.settings.ui.SettingsContent
import com.austinauyeung.nyuma.c9.settings.ui.obtainSettings

/**
 * Scroll settings screen.
 */
class ScrollSettingsActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val settingsState = obtainSettings()

        setContent {
            SettingsContent(settingsState) {
                ScrollSettingsScreen(
                    settingsState = settingsState,
                    onNavigateBack = {
                        finish()
                    },
                )
            }
        }
    }
}
