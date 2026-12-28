package com.austinauyeung.nyuma.c9.settings.ui.cursor

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import com.austinauyeung.nyuma.c9.R
import com.austinauyeung.nyuma.c9.core.domain.ScrollDirection
import com.austinauyeung.nyuma.c9.core.ui.KeyCaptureOverlay
import com.austinauyeung.nyuma.c9.core.ui.keyCaptureFeedback
import com.austinauyeung.nyuma.c9.settings.domain.OverlaySettings
import com.austinauyeung.nyuma.c9.settings.ui.ClearKeyPreferenceItem
import com.austinauyeung.nyuma.c9.settings.ui.PreferenceCategory
import com.austinauyeung.nyuma.c9.settings.ui.SetKeyPreferenceItem
import com.austinauyeung.nyuma.c9.settings.ui.SettingsPage
import com.austinauyeung.nyuma.c9.settings.ui.SettingsState

@Composable
fun AssignScrollScreen(
    settingsState: SettingsState,
    onNavigateBack: () -> Unit,
) {
    val settings = settingsState.uiState.collectAsState().value.settings
    var capturing by remember { mutableStateOf<ScrollDirection?>(null) }

    SettingsPage(R.string.settings_assign_scroll_buttons, onNavigateBack) {
        PreferenceCategory(title = stringResource(R.string.settings_reset)) {
            ClearKeyPreferenceItem(
                title = stringResource(R.string.settings_reset_scroll_buttons),
                mode = stringResource(R.string.settings_scroll_buttons),
                onClearKey = settingsState::resetScrollKeys,
            )
        }

        PreferenceCategory(title = stringResource(R.string.settings_assign)) {
            for (direction in ScrollDirection.entries) {
                val title = when (direction) {
                    ScrollDirection.UP -> R.string.settings_scroll_up_key
                    ScrollDirection.DOWN -> R.string.settings_scroll_down_key
                    ScrollDirection.LEFT -> R.string.settings_scroll_left_key
                    ScrollDirection.RIGHT -> R.string.settings_scroll_right_key
                }
                SetKeyPreferenceItem(
                    title = stringResource(title),
                    currentKeyCode = settings.scrollKey(direction),
                    onCaptureKey = {
                        settingsState.requestHideAllOverlays()
                        capturing = direction
                    },
                )
            }

            capturing?.let { direction ->
                KeyCaptureOverlay(
                    restrictedKeys = settings.restrictedScrollKeys(direction),
                    reservedKeys = emptyMap(),
                    onKeySelected = { key ->
                        when (direction) {
                            ScrollDirection.UP -> settingsState.updateScrollUpKey(key)
                            ScrollDirection.DOWN -> settingsState.updateScrollDownKey(key)
                            ScrollDirection.LEFT -> settingsState.updateScrollLeftKey(key)
                            ScrollDirection.RIGHT -> settingsState.updateScrollRightKey(key)
                        }
                    },
                    onDismiss = { capturing = null },
                    showToast = keyCaptureFeedback(),
                )
            }
        }
    }
}

private fun OverlaySettings.scrollKey(direction: ScrollDirection): Int =
    when (direction) {
        ScrollDirection.UP -> scrollUpKey
        ScrollDirection.DOWN -> scrollDownKey
        ScrollDirection.LEFT -> scrollLeftKey
        ScrollDirection.RIGHT -> scrollRightKey
    }

internal fun OverlaySettings.restrictedScrollKeys(direction: ScrollDirection): Set<Int> =
    buildSet {
        add(gridActivationKey)
        add(cursorActivationKey)
        for (other in ScrollDirection.entries) {
            if (other != direction) add(scrollKey(other))
        }
    }
