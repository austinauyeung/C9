package com.austinauyeung.nyuma.c9.settings.ui

import android.content.Intent
import android.provider.Settings
import android.view.KeyEvent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.core.graphics.toColorInt
import com.austinauyeung.nyuma.c9.BuildConfig
import com.austinauyeung.nyuma.c9.C9
import com.austinauyeung.nyuma.c9.R
import com.austinauyeung.nyuma.c9.core.constants.ApplicationConstants
import com.austinauyeung.nyuma.c9.core.shizuku.ShizukuConnection
import com.austinauyeung.nyuma.c9.core.shizuku.ShizukuStatus
import com.austinauyeung.nyuma.c9.cursor.domain.ControlScheme
import com.austinauyeung.nyuma.c9.settings.domain.OverlaySettings

/**
 * Main settings screen.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    settingsState: SettingsState,
    onNavigateToGridSettings: () -> Unit,
    onNavigateToCursorSettings: () -> Unit,
    onNavigateToDebugOptions: () -> Unit,
    onNavigateToAutoHideSettings: () -> Unit,
    onNavigateToCommonGestureSettings: () -> Unit,
    onNavigateToScrollSettings: () -> Unit,
    onNavigateToZoomSettings: () -> Unit
) {
    val uiState by settingsState.uiState.collectAsState()
    val context = LocalContext.current

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.settings_title)) },
            )
        },
    ) { paddingValues ->
        Column(
            modifier =
            Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .verticalScroll(rememberScrollState()),
        ) {
            if (BuildConfig.DEBUG) {
                NoteItem(
                    stringResource(R.string.general_prerelease),
                    Icons.Default.Info,
                    stringResource(R.string.general_information),
                )
            }

            PermissionStatusBanner(
                title = stringResource(R.string.general_accessibility_service),
                status = uiState.isAccessibilityServiceEnabled,
                onClickAction = {
                    context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                },
            )

            if (uiState.settings.enableShizukuIntegration) {
                val shizukuStatus = ShizukuConnection.statusFlow.collectAsState().value
                PermissionStatusBanner(
                    title = stringResource(R.string.general_shizuku_service),
                    status = shizukuStatus == ShizukuStatus.READY,
                    onClickAction = {
                        when (shizukuStatus) {
                            ShizukuStatus.PERMISSION_REQUIRED -> ShizukuConnection.requestPermission(forceRequest = true)
                            ShizukuStatus.ERROR, ShizukuStatus.NOT_AVAILABLE -> C9.getInstance().retryShizuku()
                            else -> {}
                        }
                    }
                )
            }

            PreferenceCategory(title = stringResource(R.string.general_input_modes)) {
                SimplePreferenceItem(
                    title = stringResource(R.string.settings_grid_cursor),
                    subtitle =
                    if (uiState.settings.gridActivationKey == OverlaySettings.KEY_NONE) {
                        stringResource(R.string.general_unmapped)
                    } else {
                        stringResource(R.string.general_mapped)
                    },
                    onClick = onNavigateToGridSettings,
                )

                SimplePreferenceItem(
                    title = stringResource(R.string.settings_standard_cursor),
                    subtitle =
                    if (uiState.settings.cursorActivationKey == OverlaySettings.KEY_NONE) {
                        stringResource(R.string.general_unmapped)
                    } else {
                        stringResource(R.string.general_mapped)
                    },
                    onClick = onNavigateToCursorSettings,
                )
            }

            PreferenceCategory(title = stringResource(R.string.general_behavior)) {
                SimplePreferenceItem(
                    title = stringResource(R.string.settings_auto_hide_cursor_options),
                    subtitle = stringResource(R.string.general_auto_hide_summary),
                    onClick = onNavigateToAutoHideSettings
                )

                SliderPreferenceItem(
                    title = stringResource(R.string.general_activation_duration),
                    value = uiState.settings.activationDuration.toFloat(),
                    valueRange = ApplicationConstants.MIN_ACTIVATION_HOLD_DURATION.toFloat()..ApplicationConstants.MAX_ACTIVATION_HOLD_DURATION.toFloat(),
                    valueText = stringResource(
                        R.string.general_activation_ms,
                        uiState.settings.activationDuration.toString(),
                    ),
                    onValueChange = { value ->
                        settingsState.updatePreference(value) { settings, v ->
                            settings.copy(activationDuration = v.toLong())
                        }
                    },
                    steps = 4,
                )

                if (uiState.settings.activationDuration == 0L) {
                    NoteItem(
                        title = stringResource(R.string.general_activation_intercepted),
                        icon = Icons.Default.Warning,
                        contentDescription = stringResource(R.string.general_warning),
                        color = Color(0xFFFFF4E6),
                    )
                    NoteItem(
                        title = stringResource(R.string.general_activation_controls_disabled),
                        icon = Icons.Default.Warning,
                        contentDescription = stringResource(R.string.general_warning),
                        color = Color(0xFFFFF4E6),
                    )
                }

                // The enable switch currently only checks standard cursor settings
                SwitchPreferenceItem(
                    title = stringResource(R.string.general_rotate_buttons),
                    subtitle = stringResource(R.string.general_rotate_buttons_summary),
                    checked = uiState.settings.rotateButtonsWithOrientation && (uiState.settings.controlScheme != ControlScheme.TV),
                    onCheckedChange = { value ->
                        settingsState.updatePreference(value) { settings, v ->
                            settings.copy(rotateButtonsWithOrientation = v)
                        }
                    },
                    enabled = uiState.settings.controlScheme != ControlScheme.TV
                )

                NotificationPreference(uiState.settings.showNotification) { enabled ->
                    settingsState.updatePreference(enabled) { settings, value -> settings.copy(showNotification = value) }
                }
            }

            PreferenceCategory(title = stringResource(R.string.general_gestures)) {
                SimplePreferenceItem(
                    title = stringResource(R.string.settings_common_gesture_options),
                    subtitle = stringResource(R.string.general_common_gesture_summary),
                    onClick = onNavigateToCommonGestureSettings
                )

                SimplePreferenceItem(
                    title = stringResource(R.string.settings_scroll_options),
                    subtitle = stringResource(R.string.general_scroll_summary),
                    onClick = onNavigateToScrollSettings
                )

                SimplePreferenceItem(
                    title = stringResource(R.string.settings_zoom_options),
                    subtitle = stringResource(R.string.general_zoom_summary),
                    onClick = onNavigateToZoomSettings
                )
            }

            PreferenceCategory(title = stringResource(R.string.general_advanced)) {
                SimplePreferenceItem(
                    title = stringResource(R.string.settings_developer_options),
                    subtitle = stringResource(R.string.general_developer_options_summary),
                    onClick = onNavigateToDebugOptions
                )
            }

            PreferenceCategory(title = stringResource(R.string.general_about)) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                    ) {
                        Row(
                            modifier =
                            Modifier
                                .fillMaxWidth()
                                .padding(dimensionResource(R.dimen.padding_standard)),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = stringResource(R.string.general_about_instructions),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Row(
                            modifier =
                            Modifier
                                .fillMaxWidth()
                                .padding(dimensionResource(R.dimen.padding_standard)),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = stringResource(
                                    R.string.general_version,
                                    BuildConfig.VERSION_NAME,
                                    stringResource(if (BuildConfig.DEBUG) R.string.general_debug else R.string.general_release),
                                ),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PreferenceCategory(
    title: String,
    content: @Composable () -> Unit,
) {
    Column {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
            modifier =
            Modifier.padding(
                start = dimensionResource(R.dimen.padding_standard),
                top = dimensionResource(R.dimen.padding_standard),
                bottom = dimensionResource(R.dimen.padding_small),
            ),
        )
        content()
        Spacer(modifier = Modifier.height(dimensionResource(R.dimen.spacing_standard)))
    }
}

@Composable
fun SliderPreferenceItem(
    title: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    valueText: String,
    modifier: Modifier = Modifier,
    steps: Int = 0,
    onValueChange: (Float) -> Unit,
    enabled: Boolean = true,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(dimensionResource(R.dimen.padding_standard)),
        ) {
            Text(text = title)
            Text(
                text = valueText,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Slider(
                modifier = modifier,
                value = value,
                onValueChange = onValueChange,
                valueRange = valueRange,
                steps = steps,
                enabled = enabled
            )
        }
    }
}

@Composable
fun SwitchPreferenceItem(
    title: String,
    subtitle: String? = null,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    enabled: Boolean = true
) {
    Surface(
        enabled = enabled,
        onClick = { onCheckedChange(!checked) },
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(dimensionResource(R.dimen.padding_standard)),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(text = title)
                if (subtitle != null) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                modifier = Modifier.padding(start = dimensionResource(R.dimen.padding_small)),
                enabled = enabled
            )
        }
    }
}

@Composable
fun <T> DropdownPreferenceItem(
    title: String,
    subtitle: String? = null,
    selectedOption: T,
    options: List<Pair<T, String>>,
    onOptionSelected: (T) -> Unit,
    enabled: Boolean? = true
) {
    var expanded by remember { mutableStateOf(false) }
    val selectedText = options.find { it.first == selectedOption }?.second ?: stringResource(R.string.general_select)
    val itemEnabled = enabled ?: true

    val titleColor = if (itemEnabled) {
        MaterialTheme.colorScheme.onSurface
    } else {
        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
    }

    val subtitleColor = if (itemEnabled) {
        MaterialTheme.colorScheme.onSurfaceVariant
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
    }

    Surface(
        onClick = { expanded = true },
        modifier = Modifier.fillMaxWidth(),
        enabled = itemEnabled
    ) {
        DropdownLayout(description = { modifier ->
            Column(modifier) {
                Text(text = title, color = titleColor)
                if (subtitle != null) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = subtitleColor,
                    )
                }
            }
        }) { modifier ->
            Box(modifier) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = selectedText,
                        modifier = Modifier.weight(1f, fill = false),
                        style = MaterialTheme.typography.bodyMedium,
                        color = subtitleColor,
                    )
                    Icon(
                        imageVector = Icons.Default.ArrowDropDown,
                        contentDescription = stringResource(R.string.general_select),
                        tint = if (itemEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
                    )
                }

                DropdownMenu(
                    expanded = expanded,
                    onDismissRequest = { expanded = false },
                ) {
                    options.forEach { (option, text) ->
                        DropdownMenuItem(
                            text = { Text(text) },
                            onClick = {
                                onOptionSelected(option)
                                expanded = false
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DropdownLayout(
    description: @Composable (Modifier) -> Unit,
    selection: @Composable (Modifier) -> Unit,
) {
    BoxWithConstraints(
        modifier = Modifier.fillMaxWidth().padding(dimensionResource(R.dimen.padding_standard)),
    ) {
        // Leave space for the description on small displays and with larger text.
        if (maxWidth < 280.dp * LocalDensity.current.fontScale) {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                description(Modifier)
                selection(Modifier.align(Alignment.End))
            }
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                description(Modifier.weight(1f))
                selection(Modifier.padding(start = 8.dp))
            }
        }
    }
}

@Composable
private fun PermissionStatusBanner(
    title: String,
    status: Boolean,
    onClickAction: () -> Unit,
    infoText: String? = null,
) {
    Column {
        Surface(
            modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            color = if (status) Color(0xFFE6F3E6) else Color(0xFFFFF4E6),
            shape = RoundedCornerShape(8.dp),
            onClick = onClickAction,
        ) {
            Row(
                modifier = Modifier.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = if (status) Icons.Default.Check else Icons.Default.Warning,
                    contentDescription = null,
                    tint = if (status) Color(0xFF4CAF50) else Color(0xFFFF9800),
                    modifier = Modifier.size(24.dp),
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = stringResource(
                            if (status) R.string.general_permission_granted else R.string.general_permission_required
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (!status) {
                    Spacer(modifier = Modifier.weight(1f))
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = stringResource(R.string.settings_configure),
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }

        if (infoText != null) {
            Text(
                text = infoText,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                modifier =
                Modifier
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 8.dp),
            )
        }
    }
}

@Composable
fun SetKeyPreferenceItem(
    title: String,
    currentKeyCode: Int,
    onCaptureKey: () -> Unit,
) {
    val subtitle =
        if (currentKeyCode == OverlaySettings.KEY_NONE) {
            stringResource(R.string.general_key_unmapped)
        } else {
            stringResource(R.string.general_key_current, KeyEvent.keyCodeToString(currentKeyCode))
        }

    SimplePreferenceItem(
        title = title,
        subtitle = subtitle,
        onClick = onCaptureKey,
    )
}

@Composable
fun ClearKeyPreferenceItem(
    title: String = stringResource(R.string.general_clear_activation_key),
    mode: String,
    onClearKey: () -> Unit,
) {
    SimplePreferenceItem(
        title = title,
        subtitle = stringResource(R.string.general_key_unmaps, mode),
        onClick = onClearKey,
    )
}

@Composable
fun SimplePreferenceItem(
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    enabled: Boolean? = true
) {
    val itemEnabled = enabled ?: true

    val titleColor = if (itemEnabled) {
        MaterialTheme.colorScheme.onSurface
    } else {
        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
    }

    val subtitleColor = if (itemEnabled) {
        MaterialTheme.colorScheme.onSurfaceVariant
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
    }

    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface,
        enabled = itemEnabled
    ) {
        Row(
            modifier = Modifier.padding(dimensionResource(R.dimen.padding_standard)),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(text = title, color = titleColor)
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = subtitleColor,
                )
            }
        }
    }
}

@Composable
fun NoteItem(
    title: String,
    icon: ImageVector,
    contentDescription: String,
    color: Color? = null,
) {
    Surface(
        modifier =
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        color = color ?: Color.Transparent,
        shape = RoundedCornerShape(8.dp),
    ) {
        Row(
            modifier = Modifier.padding(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = Color.Gray,
                modifier = Modifier.size(16.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                color = Color.Gray,
            )
        }
    }
}

@Composable
fun ColorPickerDialog(
    initialColorHex: String,
    onColorSelected: (String) -> Unit,
    onDismiss: () -> Unit,
    title: String
) {
    var colorHex by remember {
        mutableStateOf(
            TextFieldValue(
                text = initialColorHex,
                selection = TextRange(initialColorHex.length)
            )
        )
    }

    // A keyboard Done event can arrive before the next composition. Read the same
    // derived color from both the preview and the save callback.
    val parsedColor by remember {
        derivedStateOf {
            try {
                Color("#${colorHex.text}".toColorInt())
            } catch (_: IllegalArgumentException) {
                null
            }
        }
    }
    val isError = parsedColor == null
    val previewColor = parsedColor ?: Color.Black

    val saveAction = {
        if (parsedColor != null) {
            onColorSelected(colorHex.text)
            onDismiss()
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                Text(stringResource(R.string.general_hex_instructions))
                Spacer(modifier = Modifier.height(16.dp))
                OutlinedTextField(
                    value = colorHex,
                    onValueChange = { input ->
                        val filtered = input.text.filter {
                            it.isDigit() || it in 'A'..'F' || it in 'a'..'f'
                        }.take(8)

                        val newSelection = TextRange(
                            start = minOf(filtered.length, input.selection.start),
                            end = minOf(filtered.length, input.selection.end)
                        )

                        colorHex = TextFieldValue(
                            text = filtered,
                            selection = newSelection,
                            composition = input.composition
                        )
                    },
                    label = { Text(stringResource(R.string.general_hex_value)) },
                    singleLine = true,
                    isError = isError,
                    prefix = { Text(stringResource(R.string.general_hex_prefix)) },
                    supportingText = {
                        if (isError) {
                            Text(
                                text = stringResource(R.string.general_hex_invalid),
                                color = Color.Red,
                                modifier = Modifier.padding(top = 4.dp)
                            )
                        }
                    },
                    trailingIcon = {
                        if (!isError) {
                            Box(
                                modifier = Modifier
                                    .size(24.dp)
                                    .background(previewColor)
                                    .border(2.dp, Color.Black)
                            )
                        }
                    },
                    keyboardOptions = KeyboardOptions(
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(
                        onDone = { saveAction() }
                    )
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = saveAction,
                enabled = !isError
            ) {
                Text(stringResource(R.string.general_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.general_cancel))
            }
        }
    )
}
