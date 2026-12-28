package com.austinauyeung.nyuma.c9.settings.ui.cursor

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.view.KeyEvent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import com.austinauyeung.nyuma.c9.core.constants.CursorConstants
import com.austinauyeung.nyuma.c9.core.constants.GestureConstants
import com.austinauyeung.nyuma.c9.core.domain.ScreenEdgeBehavior
import com.austinauyeung.nyuma.c9.core.logs.Logger
import com.austinauyeung.nyuma.c9.core.ui.KeyCaptureOverlay
import com.austinauyeung.nyuma.c9.core.ui.keyCaptureFeedback
import com.austinauyeung.nyuma.c9.cursor.domain.ControlScheme
import com.austinauyeung.nyuma.c9.settings.domain.AppListType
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
import kotlin.math.round

/**
 * Standard cursor settings screen.
 */
@Composable
fun CursorSettingsScreen(
    settingsState: SettingsState,
    onNavigateToCursorIcon: () -> Unit,
    onNavigateToLocationClickableIcon: () -> Unit,
    onNavigateToScrollToggleIcon: () -> Unit,
    onNavigateToClickableAppsScreen: () -> Unit,
    onNavigateToAssignScrollScreen: () -> Unit,
    onNavigateBack: () -> Unit
) {
    val uiState = settingsState.uiState.collectAsState().value.settings
    var showCursorKeyCaptureOverlay by remember { mutableStateOf(false) }
    var showColorPickerDialog by remember { mutableStateOf(false) }
    val inToggleControlScheme = uiState.controlScheme.isToggle

    val reservedKeys = remember(uiState.controlScheme) { reservedKeysFor(uiState.controlScheme) }
    val currentKeyDescription = reservedKeys[uiState.cursorActivationKey]?.let { stringResource(it) }

    SettingsPage(R.string.settings_standard_cursor, onNavigateBack) {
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
                currentKeyCode = uiState.cursorActivationKey,
                onCaptureKey = {
                    settingsState.requestHideAllOverlays()
                    showCursorKeyCaptureOverlay = true
                },
            )

            ClearKeyPreferenceItem(
                mode = stringResource(R.string.cursor_standard_mode),
                onClearKey = {
                    settingsState.requestHideAllOverlays()
                    settingsState.updateCursorActivationKey(OverlaySettings.KEY_NONE)
                },
            )

            if (showCursorKeyCaptureOverlay) {
                KeyCaptureOverlay(
                    restrictedKeys = setOf(uiState.gridActivationKey),
                    reservedKeys = reservedKeys,
                    onKeySelected = { settingsState.updateCursorActivationKey(it) },
                    onDismiss = { showCursorKeyCaptureOverlay = false },
                    showToast = keyCaptureFeedback(),
                )
            }
        }

        PreferenceCategory(title = stringResource(R.string.general_behavior)) {
            DropdownPreferenceItem(
                title = stringResource(R.string.cursor_control_scheme),
                subtitle =
                when (uiState.controlScheme) {
                    ControlScheme.STANDARD -> stringResource(R.string.cursor_standard_description)
                    ControlScheme.SWAPPED -> stringResource(R.string.cursor_swapped_description)
                    ControlScheme.DPAD_TOGGLE -> stringResource(R.string.cursor_dpad_description)
                    ControlScheme.NUMPAD_TOGGLE -> stringResource(R.string.cursor_numpad_description)
                    ControlScheme.TV -> stringResource(R.string.cursor_tv_description)
                },
                selectedOption = uiState.controlScheme,
                options =
                listOf(
                    ControlScheme.STANDARD to stringResource(R.string.cursor_standard),
                    ControlScheme.SWAPPED to stringResource(R.string.cursor_swapped),
                    ControlScheme.DPAD_TOGGLE to stringResource(R.string.cursor_dpad),
                    ControlScheme.NUMPAD_TOGGLE to stringResource(R.string.cursor_numpad),
                    ControlScheme.TV to stringResource(R.string.cursor_tv)
                ),
                onOptionSelected = { value ->
                    settingsState.updatePreference(value) { settings, v ->
                        settings.copy(controlScheme = v)
                    }
                },
            )

            SimplePreferenceItem(
                title = stringResource(R.string.settings_assign_scroll_buttons),
                subtitle = stringResource(R.string.cursor_assign_scroll_description),
                onClick = onNavigateToAssignScrollScreen,
                enabled = uiState.controlScheme == ControlScheme.TV
            )

            DropdownPreferenceItem(
                title = stringResource(R.string.cursor_screen_edge),
                subtitle =
                when (uiState.cursorEdgeBehavior) {
                    ScreenEdgeBehavior.NONE -> stringResource(R.string.cursor_edge_none_description)
                    ScreenEdgeBehavior.WRAP_AROUND -> stringResource(R.string.cursor_edge_wrap_description)
                    ScreenEdgeBehavior.AUTO_SCROLL -> stringResource(R.string.cursor_edge_scroll_description)
                },
                selectedOption = uiState.cursorEdgeBehavior,
                options =
                listOf(
                    ScreenEdgeBehavior.NONE to stringResource(R.string.cursor_edge_none),
                    ScreenEdgeBehavior.WRAP_AROUND to stringResource(R.string.cursor_edge_wrap),
                    ScreenEdgeBehavior.AUTO_SCROLL to stringResource(R.string.cursor_edge_scroll)
                ),
                onOptionSelected = { value ->
                    settingsState.updatePreference(value) { settings, v ->
                        settings.copy(cursorEdgeBehavior = v)
                    }
                },
            )

            SliderPreferenceItem(
                title = stringResource(R.string.cursor_speed),
                value = uiState.cursorSpeed.toFloat(),
                valueRange = CursorConstants.MIN_SPEED.toFloat()..CursorConstants.MAX_SPEED.toFloat(),
                valueText = uiState.cursorSpeed.toString(),
                onValueChange = { value ->
                    settingsState.updatePreference(value) { settings, v ->
                        settings.copy(cursorSpeed = v.toInt())
                    }
                },
                steps = 8,
            )

            SliderPreferenceItem(
                title = stringResource(R.string.cursor_acceleration),
                value = uiState.cursorAcceleration.toFloat(),
                valueRange = CursorConstants.MIN_ACCELERATION.toFloat()..CursorConstants.MAX_ACCELERATION.toFloat(),
                valueText = if (uiState.cursorAcceleration == 0) {
                    stringResource(R.string.cursor_no_acceleration, uiState.cursorAcceleration.toString())
                } else {
                    uiState.cursorAcceleration.toString()
                },
                onValueChange = { value ->
                    settingsState.updatePreference(value) { settings, v ->
                        settings.copy(cursorAcceleration = v.toInt())
                    }
                },
                steps = 9,
            )

            SliderPreferenceItem(
                title = stringResource(R.string.cursor_acceleration_start),
                value = uiState.cursorAccelerationStart.toFloat(),
                valueRange = GestureConstants.MIN_ACCELERATION_START.toFloat()..GestureConstants.MAX_ACCELERATION_START.toFloat(),
                valueText = stringResource(
                    R.string.general_activation_ms,
                    (round(uiState.cursorAccelerationStart / 100.0).toInt() * 100).toString()
                ),
                onValueChange = { value ->
                    settingsState.updatePreference(value) { settings, v ->
                        settings.copy(cursorAccelerationStart = v.toLong())
                    }
                },
                steps = 9,
            )

            SliderPreferenceItem(
                title = stringResource(R.string.cursor_acceleration_duration),
                value = uiState.cursorAccelerationDuration.toFloat(),
                valueRange = GestureConstants.MIN_ACCELERATION_DURATION.toFloat()..GestureConstants.MAX_ACCELERATION_DURATION.toFloat(),
                valueText = stringResource(
                    R.string.general_activation_ms,
                    (round(uiState.cursorAccelerationDuration / 100.0).toInt() * 100).toString()
                ),
                onValueChange = { value ->
                    settingsState.updatePreference(value) { settings, v ->
                        settings.copy(cursorAccelerationDuration = v.toLong())
                    }
                },
                steps = 9,
            )

//                SwitchPreferenceItem(
//                    title = "Long Press Hold",
//                    subtitle = "Press both action keys to toggle hold",
//                    checked = uiState.toggleHold,
//                    onCheckedChange = { value ->
//                        settingsState.updatePreference(value) { settings, v ->
//                            settings.copy(toggleHold = v)
//                        }
//                    },
//                )
        }

        PreferenceCategory(title = stringResource(R.string.cursor_adaptive)) {
            SwitchPreferenceItem(
                title = stringResource(R.string.cursor_show_clickable),
                subtitle = stringResource(R.string.cursor_show_clickable_description),
                checked = uiState.checkClickable,
                onCheckedChange = { value ->
                    settingsState.updatePreference(value) { settings, v ->
                        settings.copy(checkClickable = v)
                    }
                },
            )

            DropdownPreferenceItem(
                title = stringResource(R.string.autohide_application_list_type),
                subtitle =
                    when (uiState.clickableListType) {
                        AppListType.ALLOW_LIST -> stringResource(R.string.cursor_allow_list_description)
                        AppListType.DENY_LIST -> stringResource(R.string.cursor_deny_list_description)
                    },
                selectedOption = uiState.clickableListType,
                options =
                    listOf(
                        AppListType.ALLOW_LIST to stringResource(R.string.autohide_allow),
                        AppListType.DENY_LIST to stringResource(R.string.autohide_deny)
                    ),
                onOptionSelected = { value ->
                    settingsState.updatePreference(value) { settings, v ->
                        settings.copy(clickableListType = v)
                    }
                },
                enabled = uiState.checkClickable
            )

            SimplePreferenceItem(
                title = stringResource(R.string.settings_apps),
                subtitle = if (uiState.clickableListType == AppListType.ALLOW_LIST) {
                    stringResource(R.string.cursor_show_in_apps)
                } else {
                    stringResource(R.string.cursor_ignore_in_apps)
                },
                onClick = onNavigateToClickableAppsScreen,
                enabled = uiState.checkClickable
            )
        }

        PreferenceCategory(title = stringResource(R.string.cursor_appearance)) {
            SliderPreferenceItem(
                title = stringResource(R.string.cursor_size),
                value = uiState.cursorSize.toFloat(),
                valueRange = CursorConstants.MIN_SIZE.toFloat()..CursorConstants.MAX_SIZE.toFloat(),
                valueText = uiState.cursorSize.toString(),
                onValueChange = { value ->
                    settingsState.updatePreference(value) { settings, v ->
                        settings.copy(cursorSize = v.toInt())
                    }
                },
                steps = 8,
            )

            SwitchPreferenceItem(
                title = stringResource(R.string.cursor_smooth_corners),
                subtitle = stringResource(R.string.cursor_smooth_corners_description),
                checked = uiState.roundedCursorCorners,
                onCheckedChange = { value ->
                    settingsState.updatePreference(value) { settings, v ->
                        settings.copy(roundedCursorCorners = v)
                    }
                },
            )

            SimplePreferenceItem(
                title = stringResource(R.string.cursor_color),
                subtitle = stringResource(R.string.cursor_hex_color, uiState.standardCursorHex),
                onClick = { showColorPickerDialog = true }
            )

            SwitchPreferenceItem(
                title = stringResource(R.string.cursor_match_border),
                subtitle = stringResource(R.string.cursor_match_border_description),
                checked = uiState.standardCursorMatchBorder,
                onCheckedChange = { value ->
                    settingsState.updatePreference(value) { settings, v ->
                        settings.copy(standardCursorMatchBorder = v)
                    }
                },
            )

            if (showColorPickerDialog) {
                ColorPickerDialog(
                    initialColorHex = uiState.standardCursorHex,
                    onColorSelected = { newColorHex ->
                        settingsState.updatePreference(newColorHex) { settings, v ->
                            settings.copy(standardCursorHex = v)
                        }
                    },
                    onDismiss = { showColorPickerDialog = false },
                    title = stringResource(R.string.cursor_color)
                )
            }
        }

        PreferenceCategory(title = stringResource(R.string.cursor_custom_icon)) {
            SwitchPreferenceItem(
                title = stringResource(R.string.cursor_custom_icons),
                subtitle = stringResource(R.string.cursor_custom_icons_description),
                checked = uiState.useCustomCursorIcon,
                onCheckedChange = { value ->
                    settingsState.updatePreference(value) { settings, v ->
                        settings.copy(useCustomCursorIcon = v)
                    }
                },
            )

            SimplePreferenceItem(
                title = stringResource(R.string.settings_cursor_icon),
                subtitle = when {
                    uiState.cursorImagePath == null -> stringResource(R.string.cursor_default_icon_fallback)
                    else -> stringResource(R.string.cursor_update_icon)
                },
                onClick = onNavigateToCursorIcon,
                enabled = uiState.useCustomCursorIcon
            )

            SimplePreferenceItem(
                title = stringResource(R.string.settings_location_clickable_icon),
                subtitle = when {
                    !uiState.checkClickable -> stringResource(R.string.cursor_clickable_icon_disabled)
                    uiState.clickableImagePath == null -> stringResource(R.string.cursor_custom_icon_fallback)
                    else -> stringResource(R.string.cursor_update_icon)
                },
                onClick = onNavigateToLocationClickableIcon,
                enabled = uiState.useCustomCursorIcon && uiState.checkClickable,
            )

            SimplePreferenceItem(
                title = stringResource(R.string.settings_scroll_toggle_icon),
                subtitle = when {
                    !inToggleControlScheme -> stringResource(R.string.cursor_scroll_icon_disabled)
                    uiState.scrollToggleImagePath == null -> stringResource(R.string.settings_scroll_icon_missing)
                    else -> stringResource(R.string.cursor_update_icon)
                },
                onClick = onNavigateToScrollToggleIcon,
                enabled = uiState.useCustomCursorIcon && inToggleControlScheme
            )

        }
    }
}

