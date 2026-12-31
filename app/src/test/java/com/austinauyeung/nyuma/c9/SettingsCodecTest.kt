package com.austinauyeung.nyuma.c9

import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.mutablePreferencesOf
import androidx.datastore.preferences.core.stringPreferencesKey
import com.austinauyeung.nyuma.c9.core.domain.GestureStyle
import com.austinauyeung.nyuma.c9.core.domain.ScreenEdgeBehavior
import com.austinauyeung.nyuma.c9.cursor.domain.ControlScheme
import com.austinauyeung.nyuma.c9.cursor.domain.IconAlignment
import com.austinauyeung.nyuma.c9.grid.domain.GridLineVisibility
import com.austinauyeung.nyuma.c9.settings.domain.AppListType
import com.austinauyeung.nyuma.c9.settings.domain.CursorBehavior
import com.austinauyeung.nyuma.c9.settings.domain.CursorRules
import com.austinauyeung.nyuma.c9.settings.domain.OverlaySettings
import com.austinauyeung.nyuma.c9.settings.repository.SettingsCodec
import com.austinauyeung.nyuma.c9.settings.ui.SettingsUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class SettingsCodecTest {
    @Test
    fun emptyPreferencesAndInitialScreenUseTheSameDefaults() {
        assertEquals(OverlaySettings.DEFAULT, SettingsCodec.decode(emptyPreferences()))
        assertEquals(OverlaySettings.DEFAULT, SettingsUiState().settings)
    }

    @Test
    fun allStoredSettingsRoundTrip() {
        val original = OverlaySettings(
            activationDuration = 900L,
            gridLevels = 4,
            persistOverlay = false,
            hideNumbers = true,
            gridLineVisibility = GridLineVisibility.FINAL_LEVEL_ONLY,
            useNaturalScrolling = true,
            showGestureVisualization = false,
            visualSize = 12,
            cursorSpeed = 14,
            cursorAcceleration = 6,
            cursorSize = 18,
            cursorAccelerationStart = 150L,
            cursorAccelerationDuration = 750L,
            gridActivationKey = 88,
            cursorActivationKey = 89,
            scrollUpKey = 90,
            scrollDownKey = 91,
            scrollLeftKey = 92,
            scrollRightKey = 93,
            controlScheme = ControlScheme.SWAPPED,
            cursorEdgeBehavior = ScreenEdgeBehavior.WRAP_AROUND,
            gestureStyle = GestureStyle.INERTIA,
            toggleHold = true,
            scrollDuration = 310L,
            scrollMultiplier = 1.3f,
            zoomDuration = 420L,
            zoomFactor = 0.7f,
            allowPassthrough = true,
            enableShizukuIntegration = !OverlaySettings.DEFAULT.enableShizukuIntegration,
            overrideAndroid7 = true,
            hideOnKeyboardOpen = true,
            hideOnLauncherOpen = true,
            hideOnLockScreen = true,
            rotateButtonsWithOrientation = true,
            roundedCursorCorners = false,
            usePhysicalSize = false,
            standardCursorHex = "FFEEDDCC",
            standardCursorMatchBorder = true,
            allowOverlappingGestures = true,
            forceSmootherGestures = true,
            cursorImagePath = "cursor.png",
            clickableImagePath = "link.webp",
            scrollToggleImagePath = "toggle.gif",
            useCustomCursorIcon = true,
            cursorImageAlignment = IconAlignment.CENTER,
            clickableImageAlignment = IconAlignment.CENTER,
            scrollToggleImageAlignment = IconAlignment.CENTER,
            useAdvancedScrolling = true,
            continuousScrollDuration = 160L,
            continuousScrollMultiplier = 1.2f,
            continuousScrollAccelerationStart = 110L,
            continuousScrollAccelerationDuration = 320L,
            edgeScrollDuration = 270L,
            edgeScrollMultiplier = 0.8f,
            edgeScrollAccelerationStart = 210L,
            edgeScrollAccelerationDuration = 440L,
            collectLogs = true,
            cursorRules = CursorRules(
                CursorBehavior.SHOW_STANDARD,
                mapOf(
                    "example.b" to CursorBehavior.SHOW_GRID,
                    "example.a" to CursorBehavior.MANUAL,
                    "example.c" to CursorBehavior.HIDE_ON_ENTRY,
                ),
            ),
            clickableApps = setOf("example.c"),
            showNotification = true,
            clickableListType = AppListType.ALLOW_LIST,
            ignoreNumpad = true,
            checkClickable = true,
            keepCurrentGridTransparent = false,
            gridCursorBackgroundHex = "22446688",
            gridCursorLinesHex = "33AABBCC",
            gridCursorNumbersHex = "44556677",
            gridCursorLineWidth = 3,
            gridCursorFontSize = 6,
            disableTouchscreen = true,
        )
        val prefs = mutablePreferencesOf()
        SettingsCodec.write(prefs, original)

        assertEquals(71, prefs.asMap().size)
        assertEquals("SHOW_STANDARD", prefs[stringPreferencesKey("default_cursor_behavior")])
        assertFalse(prefs.contains(stringPreferencesKey("auto_hide_apps")))
        assertFalse(prefs.contains(stringPreferencesKey("application_list_type")))
        assertEquals("SWAPPED", prefs[stringPreferencesKey("control_scheme")])
        assertEquals(original, SettingsCodec.decode(prefs))
    }

    @Test
    fun legacyPartialDataPreservesCommaSplittingAndDefaults() {
        val legacy = mutablePreferencesOf(
            intPreferencesKey("grid_levels") to 2,
            stringPreferencesKey("control_scheme") to "TV",
            stringPreferencesKey("auto_hide_apps") to "one,two,one, three",
            stringPreferencesKey("clickable_apps") to " ",
            stringPreferencesKey("cursor_image_path") to "",
        )
        val expected = OverlaySettings.DEFAULT.copy(
            gridLevels = 2,
            controlScheme = ControlScheme.TV,
            cursorRules = CursorRules(exceptions = setOf("one", "two", " three").associateWith { CursorBehavior.HIDE_ON_ENTRY }),
            cursorImagePath = "",
        )
        assertEquals(expected, SettingsCodec.decode(legacy))
    }

    @Test
    fun clearingIconsRemovesOnlyTheirPathKeys() {
        val unknown = stringPreferencesKey("other_setting")
        val paths = listOf("cursor_image_path", "clickable_image_path", "scroll_toggle_image_path")
            .map(::stringPreferencesKey)
        val prefs = mutablePreferencesOf(unknown to "preserved")
        paths.forEach { prefs[it] = "existing.png" }
        SettingsCodec.write(prefs, OverlaySettings.DEFAULT)

        paths.forEach { assertFalse(prefs.contains(it)) }
        assertEquals("preserved", prefs[unknown])
    }
}
