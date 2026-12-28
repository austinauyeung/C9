package com.austinauyeung.nyuma.c9.settings.domain

enum class IconRole {
    CURSOR,
    CLICKABLE,
    SCROLL_TOGGLE;

    fun path(settings: OverlaySettings): String? = when (this) {
        CURSOR -> settings.cursorImagePath
        CLICKABLE -> settings.clickableImagePath
        SCROLL_TOGGLE -> settings.scrollToggleImagePath
    }
}