// A key with a null label is still reserved, but has no action to describe.
internal fun reservedKeysFor(scheme: ControlScheme): Map<Int, Int?> =
    when (scheme) {
        ControlScheme.STANDARD -> mapOf(
            KeyEvent.KEYCODE_1 to R.string.cursor_key_zoom_out,
            KeyEvent.KEYCODE_2 to R.string.cursor_key_scroll_up,
            KeyEvent.KEYCODE_3 to R.string.cursor_key_zoom_in,
            KeyEvent.KEYCODE_4 to R.string.cursor_key_scroll_left,
            KeyEvent.KEYCODE_5 to R.string.cursor_key_select,
            KeyEvent.KEYCODE_6 to R.string.cursor_key_scroll_right,
            KeyEvent.KEYCODE_7 to null,
            KeyEvent.KEYCODE_8 to R.string.cursor_key_scroll_down,
            KeyEvent.KEYCODE_9 to null,
            KeyEvent.KEYCODE_STAR to null,
            KeyEvent.KEYCODE_0 to null,
            KeyEvent.KEYCODE_POUND to null,
            KeyEvent.KEYCODE_DPAD_UP to R.string.cursor_key_up,
            KeyEvent.KEYCODE_DPAD_DOWN to R.string.cursor_key_down,
            KeyEvent.KEYCODE_DPAD_LEFT to R.string.cursor_key_left,
            KeyEvent.KEYCODE_DPAD_RIGHT to R.string.cursor_key_right,
            KeyEvent.KEYCODE_DPAD_CENTER to R.string.cursor_key_select,
        )

        ControlScheme.SWAPPED -> mapOf(
            KeyEvent.KEYCODE_1 to R.string.cursor_key_zoom_out,
            KeyEvent.KEYCODE_2 to R.string.cursor_key_up,
            KeyEvent.KEYCODE_3 to R.string.cursor_key_zoom_in,
            KeyEvent.KEYCODE_4 to R.string.cursor_key_left,
            KeyEvent.KEYCODE_5 to R.string.cursor_key_select,
            KeyEvent.KEYCODE_6 to R.string.cursor_key_right,
            KeyEvent.KEYCODE_7 to null,
            KeyEvent.KEYCODE_8 to R.string.cursor_key_down,
            KeyEvent.KEYCODE_9 to null,
            KeyEvent.KEYCODE_STAR to null,
            KeyEvent.KEYCODE_0 to null,
            KeyEvent.KEYCODE_POUND to null,
            KeyEvent.KEYCODE_DPAD_UP to R.string.cursor_key_scroll_up,
            KeyEvent.KEYCODE_DPAD_DOWN to R.string.cursor_key_scroll_down,
            KeyEvent.KEYCODE_DPAD_LEFT to R.string.cursor_key_scroll_left,
            KeyEvent.KEYCODE_DPAD_RIGHT to R.string.cursor_key_scroll_right,
            KeyEvent.KEYCODE_DPAD_CENTER to null,
        )

        ControlScheme.DPAD_TOGGLE -> mapOf(
            KeyEvent.KEYCODE_1 to R.string.cursor_key_zoom_out,
            KeyEvent.KEYCODE_2 to null,
            KeyEvent.KEYCODE_3 to R.string.cursor_key_zoom_in,
            KeyEvent.KEYCODE_4 to null,
            KeyEvent.KEYCODE_5 to R.string.cursor_key_select,
            KeyEvent.KEYCODE_6 to null,
            KeyEvent.KEYCODE_7 to null,
            KeyEvent.KEYCODE_8 to null,
            KeyEvent.KEYCODE_9 to null,
            KeyEvent.KEYCODE_STAR to null,
            KeyEvent.KEYCODE_0 to null,
            KeyEvent.KEYCODE_POUND to null,
            KeyEvent.KEYCODE_DPAD_UP to R.string.cursor_key_up_scroll,
            KeyEvent.KEYCODE_DPAD_DOWN to R.string.cursor_key_down_scroll,
            KeyEvent.KEYCODE_DPAD_LEFT to R.string.cursor_key_left_scroll,
            KeyEvent.KEYCODE_DPAD_RIGHT to R.string.cursor_key_right_scroll,
            KeyEvent.KEYCODE_DPAD_CENTER to R.string.cursor_key_select,
        )

        ControlScheme.NUMPAD_TOGGLE -> mapOf(
            KeyEvent.KEYCODE_1 to R.string.cursor_key_zoom_out,
            KeyEvent.KEYCODE_2 to R.string.cursor_key_up_scroll,
            KeyEvent.KEYCODE_3 to R.string.cursor_key_zoom_in,
            KeyEvent.KEYCODE_4 to R.string.cursor_key_left_scroll,
            KeyEvent.KEYCODE_5 to R.string.cursor_key_select,
            KeyEvent.KEYCODE_6 to R.string.cursor_key_right_scroll,
            KeyEvent.KEYCODE_7 to null,
            KeyEvent.KEYCODE_8 to R.string.cursor_key_down_scroll,
            KeyEvent.KEYCODE_9 to null,
            KeyEvent.KEYCODE_STAR to null,
            KeyEvent.KEYCODE_0 to null,
            KeyEvent.KEYCODE_POUND to null,
            KeyEvent.KEYCODE_DPAD_UP to null,
            KeyEvent.KEYCODE_DPAD_DOWN to null,
            KeyEvent.KEYCODE_DPAD_LEFT to null,
            KeyEvent.KEYCODE_DPAD_RIGHT to null,
            KeyEvent.KEYCODE_DPAD_CENTER to R.string.cursor_key_select,
        )

        ControlScheme.TV -> emptyMap()
    }

