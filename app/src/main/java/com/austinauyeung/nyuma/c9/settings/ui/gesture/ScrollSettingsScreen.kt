package com.austinauyeung.nyuma.c9.settings.ui.gesture

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.res.stringResource
import com.austinauyeung.nyuma.c9.R
import com.austinauyeung.nyuma.c9.core.constants.GestureConstants
import com.austinauyeung.nyuma.c9.core.domain.ScreenEdgeBehavior
import com.austinauyeung.nyuma.c9.settings.ui.PreferenceCategory
import com.austinauyeung.nyuma.c9.settings.ui.SettingsPage
import com.austinauyeung.nyuma.c9.settings.ui.SettingsState
import com.austinauyeung.nyuma.c9.settings.ui.SliderPreferenceItem
import com.austinauyeung.nyuma.c9.settings.ui.SwitchPreferenceItem
import kotlin.math.max
import kotlin.math.round

@Composable
fun ScrollSettingsScreen(
    settingsState: SettingsState,
    onNavigateBack: () -> Unit
) {
    val uiState = settingsState.uiState.collectAsState().value.settings

    SettingsPage(R.string.settings_scroll_options, onNavigateBack) {
        PreferenceCategory(title = stringResource(R.string.gesture_behavior)) {
            SwitchPreferenceItem(
                title = stringResource(R.string.gesture_natural_scrolling),
                subtitle = stringResource(R.string.gesture_natural_scrolling_description),
                checked = uiState.useNaturalScrolling,
                onCheckedChange = { value ->
                    settingsState.updatePreference(value) { settings, v ->
                        settings.copy(useNaturalScrolling = v)
                    }
                }
            )

            SliderPreferenceItem(
                title = stringResource(R.string.gesture_scroll_duration),
                value = uiState.scrollDuration.toFloat(),
                valueRange = GestureConstants.MIN_SCROLL_DURATION.toFloat()..GestureConstants.MAX_SCROLL_DURATION.toFloat(),
                valueText = stringResource(R.string.gesture_duration_ms, uiState.scrollDuration.toString()),
                onValueChange = { value ->
                    settingsState.updatePreference(value) { settings, v ->
                        settings.copy(scrollDuration = v.toLong())
                    }
                },
                steps = 3,
            )

            SliderPreferenceItem(
                title = stringResource(R.string.gesture_scroll_distance),
                value = uiState.scrollMultiplier,
                valueRange = GestureConstants.MIN_SCROLL_MULTIPLIER..GestureConstants.MAX_SCROLL_MULTIPLIER,
                valueText = stringResource(
                    R.string.gesture_axis_percent,
                    round(uiState.scrollMultiplier * 100).toInt().toString(),
                ),
                onValueChange = { value ->
                    settingsState.updatePreference(value) { settings, v ->
                        settings.copy(scrollMultiplier = v)
                    }
                },
                steps = 8,
            )

            SwitchPreferenceItem(
                title = stringResource(R.string.gesture_advanced_scrolling),
                subtitle = stringResource(R.string.gesture_advanced_scrolling_description),
                checked = uiState.useAdvancedScrolling,
                onCheckedChange = { value ->
                    settingsState.updatePreference(value) { settings, v ->
                        settings.copy(useAdvancedScrolling = v)
                    }
                }
            )
        }

        if (uiState.useAdvancedScrolling) {
            PreferenceCategory(title = stringResource(R.string.gesture_continuous_scrolling)) {
                SliderPreferenceItem(
                    title = stringResource(R.string.gesture_continuous_scroll_duration),
                    value = uiState.continuousScrollDuration.toFloat(),
                    valueRange = GestureConstants.MIN_SCROLL_DURATION.toFloat()..uiState.scrollDuration.toFloat(),
                    valueText = stringResource(R.string.gesture_duration_ms, uiState.continuousScrollDuration.toString()),
                    onValueChange = { value ->
                        settingsState.updatePreference(value) { settings, v ->
                            settings.copy(continuousScrollDuration = v.toLong())
                        }
                    },
                    steps = max(
                        round((uiState.scrollDuration.toFloat() - GestureConstants.MIN_SCROLL_DURATION.toFloat()) / 100).toInt() - 1,
                        1
                    )
                )

                SliderPreferenceItem(
                    title = stringResource(R.string.gesture_continuous_scroll_distance),
                    value = uiState.continuousScrollMultiplier,
                    valueRange = uiState.scrollMultiplier..GestureConstants.MAX_SCROLL_MULTIPLIER,
                    valueText = stringResource(
                        R.string.gesture_axis_percent,
                        round(uiState.continuousScrollMultiplier * 100).toInt().toString(),
                    ),
                    onValueChange = { value ->
                        settingsState.updatePreference(value) { settings, v ->
                            settings.copy(continuousScrollMultiplier = v)
                        }
                    },
                    steps = max(
                        round((GestureConstants.MAX_SCROLL_MULTIPLIER.toFloat() - uiState.scrollMultiplier.toFloat()) / 0.1).toInt() - 1,
                        1
                    )
                )

                SliderPreferenceItem(
                    title = stringResource(R.string.gesture_acceleration_start),
                    value = uiState.continuousScrollAccelerationStart.toFloat(),
                    valueRange = GestureConstants.MIN_ACCELERATION_START.toFloat()..GestureConstants.MAX_MAX_ACCELERATION_START.toFloat(),
                    valueText = stringResource(
                        R.string.gesture_duration_ms,
                        (round(uiState.continuousScrollAccelerationStart / 100.0).toInt() * 100).toString(),
                    ),
                    onValueChange = { value ->
                        settingsState.updatePreference(value) { settings, v ->
                            settings.copy(continuousScrollAccelerationStart = v.toLong())
                        }
                    },
                    steps = 14,
                )

                SliderPreferenceItem(
                    title = stringResource(R.string.gesture_acceleration_duration),
                    value = uiState.continuousScrollAccelerationDuration.toFloat(),
                    valueRange = GestureConstants.MIN_ACCELERATION_DURATION.toFloat()..GestureConstants.MAX_MAX_ACCELERATION_DURATION.toFloat(),
                    valueText = stringResource(
                        R.string.gesture_duration_ms,
                        (round(uiState.continuousScrollAccelerationDuration / 100.0).toInt() * 100).toString(),
                    ),
                    onValueChange = { value ->
                        settingsState.updatePreference(value) { settings, v ->
                            settings.copy(continuousScrollAccelerationDuration = v.toLong())
                        }
                    },
                    steps = 14,
                )
            }

            PreferenceCategory(title = stringResource(R.string.gesture_edge_scrolling)) {
                SliderPreferenceItem(
                    title = stringResource(R.string.gesture_edge_scroll_duration),
                    value = uiState.edgeScrollDuration.toFloat(),
                    valueRange = uiState.scrollDuration.toFloat()..GestureConstants.MAX_SCROLL_DURATION.toFloat(),
                    valueText = stringResource(R.string.gesture_duration_ms, uiState.edgeScrollDuration.toString()),
                    onValueChange = { value ->
                        settingsState.updatePreference(value) { settings, v ->
                            settings.copy(edgeScrollDuration = v.toLong())
                        }
                    },
                    steps = max(
                        round((GestureConstants.MAX_SCROLL_DURATION.toFloat() - uiState.scrollDuration.toFloat()) / 100).toInt() - 1,
                        1
                    ),
                    enabled = uiState.cursorEdgeBehavior == ScreenEdgeBehavior.AUTO_SCROLL
                )

                SliderPreferenceItem(
                    title = stringResource(R.string.gesture_edge_scroll_distance),
                    value = uiState.edgeScrollMultiplier,
                    valueRange = GestureConstants.MIN_SCROLL_MULTIPLIER..uiState.scrollMultiplier,
                    valueText = stringResource(
                        R.string.gesture_axis_percent,
                        round(uiState.edgeScrollMultiplier * 100).toInt().toString(),
                    ),
                    onValueChange = { value ->
                        settingsState.updatePreference(value) { settings, v ->
                            settings.copy(edgeScrollMultiplier = v)
                        }
                    },
                    steps = max(
                        round((uiState.scrollMultiplier.toFloat() - GestureConstants.MIN_SCROLL_MULTIPLIER.toFloat()) / 0.1).toInt() - 1,
                        1
                    ),
                    enabled = uiState.cursorEdgeBehavior == ScreenEdgeBehavior.AUTO_SCROLL
                )
            }
        }
    }
}
