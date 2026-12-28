package com.austinauyeung.nyuma.c9.settings.ui.cursor

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.core.app.ActivityOptionsCompat
import com.austinauyeung.nyuma.c9.settings.ui.SettingsContent
import com.austinauyeung.nyuma.c9.settings.ui.obtainSettings

/**
 * Standard cursor settings screen.
 */
class CursorSettingsActivity : ComponentActivity() {
    private fun startCustomActivity(context: Context, activityClass: Class<*>) {
        val intent = Intent(context, activityClass)
        val options = ActivityOptionsCompat.makeBasic()
        context.startActivity(intent, options.toBundle())
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val settingsState = obtainSettings()

        setContent {
            SettingsContent(settingsState) {
                CursorSettingsScreen(
                    settingsState = settingsState,
                    onNavigateToCursorIcon = { startCustomActivity(this, CursorIconActivity::class.java) },
                    onNavigateToLocationClickableIcon = { startCustomActivity(this, LocationClickableIconActivity::class.java) },
                    onNavigateToScrollToggleIcon = { startCustomActivity(this, ScrollToggleIconActivity::class.java) },
                    onNavigateToClickableAppsScreen = { startCustomActivity(this, ClickableAppsActivity::class.java) },
                    onNavigateToAssignScrollScreen = { startCustomActivity(this, AssignScrollActivity::class.java) },
                    onNavigateBack = {
                        finish()
                    },
                )
            }
        }
    }
}
