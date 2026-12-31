package com.austinauyeung.nyuma.c9.settings.ui.cursor

import androidx.compose.runtime.Composable
import com.austinauyeung.nyuma.c9.settings.ui.AppListScreen
import com.austinauyeung.nyuma.c9.settings.ui.SettingsState

@Composable
fun ClickableAppsScreen(
    settingsState: SettingsState,
    onNavigateBack: () -> Unit
) {
    AppListScreen(
        settingsState = settingsState,
        getter = { it.clickableApps },
        setter = { settings, packages -> settings.copy(clickableApps = packages) },
        onNavigateBack = onNavigateBack,
    )
}
