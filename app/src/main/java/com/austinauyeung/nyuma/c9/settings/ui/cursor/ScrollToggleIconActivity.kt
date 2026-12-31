package com.austinauyeung.nyuma.c9.settings.ui.cursor

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.austinauyeung.nyuma.c9.settings.ui.SettingsContent
import com.austinauyeung.nyuma.c9.settings.ui.obtainSettings

/**
 * Scroll toggle icon settings.
 */
class ScrollToggleIconActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val settingsState = obtainSettings()

        setContent {
            SettingsContent(settingsState) {
                ScrollToggleIconScreen(
                    settingsState = settingsState,
                    onNavigateBack = {
                        finish()
                    },
                )
            }
        }
    }
}
