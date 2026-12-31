package com.austinauyeung.nyuma.c9.core.util

import android.view.KeyEvent
import com.austinauyeung.nyuma.c9.BuildConfig

internal object KeyGroups {
    val gridNumbers = (KeyEvent.KEYCODE_1..KeyEvent.KEYCODE_9).toSet()
    val keypad = gridNumbers + setOf(KeyEvent.KEYCODE_0, KeyEvent.KEYCODE_STAR, KeyEvent.KEYCODE_POUND)
    val dpadDirections = setOf(
        KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN,
        KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT
    )
    val numberDirections = setOf(
        KeyEvent.KEYCODE_2, KeyEvent.KEYCODE_4, KeyEvent.KEYCODE_6, KeyEvent.KEYCODE_8
    )
    val dpadActions = setOf(KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER)
    val numberActions = setOf(KeyEvent.KEYCODE_5)
    val allActions = dpadActions + numberActions
    val cursorZoom = zoomKeys(KeyEvent.KEYCODE_1, KeyEvent.KEYCODE_3)
    val gridZoom = zoomKeys(KeyEvent.KEYCODE_STAR, KeyEvent.KEYCODE_0)
    val disabledInCursor = setOf(
        KeyEvent.KEYCODE_7, KeyEvent.KEYCODE_9, KeyEvent.KEYCODE_0,
        KeyEvent.KEYCODE_POUND, KeyEvent.KEYCODE_STAR
    )

    private fun zoomKeys(zoomOut: Int, zoomIn: Int) = buildSet {
        add(zoomOut)
        add(zoomIn)
        if (BuildConfig.DEBUG) {
            add(KeyEvent.KEYCODE_LEFT_BRACKET)
            add(KeyEvent.KEYCODE_RIGHT_BRACKET)
        }
    }
}