@Composable
internal fun rememberUnifiedImagePickerLauncher(
    onPicked: (Uri) -> Unit,
): UnifiedImagePickerLauncher {
    val intentLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            result.data?.data?.let(onPicked)
        }
    }

    val pickVisualMediaLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        uri?.let(onPicked)
    }

    return remember(intentLauncher, pickVisualMediaLauncher) {
        UnifiedImagePickerLauncher(intentLauncher, pickVisualMediaLauncher)
    }
}

class UnifiedImagePickerLauncher(
    private val intentLauncher: ActivityResultLauncher<Intent>,
    private val pickVisualMediaLauncher: ActivityResultLauncher<PickVisualMediaRequest>
) {
    fun launch(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            try {
                Logger.d("Launching PickVisualMedia")
                pickVisualMediaLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                return
            } catch (e: Exception) {
                Logger.e("PickVisualMedia launch failed, falling back to Intent", e)
            }
        }

        val intents = mutableListOf<Intent>()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intents += Intent(MediaStore.ACTION_PICK_IMAGES).apply {
                type = "image/*"
                putExtra(MediaStore.EXTRA_PICK_IMAGES_MAX, 1)
            }
        }
        intents += listOf(
            Intent(Intent.ACTION_GET_CONTENT).apply {
                type = "image/*"
                addCategory(Intent.CATEGORY_OPENABLE)
            },
            Intent(Intent.ACTION_PICK).apply {
                setDataAndType(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, "image/*")
            }
        )

        for (intent in intents) {
            try {
                if (intent.resolveActivity(context.packageManager) != null) {
                    Logger.d("Launching fallback intent: $intent")
                    intentLauncher.launch(intent)
                    return
                }
            } catch (e: Exception) {
                Logger.e("Failed to launch fallback intent", e)
            }
        }

        Logger.e("No available image pickers found")
    }
}
