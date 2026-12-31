package com.austinauyeung.nyuma.c9.settings.repository

import androidx.datastore.core.DataMigration
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.austinauyeung.nyuma.c9.settings.domain.AppListType
import com.austinauyeung.nyuma.c9.settings.domain.CursorBehavior
import com.austinauyeung.nyuma.c9.settings.domain.CursorRules
import com.austinauyeung.nyuma.c9.settings.domain.IconRole
import com.austinauyeung.nyuma.c9.settings.domain.OverlaySettings
import com.austinauyeung.nyuma.c9.settings.domain.ScrollTuning

/** Converts between C9's stored preferences and the in-memory settings model. */
internal object SettingsCodec {
    private val ACTIVATION_DURATION = longPreferencesKey("activation_duration")
    private val GRID_LEVELS = intPreferencesKey("grid_levels")
    private val PERSIST_OVERLAY = booleanPreferencesKey("persist_overlay")
    private val SHOW_GRID_POINTER = booleanPreferencesKey("show_grid_pointer")
    private val HIDE_NUMBERS = booleanPreferencesKey("hide_numbers")
    private val GRID_LINE_VISIBILITY = stringPreferencesKey("grid_line_visibility")
    private val USE_NATURAL_SCROLLING = booleanPreferencesKey("use_natural_scrolling")
    private val SHOW_GESTURE_VISUAL = booleanPreferencesKey("show_gesture_visual")
    private val VISUAL_SIZE = intPreferencesKey("visual_size")
    private val CURSOR_SPEED = intPreferencesKey("cursor_speed")
    private val CURSOR_ACCELERATION = intPreferencesKey("cursor_acceleration")
    private val CURSOR_SIZE = intPreferencesKey("cursor_size")
    private val CURSOR_ACCELERATION_START = longPreferencesKey("cursor_acceleration_start")
    private val CURSOR_ACCELERATION_DURATION = longPreferencesKey("cursor_acceleration_duration")
    private val GRID_ACTIVATION_KEY = intPreferencesKey("grid_activation_key")
    private val CURSOR_ACTIVATION_KEY = intPreferencesKey("cursor_activation_key")
    private val SCROLL_UP_KEY = intPreferencesKey("scroll_up_key")
    private val SCROLL_DOWN_KEY = intPreferencesKey("scroll_down_key")
    private val SCROLL_LEFT_KEY = intPreferencesKey("scroll_left_key")
    private val SCROLL_RIGHT_KEY = intPreferencesKey("scroll_right_key")
    private val CONTROL_SCHEME = stringPreferencesKey("control_scheme")
    private val CURSOR_EDGE_BEHAVIOR = stringPreferencesKey("cursor_edge_behavior")
    private val GESTURE_STYLE = stringPreferencesKey("gesture_style")
    private val TOGGLE_HOLD = booleanPreferencesKey("toggle_hold")
    private val SCROLL_DURATION = longPreferencesKey("scroll_duration")
    private val SCROLL_MULTIPLIER = floatPreferencesKey("scroll_multiplier")
    private val ZOOM_DURATION = longPreferencesKey("zoom_duration")
    private val ZOOM_FACTOR = floatPreferencesKey("zoom_factor")
    private val ALLOW_PASSTHROUGH = booleanPreferencesKey("allow_passthrough")
    private val ENABLE_SHIZUKU_INTEGRATION = booleanPreferencesKey("enable_shizuku_integration")
    private val OVERRIDE_ANDROID_7 = booleanPreferencesKey("override_android_7")
    private val HIDE_ON_KEYBOARD_OPEN = booleanPreferencesKey("hide_on_keyboard_open")
    private val HIDE_ON_LAUNCHER_OPEN = booleanPreferencesKey("hide_on_launcher_open")
    private val HIDE_ON_LOCK_SCREEN = booleanPreferencesKey("hide_on_lock_screen")
    private val ROTATE_BUTTONS_WITH_ORIENTATION = booleanPreferencesKey("rotate_buttons_with_orientation")
    private val ROUNDED_CURSOR_CORNERS = booleanPreferencesKey("rounded_cursor_corners")
    private val USE_PHYSICAL_SIZE = booleanPreferencesKey("use_physical_size")
    private val STANDARD_CURSOR_HEX = stringPreferencesKey("standard_cursor_hex")
    private val STANDARD_CURSOR_MATCH_BORDER = booleanPreferencesKey("standard_cursor_match_border")
    private val ALLOW_OVERLAPPING_GESTURES = booleanPreferencesKey("allow_overlapping_gestures")
    private val FORCE_SMOOTHER_GESTURES = booleanPreferencesKey("force_smoother_gestures")
    private val CURSOR_IMAGE_PATH = stringPreferencesKey("cursor_image_path")
    private val CLICKABLE_IMAGE_PATH = stringPreferencesKey("clickable_image_path")
    private val SCROLL_TOGGLE_IMAGE_PATH = stringPreferencesKey("scroll_toggle_image_path")
    private val USE_CUSTOM_CURSOR_ICON = booleanPreferencesKey("use_custom_cursor_icon")
    private val CURSOR_IMAGE_ALIGNMENT = stringPreferencesKey("cursor_image_alignment")
    private val CLICKABLE_IMAGE_ALIGNMENT = stringPreferencesKey("clickable_image_alignment")
    private val SCROLL_TOGGLE_IMAGE_ALIGNMENT = stringPreferencesKey("scroll_toggle_image_alignment")
    private val SCROLL_HOLD_MODE = stringPreferencesKey("scroll_hold_mode")
    private val SWIPE_DURATION = longPreferencesKey("swipe_duration")
    private val QUICK_SWIPE_PERCENT = intPreferencesKey("quick_swipe_percent")
    // The old full-hold duration is part of the saved timing group in earlier backups.
    private val RELEASE_DURATION = longPreferencesKey("release_scroll_duration")
    private val RELEASE_DISTANCE = floatPreferencesKey("release_scroll_distance")
    private val RELEASE_START = longPreferencesKey("release_scroll_start")
    private val RELEASE_RAMP = longPreferencesKey("release_scroll_ramp")
    private val USE_ADVANCED_SCROLLING = booleanPreferencesKey("use_advanced_scrolling")
    private val CONTINUOUS_SCROLL_DURATION = longPreferencesKey("continuous_scroll_duration")
    private val CONTINUOUS_SCROLL_MULTIPLIER = floatPreferencesKey("continuous_scroll_multiplier")
    private val CONTINUOUS_SCROLL_ACCELERATION_START = longPreferencesKey("continuous_scroll_acceleration_start")
    private val CONTINUOUS_SCROLL_ACCELERATION_DURATION = longPreferencesKey("continuous_scroll_acceleration_duration")
    private val USE_CUSTOM_EDGE_SCROLLING = booleanPreferencesKey("use_custom_edge_scrolling")
    private val EDGE_SCROLL_DURATION = longPreferencesKey("edge_scroll_duration")
    private val EDGE_SCROLL_MULTIPLIER = floatPreferencesKey("edge_scroll_multiplier")
    private val EDGE_SCROLL_ACCELERATION_START = longPreferencesKey("edge_scroll_acceleration_start")
    private val EDGE_SCROLL_ACCELERATION_DURATION = longPreferencesKey("edge_scroll_acceleration_duration")
    private val COLLECT_LOGS = booleanPreferencesKey("collect_logs")
    private val AUTO_HIDE_APPS = stringPreferencesKey("auto_hide_apps")
    private val DEFAULT_CURSOR_BEHAVIOR = stringPreferencesKey("default_cursor_behavior")
    private val CURSOR_APP_EXCEPTIONS = stringPreferencesKey("cursor_app_exceptions")
    private val CLICKABLE_APPS = stringPreferencesKey("clickable_apps")
    private val SHOW_NOTIFICATION = booleanPreferencesKey("show_notification")
    private val APPLICATION_LIST_TYPE = stringPreferencesKey("application_list_type")
    private val CLICKABLE_LIST_TYPE = stringPreferencesKey("clickable_list_type")
    private val IGNORE_NUMPAD = booleanPreferencesKey("ignore_numpad")
    private val CHECK_CLICKABLE = booleanPreferencesKey("check_clickable")
    private val KEEP_CURRENT_GRID_TRANSPARENT = booleanPreferencesKey("keep_current_grid_transparent")
    private val GRID_CURSOR_BACKGROUND_HEX = stringPreferencesKey("grid_cursor_background_hex")
    private val GRID_CURSOR_LINES_HEX = stringPreferencesKey("grid_cursor_lines_hex")
    private val GRID_CURSOR_NUMBERS_HEX = stringPreferencesKey("grid_cursor_numbers_hex")
    private val GRID_CURSOR_LINE_WIDTH = intPreferencesKey("grid_cursor_line_width")
    private val GRID_CURSOR_FONT_SIZE = intPreferencesKey("grid_cursor_font_size")
    private val DISABLE_TOUCHSCREEN = booleanPreferencesKey("disable_touchscreen")

