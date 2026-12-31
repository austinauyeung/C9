package com.austinauyeung.nyuma.c9.core.control

import android.view.KeyEvent
import com.austinauyeung.nyuma.c9.core.control.ModeCoordinator.OverlayMode
import com.austinauyeung.nyuma.c9.core.domain.ScrollDirection
import com.austinauyeung.nyuma.c9.core.util.KeyGroups
import com.austinauyeung.nyuma.c9.core.util.OrientationUtil
import com.austinauyeung.nyuma.c9.cursor.domain.ControlScheme
import com.austinauyeung.nyuma.c9.cursor.domain.CursorDirection
import com.austinauyeung.nyuma.c9.settings.domain.OverlaySettings

/** Resolve once on DOWN. Neither the framework event nor a mutable key map crosses the queue. */
internal sealed interface ButtonAction {
    data class Activate(val mode: OverlayMode, val duration: Long) : ButtonAction
    data class Move(val direction: CursorDirection) : ButtonAction
    data class Scroll(val direction: ScrollDirection) : ButtonAction
    data class Zoom(val inward: Boolean) : ButtonAction
    data class Cell(val number: Int) : ButtonAction
    data object Tap : ButtonAction
    data object Disabled : ButtonAction
}

internal fun resolveButton(
    key: Int,
    mode: OverlayMode,
    settings: OverlaySettings,
    scrolling: Boolean,
    orientation: OrientationUtil.Orientation,
): ButtonAction? {
    if (mode != OverlayMode.CURSOR && key == settings.gridActivationKey) {
        return ButtonAction.Activate(OverlayMode.GRID, settings.activationDuration)
    }
    if (mode != OverlayMode.GRID && key == settings.cursorActivationKey) {
        return ButtonAction.Activate(OverlayMode.CURSOR, settings.activationDuration)
    }
    if (settings.ignoreNumpad && key in KeyGroups.keypad) return null

    val scheme = settings.controlScheme
    val rotate = settings.rotateButtonsWithOrientation && (mode == OverlayMode.GRID || scheme != ControlScheme.TV)
    val effective = if (rotate) OrientationUtil.rotatedKey(key, orientation) else key
    if (mode == OverlayMode.GRID) {
        return when (key) {
            in KeyGroups.gridNumbers -> ButtonAction.Cell(effective - KeyEvent.KEYCODE_1 + 1)
            in KeyGroups.dpadDirections -> ButtonAction.Scroll(scrollDirection(effective))
            in KeyGroups.gridZoom -> ButtonAction.Zoom(key == KeyEvent.KEYCODE_0 || key == KeyEvent.KEYCODE_RIGHT_BRACKET)
            in KeyGroups.dpadActions -> ButtonAction.Tap
            else -> null
        }
    }
    if (mode != OverlayMode.CURSOR) return null

    val moves = when (scheme) {
        ControlScheme.STANDARD, ControlScheme.TV -> key in KeyGroups.dpadDirections
        ControlScheme.SWAPPED -> key in KeyGroups.numberDirections
        ControlScheme.DPAD_TOGGLE -> !scrolling && key in KeyGroups.dpadDirections
        ControlScheme.NUMPAD_TOGGLE -> !scrolling && key in KeyGroups.numberDirections
    }
    if (moves) {
        return ButtonAction.Move(when (effective) {
            KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_2 -> CursorDirection.UP
            KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_8 -> CursorDirection.DOWN
            KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_4 -> CursorDirection.LEFT
            else -> CursorDirection.RIGHT
        })
    }
    val scroll = when (scheme) {
        ControlScheme.TV -> when (key) {
            settings.scrollUpKey -> ScrollDirection.UP
            settings.scrollDownKey -> ScrollDirection.DOWN
            settings.scrollLeftKey -> ScrollDirection.LEFT
            settings.scrollRightKey -> ScrollDirection.RIGHT
            else -> null
        }
        // Movement keys in the toggle schemes have already returned above.
        ControlScheme.STANDARD, ControlScheme.NUMPAD_TOGGLE ->
            if (key in KeyGroups.numberDirections) scrollDirection(effective) else null
        ControlScheme.SWAPPED, ControlScheme.DPAD_TOGGLE ->
            if (key in KeyGroups.dpadDirections) scrollDirection(effective) else null
    }
    val taps = when (scheme) {
        ControlScheme.STANDARD, ControlScheme.SWAPPED -> KeyGroups.allActions
        ControlScheme.DPAD_TOGGLE, ControlScheme.TV -> KeyGroups.dpadActions
        ControlScheme.NUMPAD_TOGGLE -> KeyGroups.numberActions
    }
    return when {
        scroll != null -> ButtonAction.Scroll(scroll)
        key in KeyGroups.cursorZoom -> ButtonAction.Zoom(key == KeyEvent.KEYCODE_3 || key == KeyEvent.KEYCODE_RIGHT_BRACKET)
        key in taps -> ButtonAction.Tap
        key in KeyGroups.disabledInCursor -> ButtonAction.Disabled
        else -> null
    }
}

