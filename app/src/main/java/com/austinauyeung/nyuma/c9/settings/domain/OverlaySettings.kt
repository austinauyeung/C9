package com.austinauyeung.nyuma.c9.settings.domain

import com.austinauyeung.nyuma.c9.core.constants.ApplicationConstants
import com.austinauyeung.nyuma.c9.core.constants.CursorConstants
import com.austinauyeung.nyuma.c9.core.constants.GestureConstants
import com.austinauyeung.nyuma.c9.core.constants.GridConstants
import com.austinauyeung.nyuma.c9.core.domain.GestureStyle
import com.austinauyeung.nyuma.c9.core.domain.ScreenEdgeBehavior
import com.austinauyeung.nyuma.c9.core.domain.ScrollHoldMode
import com.austinauyeung.nyuma.c9.cursor.domain.ControlScheme
import com.austinauyeung.nyuma.c9.cursor.domain.IconAlignment
import com.austinauyeung.nyuma.c9.grid.domain.GridLineVisibility

/**
 * Represents default user preferences.
 */
data class OverlaySettings(
    val activationDuration: Long = Defaults.Settings.ACTIVATION_DURATION,
    val gridLevels: Int = Defaults.Settings.GRID_LEVELS,
    val persistOverlay: Boolean = Defaults.Settings.PERSIST_OVERLAY,
    val showGridPointer: Boolean = false,
    val hideNumbers: Boolean = Defaults.Settings.HIDE_NUMBERS,
    val gridLineVisibility: GridLineVisibility = Defaults.Settings.GRID_LINE_VISIBILITY,
    val useNaturalScrolling: Boolean = Defaults.Settings.USE_NATURAL_SCROLLING,
    val showGestureVisualization: Boolean = Defaults.Settings.SHOW_GESTURE_VISUAL,
    val visualSize: Int = Defaults.Settings.VISUAL_SIZE,
    val cursorSpeed: Int = Defaults.Settings.CURSOR_SPEED,
    val cursorAcceleration: Int = Defaults.Settings.CURSOR_ACCELERATION,
    val cursorSize: Int = Defaults.Settings.CURSOR_SIZE,
    val cursorAccelerationStart: Long = Defaults.Settings.CURSOR_ACCELERATION_START,
    val cursorAccelerationDuration: Long = Defaults.Settings.CURSOR_ACCELERATION_DURATION,
    val gridActivationKey: Int = Defaults.Settings.GRID_ACTIVATION_KEY,
    val cursorActivationKey: Int = Defaults.Settings.CURSOR_ACTIVATION_KEY,
    val scrollUpKey: Int = Defaults.Settings.SCROLL_UP_KEY,
    val scrollDownKey: Int = Defaults.Settings.SCROLL_DOWN_KEY,
    val scrollLeftKey: Int = Defaults.Settings.SCROLL_LEFT_KEY,
    val scrollRightKey: Int = Defaults.Settings.SCROLL_RIGHT_KEY,
    val controlScheme: ControlScheme = Defaults.Settings.CONTROL_SCHEME,
    val cursorEdgeBehavior: ScreenEdgeBehavior = Defaults.Settings.CURSOR_EDGE_BEHAVIOR,
    val gestureStyle: GestureStyle = Defaults.Settings.GESTURE_STYLE,
    val toggleHold: Boolean = Defaults.Settings.TOGGLE_HOLD,
    val scrollDuration: Long = Defaults.Settings.SCROLL_DURATION,
    val scrollMultiplier: Float = Defaults.Settings.SCROLL_MULTIPLIER,
    val zoomDuration: Long = Defaults.Settings.ZOOM_DURATION,
    val zoomFactor: Float = Defaults.Settings.ZOOM_FACTOR,
    val allowPassthrough: Boolean = Defaults.Settings.ALLOW_PASSTHROUGH,
    val enableShizukuIntegration: Boolean = Defaults.Settings.ENABLE_SHIZUKU_INTEGRATION,
    val overrideAndroid7: Boolean = Defaults.Settings.OVERRIDE_ANDROID_7,
    val hideOnKeyboardOpen: Boolean = Defaults.Settings.HIDE_ON_KEYBOARD_OPEN,
    val hideOnLauncherOpen: Boolean = Defaults.Settings.HIDE_ON_LAUNCHER_OPEN,
    val hideOnLockScreen: Boolean = Defaults.Settings.HIDE_ON_LOCK_SCREEN,
    val rotateButtonsWithOrientation: Boolean = Defaults.Settings.ROTATE_BUTTONS_WITH_ORIENTATION,
    val roundedCursorCorners: Boolean = Defaults.Settings.ROUNDED_CURSOR_CORNERS,
    val usePhysicalSize: Boolean = Defaults.Settings.USE_PHYSICAL_SIZE,
    val standardCursorHex: String = Defaults.Settings.STANDARD_CURSOR_HEX,
    val standardCursorMatchBorder: Boolean = Defaults.Settings.STANDARD_CURSOR_MATCH_BORDER,
    val allowOverlappingGestures: Boolean = Defaults.Settings.ALLOW_OVERLAPPING_GESTURES,
    val forceSmootherGestures: Boolean = Defaults.Settings.FORCE_SMOOTHER_GESTURES,
    val cursorImagePath: String? = Defaults.Settings.CURSOR_IMAGE_PATH,
    val clickableImagePath: String? = Defaults.Settings.CLICKABLE_IMAGE_PATH,
    val scrollToggleImagePath: String? = Defaults.Settings.SCROLL_TOGGLE_IMAGE_PATH,
    val useCustomCursorIcon: Boolean = Defaults.Settings.USE_CUSTOM_CURSOR_ICON,
    val cursorImageAlignment: IconAlignment = Defaults.Settings.CURSOR_IMAGE_ALIGNMENT,
    val clickableImageAlignment: IconAlignment = Defaults.Settings.CLICKABLE_IMAGE_ALIGNMENT,
    val scrollToggleImageAlignment: IconAlignment = Defaults.Settings.SCROLL_TOGGLE_IMAGE_ALIGNMENT,
    val scrollHoldMode: ScrollHoldMode = ScrollHoldMode.REPEAT,
    val swipeDuration: Long = scrollDuration,
    val releaseTuning: ScrollTuning? = null,
    val quickSwipePercent: Int = GestureConstants.DEFAULT_QUICK_SWIPE_PERCENT,
    // Stored for backward compatibility. Only controls whether repeats have a distinct target.
    val useAdvancedScrolling: Boolean = Defaults.Settings.USE_ADVANCED_SCROLLING,
    val continuousScrollDuration: Long = Defaults.Settings.CONTINUOUS_SCROLL_DURATION,
    val continuousScrollMultiplier: Float = Defaults.Settings.CONTINUOUS_SCROLL_MULTIPLIER,
    val continuousScrollAccelerationStart: Long = Defaults.Settings.CONTINUOUS_SCROLL_ACCELERATION_START,
    val continuousScrollAccelerationDuration: Long = Defaults.Settings.CONTINUOUS_SCROLL_ACCELERATION_DURATION,
    // v3.0.4 had one switch for both repeat and edge targets. They can now be edited independently.
    val useCustomEdgeScrolling: Boolean = useAdvancedScrolling,
    val edgeScrollDuration: Long = Defaults.Settings.EDGE_SCROLL_DURATION,
    val edgeScrollMultiplier: Float = Defaults.Settings.EDGE_SCROLL_MULTIPLIER,
    val edgeScrollAccelerationStart: Long = Defaults.Settings.EDGE_SCROLL_ACCELERATION_START,
    val edgeScrollAccelerationDuration: Long = Defaults.Settings.EDGE_SCROLL_ACCELERATION_DURATION,
    val collectLogs: Boolean = Defaults.Settings.COLLECT_LOGS,
    val autoHideApps: Set<String> = Defaults.Settings.AUTO_HIDE_APPS,
    val clickableApps: Set<String> = Defaults.Settings.CLICKABLE_APPS,
    val showNotification: Boolean = Defaults.Settings.SHOW_NOTIFICATION,
    val applicationListType: AppListType = Defaults.Settings.APPLICATION_LIST_TYPE,
    val clickableListType: AppListType = Defaults.Settings.CLICKABLE_LIST_TYPE,
    val ignoreNumpad: Boolean = Defaults.Settings.IGNORE_NUMPAD,
    val checkClickable: Boolean = Defaults.Settings.CHECK_CLICKABLE,
    val keepCurrentGridTransparent: Boolean = Defaults.Settings.KEEP_CURRENT_GRID_TRANSPARENT,
    val gridCursorBackgroundHex: String = Defaults.Settings.GRID_CURSOR_BACKGROUND_HEX,
    val gridCursorLinesHex: String = Defaults.Settings.GRID_CURSOR_LINES_HEX,
    val gridCursorNumbersHex: String = Defaults.Settings.GRID_CURSOR_NUMBERS_HEX,
    val gridCursorLineWidth: Int = Defaults.Settings.GRID_CURSOR_LINE_WIDTH,
    val gridCursorFontSize: Int = Defaults.Settings.GRID_CURSOR_FONT_SIZE,
    val disableTouchscreen: Boolean = Defaults.Settings.DISABLE_TOUCHSCREEN
) {
    companion object {
        val DEFAULT = OverlaySettings()
        const val KEY_NONE = ApplicationConstants.OVERLAY_DISABLED
        internal const val DUPLICATE_KEY = "Grid and cursor activation keys must be different"
        private val hexColor = Regex("[0-9a-fA-F]{6}([0-9a-fA-F]{2})?")
    }

    val effectiveEdgeScrollDuration: Long
        get() = if (useCustomEdgeScrolling) edgeScrollDuration else Defaults.Settings.EDGE_SCROLL_DURATION

    val effectiveEdgeScrollMultiplier: Float
        get() = if (useCustomEdgeScrolling) edgeScrollMultiplier else Defaults.Settings.EDGE_SCROLL_MULTIPLIER

    fun withEdgeScroll(
        duration: Long = effectiveEdgeScrollDuration,
        multiplier: Float = effectiveEdgeScrollMultiplier,
    ) = copy(useCustomEdgeScrolling = true, edgeScrollDuration = duration, edgeScrollMultiplier = multiplier)

    val hasKeyConflict: Boolean
        get() = gridActivationKey != KEY_NONE && gridActivationKey == cursorActivationKey

    fun validate(): ValidationResult {
        val errors = mutableListOf<String>()
        sanitized { errors.add(it) }
        return ValidationResult(errors.isEmpty(), errors)
    }

    // When reading a legacy duplicate, retain the grid binding (it handles input first).
    // The repository rejects newly conflicting edits rather than replacing either mapping.
    fun sanitized(report: (String) -> Unit = {}): OverlaySettings {
        fun <T : Comparable<T>> T.bound(min: T, max: T, name: String): T {
            val bounded = coerceIn(min, max)
            if (bounded != this) report(name)
            return bounded
        }

        fun Float.finiteOr(fallback: Float, name: String): Float {
            if (isFinite()) return this
            report(name)
            return fallback
        }

        fun String.colorOr(fallback: String, name: String): String {
            if (hexColor.matches(this)) return this
            report(name)
            return fallback
        }

        val duration = scrollDuration.bound(
            GestureConstants.MIN_SCROLL_DURATION, GestureConstants.MAX_SCROLL_DURATION, "Scroll duration"
        )
        val distance = scrollMultiplier.finiteOr(DEFAULT.scrollMultiplier, "Scroll distance").bound(
            GestureConstants.MIN_SCROLL_MULTIPLIER, GestureConstants.MAX_SCROLL_MULTIPLIER, "Scroll distance"
        )
        val gridKey = gridActivationKey.takeIf { it >= 0 || it == KEY_NONE }
        val cursorKey = cursorActivationKey.takeIf { it >= 0 || it == KEY_NONE }
        if (gridKey == null) report("Grid activation key")
        if (cursorKey == null) report("Cursor activation key")
        if (hasKeyConflict) report(DUPLICATE_KEY)

        return copy(
            activationDuration = activationDuration.bound(
                ApplicationConstants.MIN_ACTIVATION_HOLD_DURATION,
                ApplicationConstants.MAX_ACTIVATION_HOLD_DURATION,
                "Activation duration",
            ),
            gridLevels = gridLevels.bound(GridConstants.MIN_LEVELS, GridConstants.MAX_LEVELS, "Grid levels"),
            gridCursorLineWidth = gridCursorLineWidth.bound(
                GridConstants.GRID_LINE_MIN_WIDTH, GridConstants.GRID_LINE_MAX_WIDTH, "Grid line width"
            ),
            gridCursorFontSize = gridCursorFontSize.bound(
                GridConstants.GRID_MIN_FONT_SIZE, GridConstants.GRID_MAX_FONT_SIZE, "Grid font size"
            ),
            visualSize = visualSize.bound(GestureConstants.MIN_SIZE, GestureConstants.MAX_SIZE, "Gesture size"),
            cursorSpeed = cursorSpeed.bound(CursorConstants.MIN_SPEED, CursorConstants.MAX_SPEED, "Cursor speed"),
            cursorAcceleration = cursorAcceleration.bound(
                CursorConstants.MIN_ACCELERATION, CursorConstants.MAX_ACCELERATION, "Cursor acceleration"
            ),
            cursorSize = cursorSize.bound(CursorConstants.MIN_SIZE, CursorConstants.MAX_SIZE, "Cursor size"),
            cursorAccelerationStart = cursorAccelerationStart.bound(
                GestureConstants.MIN_ACCELERATION_START, GestureConstants.MAX_ACCELERATION_START, "Acceleration start"
            ),
            cursorAccelerationDuration = cursorAccelerationDuration.bound(
                GestureConstants.MIN_ACCELERATION_DURATION, GestureConstants.MAX_ACCELERATION_DURATION, "Acceleration duration"
            ),
            gridActivationKey = gridKey ?: KEY_NONE,
            cursorActivationKey = if (hasKeyConflict) KEY_NONE else cursorKey ?: KEY_NONE,
            scrollDuration = duration,
            scrollMultiplier = distance,
            swipeDuration = swipeDuration.bound(
                GestureConstants.MIN_SCROLL_DURATION, GestureConstants.MAX_SCROLL_DURATION, "Swipe duration"
            ),
            quickSwipePercent = quickSwipePercent.bound(
                GestureConstants.MIN_QUICK_SWIPE_PERCENT, GestureConstants.MAX_QUICK_SWIPE_PERCENT, "Quick swipe distance"
            ),
            releaseTuning = releaseTuning?.let { tuning ->
                tuning.copy(
                    duration = tuning.duration.bound(GestureConstants.MIN_SCROLL_DURATION, duration, "Release duration"),
                    // Keep v2's cap round-trippable in backups. It no longer limits travel.
                    distance = tuning.distance.finiteOr(1f, "Release distance")
                        .bound(GestureConstants.MIN_SCROLL_MULTIPLIER, 1f, "Release distance"),
                    startMs = tuning.startMs.bound(0L, GestureConstants.MAX_MAX_ACCELERATION_START, "Release start"),
                    rampMs = tuning.rampMs.bound(0L, GestureConstants.MAX_MAX_ACCELERATION_DURATION, "Release ramp"),
                ).limitReleaseTiming()
            },
            continuousScrollDuration = continuousScrollDuration.bound(
                GestureConstants.MIN_SCROLL_DURATION, duration, "Continuous scroll duration"
            ),
            continuousScrollMultiplier = continuousScrollMultiplier
                .finiteOr(DEFAULT.continuousScrollMultiplier, "Continuous scroll distance")
                .bound(distance, GestureConstants.MAX_SCROLL_MULTIPLIER, "Continuous scroll distance"),
            continuousScrollAccelerationStart = continuousScrollAccelerationStart.bound(
                GestureConstants.MIN_ACCELERATION_START, GestureConstants.MAX_MAX_ACCELERATION_START,
                "Continuous scroll acceleration start",
            ),
            continuousScrollAccelerationDuration = continuousScrollAccelerationDuration.bound(
                GestureConstants.MIN_ACCELERATION_DURATION, GestureConstants.MAX_MAX_ACCELERATION_DURATION,
                "Continuous scroll acceleration duration",
            ),
            edgeScrollDuration = edgeScrollDuration.bound(
                duration, GestureConstants.MAX_SCROLL_DURATION, "Edge scroll duration"
            ),
            edgeScrollMultiplier = edgeScrollMultiplier
                .finiteOr(DEFAULT.edgeScrollMultiplier, "Edge scroll distance")
                .bound(GestureConstants.MIN_SCROLL_MULTIPLIER, distance, "Edge scroll distance"),
            edgeScrollAccelerationStart = edgeScrollAccelerationStart.bound(
                GestureConstants.MIN_ACCELERATION_START, GestureConstants.MAX_MAX_ACCELERATION_START,
                "Edge scroll acceleration start",
            ),
            edgeScrollAccelerationDuration = edgeScrollAccelerationDuration.bound(
                GestureConstants.MIN_ACCELERATION_DURATION, GestureConstants.MAX_MAX_ACCELERATION_DURATION,
                "Edge scroll acceleration duration",
            ),
            zoomDuration = zoomDuration.bound(
                GestureConstants.MIN_ZOOM_DURATION, GestureConstants.MAX_ZOOM_DURATION, "Zoom duration"
            ),
            zoomFactor = zoomFactor.finiteOr(DEFAULT.zoomFactor, "Zoom factor").bound(
                GestureConstants.MIN_ZOOM_DISTANCE_FACTOR, GestureConstants.MAX_ZOOM_DISTANCE_FACTOR, "Zoom factor"
            ),
            standardCursorHex = standardCursorHex.colorOr(DEFAULT.standardCursorHex, "Cursor color"),
            gridCursorBackgroundHex = gridCursorBackgroundHex.colorOr(DEFAULT.gridCursorBackgroundHex, "Grid background"),
            gridCursorLinesHex = gridCursorLinesHex.colorOr(DEFAULT.gridCursorLinesHex, "Grid lines"),
            gridCursorNumbersHex = gridCursorNumbersHex.colorOr(DEFAULT.gridCursorNumbersHex, "Grid numbers"),
        )
    }

    data class ValidationResult(
        val isValid: Boolean,
        val errors: List<String> = emptyList(),
    )
}
