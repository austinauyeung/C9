package com.austinauyeung.nyuma.c9.shortcuts

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import androidx.annotation.StringRes
import com.austinauyeung.nyuma.c9.R

/** Keep the legacy shortcut result used by launchers and button mappers. */
abstract class CreateCursorShortcutActivity(
    private val target: Class<out Activity>,
    @param:StringRes private val label: Int,
) : Activity() {
    @Suppress("DEPRECATION")
    final override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val shortcut = Intent(this, target).setAction(Intent.ACTION_VIEW)
        val icon = Intent.ShortcutIconResource.fromContext(this, R.mipmap.ic_launcher)
        val result = Intent()
            .putExtra(Intent.EXTRA_SHORTCUT_INTENT, shortcut)
            .putExtra(Intent.EXTRA_SHORTCUT_NAME, getString(label))
            .putExtra(Intent.EXTRA_SHORTCUT_ICON_RESOURCE, icon)
        setResult(RESULT_OK, result)
        finish()
    }
}
