package com.austinauyeung.nyuma.c9.settings.ui.gesture

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.res.stringResource
import com.austinauyeung.nyuma.c9.R
import com.austinauyeung.nyuma.c9.core.constants.GestureConstants
import com.austinauyeung.nyuma.c9.core.domain.GestureStyle
import com.austinauyeung.nyuma.c9.settings.ui.DropdownPreferenceItem
import com.austinauyeung.nyuma.c9.settings.ui.PreferenceCategory
import com.austinauyeung.nyuma.c9.settings.ui.SettingsPage
import com.austinauyeung.nyuma.c9.settings.ui.SettingsState
import com.austinauyeung.nyuma.c9.settings.ui.SliderPreferenceItem
import com.austinauyeung.nyuma.c9.settings.ui.SwitchPreferenceItem

@Composable
fun CommonGestureSettingsScreen(
    settingsState: SettingsState,
    onNavigateBack: () -> Unit
) {
    val uiState = settingsState.uiState.collectAsState().value.settings

    SettingsPage(R.string.settings_common_gesture_options, onNavigateBack) {
        PreferenceCategory(title = stringResource(R.string.gesture_behavior)) {
            DropdownPreferenceItem(
                title = stringResource(R.string.gesture_style),
                subtitle =
                when (uiState.gestureStyle) {
                    GestureStyle.FIXED -> stringResource(R.string.gesture_fixed_1_description)
                    GestureStyle.FIXED_2 -> stringResource(R.string.gesture_fixed_2_description)
                    GestureStyle.INERTIA -> stringResource(R.string.gesture_inertia_description)
                },
                selectedOption = uiState.gestureStyle,
                options = if (!uiState.enableShizukuIntegration) listOf(
                    GestureStyle.FIXED to stringResource(R.string.gesture_fixed_1),
                    GestureStyle.FIXED_2 to stringResource(R.string.gesture_fixed_2),
                    GestureStyle.INERTIA to stringResource(R.string.gesture_inertia),
                ) else listOf(
                    GestureStyle.FIXED to stringResource(R.string.gesture_fixed_1),
                    GestureStyle.INERTIA to stringResource(R.string.gesture_inertia),
                ),
                onOptionSelected = { value ->
                    settingsState.updatePreference(value) { settings, v ->
                        settings.copy(gestureStyle = v)
                    }
                },
            )
        }

        PreferenceCategory(title = stringResource(R.string.gesture_visualization_category)) {
            SwitchPreferenceItem(
                title = stringResource(R.string.gesture_visualization),
                subtitle = stringResource(R.string.gesture_visualization_description),
                checked = uiState.showGestureVisualization,
                onCheckedChange = { value ->
                    settingsState.updatePreference(value) { settings, v ->
                        settings.copy(showGestureVisualization = v)
                    }
                },
            )

            SliderPreferenceItem(
                title = stringResource(R.string.gesture_visualization_size),
                value = uiState.visualSize.toFloat(),
                valueRange = GestureConstants.MIN_SIZE.toFloat()..GestureConstants.MAX_SIZE.toFloat(),
                valueText = uiState.visualSize.toString(),
                onValueChange = { value ->
                    settingsState.updatePreference(value) { settings, v ->
                        settings.copy(visualSize = v.toInt())
                    }
                },
                steps = 8,
                enabled = uiState.showGestureVisualization
            )
        }
    }
}
