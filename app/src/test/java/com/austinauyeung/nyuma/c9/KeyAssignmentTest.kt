package com.austinauyeung.nyuma.c9

import android.view.KeyEvent
import com.austinauyeung.nyuma.c9.core.domain.ScrollDirection
import com.austinauyeung.nyuma.c9.cursor.domain.ControlScheme
import com.austinauyeung.nyuma.c9.settings.domain.OverlaySettings
import com.austinauyeung.nyuma.c9.settings.ui.cursor.reservedKeysFor
import com.austinauyeung.nyuma.c9.settings.ui.cursor.restrictedScrollKeys
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class KeyAssignmentTest {
    @Test
    fun changingOneScrollKeyExcludesTheOtherThreeAndBothActivationKeys() {
        val settings = OverlaySettings(
            gridActivationKey = 51, cursorActivationKey = 52,
            scrollUpKey = 61, scrollDownKey = 62, scrollLeftKey = 63, scrollRightKey = 64,
        )
        val keys = setOf(51, 52, 61, 62, 63, 64)
        assertEquals(keys - 61, settings.restrictedScrollKeys(ScrollDirection.UP))
        assertEquals(keys - 62, settings.restrictedScrollKeys(ScrollDirection.DOWN))
        assertEquals(keys - 63, settings.restrictedScrollKeys(ScrollDirection.LEFT))
        assertEquals(keys - 64, settings.restrictedScrollKeys(ScrollDirection.RIGHT))
    }

    @Test
    fun duplicateAssignmentsStayRestrictedWhenOneIsBeingChanged() {
        val settings = OverlaySettings(scrollUpKey = 51, scrollRightKey = 51)
        assertTrue(51 in settings.restrictedScrollKeys(ScrollDirection.UP))
    }

    @Test
    fun allPhoneSchemesReserveUnlabelledKeysAndTvReservesNone() {
        val phoneKeys = (KeyEvent.KEYCODE_0..KeyEvent.KEYCODE_9).toSet() + setOf(
            KeyEvent.KEYCODE_STAR, KeyEvent.KEYCODE_POUND,
            KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN,
            KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_DPAD_CENTER,
        )
        for (scheme in ControlScheme.entries) {
            val keys = reservedKeysFor(scheme)
            if (scheme == ControlScheme.TV) {
                assertTrue(keys.isEmpty())
            } else {
                assertEquals(phoneKeys, keys.keys)
                assertNull(keys[KeyEvent.KEYCODE_7])
            }
        }
    }

    @Test
    fun swapAndToggleLabelsFollowTheActiveControlScheme() {
        val standard = reservedKeysFor(ControlScheme.STANDARD)
        val swapped = reservedKeysFor(ControlScheme.SWAPPED)
        assertEquals(R.string.cursor_key_scroll_up, standard[KeyEvent.KEYCODE_2])
        assertEquals(R.string.cursor_key_up, swapped[KeyEvent.KEYCODE_2])
        assertEquals(R.string.cursor_key_up, standard[KeyEvent.KEYCODE_DPAD_UP])
        assertEquals(R.string.cursor_key_scroll_up, swapped[KeyEvent.KEYCODE_DPAD_UP])
        assertNull(reservedKeysFor(ControlScheme.DPAD_TOGGLE)[KeyEvent.KEYCODE_2])
        assertNull(reservedKeysFor(ControlScheme.NUMPAD_TOGGLE)[KeyEvent.KEYCODE_DPAD_UP])
    }
}
