package com.austinauyeung.nyuma.c9.settings.ui

import android.Manifest
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import com.austinauyeung.nyuma.c9.R
import com.austinauyeung.nyuma.c9.accessibility.AppAccessibilityService
import com.austinauyeung.nyuma.c9.core.notification.NotificationAccess
import com.austinauyeung.nyuma.c9.core.notification.NotificationManager

@Composable
internal fun NotificationPreference(enabled: Boolean, save: (Boolean) -> Unit) {
    val context = LocalContext.current
    var access by remember { mutableStateOf(NotificationManager.access(context)) }
    fun refresh() {
        access = NotificationManager.access(context)
        AppAccessibilityService.getInstance()?.refreshNotification()
    }

    DisposableEffect(context) {
        val lifecycle = (context as? LifecycleOwner)?.lifecycle
        val observer = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_RESUME) refresh() }
        lifecycle?.addObserver(observer)
        onDispose { lifecycle?.removeObserver(observer) }
    }
    val request = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        refresh()
        if (granted && access == NotificationAccess.ALLOWED) save(true)
    }
    val description = when (access) {
        NotificationAccess.ALLOWED -> R.string.general_notification_icon_summary
        NotificationAccess.PERMISSION_REQUIRED -> R.string.notifications_need_permission
        NotificationAccess.APP_DISABLED -> R.string.notifications_app_blocked
        NotificationAccess.CHANNEL_DISABLED -> R.string.notifications_channel_blocked
    }
    SwitchPreferenceItem(
        title = stringResource(R.string.general_notification_icon),
        subtitle = stringResource(description),
        checked = enabled && access == NotificationAccess.ALLOWED,
        onCheckedChange = { value ->
            when {
                !value -> save(false)
                access == NotificationAccess.ALLOWED -> save(true)
                Build.VERSION.SDK_INT >= 33 && access == NotificationAccess.PERMISSION_REQUIRED ->
                    request.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        },
        enabled = access == NotificationAccess.ALLOWED || access == NotificationAccess.PERMISSION_REQUIRED,
    )
    if (access != NotificationAccess.ALLOWED) {
        SimplePreferenceItem(
            title = stringResource(R.string.notifications_open_settings),
            subtitle = stringResource(R.string.general_notification_icon_summary),
            onClick = {
                val details = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, "package:${context.packageName}".toUri())
                val target = if (Build.VERSION.SDK_INT < 26) details
                else if (access == NotificationAccess.CHANNEL_DISABLED) {
                    Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
                        .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                        .putExtra(Settings.EXTRA_CHANNEL_ID, NotificationManager.CHANNEL_ID)
                } else {
                    Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                        .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                }
                context.startActivity(if (target.resolveActivity(context.packageManager) == null) details else target)
            }
        )
    }
}
