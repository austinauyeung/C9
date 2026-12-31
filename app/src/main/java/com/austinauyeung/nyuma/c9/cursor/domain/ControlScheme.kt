package com.austinauyeung.nyuma.c9.cursor.domain

/**
 * Represents standard cursor schemes.
 */
enum class ControlScheme {
    STANDARD,       // D-pad moves cursor, numpad scrolls
    SWAPPED,        // D-pad scrolls, numpad moves cursor
    DPAD_TOGGLE,    // Press activation key to toggle between move and scroll modes on the D-pad
    NUMPAD_TOGGLE,  // Press activation key to toggle between move and scroll modes on the numpad
    TV;             // D-pad moves cursor, scroll keys are manually assigned

    val isToggle: Boolean
        get() = this == DPAD_TOGGLE || this == NUMPAD_TOGGLE
}
