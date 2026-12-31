package com.austinauyeung.nyuma.c9.settings.domain

enum class CursorBehavior {
    MANUAL,
    HIDE_ON_ENTRY,
    SHOW_STANDARD,
    SHOW_GRID;

    internal val autoShows: Boolean get() = this == SHOW_STANDARD || this == SHOW_GRID
}

data class CursorRules(
    val defaultBehavior: CursorBehavior = CursorBehavior.MANUAL,
    val exceptions: Map<String, CursorBehavior> = emptyMap(),
) {
    // With no foreground app yet, even a global auto-show rule must wait.
    operator fun get(packageName: String?): CursorBehavior =
        if (packageName == null) CursorBehavior.MANUAL else exceptions[packageName] ?: defaultBehavior

    // An explicit choice equal to today's default must survive a later default change.
    fun withException(packageName: String, behavior: CursorBehavior?): CursorRules =
        copy(exceptions = if (behavior == null) exceptions - packageName else exceptions + (packageName to behavior))
}

// This is a hint in the picker only. Shortcuts work without an activation key.
internal val OverlaySettings.suggestedCursorBehavior: CursorBehavior
    get() = when {
        cursorActivationKey != OverlaySettings.KEY_NONE -> CursorBehavior.SHOW_STANDARD
        gridActivationKey != OverlaySettings.KEY_NONE -> CursorBehavior.SHOW_GRID
        else -> CursorBehavior.MANUAL
    }
