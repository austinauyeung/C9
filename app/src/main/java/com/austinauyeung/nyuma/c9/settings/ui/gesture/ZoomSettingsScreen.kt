package com.austinauyeung.nyuma.c9.settings.ui.gesture

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.res.stringResource
import com.austinauyeung.nyuma.c9.R
import com.austinauyeung.nyuma.c9.core.constants.GestureConstants
import com.austinauyeung.nyuma.c9.settings.ui.PreferenceCategory
import com.austinauyeung.nyuma.c9.settings.ui.SettingsPage
import com.austinauyeung.nyuma.c9.settings.ui.SettingsState
import com.austinauyeung.nyuma.c9.settings.ui.SliderPreferenceItem
import kotlin.math.round

@Composable
fun ZoomSettingsScreen(
    settingsState: SettingsState,
    onNavigateBack: () -> Unit
) {
    val uiState = settingsState.uiState.collectAsState().value.settings

    SettingsPage(R.string.settings_zoom_options, onNavigateBack) {
        PreferenceCategory(title = stringResource(R.string.gesture_behavior)) {
            SliderPreferenceItem(
                title = stringResource(R.string.gesture_zoom_duration),
                value = uiState.zoomDuration.toFloat(),
                valueRange = GestureConstants.MIN_ZOOM_DURATION.toFloat()..GestureConstants.MAX_ZOOM_DURATION.toFloat(),
                valueText = stringResource(R.string.gesture_duration_ms, uiState.zoomDuration.toString()),
                onValueChange = { value ->
                    settingsState.updatePreference(value) { settings, v ->
                        settings.copy(zoomDuration = v.toLong())
                    }
                },
                steps = 3,
            )

            SliderPreferenceItem(
                title = stringResource(R.string.gesture_zoom_distance),
                value = uiState.zoomFactor,
                valueRange = GestureConstants.MIN_ZOOM_DISTANCE_FACTOR..GestureConstants.MAX_ZOOM_DISTANCE_FACTOR,
                valueText = stringResource(
                    R.string.gesture_axis_percent,
                    round(uiState.zoomFactor * 100 * 2).toInt().toString(),
                ),
                onValueChange = { value ->
                    settingsState.updatePreference(value) { settings, v ->
                        settings.copy(zoomFactor = v)
                    }
                },
                steps = 9,
            )
        }
    }
}
