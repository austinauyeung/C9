package com.austinauyeung.nyuma.c9.settings.ui.cursor

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.platform.LocalContext
import com.austinauyeung.nyuma.c9.R
import com.austinauyeung.nyuma.c9.settings.domain.IconRole
import com.austinauyeung.nyuma.c9.settings.ui.SettingsState

@Composable
fun ScrollToggleIconScreen(
    settingsState: SettingsState,
    onNavigateBack: () -> Unit,
) {
    val settings = settingsState.uiState.collectAsState().value.settings
    val context = LocalContext.current
    IconEditor(
        title = R.string.settings_scroll_toggle_icon,
        fallback = R.string.settings_scroll_toggle_icon_fallback,
        path = settings.scrollToggleImagePath,
        alignment = settings.scrollToggleImageAlignment,
        enabled = settings.useCustomCursorIcon && settings.controlScheme.isToggle,
        onIconChange = { uri -> settingsState.replaceIcon(IconRole.SCROLL_TOGGLE, context, uri) },
        onAlign = { alignment ->
            settingsState.updatePreference(alignment) { current, value -> current.copy(scrollToggleImageAlignment = value) }
        },
        onNavigateBack = onNavigateBack,
    )
}
