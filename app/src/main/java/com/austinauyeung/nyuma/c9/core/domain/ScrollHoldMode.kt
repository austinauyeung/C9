package com.austinauyeung.nyuma.c9.core.domain

/** Timing is chosen once for a physical hold. Edge scrolling and zoom have their own loops. */
enum class ScrollHoldMode {
    REPEAT,
    SWIPE_ON_RELEASE,
}
