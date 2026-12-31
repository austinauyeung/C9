package com.austinauyeung.nyuma.c9.settings.ui.grid

import android.view.KeyEvent
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Warning
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import com.austinauyeung.nyuma.c9.R
import com.austinauyeung.nyuma.c9.core.constants.GridConstants
import com.austinauyeung.nyuma.c9.core.ui.KeyCaptureOverlay
import com.austinauyeung.nyuma.c9.core.ui.keyCaptureFeedback
import com.austinauyeung.nyuma.c9.grid.domain.GridLineVisibility
import com.austinauyeung.nyuma.c9.settings.domain.OverlaySettings
import com.austinauyeung.nyuma.c9.settings.ui.ClearKeyPreferenceItem
import com.austinauyeung.nyuma.c9.settings.ui.ColorPickerDialog
import com.austinauyeung.nyuma.c9.settings.ui.DropdownPreferenceItem
import com.austinauyeung.nyuma.c9.settings.ui.NoteItem
import com.austinauyeung.nyuma.c9.settings.ui.PreferenceCategory
import com.austinauyeung.nyuma.c9.settings.ui.SetKeyPreferenceItem
import com.austinauyeung.nyuma.c9.settings.ui.SettingsPage
import com.austinauyeung.nyuma.c9.settings.ui.SettingsState
import com.austinauyeung.nyuma.c9.settings.ui.SimplePreferenceItem
import com.austinauyeung.nyuma.c9.settings.ui.SliderPreferenceItem
import com.austinauyeung.nyuma.c9.settings.ui.SwitchPreferenceItem

private val reservedKeys = buildMap<Int, Int?> {
    for (key in KeyEvent.KEYCODE_1..KeyEvent.KEYCODE_9) put(key, R.string.grid_key_click_cell)
    put(KeyEvent.KEYCODE_STAR, R.string.cursor_key_zoom_out)
    put(KeyEvent.KEYCODE_0, R.string.cursor_key_zoom_in)
    put(KeyEvent.KEYCODE_POUND, null)
    put(KeyEvent.KEYCODE_DPAD_UP, R.string.cursor_key_scroll_up)
    put(KeyEvent.KEYCODE_DPAD_DOWN, R.string.cursor_key_scroll_down)
    put(KeyEvent.KEYCODE_DPAD_LEFT, R.string.cursor_key_scroll_left)
    put(KeyEvent.KEYCODE_DPAD_RIGHT, R.string.cursor_key_scroll_right)
    put(KeyEvent.KEYCODE_DPAD_CENTER, R.string.grid_key_double_tap)
}

/**
 * Grid cursor settings screen.
 */