    // Preference keys compare by name. A legacy value with the wrong type
    // must not make every other setting unreadable.
    private class Reader(val source: Preferences, val warn: (String) -> Unit) {
        inline operator fun <reified T : Any> get(key: Preferences.Key<T>): T? {
            val value: Any = source[key] ?: return null
            if (value is T) return value
            warn("Unexpected type for ${key.name}")
            return null
        }
    }

    private inline fun <reified T : Enum<T>> getEnumPreference(
        preferences: Reader,
        preferencesKey: Preferences.Key<String>,
        defaultValue: T,
        logTag: String,
        onWarning: (String) -> Unit,
    ): T {
        val valueStr = preferences[preferencesKey]
        return if (valueStr != null) {
            try {
                enumValueOf<T>(valueStr)
            } catch (_: IllegalArgumentException) {
                onWarning("Unknown $logTag")
                defaultValue
            }
        } else {
            defaultValue
        }
    }

    private fun String?.packages(): Set<String> =
        if (isNullOrBlank()) emptySet() else split(",").toSet()

    private val Preferences.hasCursorRules: Boolean
        get() = DEFAULT_CURSOR_BEHAVIOR in this || CURSOR_APP_EXCEPTIONS in this

    private fun readCursorRules(preferences: Reader): CursorRules {
        if (!preferences.source.hasCursorRules) {
            // The old "show" side only restored a cursor hidden by the service.
            val allow = getEnumPreference(
                preferences, APPLICATION_LIST_TYPE, AppListType.DENY_LIST, "application list type", preferences.warn,
            ) == AppListType.ALLOW_LIST
            val selected = if (allow) CursorBehavior.MANUAL else CursorBehavior.HIDE_ON_ENTRY
            return CursorRules(
                defaultBehavior = if (allow) CursorBehavior.HIDE_ON_ENTRY else CursorBehavior.MANUAL,
                exceptions = preferences[AUTO_HIDE_APPS].packages().filterNot { it.isBlank() }.associateWith { selected },
            )
        }

        val default = getEnumPreference(
            preferences, DEFAULT_CURSOR_BEHAVIOR, CursorBehavior.MANUAL, "default cursor behavior", preferences.warn,
        )
        val exceptions = buildMap {
            for (entry in preferences[CURSOR_APP_EXCEPTIONS].packages()) {
                val name = entry.substringBefore(':')
                val value = entry.substringAfter(':', "")
                val behavior = CursorBehavior.entries.find { it.name == value }
                if (name.isBlank() || behavior == null) {
                    preferences.warn("Invalid cursor app exception")
                } else {
                    put(name, behavior)
                }
            }
        }
        return CursorRules(default, exceptions)
    }

