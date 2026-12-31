package com.austinauyeung.nyuma.c9.settings.ui.autohide

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.austinauyeung.nyuma.c9.R
import com.austinauyeung.nyuma.c9.settings.ui.PreferenceCategory
import com.austinauyeung.nyuma.c9.settings.ui.SettingsPage
import com.austinauyeung.nyuma.c9.settings.ui.SettingsState
import com.austinauyeung.nyuma.c9.settings.ui.SimplePreferenceItem
import com.austinauyeung.nyuma.c9.settings.ui.SwitchPreferenceItem

@Composable
fun AutoHideSettingsScreen(
    settingsState: SettingsState,
    onNavigateBack: () -> Unit,
    onNavigateToAutoHideAppsScreen: () -> Unit
) {
    val uiState = settingsState.uiState.collectAsState().value.settings
    val rules = uiState.cursorRules
    val count = rules.exceptions.size
    var choosingDefault by rememberSaveable { mutableStateOf(false) }

    SettingsPage(R.string.settings_auto_hide_cursor_options, onNavigateBack) {
        PreferenceCategory(title = stringResource(R.string.autohide_locations)) {
            SwitchPreferenceItem(
                title = stringResource(R.string.autohide_text_fields),
                checked = uiState.hideOnKeyboardOpen,
                onCheckedChange = { value ->
                    settingsState.updatePreference(value) { settings, v ->
                        settings.copy(hideOnKeyboardOpen = v)
                    }
                },
            )
            SwitchPreferenceItem(
                title = stringResource(R.string.autohide_lock_screen),
                checked = uiState.hideOnLockScreen,
                onCheckedChange = { value ->
                    settingsState.updatePreference(value) { settings, v ->
                        settings.copy(hideOnLockScreen = v)
                    }
                },
            )
        }
        PreferenceCategory(title = stringResource(R.string.autohide_applications)) {
            SimplePreferenceItem(
                title = stringResource(R.string.cursor_behavior_default),
                subtitle = rules.defaultBehavior.label(),
                onClick = { choosingDefault = true },
            )
            SimplePreferenceItem(
                title = stringResource(R.string.cursor_behavior_exceptions),
                subtitle = if (count == 0) stringResource(R.string.cursor_behavior_no_exceptions)
                else pluralStringResource(R.plurals.cursor_behavior_exception_count, count, count),
                onClick = onNavigateToAutoHideAppsScreen,
            )
        }
    }

    if (choosingDefault) {
        CursorBehaviorDialog(
            settings = uiState,
            onDismiss = { choosingDefault = false },
            onSelect = { behavior ->
                if (behavior != null && behavior != rules.defaultBehavior) {
                    settingsState.updatePreference(behavior) { settings, value ->
                        settings.copy(cursorRules = settings.cursorRules.copy(defaultBehavior = value))
                    }
                }
                choosingDefault = false
            },
        )
    }
}