private fun scrollDirection(key: Int): ScrollDirection = when (key) {
    KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_2 -> ScrollDirection.UP
    KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_8 -> ScrollDirection.DOWN
    KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_4 -> ScrollDirection.LEFT
    else -> ScrollDirection.RIGHT
}

internal data class PhysicalButton(val device: Int, val code: Int)

/** Main-thread ownership. A second remote holding the same action extends the first hold. */
internal class ButtonRouting {
    private data class Press(val action: ButtonAction, val consumed: Boolean, val downTime: Long)
    private val held = mutableMapOf<PhysicalButton, Press>()
    private val awaitingRelease = mutableSetOf<PhysicalButton>()

    var inputBlocked = false
        set(value) {
            if (value && !field) interrupt()
            field = value
        }

    fun isHeld(key: PhysicalButton): Boolean = key in held

    fun canStartGestureOnRelease(key: PhysicalButton): Boolean = when (held[key]?.action) {
        is ButtonAction.Cell, is ButtonAction.Scroll -> true
        else -> false
    }

    fun isInterrupted(key: PhysicalButton, downTime: Long, down: Boolean, repeat: Boolean, canceled: Boolean): Boolean {
        val press = held[key] ?: return false
        // A new physical press can also signal that a previous UP was lost.
        return if (down) !repeat && press.downTime != downTime else canceled
    }

    fun interrupt() {
        // Preserve the foreground app's DOWN/UP pairing even if the overlay disappears mid-press.
        held.forEach { (key, press) -> if (press.consumed) awaitingRelease.add(key) }
        held.clear()
    }

    fun handle(
        key: PhysicalButton,
        downTime: Long,
        down: Boolean,
        repeat: Boolean,
        mode: OverlayMode,
        passthrough: Boolean,
        resolve: () -> ButtonAction?,
        dispatch: (ButtonAction, Boolean) -> Boolean,
    ): Boolean {
        if (!down) {
            val press = held.remove(key) ?: return awaitingRelease.remove(key)
            if (held.values.none { it.action == press.action }) dispatch(press.action, false)
            return press.consumed
        }

        // C9 drives continuous motion, scrolling and zoom itself. Repeats must not restart
        // those jobs, arm another activation timer, or start another tap/digit selection.
        held[key]?.let { return it.consumed }
        if (repeat) return key in awaitingRelease
        awaitingRelease.remove(key)
        // Keep pairing releases above, but don't claim any new keys while Android has priority.
        if (inputBlocked) return false
        val action = resolve() ?: return false
        val consumed = !passthrough &&
            (action !is ButtonAction.Activate || action.mode == mode || action.duration == 0L)
        val first = held.values.none { it.action == action }
        held[key] = Press(action, consumed, downTime)
        if (first && !dispatch(action, true)) {
            held.remove(key)
            return false
        }
        return consumed
    }
}
