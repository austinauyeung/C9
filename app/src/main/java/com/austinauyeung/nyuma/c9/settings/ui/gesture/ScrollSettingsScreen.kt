package com.austinauyeung.nyuma.c9.settings.ui.gesture

import android.view.ViewConfiguration
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.LayoutDirection
import com.austinauyeung.nyuma.c9.R
import com.austinauyeung.nyuma.c9.core.constants.GestureConstants
import com.austinauyeung.nyuma.c9.core.domain.ScreenEdgeBehavior
import com.austinauyeung.nyuma.c9.core.domain.ScrollHoldMode
import com.austinauyeung.nyuma.c9.settings.domain.ScrollTuning
import com.austinauyeung.nyuma.c9.settings.domain.editScrollTuning
import com.austinauyeung.nyuma.c9.settings.domain.minimumQuickSwipePixels
import com.austinauyeung.nyuma.c9.settings.domain.scrollTuning
import com.austinauyeung.nyuma.c9.settings.ui.DropdownPreferenceItem
import com.austinauyeung.nyuma.c9.settings.ui.PreferenceCategory
import com.austinauyeung.nyuma.c9.settings.ui.SettingsPage
import com.austinauyeung.nyuma.c9.settings.ui.SettingsState
import com.austinauyeung.nyuma.c9.settings.ui.SliderPreferenceItem
import com.austinauyeung.nyuma.c9.settings.ui.SwitchPreferenceItem
import kotlin.math.roundToInt