    private fun writeCursorRules(preferences: MutablePreferences, rules: CursorRules) {
        preferences[DEFAULT_CURSOR_BEHAVIOR] = rules.defaultBehavior.name
        // Package names contain neither commas nor colons. An absent entry inherits the default.
        preferences[CURSOR_APP_EXCEPTIONS] = rules.exceptions.entries.joinToString(",") { (name, behavior) ->
            "$name:${behavior.name}"
        }
    }

    // Migrate atomically before the first settings emission, without normalizing any unrelated values.
    object CursorRulesMigration : DataMigration<Preferences> {
        override suspend fun shouldMigrate(currentData: Preferences): Boolean =
            AUTO_HIDE_APPS in currentData || APPLICATION_LIST_TYPE in currentData

        override suspend fun migrate(currentData: Preferences): Preferences {
            val next = currentData.toMutablePreferences()
            if (!currentData.hasCursorRules) writeCursorRules(next, readCursorRules(Reader(currentData) {}))
            next.remove(AUTO_HIDE_APPS)
            next.remove(APPLICATION_LIST_TYPE)
            return next.toPreferences()
        }

        override suspend fun cleanUp() = Unit
    }

    private fun MutablePreferences.putPath(key: Preferences.Key<String>, path: String?) {
        if (path == null) remove(key) else this[key] = path
    }

