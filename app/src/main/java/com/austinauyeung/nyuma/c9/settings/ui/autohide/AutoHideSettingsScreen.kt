package com.austinauyeung.nyuma.c9.settings.ui.autohide

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.res.stringResource
import com.austinauyeung.nyuma.c9.R
import com.austinauyeung.nyuma.c9.settings.domain.AppListType
import com.austinauyeung.nyuma.c9.settings.ui.DropdownPreferenceItem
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

    SettingsPage(R.string.settings_auto_hide_cursor_options, onNavigateBack) {
        PreferenceCategory(title = stringResource(R.string.autohide_locations)) {
            SwitchPreferenceItem(
                title = stringResource(R.string.autohide_text_fields),
                subtitle = stringResource(R.string.autohide_text_fields_description),
                checked = uiState.hideOnKeyboardOpen,
                onCheckedChange = { value ->
                    settingsState.updatePreference(value) { settings, v ->
                        settings.copy(hideOnKeyboardOpen = v)
                    }
                },
            )
            SwitchPreferenceItem(
                title = stringResource(R.string.autohide_lock_screen),
                subtitle = stringResource(R.string.autohide_lock_screen_description),
                checked = uiState.hideOnLockScreen,
                onCheckedChange = { value ->
                    settingsState.updatePreference(value) { settings, v ->
                        settings.copy(hideOnLockScreen = v)
                    }
                },
            )
        }
        PreferenceCategory(title = stringResource(R.string.autohide_applications)) {
            DropdownPreferenceItem(
                title = stringResource(R.string.autohide_application_list_type),
                subtitle =
                    when (uiState.applicationListType) {
                        AppListType.ALLOW_LIST -> stringResource(R.string.autohide_allow_list_description)
                        AppListType.DENY_LIST -> stringResource(R.string.autohide_deny_list_description)
                    },
                selectedOption = uiState.applicationListType,
                options =
                    listOf(
                        AppListType.ALLOW_LIST to stringResource(R.string.autohide_allow),
                        AppListType.DENY_LIST to stringResource(R.string.autohide_deny)
                    ),
                onOptionSelected = { value ->
                    settingsState.updatePreference(value) { settings, v ->
                        settings.copy(applicationListType = v)
                    }
                },
            )

            SimplePreferenceItem(
                title = stringResource(R.string.settings_apps),
                subtitle = stringResource(
                    if (uiState.applicationListType == AppListType.ALLOW_LIST) {
                        R.string.autohide_show_in_apps
                    } else {
                        R.string.autohide_hide_in_apps
                    }
                ),
                onClick = onNavigateToAutoHideAppsScreen
            )
        }
    }
}
