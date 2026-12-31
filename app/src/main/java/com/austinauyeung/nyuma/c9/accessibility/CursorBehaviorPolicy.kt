package com.austinauyeung.nyuma.c9.accessibility

import com.austinauyeung.nyuma.c9.core.control.ModeCoordinator.OverlayMode
import com.austinauyeung.nyuma.c9.settings.domain.CursorBehavior
import com.austinauyeung.nyuma.c9.settings.domain.CursorRules
import com.austinauyeung.nyuma.c9.settings.domain.OverlaySettings

internal data class CursorBehaviorPolicy(
    val keyboard: Boolean,
    val lock: Boolean,
    val rules: CursorRules,
) {
    private val usesAutoShow = rules.defaultBehavior.autoShows || rules.exceptions.values.any { it.autoShows }

    fun resolve(app: String?, imeVisible: Boolean, locked: Boolean): CursorConditions {
        val behavior = rules[app]
        // Legacy hide-only rules preserve the manual cursor. Keep them separate from
        // system input priority so a keyboard or lock can still interrupt a manual override.
        val hideForApp = !usesAutoShow && behavior == CursorBehavior.HIDE_ON_ENTRY
        return CursorConditions(
            app = app,
            behavior = if (hideForApp) CursorBehavior.MANUAL else behavior,
            hideForApp = hideForApp,
            systemHasPriority = (keyboard && imeVisible) || (lock && locked),
        )
    }

    companion object {
        fun from(settings: OverlaySettings) = CursorBehaviorPolicy(
            settings.hideOnKeyboardOpen, settings.hideOnLockScreen, settings.cursorRules,
        )
    }
}

internal data class CursorConditions(
    val app: String?,
    val behavior: CursorBehavior,
    private val hideForApp: Boolean,
    val systemHasPriority: Boolean,
) {
    val hidden: Boolean get() = hideForApp || systemHasPriority
}

/** One service connection. Manual choices and temporary hides live only in memory. */
internal class CursorSession {
    private var previous: CursorConditions? = null
    private var manual = OverlayMode.OFF
    private var suspended = OverlayMode.OFF

    fun update(next: CursorConditions, active: OverlayMode): OverlayMode {
        val last = previous
        if (next == last) return active
        previous = next

        // Sample the actual mode, including a shortcut, a manual dismissal, or a completed grid.
        val current = if (active == OverlayMode.AUTOHIDDEN) suspended else active
        if (last == null || last.behavior == CursorBehavior.MANUAL) manual = current

        // Only run the entry action on a new package or a change to its effective rule.
        val sameVisit = last != null && last.app == next.app && last.behavior == next.behavior
        val desired = if (sameVisit) current else when (next.behavior) {
            CursorBehavior.MANUAL -> manual
            CursorBehavior.HIDE_ON_ENTRY -> OverlayMode.OFF
            CursorBehavior.SHOW_STANDARD -> OverlayMode.CURSOR
            CursorBehavior.SHOW_GRID -> OverlayMode.GRID
        }

        suspended = desired
        return when {
            next.hidden && desired != OverlayMode.OFF -> OverlayMode.AUTOHIDDEN
            next.behavior == CursorBehavior.HIDE_ON_ENTRY && desired == OverlayMode.OFF &&
                manual != OverlayMode.OFF -> OverlayMode.AUTOHIDDEN
            else -> desired
        }
    }
}