    fun writeIcon(preferences: MutablePreferences, role: IconRole, path: String?) {
        val key = when (role) {
            IconRole.CURSOR -> CURSOR_IMAGE_PATH
            IconRole.CLICKABLE -> CLICKABLE_IMAGE_PATH
            IconRole.SCROLL_TOGGLE -> SCROLL_TOGGLE_IMAGE_PATH
        }
        preferences.putPath(key, path)
    }

    fun decode(preferences: Preferences, onWarning: (String) -> Unit = {}): OverlaySettings =
        decode(Reader(preferences, onWarning), onWarning)

    private fun decode(preferences: Reader, onWarning: (String) -> Unit): OverlaySettings {
        val controlScheme = getEnumPreference(
            preferences,
            CONTROL_SCHEME,
            OverlaySettings.DEFAULT.controlScheme,
            "control scheme",
            onWarning,
        )

        val gestureStyle = getEnumPreference(
            preferences,
            GESTURE_STYLE,
            OverlaySettings.DEFAULT.gestureStyle,
            "gesture style",
            onWarning,
        )

        val gridLineVisibility = getEnumPreference(
            preferences,
            GRID_LINE_VISIBILITY,
            OverlaySettings.DEFAULT.gridLineVisibility,
            "grid line visibility",
            onWarning,
        )

        val cursorEdgeBehavior = getEnumPreference(
            preferences,
            CURSOR_EDGE_BEHAVIOR,
            OverlaySettings.DEFAULT.cursorEdgeBehavior,
            "cursor edge behavior",
            onWarning,
        )

        val cursorImageAlignment = getEnumPreference(
            preferences,
            CURSOR_IMAGE_ALIGNMENT,
            OverlaySettings.DEFAULT.cursorImageAlignment,
            "cursor image alignment",
            onWarning,
        )

        val clickableImageAlignment = getEnumPreference(
            preferences,
            CLICKABLE_IMAGE_ALIGNMENT,
            OverlaySettings.DEFAULT.clickableImageAlignment,
            "clickable image alignment",
            onWarning,
        )

        val scrollToggleImageAlignment = getEnumPreference(
            preferences,
            SCROLL_TOGGLE_IMAGE_ALIGNMENT,
            OverlaySettings.DEFAULT.scrollToggleImageAlignment,
            "scroll toggle image alignment",
            onWarning,
        )

        val clickableApps = preferences[CLICKABLE_APPS].packages()

        val clickableListType = getEnumPreference(
            preferences,
            CLICKABLE_LIST_TYPE,
            OverlaySettings.DEFAULT.clickableListType,
            "clickable list type",
            onWarning,
        )

        val advanced = preferences[USE_ADVANCED_SCROLLING] ?: OverlaySettings.DEFAULT.useAdvancedScrolling
        val scrollDuration = preferences[SCROLL_DURATION] ?: OverlaySettings.DEFAULT.scrollDuration
        return OverlaySettings(
            activationDuration = preferences[ACTIVATION_DURATION]
                ?: OverlaySettings.DEFAULT.activationDuration,
            gridLevels = preferences[GRID_LEVELS] ?: OverlaySettings.DEFAULT.gridLevels,
            persistOverlay = preferences[PERSIST_OVERLAY]
                ?: OverlaySettings.DEFAULT.persistOverlay,
            showGridPointer = preferences[SHOW_GRID_POINTER] ?: OverlaySettings.DEFAULT.showGridPointer,
            hideNumbers = preferences[HIDE_NUMBERS] ?: OverlaySettings.DEFAULT.hideNumbers,
            gridLineVisibility = gridLineVisibility,
            useNaturalScrolling = preferences[USE_NATURAL_SCROLLING]
                ?: OverlaySettings.DEFAULT.useNaturalScrolling,
            showGestureVisualization = preferences[SHOW_GESTURE_VISUAL]
                ?: OverlaySettings.DEFAULT.showGestureVisualization,
            visualSize = preferences[VISUAL_SIZE] ?: OverlaySettings.DEFAULT.visualSize,
            cursorSpeed = preferences[CURSOR_SPEED] ?: OverlaySettings.DEFAULT.cursorSpeed,
            cursorAcceleration = preferences[CURSOR_ACCELERATION]
                ?: OverlaySettings.DEFAULT.cursorAcceleration,
            cursorSize = preferences[CURSOR_SIZE] ?: OverlaySettings.DEFAULT.cursorSize,
            cursorAccelerationStart = preferences[CURSOR_ACCELERATION_START]
                ?: OverlaySettings.DEFAULT.cursorAccelerationStart,
            cursorAccelerationDuration = preferences[CURSOR_ACCELERATION_DURATION]
                ?: OverlaySettings.DEFAULT.cursorAccelerationDuration,
            gridActivationKey = preferences[GRID_ACTIVATION_KEY]
                ?: OverlaySettings.DEFAULT.gridActivationKey,
            cursorActivationKey = preferences[CURSOR_ACTIVATION_KEY]
                ?: OverlaySettings.DEFAULT.cursorActivationKey,
            scrollUpKey = preferences[SCROLL_UP_KEY]
                ?: OverlaySettings.DEFAULT.scrollUpKey,
            scrollDownKey = preferences[SCROLL_DOWN_KEY]
                ?: OverlaySettings.DEFAULT.scrollDownKey,
            scrollLeftKey = preferences[SCROLL_LEFT_KEY]
                ?: OverlaySettings.DEFAULT.scrollLeftKey,
            scrollRightKey = preferences[SCROLL_RIGHT_KEY]
                ?: OverlaySettings.DEFAULT.scrollRightKey,
            controlScheme = controlScheme,
            cursorEdgeBehavior = cursorEdgeBehavior,
            gestureStyle = gestureStyle,
            toggleHold = preferences[TOGGLE_HOLD] ?: OverlaySettings.DEFAULT.toggleHold,
            scrollDuration = scrollDuration,
            scrollMultiplier = preferences[SCROLL_MULTIPLIER]
                ?: OverlaySettings.DEFAULT.scrollMultiplier,
            zoomDuration = preferences[ZOOM_DURATION]
                ?: OverlaySettings.DEFAULT.zoomDuration,
            zoomFactor = preferences[ZOOM_FACTOR]
                ?: OverlaySettings.DEFAULT.zoomFactor,
            allowPassthrough = preferences[ALLOW_PASSTHROUGH]
                ?: OverlaySettings.DEFAULT.allowPassthrough,
            enableShizukuIntegration = preferences[ENABLE_SHIZUKU_INTEGRATION]
                ?: OverlaySettings.DEFAULT.enableShizukuIntegration,
            overrideAndroid7 = preferences[OVERRIDE_ANDROID_7]
                ?: OverlaySettings.DEFAULT.overrideAndroid7,
            hideOnKeyboardOpen = preferences[HIDE_ON_KEYBOARD_OPEN]
                ?: OverlaySettings.DEFAULT.hideOnKeyboardOpen,
            hideOnLauncherOpen = preferences[HIDE_ON_LAUNCHER_OPEN]
                ?: OverlaySettings.DEFAULT.hideOnLauncherOpen,
            hideOnLockScreen = preferences[HIDE_ON_LOCK_SCREEN]
                ?: OverlaySettings.DEFAULT.hideOnLockScreen,
            rotateButtonsWithOrientation = preferences[ROTATE_BUTTONS_WITH_ORIENTATION]
                ?: OverlaySettings.DEFAULT.rotateButtonsWithOrientation,
            roundedCursorCorners = preferences[ROUNDED_CURSOR_CORNERS]
                ?: OverlaySettings.DEFAULT.roundedCursorCorners,
            usePhysicalSize = preferences[USE_PHYSICAL_SIZE]
                ?: OverlaySettings.DEFAULT.usePhysicalSize,
            standardCursorHex = preferences[STANDARD_CURSOR_HEX]
                ?: OverlaySettings.DEFAULT.standardCursorHex,
            standardCursorMatchBorder = preferences[STANDARD_CURSOR_MATCH_BORDER]
                ?: OverlaySettings.DEFAULT.standardCursorMatchBorder,
            allowOverlappingGestures = preferences[ALLOW_OVERLAPPING_GESTURES]
                ?: OverlaySettings.DEFAULT.allowOverlappingGestures,
            forceSmootherGestures = preferences[FORCE_SMOOTHER_GESTURES]
                ?: OverlaySettings.DEFAULT.forceSmootherGestures,
            cursorImagePath = preferences[CURSOR_IMAGE_PATH]
                ?: OverlaySettings.DEFAULT.cursorImagePath,
            clickableImagePath = preferences[CLICKABLE_IMAGE_PATH]
                ?: OverlaySettings.DEFAULT.clickableImagePath,
            scrollToggleImagePath = preferences[SCROLL_TOGGLE_IMAGE_PATH]
                ?: OverlaySettings.DEFAULT.scrollToggleImagePath,
            useCustomCursorIcon = preferences[USE_CUSTOM_CURSOR_ICON]
                ?: OverlaySettings.DEFAULT.useCustomCursorIcon,
            cursorImageAlignment = cursorImageAlignment,
            clickableImageAlignment = clickableImageAlignment,
            scrollToggleImageAlignment = scrollToggleImageAlignment,
            scrollHoldMode = if (preferences[SCROLL_HOLD_MODE] == "ACCELERATE_FROM_PRESS") {
                // The retired repeat variant maps to ordinary continuous scrolling.
                OverlaySettings.DEFAULT.scrollHoldMode
            } else getEnumPreference(
                preferences, SCROLL_HOLD_MODE, OverlaySettings.DEFAULT.scrollHoldMode, "scroll hold mode", onWarning,
            ),
            // Quick Swipe Duration used to share the base duration with continuous scrolling.
            swipeDuration = preferences[SWIPE_DURATION] ?: scrollDuration,
            quickSwipePercent = preferences[QUICK_SWIPE_PERCENT] ?: OverlaySettings.DEFAULT.quickSwipePercent,
            releaseTuning = preferences[RELEASE_DURATION]?.let { duration ->
                val distance = preferences[RELEASE_DISTANCE]
                val start = preferences[RELEASE_START]
                val ramp = preferences[RELEASE_RAMP]
                if (distance == null || start == null || ramp == null) {
                    onWarning("Incomplete release settings")
                    null
                } else ScrollTuning(duration, distance, start, ramp)
            },
            useAdvancedScrolling = advanced,
            useCustomEdgeScrolling = preferences[USE_CUSTOM_EDGE_SCROLLING] ?: advanced,
            continuousScrollDuration = preferences[CONTINUOUS_SCROLL_DURATION]
                ?: OverlaySettings.DEFAULT.continuousScrollDuration,
            continuousScrollMultiplier = preferences[CONTINUOUS_SCROLL_MULTIPLIER]
                ?: OverlaySettings.DEFAULT.continuousScrollMultiplier,
            continuousScrollAccelerationStart = preferences[CONTINUOUS_SCROLL_ACCELERATION_START]
                ?: OverlaySettings.DEFAULT.continuousScrollAccelerationStart,
            continuousScrollAccelerationDuration = preferences[CONTINUOUS_SCROLL_ACCELERATION_DURATION]
                ?: OverlaySettings.DEFAULT.continuousScrollAccelerationDuration,
            edgeScrollDuration = preferences[EDGE_SCROLL_DURATION]
                ?: OverlaySettings.DEFAULT.edgeScrollDuration,
            edgeScrollMultiplier = preferences[EDGE_SCROLL_MULTIPLIER]
                ?: OverlaySettings.DEFAULT.edgeScrollMultiplier,
            edgeScrollAccelerationStart = preferences[EDGE_SCROLL_ACCELERATION_START]
                ?: OverlaySettings.DEFAULT.edgeScrollAccelerationStart,
            edgeScrollAccelerationDuration = preferences[EDGE_SCROLL_ACCELERATION_DURATION]
                ?: OverlaySettings.DEFAULT.edgeScrollAccelerationDuration,
            collectLogs = preferences[COLLECT_LOGS]
                ?: OverlaySettings.DEFAULT.collectLogs,
            cursorRules = readCursorRules(preferences),
            clickableApps = clickableApps,
            showNotification = preferences[SHOW_NOTIFICATION]
                ?: OverlaySettings.DEFAULT.showNotification,
            clickableListType = clickableListType,
            ignoreNumpad = preferences[IGNORE_NUMPAD]
                ?: OverlaySettings.DEFAULT.ignoreNumpad,
            checkClickable = preferences[CHECK_CLICKABLE]
                ?: OverlaySettings.DEFAULT.checkClickable,
            keepCurrentGridTransparent = preferences[KEEP_CURRENT_GRID_TRANSPARENT]
                ?: OverlaySettings.DEFAULT.keepCurrentGridTransparent,
            gridCursorBackgroundHex = preferences[GRID_CURSOR_BACKGROUND_HEX]
                ?: OverlaySettings.DEFAULT.gridCursorBackgroundHex,
            gridCursorLinesHex = preferences[GRID_CURSOR_LINES_HEX]
                ?: OverlaySettings.DEFAULT.gridCursorLinesHex,
            gridCursorNumbersHex = preferences[GRID_CURSOR_NUMBERS_HEX]
                ?: OverlaySettings.DEFAULT.gridCursorNumbersHex,
            gridCursorLineWidth = preferences[GRID_CURSOR_LINE_WIDTH] ?: OverlaySettings.DEFAULT.gridCursorLineWidth,
            gridCursorFontSize = preferences[GRID_CURSOR_FONT_SIZE] ?: OverlaySettings.DEFAULT.gridCursorFontSize,
            disableTouchscreen = preferences[DISABLE_TOUCHSCREEN] ?: OverlaySettings.DEFAULT.disableTouchscreen
        )
    }

