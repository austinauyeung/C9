package com.austinauyeung.nyuma.c9

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewModelScope
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.austinauyeung.nyuma.c9.settings.domain.CursorBehavior
import com.austinauyeung.nyuma.c9.settings.domain.CursorRules
import com.austinauyeung.nyuma.c9.settings.domain.OverlaySettings
import com.austinauyeung.nyuma.c9.settings.repository.SettingsLoadState
import com.austinauyeung.nyuma.c9.settings.repository.SettingsRepository
import com.austinauyeung.nyuma.c9.settings.ui.SettingsState
import com.austinauyeung.nyuma.c9.settings.ui.autohide.AutoHideAppsScreen
import com.austinauyeung.nyuma.c9.settings.ui.autohide.AutoHideSettingsScreen
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CursorBehaviorSettingsTest {
    @get:Rule val compose = createComposeRule()
    private val app get() = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext as C9
    private lateinit var state: SettingsState
    private var edits = 0

    private fun show(settings: OverlaySettings, apps: Boolean = false) {
        val loads = MutableStateFlow<SettingsLoadState>(SettingsLoadState.Ready(settings))
        val repository = object : SettingsRepository by app.settingsRepository {
            override suspend fun editSettings(
                transform: (OverlaySettings) -> OverlaySettings,
            ): OverlaySettings.ValidationResult {
                edits++
                val next = transform(requireNotNull(loads.value.settings))
                loads.value = SettingsLoadState.Ready(next)
                return next.validate()
            }
        }
        state = SettingsState(repository, loads)
        compose.setContent {
            Box(Modifier.width(240.dp)) {
                if (apps) AutoHideAppsScreen(state) {}
                else AutoHideSettingsScreen(state, {}, {})
            }
        }
    }

    @After
    fun close() {
        if (::state.isInitialized) state.viewModelScope.cancel()
    }

    private fun text(@StringRes id: Int) = compose.onNodeWithText(app.getString(id))

    @Test
    fun aSuggestedGridDoesNotActivateUntilSelectedAndPreservesExceptions() {
        val original = OverlaySettings(
            cursorActivationKey = OverlaySettings.KEY_NONE,
            hideOnKeyboardOpen = true,
            cursorRules = CursorRules().withException("other", CursorBehavior.HIDE_ON_ENTRY),
        )
        show(original)
        text(R.string.cursor_behavior_default).performScrollTo().performClick()
        text(R.string.cursor_behavior_use_default).assertDoesNotExist()
        compose.onNode(
            hasText(app.getString(R.string.cursor_behavior_manual)) and hasAnyAncestor(isDialog()),
        ).assertIsSelected()
        compose.onNode(
            hasText(app.getString(R.string.cursor_behavior_grid)) and
                hasText(app.getString(R.string.cursor_behavior_suggested)),
        ).performScrollTo().performClick()
        compose.runOnIdle {
            assertEquals(1, edits)
            val expected = original.cursorRules.copy(defaultBehavior = CursorBehavior.SHOW_GRID)
            assertEquals(original.copy(cursorRules = expected), state.uiState.value.settings)
        }
    }

    @Test
    fun appSearchCanAddAndRemoveASingleException() {
        val original = OverlaySettings(
            cursorRules = CursorRules(CursorBehavior.SHOW_STANDARD).withException("other", CursorBehavior.MANUAL),
        )
        show(original, apps = true)
        val name = app.packageName
        compose.waitUntil(5_000) { compose.onAllNodes(hasText("other")).fetchSemanticsNodes().isNotEmpty() }
        val search = compose.onNode(hasSetTextAction())
        search.performTextInput(name.uppercase())
        search.performImeAction()
        compose.onNodeWithText("other").assertDoesNotExist()
        compose.onNodeWithText(name).performClick()
        text(R.string.cursor_behavior_use_default).assertIsSelected()
        text(R.string.cursor_behavior_grid).performScrollTo().performClick()
        compose.runOnIdle {
            assertEquals(1, edits)
            val expected = original.cursorRules.withException(name, CursorBehavior.SHOW_GRID)
            assertEquals(original.copy(cursorRules = expected), state.uiState.value.settings)
        }
        compose.onNodeWithText(name).performClick()
        text(R.string.cursor_behavior_use_default).performScrollTo().performClick()
        compose.runOnIdle {
            assertEquals(2, edits)
            assertEquals(original, state.uiState.value.settings)
        }
    }
}
