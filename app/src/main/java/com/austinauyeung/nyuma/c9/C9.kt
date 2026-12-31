package com.austinauyeung.nyuma.c9

import android.accessibilityservice.AccessibilityServiceInfo
import android.app.Application
import android.content.Context
import android.view.accessibility.AccessibilityManager
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStore
import com.austinauyeung.nyuma.c9.accessibility.AppAccessibilityService
import com.austinauyeung.nyuma.c9.core.logs.LogManager
import com.austinauyeung.nyuma.c9.core.logs.Logger
import com.austinauyeung.nyuma.c9.core.shizuku.ShizukuConnection
import com.austinauyeung.nyuma.c9.core.shizuku.ShizukuStatus
import com.austinauyeung.nyuma.c9.gesture.shizuku.ShizukuGestureStrategy
import com.austinauyeung.nyuma.c9.settings.domain.OverlaySettings
import com.austinauyeung.nyuma.c9.settings.repository.SettingsCodec
import com.austinauyeung.nyuma.c9.settings.repository.SettingsLoadState
import com.austinauyeung.nyuma.c9.settings.repository.SettingsRepository
import com.austinauyeung.nyuma.c9.settings.repository.SettingsRepositoryImpl
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Checks accessibility service and initializes Shizuku service on Android 11.
 */
class C9 : Application() {
    private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(
        name = "settings",
        produceMigrations = { listOf(SettingsCodec.CursorRulesMigration) },
    )
    private val _settingsRepository: Lazy<SettingsRepository> =
        lazy {
            SettingsRepositoryImpl(applicationContext.dataStore)
        }
    val settingsRepository: SettingsRepository by _settingsRepository
    private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var shizukuObserverJob: Job? = null
    private var shizukuStrategy: ShizukuGestureStrategy? = null
    private val loadState = MutableStateFlow<SettingsLoadState>(SettingsLoadState.Loading)
    val settingsState = loadState.asStateFlow()
    private val confirmed = MutableStateFlow(OverlaySettings.DEFAULT)
    private val settings = confirmed.asStateFlow()

    fun getSettingsFlow(): StateFlow<OverlaySettings> = settings

    fun setShizukuGestureStrategy(strategy: ShizukuGestureStrategy?) {
        shizukuStrategy = strategy
    }

    internal fun retryShizuku() {
        if (!confirmed.value.enableShizukuIntegration) return
        if (shizukuObserverJob?.isActive == true) ShizukuConnection.refreshStatus()
        else initializeShizuku()
    }

    override fun onCreate() {
        super.onCreate()
        instance = this

        // A single reader supplies every activity and the service. Publish the
        // confirmed mappings before allowing key handling on first startup.
        applicationScope.launch {
            settingsRepository.observeSettings().collect { state ->
                if (state is SettingsLoadState.Ready) {
                    val previous = confirmed.value
                    val next = state.settings
                    confirmed.value = next
                    if (!next.collectLogs) LogManager.clear()
                    if (previous.enableShizukuIntegration != next.enableShizukuIntegration) {
                        Logger.d(
                            if (next.enableShizukuIntegration) "Shizuku integration enabled"
                            else "Shizuku integration disabled"
                        )
                    }
                    if (next.enableShizukuIntegration) {
                        if (shizukuObserverJob?.isActive != true) initializeShizuku()
                    } else if (previous.enableShizukuIntegration || shizukuObserverJob != null) {
                        cleanupShizuku()
                    }
                }
                loadState.value = state
            }
        }
        Logger.i("C9 application initialized")
    }

    private fun initializeShizuku() {
        if (!ShizukuConnection.initialize()) return
        shizukuObserverJob =
            ShizukuConnection.observeStatus { status ->
                Logger.d("Shizuku status changed: $status")

                when (status) {
                    ShizukuStatus.PERMISSION_REQUIRED -> {
                        Logger.d("Auto-requesting Shizuku permission")
                        ShizukuConnection.requestPermission()
                    }

                    ShizukuStatus.NOT_AVAILABLE -> {
                        ShizukuConnection.resetPermissionRetryCount()
                        shizukuStrategy?.reset()
                    }

                    ShizukuStatus.ERROR -> {
                        shizukuStrategy?.reset()
                    }

                    ShizukuStatus.READY -> {
                        ShizukuConnection.resetPermissionRetryCount()
                        Logger.i("Shizuku ready")
                    }

                    else -> {}
                }
            }
    }

    private fun cleanupShizuku() {
        shizukuObserverJob?.cancel()
        shizukuObserverJob = null
        try {
            shizukuStrategy?.shutdown()
        } finally {
            ShizukuConnection.cleanup()
        }
    }

    override fun onTerminate() {
        Logger.i("C9 application terminating")

        applicationScope.cancel()
        cleanupShizuku()

        super.onTerminate()
    }

    companion object {
        private lateinit var instance: C9

        fun getInstance(): C9 {
            return instance
        }

        fun isAccessibilityServiceEnabled(context: Context): Boolean {
            try {
                val am =
                    context.getSystemService(Context.ACCESSIBILITY_SERVICE) as AccessibilityManager
                val enabledServices =
                    am.getEnabledAccessibilityServiceList(
                        AccessibilityServiceInfo.FEEDBACK_ALL_MASK,
                    )
                return enabledServices.any {
                    it.id.contains(context.packageName) &&
                            it.id.contains(AppAccessibilityService::class.java.simpleName)
                }
            } catch (e: Exception) {
                Logger.e("Error checking accessibility service status", e)
                return false
            }
        }
    }
}