@Composable
fun ScrollSettingsScreen(
    settingsState: SettingsState,
    onNavigateBack: () -> Unit,
) {
    val settings = settingsState.uiState.collectAsState().value.settings
    val mode = settings.scrollHoldMode
    val release = mode == ScrollHoldMode.SWIPE_ON_RELEASE
    val tuning = settings.scrollTuning(mode)

    fun tune(edit: (ScrollTuning) -> ScrollTuning) {
        // Apply each slider edit to the latest stored values, including rapid key presses.
        settingsState.updatePreference(mode) { current, target -> current.editScrollTuning(target, edit) }
    }

    SettingsPage(R.string.settings_scroll_options, onNavigateBack) {
        PreferenceCategory(title = stringResource(R.string.gesture_behavior)) {
            DropdownPreferenceItem(
                title = stringResource(R.string.scroll_hold_title),
                subtitle = stringResource(if (release) R.string.scroll_hold_release_summary else R.string.scroll_hold_repeat_summary),
                selectedOption = mode,
                options = listOf(
                    ScrollHoldMode.REPEAT to stringResource(R.string.scroll_hold_repeat),
                    ScrollHoldMode.SWIPE_ON_RELEASE to stringResource(R.string.scroll_hold_release),
                ),
                onOptionSelected = { choice ->
                    settingsState.updatePreference(choice) { current, value -> current.copy(scrollHoldMode = value) }
                },
            )
            SwitchPreferenceItem(
                title = stringResource(R.string.gesture_natural_scrolling),
                subtitle = stringResource(R.string.gesture_natural_scrolling_description),
                checked = settings.useNaturalScrolling,
                onCheckedChange = { choice ->
                    settingsState.updatePreference(choice) { current, value -> current.copy(useNaturalScrolling = value) }
                },
            )
            if (release) {
                TimeSlider(R.string.gesture_scroll_duration, settings.swipeDuration) { ms ->
                    settingsState.updatePreference(ms) { current, value -> current.copy(swipeDuration = value) }
                }
            } else {
                TimeSlider(R.string.gesture_scroll_duration, settings.scrollDuration) { ms ->
                    settingsState.updatePreference(ms) { current, value -> current.copy(scrollDuration = value) }
                }
                DistanceSlider(R.string.gesture_scroll_distance, settings.scrollMultiplier) { distance ->
                    settingsState.updatePreference(distance) { current, value -> current.copy(scrollMultiplier = value) }
                }
            }
        }

        if (release) {
            PreferenceCategory(title = stringResource(R.string.scroll_quick_press)) {
                ScrollHint(R.string.scroll_quick_hint)
                val touchSlop = ViewConfiguration.get(LocalContext.current).scaledTouchSlop
                PresetSlider(
                    title = stringResource(R.string.scroll_quick_distance),
                    value = settings.quickSwipePercent,
                    presets = quickSwipePercents,
                    valueText = stringResource(
                        R.string.scroll_quick_distance_value, settings.quickSwipePercent,
                        settings.minimumQuickSwipePixels(touchSlop),
                    ),
                ) { percent ->
                    settingsState.updatePreference(percent) { current, value ->
                        current.copy(quickSwipePercent = value)
                    }
                }
                TimeSlider(
                    R.string.scroll_quick_window, tuning.startMs,
                    presets = remember(tuning.edgeTimeMs) { quickWindowOptions(tuning.edgeTimeMs) },
                ) { ms -> tune { it.withQuickWindow(ms) } }
            }
            PreferenceCategory(title = stringResource(R.string.scroll_hold_limits)) {
                ScrollHint(R.string.scroll_hold_hint)
                TimeSlider(
                    R.string.scroll_time_to_edge, tuning.edgeTimeMs,
                    presets = remember(tuning.startMs) { edgeTimeOptions(tuning.startMs) },
                ) { ms -> tune { it.withEdgeTime(ms) } }
            }
        } else {
            PreferenceCategory(title = stringResource(R.string.gesture_continuous_scrolling)) {
                ScrollHint(R.string.scroll_repeat_hint)
                TimeSlider(
                    R.string.gesture_continuous_scroll_duration, tuning.duration,
                    presets = remember(settings.scrollDuration) { scrollDurations.withinLimits(max = settings.scrollDuration) },
                ) { ms -> tune { it.copy(duration = ms) } }
                DistanceSlider(
                    R.string.gesture_continuous_scroll_distance, tuning.distance, min = settings.scrollMultiplier,
                ) { distance -> tune { it.copy(distance = distance) } }
                TimeSlider(
                    R.string.gesture_acceleration_start, tuning.startMs, accelerationStartTimes,
                ) { ms -> tune { it.copy(startMs = ms) } }
                TimeSlider(
                    R.string.gesture_acceleration_duration, tuning.rampMs, accelerationDurations,
                ) { ms -> tune { it.copy(rampMs = ms) } }
            }
        }

        PreferenceCategory(title = stringResource(R.string.gesture_edge_scrolling)) {
            val enabled = settings.cursorEdgeBehavior == ScreenEdgeBehavior.AUTO_SCROLL && !settings.overrideAndroid7
            ScrollHint(R.string.scroll_edge_hint)
            TimeSlider(
                R.string.gesture_edge_scroll_duration, settings.effectiveEdgeScrollDuration,
                presets = remember(settings.scrollDuration) { scrollDurations.withinLimits(min = settings.scrollDuration) },
                enabled = enabled,
            ) { ms ->
                settingsState.updatePreference(ms) { current, value -> current.withEdgeScroll(duration = value) }
            }
            DistanceSlider(
                R.string.gesture_edge_scroll_distance, settings.effectiveEdgeScrollMultiplier,
                max = settings.scrollMultiplier, enabled = enabled,
            ) { distance ->
                settingsState.updatePreference(distance) { current, value -> current.withEdgeScroll(multiplier = value) }
            }
        }
    }
}

// The same values remain selectable when another slider changes the allowed range.
// Keep exact limits (including a saved non-standard bound) without redistributing the steps.
internal fun <T : Comparable<T>> List<T>.withinLimits(min: T = first(), max: T = last()): List<T> =
    map { it.coerceIn(min, max) }.distinct()

internal fun <T : Comparable<T>> List<T>.includingSaved(value: T): List<T> =
    if (value in this) this else (this + value).sorted()

internal val scrollDurations =
    (GestureConstants.MIN_SCROLL_DURATION..GestureConstants.MAX_SCROLL_DURATION step 100L).toList()

private fun Float.asPercent() = (this * 100).roundToInt()

internal val scrollPercents =
    (GestureConstants.MIN_SCROLL_MULTIPLIER.asPercent()..GestureConstants.MAX_SCROLL_MULTIPLIER.asPercent() step 10).toList()
internal val quickSwipePercents = listOf(1, 2, 3, 4, 5, 10, 15, 20, 25, 30)

internal val accelerationStartTimes =
    (GestureConstants.MIN_ACCELERATION_START..GestureConstants.MAX_MAX_ACCELERATION_START step 300L).toList()
