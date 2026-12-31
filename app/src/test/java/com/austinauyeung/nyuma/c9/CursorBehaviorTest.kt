package com.austinauyeung.nyuma.c9

import com.austinauyeung.nyuma.c9.accessibility.CursorBehaviorPolicy
import com.austinauyeung.nyuma.c9.accessibility.CursorSession
import com.austinauyeung.nyuma.c9.core.control.ModeCoordinator.OverlayMode
import com.austinauyeung.nyuma.c9.core.control.ModeCoordinator.OverlayMode.AUTOHIDDEN
import com.austinauyeung.nyuma.c9.core.control.ModeCoordinator.OverlayMode.CURSOR
import com.austinauyeung.nyuma.c9.core.control.ModeCoordinator.OverlayMode.GRID
import com.austinauyeung.nyuma.c9.core.control.ModeCoordinator.OverlayMode.OFF
import com.austinauyeung.nyuma.c9.settings.domain.CursorBehavior.HIDE_ON_ENTRY
import com.austinauyeung.nyuma.c9.settings.domain.CursorBehavior.MANUAL
import com.austinauyeung.nyuma.c9.settings.domain.CursorBehavior.SHOW_GRID
import com.austinauyeung.nyuma.c9.settings.domain.CursorBehavior.SHOW_STANDARD
import com.austinauyeung.nyuma.c9.settings.domain.CursorRules
import com.austinauyeung.nyuma.c9.settings.domain.OverlaySettings
import com.austinauyeung.nyuma.c9.settings.domain.suggestedCursorBehavior
import com.austinauyeung.nyuma.c9.settings.ui.AppInfo
import com.austinauyeung.nyuma.c9.settings.ui.autohide.cursorApps
import com.austinauyeung.nyuma.c9.settings.ui.autohide.matchingApps
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class CursorBehaviorTest {
    private var rules = CursorRules(
        exceptions = mapOf("maps" to SHOW_GRID, "browser" to SHOW_STANDARD, "camera" to HIDE_ON_ENTRY),
    )
    private val session = CursorSession()
    private var active = OFF

    private fun visit(app: String?, expected: OverlayMode, keyboard: Boolean = false, locked: Boolean = false) {
        val policy = CursorBehaviorPolicy(keyboard = true, lock = true, rules)
        active = session.update(policy.resolve(app, keyboard, locked), active)
        assertEquals("app=$app, keyboard=$keyboard, locked=$locked", expected, active)
    }

    @Test
    fun manualModeIncludingOffSurvivesMultipleAutomaticVisits() {
        visit("notes", OFF)
        visit("maps", GRID)
        visit("browser", CURSOR)
        visit("notes", OFF)
        active = CURSOR
        visit("maps", GRID)
        visit("camera", AUTOHIDDEN)
        visit("notes", CURSOR)
        active = GRID
        visit("browser", CURSOR)
        visit("notes", GRID)
        active = OFF
        visit("maps", GRID)
        visit("notes", OFF)
    }

    @Test
    fun completedGridOrDismissedCursorStaysOffUntilNextEntry() {
        visit("maps", GRID)
        active = OFF
        visit("maps", OFF)
        visit("maps", OFF, keyboard = true)
        visit("maps", OFF)
        rules = rules.withException("unrelated", SHOW_STANDARD)
        visit("maps", OFF)
        visit("notes", OFF)
        visit("maps", GRID)
        visit("browser", CURSOR)
        active = OFF
        visit("browser", OFF, locked = true)
        visit("browser", OFF)
        visit("notes", OFF)
        visit("browser", CURSOR)
    }

    @Test
    fun manualOverrideIsRestoredAfterBothTemporaryConditionsClear() {
        visit("maps", GRID)
        active = CURSOR
        visit("maps", AUTOHIDDEN, keyboard = true)
        visit("maps", AUTOHIDDEN, keyboard = true, locked = true)
        visit("maps", AUTOHIDDEN, locked = true)
        visit("maps", CURSOR)
        visit("camera", OFF)
        active = GRID
        visit("camera", GRID)
        visit("camera", AUTOHIDDEN, keyboard = true)
        visit("camera", GRID)
        visit("notes", OFF)
        visit("maps", GRID)
    }

    @Test
    fun keyboardAndLockTakePriorityOverEveryAppRuleEvenWhenNoCursorWasOn() {
        val policy = CursorBehaviorPolicy(keyboard = true, lock = true, rules)
        for (app in listOf(null, "notes", "maps", "browser", "camera")) {
            val session = CursorSession()
            var mode = OFF
            for ((ime, locked) in listOf(true to false, true to true, false to true, false to false)) {
                val conditions = policy.resolve(app, ime, locked)
                assertEquals(ime || locked, conditions.systemHasPriority)
                mode = session.update(conditions, mode)
                val expected = when (rules[app]) {
                    SHOW_GRID -> if (ime || locked) AUTOHIDDEN else GRID
                    SHOW_STANDARD -> if (ime || locked) AUTOHIDDEN else CURSOR
                    else -> OFF
                }
                assertEquals(expected, mode)
            }
        }
    }

    @Test
    fun changingAppsWhileSuppressedResolvesTheDestinationWithoutLosingManualMode() {
        active = CURSOR
        visit("notes", AUTOHIDDEN, keyboard = true)
        visit("maps", AUTOHIDDEN, keyboard = true)
        visit("maps", GRID)
        visit("maps", AUTOHIDDEN, locked = true)
        visit("browser", AUTOHIDDEN, locked = true)
        visit("camera", AUTOHIDDEN, locked = true)
        visit("camera", AUTOHIDDEN)
        visit("notes", CURSOR)
        active = OFF
        visit("maps", AUTOHIDDEN, locked = true)
        visit("browser", AUTOHIDDEN, locked = true)
        visit("browser", CURSOR)
        visit("notes", OFF)
    }

    @Test
    fun globalRulesWaitForAnAppAndExplicitExceptionsSurviveDefaultChanges() {
        rules = CursorRules(SHOW_STANDARD).withException("maps", SHOW_STANDARD).withException("notes", MANUAL)
        visit(null, OFF)
        visit("notes", OFF)
        visit("maps", CURSOR)
        rules = rules.copy(defaultBehavior = SHOW_GRID)
        visit("maps", CURSOR)
        visit("browser", GRID)
        visit("notes", OFF)
        visit("maps", CURSOR)
        rules = rules.withException("maps", null)
        assertFalse("maps" in rules.exceptions)
        visit("maps", GRID)
        rules = rules.withException("maps", MANUAL)
        visit("maps", OFF)
    }

    @Test
    fun mappedKeysOnlySuggestAChoiceAndShortcutsRemainUsable() {
        val both = OverlaySettings(cursorRules = rules)
        val onlyGrid = both.copy(cursorActivationKey = OverlaySettings.KEY_NONE)
        val onlyStandard = both.copy(gridActivationKey = OverlaySettings.KEY_NONE)
        val neither = onlyGrid.copy(gridActivationKey = OverlaySettings.KEY_NONE)
        assertEquals(SHOW_STANDARD, both.suggestedCursorBehavior)
        assertEquals(SHOW_STANDARD, onlyStandard.suggestedCursorBehavior)
        assertEquals(SHOW_GRID, onlyGrid.suggestedCursorBehavior)
        assertEquals(MANUAL, neither.suggestedCursorBehavior)
        assertEquals(CursorBehaviorPolicy.from(both), CursorBehaviorPolicy.from(neither))
        assertEquals(MANUAL, both.cursorRules.defaultBehavior)
        assertEquals(SHOW_GRID, neither.cursorRules["maps"])
    }

    @Test
    fun appPickerPinsExceptionsAndSearchesNamesAndPackagesEvenForMissingApps() {
        val alpha = AppInfo("org.first", "Alpha")
        val beta = AppInfo("org.second", "Beta")
        val gamma = AppInfo("org.third", "Gamma")
        val missing = AppInfo("org.gone", "org.gone")
        val installed = listOf(alpha, beta, gamma)
        val exceptions = setOf("org.gone", "org.third", "org.second")
        val apps = cursorApps(installed, exceptions)
        assertEquals(listOf(beta, gamma, missing, alpha), apps.matchingApps(""))
        assertEquals(listOf(beta), apps.matchingApps("  bEtA "))
        assertEquals(listOf(alpha), apps.matchingApps("FIRST"))
        assertEquals(listOf(missing), apps.matchingApps("gone"))
    }
}
