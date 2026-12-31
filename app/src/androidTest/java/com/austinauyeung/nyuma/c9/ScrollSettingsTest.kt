package com.austinauyeung.nyuma.c9

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewModelScope
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.austinauyeung.nyuma.c9.core.domain.ScreenEdgeBehavior
import com.austinauyeung.nyuma.c9.settings.domain.OverlaySettings
import com.austinauyeung.nyuma.c9.settings.repository.SettingsLoadState
import com.austinauyeung.nyuma.c9.settings.repository.SettingsRepository
import com.austinauyeung.nyuma.c9.settings.ui.DropdownPreferenceItem
import com.austinauyeung.nyuma.c9.settings.ui.SettingsState
import com.austinauyeung.nyuma.c9.settings.ui.gesture.ScrollSettingsScreen
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ScrollSettingsTest {
    @get:Rule val compose = createComposeRule()
    private val app get() = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext as C9
    private lateinit var state: SettingsState
    private var edits = 0
    private val settings get() = state.uiState.value.settings

    private fun show(initial: OverlaySettings) {
        val loads = MutableStateFlow<SettingsLoadState>(SettingsLoadState.Ready(initial))
        val repository = object : SettingsRepository by app.settingsRepository {
            override suspend fun editSettings(
                transform: (OverlaySettings) -> OverlaySettings,
            ): OverlaySettings.ValidationResult {
                edits++
                val candidate = transform(requireNotNull(loads.value.settings))
                if (!candidate.hasKeyConflict) loads.value = SettingsLoadState.Ready(candidate.sanitized())
                return candidate.validate()
            }
        }
        state = SettingsState(repository, loads)
        compose.setContent { ScrollSettingsScreen(state) {} }
        compose.waitForIdle()
    }

    @After
    fun close() {
        if (::state.isInitialized) state.viewModelScope.cancel()
    }

    private fun slider(@StringRes title: Int) = compose.onNodeWithContentDescription(app.getString(title))

    private fun SemanticsNodeInteraction.select(index: Float) {
        performSemanticsAction(SemanticsActions.SetProgress) { it(index) }
        compose.waitForIdle()
    }

    @Test
    fun compactModeSelectorLeavesTheDescriptionReadableAndStillOpens() {
        val title = app.getString(R.string.scroll_hold_title)
        val hint = app.getString(R.string.scroll_hold_release_summary)
        val release = app.getString(R.string.scroll_hold_release)
        val repeat = app.getString(R.string.scroll_hold_repeat)
        val selected = mutableStateOf(release)
        compose.setContent {
            Box(Modifier.width(240.dp)) {
                DropdownPreferenceItem(
                    title = title,
                    subtitle = hint,
                    selectedOption = selected.value,
                    options = listOf(repeat to repeat, release to release),
                    onOptionSelected = { selected.value = it },
                )
            }
        }

        val caption = compose.onNodeWithText(hint, useUnmergedTree = true).getUnclippedBoundsInRoot()
        val choice = compose.onNodeWithText(release, useUnmergedTree = true).getUnclippedBoundsInRoot()
        assertTrue(choice.top >= caption.bottom)
        compose.onNodeWithText(title).performClick()
        compose.onNodeWithText(repeat).performClick()
        compose.runOnIdle { assertEquals(repeat, selected.value) }
    }

    @Test
    fun olderValuesAreSelectableWithoutWritesOnOpen() {
        val old = OverlaySettings(
            useAdvancedScrolling = true,
            continuousScrollAccelerationStart = 400L,
            continuousScrollAccelerationDuration = 1400L,
            continuousScrollMultiplier = 0.854f,
        )
        show(old)
        val start = slider(R.string.gesture_acceleration_start)
        val duration = slider(R.string.gesture_acceleration_duration)
        val distance = slider(R.string.gesture_continuous_scroll_distance)
        assertEquals(0, edits)
        assertEquals(10, start.fetchSemanticsNode().config[SemanticsProperties.ProgressBarRangeInfo].steps)
        start.select(3f)
        duration.select(4f)
        distance.select(7f)
        assertEquals(600L, settings.continuousScrollAccelerationStart)
        assertEquals(1200L, settings.continuousScrollAccelerationDuration)
        assertEquals(0.9f, settings.continuousScrollMultiplier, 0f)
        start.select(2f)
        duration.select(5f)
        distance.select(6f)
        assertEquals(old, settings)
    }

    @Test
    fun narrowRangesSnapToTheirEndpointsAndAdjustQuietly() {
        show(OverlaySettings(useAdvancedScrolling = true, continuousScrollDuration = 300L))
        val base = slider(R.string.gesture_scroll_duration)
        val repeat = slider(R.string.gesture_continuous_scroll_duration)
        base.select(1f)
        assertEquals(200L, settings.continuousScrollDuration)
        repeat.select(0.3f)
        assertEquals(100L, settings.continuousScrollDuration)
        repeat.select(0.8f)
        assertEquals(200L, settings.continuousScrollDuration)
        base.select(0f)
        repeat.assertIsNotEnabled()
        base.select(2f)
        repeat.assertIsEnabled()
        assertNull(state.uiState.value.message)

        compose.runOnIdle { state.updateCursorActivationKey(settings.gridActivationKey) }
        compose.waitForIdle()
        assertEquals(R.string.settings_conflicting_keys, state.uiState.value.message)
    }

    @Test
    fun edgeSlidersRequireAutoScrollAndKeepInactiveValuesDormant() {
        show(OverlaySettings(edgeScrollDuration = 400L, edgeScrollMultiplier = 0.2f))
        val duration = slider(R.string.gesture_edge_scroll_duration)
        val distance = slider(R.string.gesture_edge_scroll_distance)
        duration.assertIsNotEnabled()
        distance.assertIsNotEnabled()
        compose.runOnIdle {
            state.updatePreference(ScreenEdgeBehavior.AUTO_SCROLL) { current, behavior ->
                current.copy(cursorEdgeBehavior = behavior)
            }
        }
        compose.waitForIdle()
        duration.assertIsEnabled()
        distance.assertIsEnabled()
        distance.select(2f)
        assertEquals(0.3f, settings.effectiveEdgeScrollMultiplier, 0f)
        assertEquals(500L, settings.effectiveEdgeScrollDuration)
        assertEquals(false, settings.useAdvancedScrolling)
    }
}