internal val accelerationDurations =
    (GestureConstants.MIN_ACCELERATION_DURATION..GestureConstants.MAX_MAX_ACCELERATION_DURATION step 300L).toList()

private val edgeTimes = listOf(0L, 400L, 600L, 800L, GestureConstants.MAX_TIME_TO_EDGE_MS)
private val quickWindows = listOf(0L, 50L, 100L, 150L, 200L, 300L, 400L, 600L, 800L, GestureConstants.MAX_TIME_TO_EDGE_MS)

internal fun edgeTimeOptions(windowMs: Long): List<Long> =
    edgeTimes.withinLimits(min = windowMs.coerceIn(edgeTimes.first(), edgeTimes.last()))

internal fun quickWindowOptions(edgeTimeMs: Long): List<Long> =
    quickWindows.withinLimits(max = edgeTimeMs.coerceIn(quickWindows.first(), quickWindows.last()))

@Composable
private fun <T : Comparable<T>> PresetSlider(
    title: String,
    value: T,
    presets: List<T>,
    valueText: String,
    enabled: Boolean = true,
    onChange: (T) -> Unit,
) {
    // Keep the original saved value available for this visit. The thumb must not move its own stops.
    val initial = remember(presets) { presets.includingSaved(value) }
    val choices = if (value in initial) initial else presets.includingSaved(value)
    val index = choices.indexOf(value)
    val adjustable = enabled && choices.size > 1
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    SliderPreferenceItem(
        title = title,
        value = index.toFloat(),
        valueRange = 0f..choices.lastIndex.coerceAtLeast(1).toFloat(),
        valueText = valueText,
        steps = (choices.size - 2).coerceAtLeast(0),
        enabled = adjustable,
        onValueChange = { position ->
            // Material treats two stops (zero intermediate steps) as a continuous range.
            val next = position.roundToInt()
            if (adjustable && next != index) choices.getOrNull(next)?.let(onChange)
        },
        modifier = Modifier
            // A drag starting on either endpoint can otherwise trigger Android's Back gesture.
            .then(if (adjustable) Modifier.systemGestureExclusion() else Modifier)
            .semantics {
                contentDescription = title
                stateDescription = valueText
            }
            .onKeyEvent { event ->
                if (!adjustable) return@onKeyEvent false
                val step = when (event.key) {
                    Key.DirectionLeft -> if (rtl) 1 else -1
                    Key.DirectionRight -> if (rtl) -1 else 1
                    else -> return@onKeyEvent false
                }
                if (event.type == KeyEventType.KeyDown) choices.getOrNull(index + step)?.let(onChange)
                true
            },
    )
}

@Composable
private fun ScrollHint(@StringRes text: Int) {
    Text(
        text = stringResource(text),
        modifier = Modifier.padding(horizontal = dimensionResource(R.dimen.padding_standard)),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun TimeSlider(
    @StringRes title: Int,
    value: Long,
    presets: List<Long> = scrollDurations,
    enabled: Boolean = true,
    onChange: (Long) -> Unit,
) {
    PresetSlider(
        title = stringResource(title),
        value = value,
        presets = presets,
        valueText = stringResource(R.string.gesture_duration_ms, value.toString()),
        enabled = enabled,
        onChange = onChange,
    )
}

@Composable
private fun DistanceSlider(
    @StringRes title: Int,
    value: Float,
    min: Float = GestureConstants.MIN_SCROLL_MULTIPLIER,
    max: Float = GestureConstants.MAX_SCROLL_MULTIPLIER,
    enabled: Boolean = true,
    onChange: (Float) -> Unit,
) {
    // One stop per displayed percentage. Returning to a saved stop restores its exact fraction.
    val original = remember(min, max) { value }
    val percent = value.asPercent()
    val options = remember(min, max) { scrollPercents.withinLimits(min.asPercent(), max.asPercent()) }
    PresetSlider(
        title = stringResource(title),
        value = percent,
        presets = options,
        valueText = stringResource(R.string.gesture_axis_percent, percent.toString()),
        enabled = enabled,
    ) { selected ->
        onChange(if (selected == original.asPercent()) original else (selected / 100f).coerceIn(min, max))
    }
}
