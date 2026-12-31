package com.austinauyeung.nyuma.c9.settings.ui

import android.os.Build
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import com.austinauyeung.nyuma.c9.R
import com.austinauyeung.nyuma.c9.core.util.VersionUtil

@Composable
fun DebugOptionsScreen(
    settingsState: SettingsState,
    onNavigateBack: () -> Unit
) {
    val uiState by settingsState.uiState.collectAsState()
    var showShizukuDialog by remember { mutableStateOf(false) }
    var showPassthroughDialog by remember { mutableStateOf(false) }
    var showTouchscreenDialog by remember { mutableStateOf(false) }

    SettingsPage(R.string.settings_developer_options, onNavigateBack) {
//            PreferenceCategory(title = "Logging") {
//                SwitchPreferenceItem(
//                    title = "Collect Logs",
//                    subtitle = "Logs will be written to the log screen",
//                    checked = uiState.settings.collectLogs,
//                    onCheckedChange = { value ->
//                        settingsState.updatePreference(value) { settings, v ->
//                            settings.copy(collectLogs = v)
//                        }
//                    }
//                )
//                SimplePreferenceItem(
//                    title = "Log Screen",
//                    subtitle = "View application logs",
//                    onClick = onNavigateToLogScreen,
//                )
//            }

        PreferenceCategory(title = stringResource(R.string.general_shizuku)) {
            SwitchPreferenceItem(
                title = stringResource(R.string.general_shizuku_enable),
                subtitle = stringResource(R.string.general_shizuku_summary),
                checked = uiState.settings.enableShizukuIntegration,
                onCheckedChange = { newValue ->
                    if (newValue && !uiState.settings.enableShizukuIntegration) {
                        showShizukuDialog = true
                    } else {
                        settingsState.updateEnableShizukuIntegration(newValue)
                    }
                },
                enabled = !VersionUtil.belowVersion(Build.VERSION_CODES.O)
            )

            SwitchPreferenceItem(
                title = stringResource(R.string.general_android_7_override),
                subtitle = stringResource(R.string.general_android_7_override_summary),
                checked = uiState.settings.overrideAndroid7,
                onCheckedChange = { value ->
                    settingsState.updatePreference(value) { settings, v ->
                        settings.copy(overrideAndroid7 = v, enableShizukuIntegration = !v)
                    }
                },
                enabled = VersionUtil.belowVersion(Build.VERSION_CODES.O)
            )
        }

        if (showShizukuDialog) {
            AlertDialog(
                onDismissRequest = { showShizukuDialog = false },
                title = { Text(stringResource(R.string.general_shizuku_enable)) },
                text = {
                    Text(stringResource(R.string.general_shizuku_message))
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            settingsState.updateEnableShizukuIntegration(true)
                            showShizukuDialog = false
                        }
                    ) {
                        Text(stringResource(R.string.general_enable))
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = { showShizukuDialog = false }
                    ) {
                        Text(stringResource(R.string.general_cancel))
                    }
                }
            )
        }

        PreferenceCategory(title = stringResource(R.string.general_gestures)) {
            SwitchPreferenceItem(
                title = stringResource(R.string.general_overlap_gestures),
                subtitle = stringResource(R.string.general_overlap_gestures_summary),
                checked = uiState.settings.allowOverlappingGestures,
                onCheckedChange = { value ->
                    settingsState.updatePreference(value) { settings, v ->
                        settings.copy(allowOverlappingGestures = v)
                    }
                },
            )
            SwitchPreferenceItem(
                title = stringResource(R.string.general_improve_gestures),
                subtitle = stringResource(R.string.general_improve_gestures_summary),
                checked = uiState.settings.forceSmootherGestures,
                onCheckedChange = { value ->
                    settingsState.updatePreference(value) { settings, v ->
                        settings.copy(forceSmootherGestures = v)
                    }
                },
            )

            if (uiState.settings.forceSmootherGestures && Build.VERSION.SDK_INT !in Build.VERSION_CODES.O..Build.VERSION_CODES.Q) {
                NoteItem(
                    title = stringResource(R.string.general_device_warning),
                    icon = Icons.Default.Warning,
                    contentDescription = stringResource(R.string.general_warning),
                    color = Color(0xFFFFF4E6),
                )
            }
        }

        PreferenceCategory(title = stringResource(R.string.general_display)) {
            SwitchPreferenceItem(
                title = stringResource(R.string.general_physical_size),
                subtitle = stringResource(R.string.general_physical_size_summary),
                checked = uiState.settings.usePhysicalSize,
                onCheckedChange = { value ->
                    settingsState.updatePreference(value) { settings, v ->
                        settings.copy(usePhysicalSize = v)
                    }
                },
            )
        }

        PreferenceCategory(title = stringResource(R.string.general_experimental)) {
            SwitchPreferenceItem(
                title = stringResource(R.string.general_disable_touch),
                subtitle = stringResource(R.string.general_disable_touch_summary),
                checked = uiState.settings.disableTouchscreen,
                onCheckedChange = { newValue ->
                    if (newValue && !uiState.settings.disableTouchscreen) {
                        showTouchscreenDialog = true
                    } else {
                        settingsState.updateDisableTouchscreen(newValue)
                    }
                },
            )

            SwitchPreferenceItem(
                title = stringResource(R.string.general_ignore_numpad),
                subtitle = stringResource(R.string.general_ignore_numpad_summary),
                checked = uiState.settings.ignoreNumpad,
                onCheckedChange = { value ->
                    settingsState.updatePreference(value) { settings, v ->
                        settings.copy(ignoreNumpad = v)
                    }
                },
            )

            SwitchPreferenceItem(
                title = stringResource(R.string.general_passthrough),
                subtitle = stringResource(R.string.general_passthrough_summary),
                checked = uiState.settings.allowPassthrough,
                onCheckedChange = { newValue ->
                    if (newValue && !uiState.settings.allowPassthrough) {
                        showPassthroughDialog = true
                    } else {
                        settingsState.updateAllowPassthrough(newValue)
                    }
                },
            )
        }

        if (showPassthroughDialog) {
            AlertDialog(
                onDismissRequest = { showPassthroughDialog = false },
                title = { Text(stringResource(R.string.general_passthrough)) },
                text = {
                    Text(stringResource(R.string.general_passthrough_message))
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            settingsState.updateAllowPassthrough(true)
                            showPassthroughDialog = false
                        }
                    ) {
                        Text(stringResource(R.string.general_enable))
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = { showPassthroughDialog = false }
                    ) {
                        Text(stringResource(R.string.general_cancel))
                    }
                }
            )
        }

        if (showTouchscreenDialog) {
            AlertDialog(
                onDismissRequest = { showTouchscreenDialog = false },
                title = { Text(stringResource(R.string.general_disable_touch)) },
                text = {
                    Text(stringResource(R.string.general_disable_touch_message))
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            settingsState.updateDisableTouchscreen(true)
                            showTouchscreenDialog = false
                        }
                    ) {
                        Text(stringResource(R.string.general_disable))
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = { showTouchscreenDialog = false }
                    ) {
                        Text(stringResource(R.string.general_cancel))
                    }
                }
            )
        }
    }
}
