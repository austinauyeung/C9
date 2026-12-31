package com.austinauyeung.nyuma.c9.settings.ui.cursor

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.platform.LocalContext
import com.austinauyeung.nyuma.c9.R
import com.austinauyeung.nyuma.c9.settings.domain.IconRole
import com.austinauyeung.nyuma.c9.settings.ui.SettingsState

@Composable
fun LocationClickableIconScreen(
    settingsState: SettingsState,
    onNavigateBack: () -> Unit,
) {
    val settings = settingsState.uiState.collectAsState().value.settings
    val context = LocalContext.current
    IconEditor(
        title = R.string.settings_location_clickable_icon,
        fallback = R.string.settings_location_clickable_icon_fallback,
        path = settings.clickableImagePath,
        alignment = settings.clickableImageAlignment,
        enabled = settings.useCustomCursorIcon,
        onIconChange = { uri -> settingsState.replaceIcon(IconRole.CLICKABLE, context, uri) },
        onAlign = { alignment ->
            settingsState.updatePreference(alignment) { current, value -> current.copy(clickableImageAlignment = value) }
        },
        onNavigateBack = onNavigateBack,
    )
}
