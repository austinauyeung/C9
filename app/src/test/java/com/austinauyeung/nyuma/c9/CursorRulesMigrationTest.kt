package com.austinauyeung.nyuma.c9

import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.mutablePreferencesOf
import androidx.datastore.preferences.core.stringPreferencesKey
import com.austinauyeung.nyuma.c9.accessibility.CursorBehaviorPolicy
import com.austinauyeung.nyuma.c9.accessibility.CursorSession
import com.austinauyeung.nyuma.c9.core.control.ModeCoordinator.OverlayMode
import com.austinauyeung.nyuma.c9.settings.domain.AppListType
import com.austinauyeung.nyuma.c9.settings.domain.CursorBehavior
import com.austinauyeung.nyuma.c9.settings.domain.CursorRules
import com.austinauyeung.nyuma.c9.settings.repository.SettingsCodec
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CursorRulesMigrationTest {
    private val migration = SettingsCodec.CursorRulesMigration
    private val type = stringPreferencesKey("application_list_type")
    private val apps = stringPreferencesKey("auto_hide_apps")
    private val default = stringPreferencesKey("default_cursor_behavior")
    private val exceptions = stringPreferencesKey("cursor_app_exceptions")

    @Test
    fun onlyTheTwoLegacyKeysChangeBeforeTheFirstRead() = runBlocking {
        assertFalse(migration.shouldMigrate(emptyPreferences()))
        for (list in AppListType.entries) {
            val allow = list == AppListType.ALLOW_LIST
            val selected = if (allow) CursorBehavior.MANUAL else CursorBehavior.HIDE_ON_ENTRY
            val other = if (allow) CursorBehavior.HIDE_ON_ENTRY else CursorBehavior.MANUAL
            val old = mutablePreferencesOf(
                type to list.name,
                apps to "app.one,app.two,app.one",
                booleanPreferencesKey("hide_on_keyboard_open") to true,
                booleanPreferencesKey("hide_on_lock_screen") to true,
                booleanPreferencesKey("hide_on_launcher_open") to true,
                stringPreferencesKey("clickable_list_type") to "ALLOW_LIST",
                stringPreferencesKey("clickable_apps") to "app.other",
                intPreferencesKey("cursor_speed") to 99,
                stringPreferencesKey("unrecognized") to "keep this",
            )
            assertTrue(migration.shouldMigrate(old))
            val migrated = migration.migrate(old)
            assertFalse(migration.shouldMigrate(migrated))
            assertEquals(migrated, migration.migrate(migrated))
            assertEquals(old.asMap() - type - apps, migrated.asMap() - default - exceptions)
            val settings = SettingsCodec.decode(migrated)
            assertEquals(SettingsCodec.decode(old), settings)
            assertEquals(
                CursorRules(other, mapOf("app.one" to selected, "app.two" to selected)),
                settings.cursorRules,
            )
            assertEquals(AppListType.ALLOW_LIST, settings.clickableListType)
            assertEquals(setOf("app.other"), settings.clickableApps)
        }
    }

    @Test
    fun partialOrEmptyListsKeepTheirOriginalMeaning() = runBlocking {
        val cases = listOf(
            mutablePreferencesOf(type to "ALLOW_LIST") to CursorRules(CursorBehavior.HIDE_ON_ENTRY),
            mutablePreferencesOf(type to "ALLOW_LIST", apps to "") to CursorRules(CursorBehavior.HIDE_ON_ENTRY),
            mutablePreferencesOf(type to "DENY_LIST") to CursorRules(),
            mutablePreferencesOf(apps to "app") to CursorRules().withException("app", CursorBehavior.HIDE_ON_ENTRY),
            mutablePreferencesOf(type to "unknown", apps to "app") to
                CursorRules().withException("app", CursorBehavior.HIDE_ON_ENTRY),
        )
        for ((old, expected) in cases) {
            assertTrue(migration.shouldMigrate(old))
            assertEquals(expected, SettingsCodec.decode(migration.migrate(old)).cursorRules)
        }
    }

    @Test
    fun oldBackupsCannotOverrideNewChoicesAndInvalidEntriesAreIsolated() = runBlocking {
        val mixed = mutablePreferencesOf(
            type to "ALLOW_LIST",
            apps to "old",
            default to "unknown",
            exceptions to "browser:SHOW_STANDARD,invalid,maps:SHOW_GRID,other:future",
        )
        val warnings = mutableListOf<String>()
        val migrated = migration.migrate(mixed)
        val decoded = SettingsCodec.decode(migrated) { warnings.add(it) }
        assertEquals(3, warnings.size)
        assertEquals(
            CursorRules(exceptions = mapOf("browser" to CursorBehavior.SHOW_STANDARD, "maps" to CursorBehavior.SHOW_GRID)),
            decoded.cursorRules,
        )
        assertFalse(migration.shouldMigrate(migrated))
    }

    @Test
    fun migratedVisibilityMatchesThePreviousServiceForAllSwitchAndListCombinations() = runBlocking {
        val flags = listOf(false, true)
        for (list in AppListType.entries) for (keyboard in flags) for (lock in flags) {
            val old = mutablePreferencesOf(
                type to list.name, apps to "listed",
                booleanPreferencesKey("hide_on_keyboard_open") to keyboard,
                booleanPreferencesKey("hide_on_lock_screen") to lock,
            )
            val policy = CursorBehaviorPolicy.from(SettingsCodec.decode(migration.migrate(old)))
            for (initial in listOf(OverlayMode.OFF, OverlayMode.GRID, OverlayMode.CURSOR)) {
                val session = CursorSession()
                var current = initial
                for (app in listOf(null, "listed", "other", "third", "listed")) {
                    for ((ime, locked) in listOf(false to false, true to false, true to true, false to true, false to false)) {
                        val conditions = policy.resolve(app, ime, locked)
                        val systemHasPriority = (keyboard && ime) || (lock && locked)
                        assertEquals(systemHasPriority, conditions.systemHasPriority)
                        val hidden = systemHasPriority ||
                            (app != null && ((app == "listed") == (list == AppListType.DENY_LIST)))
                        val expected = if (hidden && initial != OverlayMode.OFF) OverlayMode.AUTOHIDDEN else initial
                        current = session.update(conditions, current)
                        assertEquals("$list, $app, $initial, keyboard=$ime, lock=$locked", expected, current)
                    }
                }
            }
        }
    }

    @Test
    fun explicitlyTurningOnACursorInAHiddenAppStillChangesTheManualCursor() = runBlocking {
        val migrated = migration.migrate(mutablePreferencesOf(apps to "blocked", type to "DENY_LIST"))
        val policy = CursorBehaviorPolicy.from(SettingsCodec.decode(migrated))
        val session = CursorSession()
        val hidden = policy.resolve("blocked", false, false)
        assertEquals(OverlayMode.AUTOHIDDEN, session.update(hidden, OverlayMode.CURSOR))
        assertEquals(OverlayMode.GRID, session.update(hidden, OverlayMode.GRID))
        assertEquals(OverlayMode.GRID, session.update(policy.resolve("other", false, false), OverlayMode.GRID))
    }

    @Test
    fun aNewHideReasonStillHidesAManuallyEnabledCursorInALegacyHiddenApp() = runBlocking {
        for (list in AppListType.entries) {
            val migrated = migration.migrate(mutablePreferencesOf(
                type to list.name,
                apps to "listed",
                booleanPreferencesKey("hide_on_keyboard_open") to true,
                booleanPreferencesKey("hide_on_lock_screen") to true,
            ))
            val policy = CursorBehaviorPolicy.from(SettingsCodec.decode(migrated))
            val hidden = if (list == AppListType.DENY_LIST) "listed" else "other"
            val visible = if (list == AppListType.DENY_LIST) "other" else "listed"

            for (keyboard in listOf(true, false)) {
                val session = CursorSession()
                val entry = policy.resolve(hidden, imeVisible = false, locked = false)
                assertEquals(OverlayMode.OFF, session.update(entry, OverlayMode.OFF))
                // A manual activation survives duplicate window events in the same app.
                assertEquals(OverlayMode.GRID, session.update(entry, OverlayMode.GRID))

                val interrupted = policy.resolve(hidden, imeVisible = keyboard, locked = !keyboard)
                val active = session.update(interrupted, OverlayMode.GRID)
                assertEquals(OverlayMode.AUTOHIDDEN, active)
                // Closing the keyboard or unlocking does not cancel the app's hide rule.
                assertEquals(OverlayMode.AUTOHIDDEN, session.update(entry, active))
                assertEquals(OverlayMode.GRID, session.update(policy.resolve(visible, false, false), active))
            }
        }
    }
}