@Composable
fun GridSettingsScreen(
    settingsState: SettingsState,
    onNavigateBack: () -> Unit,
) {
    val uiState = settingsState.uiState.collectAsState().value.settings
    var showGridKeyCaptureOverlay by remember { mutableStateOf(false) }
    var showBackgroundColorPickerDialog by remember { mutableStateOf(false) }
    var showLinesColorPickerDialog by remember { mutableStateOf(false) }
    var showNumbersColorPickerDialog by remember { mutableStateOf(false) }

    val currentKeyDescription = when (val label = reservedKeys[uiState.gridActivationKey]) {
        null -> null
        R.string.grid_key_click_cell -> stringResource(
            R.string.grid_key_click_cell,
            (uiState.gridActivationKey - KeyEvent.KEYCODE_1 + 1).toString()
        )
        else -> stringResource(label)
    }

    SettingsPage(R.string.settings_grid_cursor, onNavigateBack) {
        PreferenceCategory(title = stringResource(R.string.cursor_activation)) {
            if (currentKeyDescription != null) {
                NoteItem(
                    title = stringResource(R.string.cursor_key_overridden, currentKeyDescription),
                    icon = Icons.Default.Warning,
                    contentDescription = stringResource(R.string.general_warning),
                    color = Color(0xFFFFF4E6),
                )
            }

            SetKeyPreferenceItem(
                title = stringResource(R.string.cursor_set_activation_key),
                currentKeyCode = uiState.gridActivationKey,
                onCaptureKey = {
                    settingsState.requestHideAllOverlays()
                    showGridKeyCaptureOverlay = true
                },
            )

            ClearKeyPreferenceItem(
                mode = stringResource(R.string.grid_mode),
                onClearKey = {
                    settingsState.requestHideAllOverlays()
                    settingsState.updateGridActivationKey(OverlaySettings.KEY_NONE)
                },
            )

            if (showGridKeyCaptureOverlay) {
                KeyCaptureOverlay(
                    restrictedKeys = setOf(uiState.cursorActivationKey),
                    reservedKeys = reservedKeys,
                    onKeySelected = { settingsState.updateGridActivationKey(it) },
                    onDismiss = { showGridKeyCaptureOverlay = false },
                    showToast = keyCaptureFeedback(),
                )
            }
        }

        PreferenceCategory(title = stringResource(R.string.general_behavior)) {
            SliderPreferenceItem(
                title = stringResource(R.string.grid_levels),
                value = uiState.gridLevels.toFloat(),
                valueRange = GridConstants.MIN_LEVELS.toFloat()..GridConstants.MAX_LEVELS.toFloat(),
                steps = 1,
                valueText =
                when (uiState.gridLevels) {
                    2 -> stringResource(R.string.settings_grid_levels_2)
                    3 -> stringResource(R.string.settings_grid_levels_3)
                    else -> stringResource(R.string.settings_grid_levels_4)
                },
                onValueChange = { value ->
                    settingsState.updatePreference(value) { settings, v ->
                        settings.copy(gridLevels = v.toInt())
                    }
                },
            )
            SwitchPreferenceItem(
                title = stringResource(R.string.grid_persistent_overlay),
                subtitle = stringResource(R.string.grid_persistent_overlay_description),
                checked = uiState.persistOverlay,
                onCheckedChange = { value ->
                    settingsState.updatePreference(value) { settings, v ->
                        settings.copy(persistOverlay = v)
                    }
                },
            )
        }

        PreferenceCategory(title = stringResource(R.string.cursor_appearance)) {
            SimplePreferenceItem(
                title = stringResource(R.string.grid_background_color),
                subtitle = stringResource(R.string.grid_hex_color, uiState.gridCursorBackgroundHex),
                onClick = { showBackgroundColorPickerDialog = true }
            )

            if (showBackgroundColorPickerDialog) {
                ColorPickerDialog(
                    initialColorHex = uiState.gridCursorBackgroundHex,
                    onColorSelected = { newColorHex ->
                        settingsState.updatePreference(newColorHex) { settings, v ->
                            settings.copy(gridCursorBackgroundHex = v)
                        }
                    },
                    onDismiss = { showBackgroundColorPickerDialog = false },
                    title = stringResource(R.string.grid_background_color)
                )
            }

            SwitchPreferenceItem(
                title = stringResource(R.string.grid_keep_transparent),
                subtitle = stringResource(R.string.grid_keep_transparent_description),
                checked = uiState.keepCurrentGridTransparent,
                onCheckedChange = { value ->
                    settingsState.updatePreference(value) { settings, v ->
                        settings.copy(keepCurrentGridTransparent = v)
                    }
                },
            )

            SimplePreferenceItem(
                title = stringResource(R.string.grid_lines_color),
                subtitle = stringResource(R.string.grid_hex_color, uiState.gridCursorLinesHex),
                onClick = { showLinesColorPickerDialog = true }
            )

            if (showLinesColorPickerDialog) {
                ColorPickerDialog(
                    initialColorHex = uiState.gridCursorLinesHex,
                    onColorSelected = { newColorHex ->
                        settingsState.updatePreference(newColorHex) { settings, v ->
                            settings.copy(gridCursorLinesHex = v)
                        }
                    },
                    onDismiss = { showLinesColorPickerDialog = false },
                    title = stringResource(R.string.grid_lines_color)
                )
            }

            SliderPreferenceItem(
                title = stringResource(R.string.grid_line_width),
                value = uiState.gridCursorLineWidth.toFloat(),
                valueRange = GridConstants.GRID_LINE_MIN_WIDTH.toFloat()..GridConstants.GRID_LINE_MAX_WIDTH.toFloat(),
                steps = 3,
                valueText = uiState.gridCursorLineWidth.toString(),
                onValueChange = { value ->
                    settingsState.updatePreference(value) { settings, v ->
                        settings.copy(gridCursorLineWidth = v.toInt())
                    }
                },
            )

            DropdownPreferenceItem(
                title = stringResource(R.string.grid_lines),
                subtitle = when (uiState.gridLineVisibility) {
                    GridLineVisibility.SHOW_ALL -> stringResource(R.string.grid_show_lines_description)
                    GridLineVisibility.FINAL_LEVEL_ONLY -> stringResource(R.string.grid_final_lines_description)
                    GridLineVisibility.HIDE_ALL -> stringResource(R.string.grid_hide_lines_description)
                },
                selectedOption = uiState.gridLineVisibility,
                options = listOf(
                    GridLineVisibility.SHOW_ALL to stringResource(R.string.grid_show),
                    GridLineVisibility.FINAL_LEVEL_ONLY to stringResource(R.string.grid_final),
                    GridLineVisibility.HIDE_ALL to stringResource(R.string.grid_hide)
                ),
                onOptionSelected = { value ->
                    settingsState.updatePreference(value) { settings, v ->
                        settings.copy(gridLineVisibility = v)
                    }
                },
            )

            SwitchPreferenceItem(
                title = stringResource(R.string.grid_use_pointer),
                subtitle = stringResource(R.string.grid_use_pointer_description),
                checked = uiState.showGridPointer,
                onCheckedChange = { enabled ->
                    settingsState.updatePreference(enabled) { settings, value ->
                        settings.copy(showGridPointer = value)
                    }
                },
            )

            SimplePreferenceItem(
                title = stringResource(R.string.grid_numbers_color),
                enabled = !uiState.showGridPointer && !uiState.hideNumbers,
                subtitle = stringResource(R.string.grid_hex_color, uiState.gridCursorNumbersHex),
                onClick = { showNumbersColorPickerDialog = true }
            )

            if (showNumbersColorPickerDialog) {
                ColorPickerDialog(
                    initialColorHex = uiState.gridCursorNumbersHex,
                    onColorSelected = { newColorHex ->
                        settingsState.updatePreference(newColorHex) { settings, v ->
                            settings.copy(gridCursorNumbersHex = v)
                        }
                    },
                    onDismiss = { showNumbersColorPickerDialog = false },
                    title = stringResource(R.string.grid_numbers_color)
                )
            }

            SwitchPreferenceItem(
                title = stringResource(R.string.grid_hide_numbers),
                subtitle = stringResource(R.string.grid_hide_numbers_description),
                enabled = !uiState.showGridPointer,
                checked = uiState.showGridPointer || uiState.hideNumbers,
                onCheckedChange = { value ->
                    settingsState.updatePreference(value) { settings, v ->
                        settings.copy(hideNumbers = v)
                    }
                },
            )

            SliderPreferenceItem(
                title = stringResource(R.string.grid_font_size),
                value = uiState.gridCursorFontSize.toFloat(),
                valueRange = GridConstants.GRID_MIN_FONT_SIZE.toFloat()..GridConstants.GRID_MAX_FONT_SIZE.toFloat(),
                steps = 5,
                valueText = stringResource(R.string.grid_font_percent, uiState.gridCursorFontSize.toString()),
                onValueChange = { value ->
                    settingsState.updatePreference(value) { settings, v ->
                        settings.copy(gridCursorFontSize = v.toInt())
                    }
                },
                enabled = !uiState.showGridPointer && !uiState.hideNumbers
            )
        }
    }
}
