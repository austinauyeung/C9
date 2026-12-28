package com.austinauyeung.nyuma.c9.core.shizuku

import android.content.pm.PackageManager
import android.os.SystemClock
import com.austinauyeung.nyuma.c9.core.logs.Logger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import rikka.shizuku.Shizuku
import rikka.shizuku.SystemServiceHelper

/** Registrations and permission state belong to one enable cycle. C9 owns initialization. */
object ShizukuConnection {
    private val _statusFlow = MutableStateFlow(ShizukuStatus.UNKNOWN)
    val statusFlow: StateFlow<ShizukuStatus> = _statusFlow.asStateFlow()
    private val scope = CoroutineScope(Dispatchers.Main.immediate + SupervisorJob())
    private var registration: Registration? = null
    private var lastPermissionRequestTime = 0L
    private var permissionRetryCount = 0
    private const val MAX_RETRIES = 3

    private class Registration {
        var pendingRequest: Int? = null
        private val received = Shizuku.OnBinderReceivedListener {
            onMain { checkPermissionAndUpdateStatus() }
        }
        private val died = Shizuku.OnBinderDeadListener {
            onMain {
                resetPermissionRetryCount()
                _statusFlow.value = ShizukuStatus.NOT_AVAILABLE
            }
        }
        private val permission = Shizuku.OnRequestPermissionResultListener { requestCode, grant ->
            onMain {
                if (requestCode != pendingRequest) return@onMain
                pendingRequest = null
                if (grant == PackageManager.PERMISSION_GRANTED) {
                    checkPermissionAndUpdateStatus()
                } else {
                    _statusFlow.value = ShizukuStatus.PERMISSION_REQUIRED
                }
            }
        }
        private fun onMain(action: () -> Unit) {
            scope.launch {
                synchronized(ShizukuConnection) {
                    if (registration === this@Registration) action()
                }
            }
        }

        fun attach() {
            Shizuku.addBinderReceivedListener(received)
            Shizuku.addBinderDeadListener(died)
            Shizuku.addRequestPermissionResultListener(permission)
        }

        fun detach() {
            // Each removal is independent, including rollback after partial initialization.
            remove { Shizuku.removeBinderReceivedListener(received) }
            remove { Shizuku.removeBinderDeadListener(died) }
            remove { Shizuku.removeRequestPermissionResultListener(permission) }
        }

        private fun remove(action: () -> Unit) {
            try {
                action()
            } catch (e: Exception) {
                Logger.w("Could not unregister Shizuku listener", e)
            }
        }
    }

    @Synchronized
    fun initialize(): Boolean {
        if (registration != null) return true
        val current = Registration()
        registration = current
        return try {
            current.attach()
            if (checkPermissionAndUpdateStatus() == ShizukuStatus.ERROR) {
                cleanup()
                _statusFlow.value = ShizukuStatus.ERROR
                false
            } else true
        } catch (e: Exception) {
            cleanup()
            Logger.e("Failed to initialize Shizuku", e)
            _statusFlow.value = ShizukuStatus.ERROR
            false
        }
    }

    @Synchronized
    fun cleanup() {
        val previous = registration
        registration = null
        resetPermissionRetryCount()
        _statusFlow.value = ShizukuStatus.UNKNOWN
        previous?.detach()
    }

    @Synchronized
    fun requestPermission(requestCode: Int = 100, forceRequest: Boolean = false) {
        val current = registration ?: return
        try {
            if (!Shizuku.pingBinder()) {
                _statusFlow.value = ShizukuStatus.NOT_AVAILABLE
                return
            }
            val now = SystemClock.elapsedRealtime()
            if (!forceRequest && permissionRetryCount > 0) {
                if (permissionRetryCount >= MAX_RETRIES || current.pendingRequest != null) return
                val backoffMs = 1000L shl (permissionRetryCount - 1)
                if (now - lastPermissionRequestTime < backoffMs) return
            }

            lastPermissionRequestTime = now
            permissionRetryCount = (permissionRetryCount + 1).coerceAtMost(MAX_RETRIES)
            current.pendingRequest = requestCode
            _statusFlow.value = ShizukuStatus.PERMISSION_REQUIRED
            Shizuku.requestPermission(requestCode)
        } catch (e: Exception) {
            current.pendingRequest = null
            Logger.e("Failed to request Shizuku permission", e)
            _statusFlow.value = ShizukuStatus.ERROR
        }
    }

    @Synchronized
    fun resetPermissionRetryCount() {
        permissionRetryCount = 0
        lastPermissionRequestTime = 0L
        registration?.pendingRequest = null
    }

    private fun checkPermissionAndUpdateStatus(): ShizukuStatus {
        if (registration == null) return _statusFlow.value
        val status = try {
            when {
                !Shizuku.pingBinder() -> ShizukuStatus.NOT_AVAILABLE
                Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED -> ShizukuStatus.PERMISSION_REQUIRED
                SystemServiceHelper.getSystemService("input") == null -> ShizukuStatus.ERROR
                else -> ShizukuStatus.READY
            }
        } catch (e: Exception) {
            Logger.e("Failed to check Shizuku status", e)
            ShizukuStatus.ERROR
        }
        _statusFlow.value = status
        return status
    }

    fun isReady(forceRefresh: Boolean = false): Boolean {
        val status = if (forceRefresh) refreshStatus() else _statusFlow.value
        return status == ShizukuStatus.READY
    }

    @Synchronized
    fun refreshStatus(): ShizukuStatus = checkPermissionAndUpdateStatus()

    fun observeStatus(observer: (ShizukuStatus) -> Unit): Job =
        statusFlow.onEach { observer(it) }.launchIn(scope)
}