    fun write(preferences: MutablePreferences, settings: OverlaySettings) {
        preferences[ACTIVATION_DURATION] = settings.activationDuration
        preferences[GRID_LEVELS] = settings.gridLevels
        preferences[PERSIST_OVERLAY] = settings.persistOverlay
        if (settings.showGridPointer) preferences[SHOW_GRID_POINTER] = true else preferences.remove(SHOW_GRID_POINTER)
        preferences[HIDE_NUMBERS] = settings.hideNumbers
        preferences[GRID_LINE_VISIBILITY] = settings.gridLineVisibility.name
        preferences[USE_NATURAL_SCROLLING] = settings.useNaturalScrolling
        preferences[SHOW_GESTURE_VISUAL] = settings.showGestureVisualization
        preferences[VISUAL_SIZE] = settings.visualSize
        preferences[CURSOR_SPEED] = settings.cursorSpeed
        preferences[CURSOR_ACCELERATION] = settings.cursorAcceleration
        preferences[CURSOR_SIZE] = settings.cursorSize
        preferences[CURSOR_ACCELERATION_START] = settings.cursorAccelerationStart
        preferences[CURSOR_ACCELERATION_DURATION] = settings.cursorAccelerationDuration
        preferences[GRID_ACTIVATION_KEY] = settings.gridActivationKey
        preferences[CURSOR_ACTIVATION_KEY] = settings.cursorActivationKey
        preferences[SCROLL_UP_KEY] = settings.scrollUpKey
        preferences[SCROLL_DOWN_KEY] = settings.scrollDownKey
        preferences[SCROLL_LEFT_KEY] = settings.scrollLeftKey
        preferences[SCROLL_RIGHT_KEY] = settings.scrollRightKey
        preferences[CONTROL_SCHEME] = settings.controlScheme.name
        preferences[CURSOR_EDGE_BEHAVIOR] = settings.cursorEdgeBehavior.name
        preferences[GESTURE_STYLE] = settings.gestureStyle.name
        preferences[TOGGLE_HOLD] = settings.toggleHold
        preferences[SCROLL_DURATION] = settings.scrollDuration
        preferences[SCROLL_MULTIPLIER] = settings.scrollMultiplier
        preferences[ZOOM_DURATION] = settings.zoomDuration
        preferences[ZOOM_FACTOR] = settings.zoomFactor
        preferences[ALLOW_PASSTHROUGH] = settings.allowPassthrough
        preferences[ENABLE_SHIZUKU_INTEGRATION] = settings.enableShizukuIntegration
        preferences[OVERRIDE_ANDROID_7] = settings.overrideAndroid7
        preferences[HIDE_ON_KEYBOARD_OPEN] = settings.hideOnKeyboardOpen
        preferences[HIDE_ON_LAUNCHER_OPEN] = settings.hideOnLauncherOpen
        preferences[HIDE_ON_LOCK_SCREEN] = settings.hideOnLockScreen
        preferences[ROTATE_BUTTONS_WITH_ORIENTATION] = settings.rotateButtonsWithOrientation
        preferences[ROUNDED_CURSOR_CORNERS] = settings.roundedCursorCorners
        preferences[USE_PHYSICAL_SIZE] = settings.usePhysicalSize
        preferences[STANDARD_CURSOR_HEX] = settings.standardCursorHex
        preferences[STANDARD_CURSOR_MATCH_BORDER] = settings.standardCursorMatchBorder
        preferences[ALLOW_OVERLAPPING_GESTURES] = settings.allowOverlappingGestures
        preferences[FORCE_SMOOTHER_GESTURES] = settings.forceSmootherGestures
        preferences[USE_CUSTOM_CURSOR_ICON] = settings.useCustomCursorIcon
        preferences[CURSOR_IMAGE_ALIGNMENT] = settings.cursorImageAlignment.name
        preferences[CLICKABLE_IMAGE_ALIGNMENT] = settings.clickableImageAlignment.name
        preferences[SCROLL_TOGGLE_IMAGE_ALIGNMENT] = settings.scrollToggleImageAlignment.name
        if (settings.scrollHoldMode == OverlaySettings.DEFAULT.scrollHoldMode) preferences.remove(SCROLL_HOLD_MODE)
        else preferences[SCROLL_HOLD_MODE] = settings.scrollHoldMode.name
        if (settings.swipeDuration == settings.scrollDuration) preferences.remove(SWIPE_DURATION)
        else preferences[SWIPE_DURATION] = settings.swipeDuration
        if (settings.quickSwipePercent == OverlaySettings.DEFAULT.quickSwipePercent) preferences.remove(QUICK_SWIPE_PERCENT)
        else preferences[QUICK_SWIPE_PERCENT] = settings.quickSwipePercent
        val release = settings.releaseTuning
        if (release == null) {
            preferences.remove(RELEASE_DURATION)
            preferences.remove(RELEASE_DISTANCE)
            preferences.remove(RELEASE_START)
            preferences.remove(RELEASE_RAMP)
        } else {
            preferences[RELEASE_DURATION] = release.duration
            preferences[RELEASE_DISTANCE] = release.distance
            preferences[RELEASE_START] = release.startMs
            preferences[RELEASE_RAMP] = release.rampMs
        }
        preferences[USE_ADVANCED_SCROLLING] = settings.useAdvancedScrolling
        preferences[CONTINUOUS_SCROLL_DURATION] = settings.continuousScrollDuration
        preferences[CONTINUOUS_SCROLL_MULTIPLIER] = settings.continuousScrollMultiplier
        preferences[CONTINUOUS_SCROLL_ACCELERATION_START] = settings.continuousScrollAccelerationStart
        preferences[CONTINUOUS_SCROLL_ACCELERATION_DURATION] = settings.continuousScrollAccelerationDuration
        // Keep the legacy representation until the two sets of controls diverge.
        if (settings.useCustomEdgeScrolling == settings.useAdvancedScrolling) preferences.remove(USE_CUSTOM_EDGE_SCROLLING)
        else preferences[USE_CUSTOM_EDGE_SCROLLING] = settings.useCustomEdgeScrolling
        preferences[EDGE_SCROLL_DURATION] = settings.edgeScrollDuration
        preferences[EDGE_SCROLL_MULTIPLIER] = settings.edgeScrollMultiplier
        preferences[EDGE_SCROLL_ACCELERATION_START] = settings.edgeScrollAccelerationStart
        preferences[EDGE_SCROLL_ACCELERATION_DURATION] = settings.edgeScrollAccelerationDuration
        preferences[COLLECT_LOGS] = settings.collectLogs
        writeCursorRules(preferences, settings.cursorRules)
        preferences[CLICKABLE_APPS] = settings.clickableApps.joinToString(",")
        preferences[SHOW_NOTIFICATION] = settings.showNotification
        preferences[CLICKABLE_LIST_TYPE] = settings.clickableListType.name
        preferences[IGNORE_NUMPAD] = settings.ignoreNumpad
        preferences[CHECK_CLICKABLE] = settings.checkClickable
        preferences[KEEP_CURRENT_GRID_TRANSPARENT] = settings.keepCurrentGridTransparent
        preferences[GRID_CURSOR_BACKGROUND_HEX] = settings.gridCursorBackgroundHex
        preferences[GRID_CURSOR_LINES_HEX] = settings.gridCursorLinesHex
        preferences[GRID_CURSOR_NUMBERS_HEX] = settings.gridCursorNumbersHex
        preferences[GRID_CURSOR_LINE_WIDTH] = settings.gridCursorLineWidth
        preferences[GRID_CURSOR_FONT_SIZE] = settings.gridCursorFontSize
        preferences[DISABLE_TOUCHSCREEN] = settings.disableTouchscreen
        preferences.putPath(CURSOR_IMAGE_PATH, settings.cursorImagePath)
        preferences.putPath(CLICKABLE_IMAGE_PATH, settings.clickableImagePath)
        preferences.putPath(SCROLL_TOGGLE_IMAGE_PATH, settings.scrollToggleImagePath)
    }
}
