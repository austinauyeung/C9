package com.austinauyeung.nyuma.c9.core.domain

import android.content.Context
import android.graphics.Rect
import android.hardware.display.DisplayManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.DisplayMetrics
import android.view.Choreographer
import android.view.Display
import android.view.WindowInsets
import android.view.WindowManager
import com.austinauyeung.nyuma.c9.core.logs.Logger
import com.austinauyeung.nyuma.c9.core.util.OrientationUtil
import com.austinauyeung.nyuma.c9.settings.domain.OverlaySettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach

/**
 * Handles device orientation changes.
 */
class OrientationHandler(
    private val context: Context,
    private val settingsFlow: StateFlow<OverlaySettings>
) {
    private val displayManager = context.getSystemService(Context.DISPLAY_SERVICE) as DisplayManager
    private val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val mainHandler = Handler(Looper.getMainLooper())

    private val _screenDimensions = MutableStateFlow(getPhysicalDimensions())
    val screenDimensions: StateFlow<ScreenDimensions> = _screenDimensions.asStateFlow()

    private val _currentOrientation = MutableStateFlow(getOrientation())
    val currentOrientation: StateFlow<OrientationUtil.Orientation> = _currentOrientation.asStateFlow()

    private var observer: Job? = null
    private var registered = false
    private val frame = Choreographer.FrameCallback { if (registered) updateScreenInfo() }
    private var legacyInsets = Rect()

    private val displayListener = object : DisplayManager.DisplayListener {
        override fun onDisplayAdded(displayId: Int) {}
        override fun onDisplayRemoved(displayId: Int) {}
        override fun onDisplayChanged(displayId: Int) {
            if (!registered || displayId != Display.DEFAULT_DISPLAY) return
            Choreographer.getInstance().apply {
                removeFrameCallback(frame)
                postFrameCallback(frame)
            }
        }
    }

    fun initialize(mainScope: CoroutineScope) {
        displayManager.registerDisplayListener(displayListener, mainHandler)
        registered = true
        observer = settingsFlow.map { it.usePhysicalSize }.distinctUntilChanged()
            .onEach { updateScreenInfo() }.launchIn(mainScope)
    }

    @Suppress("DEPRECATION")
    fun onInsetsChanged(insets: WindowInsets) {
        if (!registered) return
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            // The full-screen overlay can have zero content insets even when bars are visible.
            // Stable insets also keep the grid from resizing when the keyboard appears.
            legacyInsets = if (insets.hasStableInsets()) {
                Rect(
                    insets.stableInsetLeft, insets.stableInsetTop,
                    insets.stableInsetRight, insets.stableInsetBottom,
                )
            } else {
                Rect(
                    insets.systemWindowInsetLeft, insets.systemWindowInsetTop,
                    insets.systemWindowInsetRight, insets.systemWindowInsetBottom,
                )
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                insets.displayCutout?.let { cutout ->
                    legacyInsets.apply {
                        left = maxOf(left, cutout.safeInsetLeft)
                        top = maxOf(top, cutout.safeInsetTop)
                        right = maxOf(right, cutout.safeInsetRight)
                        bottom = maxOf(bottom, cutout.safeInsetBottom)
                    }
                }
            }
        }
        updateScreenInfo()
    }

    private fun updateScreenInfo() {
        try {
            val settings = settingsFlow.value
            val dimensions = if (settings.usePhysicalSize) getPhysicalDimensions() else getUsableDimensions()
            _screenDimensions.value = dimensions

            val orientation = getOrientation()
            _currentOrientation.value = orientation

            Logger.i("Updated screen dimensions to: ${dimensions.width} x ${dimensions.height}, $orientation")
        } catch (e: Exception) {
            Logger.e("Error updating screen dimensions", e)
        }
    }

    @Suppress("Deprecation")
    private fun getPhysicalDimensions(): ScreenDimensions {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val bounds = windowManager.currentWindowMetrics.bounds
            ScreenDimensions(bounds.width(), bounds.height(), bounds.left, bounds.top)
        } else {
            val display = windowManager.defaultDisplay
            val metrics = DisplayMetrics()
            display.getRealMetrics(metrics)
            ScreenDimensions(metrics.widthPixels, metrics.heightPixels)
        }
    }

    @Suppress("DEPRECATION")
    private fun getUsableDimensions(): ScreenDimensions {
        val full = getPhysicalDimensions()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val insets = windowManager.currentWindowMetrics.windowInsets.getInsetsIgnoringVisibility(
                WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout()
            )
            return full.inset(insets.left, insets.top, insets.right, insets.bottom)
        }
        if (legacyInsets != Rect()) {
            return legacyInsets.run { full.inset(left, top, right, bottom) }
        }
        // Before the overlay attaches, only the app-area metrics are available.
        val metrics = DisplayMetrics()
        windowManager.defaultDisplay.getMetrics(metrics)
        return ScreenDimensions(metrics.widthPixels, metrics.heightPixels)
    }

    private fun getOrientation(): OrientationUtil.Orientation {
        @Suppress("Deprecation")
        val defaultRotation = windowManager.defaultDisplay.rotation

        val rotation = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) context.display.rotation else defaultRotation
        }.getOrDefault(defaultRotation)

        return OrientationUtil.getOrientationFromRotation(rotation)
    }

    fun getCurrentScreenDimensions(): ScreenDimensions {
        return _screenDimensions.value
    }

    fun getCurrentOrientation(): OrientationUtil.Orientation {
        return _currentOrientation.value
    }

    fun cleanup() {
        observer?.cancel()
        observer = null
        mainHandler.removeCallbacksAndMessages(null)
        Choreographer.getInstance().removeFrameCallback(frame)
        if (registered) {
            registered = false
            displayManager.unregisterDisplayListener(displayListener)
        }
    }
}
