package com.austinauyeung.nyuma.c9.settings.ui

import android.content.Intent
import android.content.pm.PackageManager
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import com.austinauyeung.nyuma.c9.R
import com.austinauyeung.nyuma.c9.settings.domain.OverlaySettings
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class AppInfo(
    val packageName: String,
    val appName: String,
)

@Composable
fun AppListScreen(
    settingsState: SettingsState,
    getter: (OverlaySettings) -> Set<String>,
    setter: (OverlaySettings, Set<String>) -> OverlaySettings,
    onNavigateBack: () -> Unit
) {
    val uiState by settingsState.uiState.collectAsState()
    val context = LocalContext.current
    var installedApps by remember { mutableStateOf<List<AppInfo>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }

    LaunchedEffect(Unit) {
        installedApps = loadInstalledApps(context.packageManager)
        isLoading = false
    }

    Scaffold(
        topBar = { SettingsTopBar(R.string.settings_apps, onNavigateBack) }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            if (isLoading) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(vertical = 8.dp)
                ) {
                    items(installedApps, key = { it.packageName }) { app ->
                        AppItem(
                            app = app,
                            isSelected = app.packageName in getter(uiState.settings),
                            onSelectionChanged = { isSelected ->
                                settingsState.updatePreference(isSelected) { current, selected ->
                                    val packages = getter(current)
                                    val next = if (selected) packages + app.packageName else packages - app.packageName
                                    setter(current, next)
                                }
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun AppItem(
    app: AppInfo,
    isSelected: Boolean,
    onSelectionChanged: (Boolean) -> Unit
) {
    AppRow(app, onClick = { onSelectionChanged(!isSelected) }) {
        Checkbox(checked = isSelected, onCheckedChange = onSelectionChanged)
    }
}

@Composable
internal fun AppRow(
    app: AppInfo,
    onClick: () -> Unit,
    detail: String? = null,
    trailing: @Composable () -> Unit = {},
) {
    val context = LocalContext.current
    var appIcon by remember(app.packageName) { mutableStateOf<ImageBitmap?>(null) }

    LaunchedEffect(app.packageName) {
        appIcon = try {
            withContext(Dispatchers.IO) {
                context.packageManager.getApplicationIcon(app.packageName).toBitmap(48, 48).asImageBitmap()
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            null
        }
    }

    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val icon = appIcon
            if (icon != null) {
                Image(
                    bitmap = icon,
                    contentDescription = null,
                    modifier = Modifier.size(32.dp)
                )
            } else {
                Box(
                    modifier = Modifier.size(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = app.appName,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = app.packageName,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (detail != null) {
                    Text(detail, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                }
            }

            trailing()
        }
    }
}

private fun PackageManager.packagesFor(category: String): Set<String> {
    val intent = Intent(Intent.ACTION_MAIN).addCategory(category)
    return queryIntentActivities(intent, 0).mapNotNullTo(linkedSetOf()) { it.activityInfo?.packageName }
}

internal suspend fun loadInstalledApps(packageManager: PackageManager): List<AppInfo> =
    withContext(Dispatchers.IO) {
        try {
            val packages = packageManager.packagesFor(Intent.CATEGORY_LAUNCHER) +
                packageManager.packagesFor(Intent.CATEGORY_LEANBACK_LAUNCHER) +
                packageManager.packagesFor(Intent.CATEGORY_HOME)

            packages.mapNotNull { name ->
                try {
                    val appInfo = packageManager.getApplicationInfo(name, 0)
                    val appName = packageManager.getApplicationLabel(appInfo).toString()
                    if (appName.isBlank() || !appInfo.enabled) return@mapNotNull null
                    AppInfo(packageName = appInfo.packageName, appName = appName)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    // A package may disappear between discovery and label lookup.
                    null
                }
            }
                .distinctBy { it.packageName }
                .sortedBy { it.appName.lowercase() }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            emptyList()
        }
    }
