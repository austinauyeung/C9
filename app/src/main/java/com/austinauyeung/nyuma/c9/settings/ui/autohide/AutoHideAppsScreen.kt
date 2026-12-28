package com.austinauyeung.nyuma.c9.settings.ui.autohide

import androidx.compose.runtime.Composable
import com.austinauyeung.nyuma.c9.settings.ui.AppListScreen
import com.austinauyeung.nyuma.c9.settings.ui.SettingsState

@Composable
fun AutoHideAppsScreen(
    settingsState: SettingsState,
    onNavigateBack: () -> Unit
) {
    AppListScreen(
        settingsState = settingsState,
        getter = { it.autoHideApps },
        setter = { settings, packages -> settings.copy(autoHideApps = packages) },
        onNavigateBack = onNavigateBack,
    )
}
