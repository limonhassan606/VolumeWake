package com.volumewake.app.ui.viewmodel

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.volumewake.app.container
import com.volumewake.app.core.AppSettings
import com.volumewake.app.core.BackupCodec
import com.volumewake.app.core.BatteryImpact
import com.volumewake.app.core.BatteryImpactEstimator
import com.volumewake.app.data.Stats
import com.volumewake.app.service.GestureEvent
import com.volumewake.app.service.RuntimeError
import com.volumewake.app.service.ServiceController
import com.volumewake.app.setup.SetupChecker
import com.volumewake.app.setup.SetupStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Settings state + every mutation the UI can make. Screens never touch DataStore directly. */
class SettingsViewModel(app: Application) : AndroidViewModel(app) {
    private val c = app.container

    val settings: StateFlow<AppSettings> = c.settings

    fun update(transform: (AppSettings) -> AppSettings) {
        viewModelScope.launch { c.settingsRepo.update(transform) }
    }

    /** Master switch: persists the choice and starts / stops the foreground service. */
    fun setServiceEnabled(enabled: Boolean) {
        val app = getApplication<Application>()
        viewModelScope.launch {
            // Persist first, then start/stop: the service reads the stored value when it starts, so it
            // must never see the old one.
            c.settingsRepo.update { it.copy(serviceEnabled = enabled) }
            if (enabled) ServiceController.start(app) else ServiceController.stop(app)
        }
    }

    /** @return true if the file was written. */
    suspend fun exportTo(uri: Uri): Boolean = withContext(Dispatchers.IO) {
        try {
            val text = BackupCodec.encode(c.settings.value.toMap())
            getApplication<Application>().contentResolver.openOutputStream(uri, "wt")?.use { out ->
                out.write(text.toByteArray(Charsets.UTF_8))
            } != null
        } catch (t: Throwable) {
            false
        }
    }

    /** @return true if the file was a valid backup and has been applied. */
    suspend fun importFrom(uri: Uri): Boolean {
        val text = withContext(Dispatchers.IO) {
            try {
                getApplication<Application>().contentResolver.openInputStream(uri)?.use {
                    it.readBytes().toString(Charsets.UTF_8)
                }
            } catch (t: Throwable) {
                null
            }
        } ?: return false
        val map = BackupCodec.decode(text) ?: return false
        val imported = AppSettings.fromMap(map)
        // The master switch and the manual confirmations describe THIS phone, so keep them.
        c.settingsRepo.update { current ->
            imported.copy(
                serviceEnabled = current.serviceEnabled,
                autoStartConfirmed = current.autoStartConfirmed,
                recentsLockConfirmed = current.recentsLockConfirmed,
            )
        }
        return true
    }

    fun resetStats() {
        viewModelScope.launch { c.statsRepo.reset() }
    }
}

/** Everything the Home / Setup / Troubleshooting screens show about the live state of the app. */
class StatusViewModel(app: Application) : AndroidViewModel(app) {
    private val c = app.container
    private val checker = SetupChecker(app)

    private val _setup = MutableStateFlow(SetupStatus())
    val setup: StateFlow<SetupStatus> = _setup.asStateFlow()

    val serviceRunning: StateFlow<Boolean> = c.runtime.serviceRunning
    val accessibilityConnected: StateFlow<Boolean> = c.runtime.accessibilityConnected
    val keepAliveActive: StateFlow<Boolean> = c.runtime.keepAliveActive
    val lastGesture: StateFlow<GestureEvent?> = c.runtime.lastGesture
    val lastError: StateFlow<RuntimeError?> = c.runtime.lastError

    val stats: StateFlow<Stats> =
        c.statsRepo.stats.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), Stats())

    val batteryImpact: StateFlow<BatteryImpact> =
        c.settings.combine(c.runtime.serviceRunning) { s, _ -> BatteryImpactEstimator.estimate(s) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), BatteryImpactEstimator.estimate(AppSettings()))

    init {
        refresh()
        // Manual confirmations come from settings, so re-check when settings change.
        viewModelScope.launch { c.settings.collect { refresh() } }
    }

    /** Re-reads every system setting. Call when the screen is resumed. */
    fun refresh() {
        _setup.value = checker.check(c.settings.value)
    }

    fun clearError() {
        c.runtime.lastError.value = null
    }

    /** Enables / disables "test mode" (gestures are shown but not executed). */
    fun setTestMode(enabled: Boolean) {
        c.runtime.testMode.value = enabled
        if (enabled) c.runtime.lastGesture.value = null
    }

    /** Lock the screen now and wake it after [delayMs]. @return false if accessibility is off. */
    fun testLockAndWake(delayMs: Long): Boolean = c.actions.testLockAndWake(delayMs)

    fun openRecents(): Boolean = c.actions.openRecents()

    /** Plain-text diagnostics for the "Copy report" button. */
    fun buildReport(labels: Map<String, Boolean>, header: String, ok: String, missing: String): String {
        val ctx: Context = getApplication()
        val sb = StringBuilder(header).append('\n')
        sb.append("Android ").append(android.os.Build.VERSION.RELEASE)
            .append(" (API ").append(android.os.Build.VERSION.SDK_INT).append(")\n")
        sb.append(android.os.Build.MANUFACTURER).append(' ').append(android.os.Build.MODEL).append('\n')
        val version = try {
            ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName
        } catch (t: Throwable) {
            "?"
        }
        sb.append("VolumeWake ").append(version).append('\n')
        for ((label, passed) in labels) {
            sb.append("- ").append(label).append(": ").append(if (passed) ok else missing).append('\n')
        }
        return sb.toString()
    }
}
