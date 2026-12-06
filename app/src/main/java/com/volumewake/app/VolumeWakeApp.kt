package com.volumewake.app

import android.app.Application
import android.content.Context
import com.volumewake.app.core.AppSettings
import com.volumewake.app.data.SettingsRepository
import com.volumewake.app.data.StatsRepository
import com.volumewake.app.service.ActionExecutor
import com.volumewake.app.service.CrashGuard
import com.volumewake.app.service.InputHub
import com.volumewake.app.service.RuntimeState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn

/**
 * Application class. It exists mainly to own the [AppContainer]: the services, receivers, tiles
 * and the UI all run in this one process and share the same instances.
 *
 * It is created before the first unlock too (the service is direct-boot aware), so nothing
 * here may touch credential-encrypted storage.
 */
class VolumeWakeApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        CrashGuard.install(this)
    }
}

/** Process-wide singletons (a tiny hand-rolled service locator; no DI framework needed). */
class AppContainer(val app: Application) {
    /** Main-thread scope that lives as long as the process. */
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    // Settings are not sensitive, so they live in device-protected storage: that keeps the app
    // working before the first unlock after a reboot (LOCKED_BOOT_COMPLETED).
    private val storage: Context = app.createDeviceProtectedStorageContext()

    val settingsRepo = SettingsRepository(storage)
    val statsRepo = StatsRepository(storage)

    /** Latest settings. Holds defaults for a few milliseconds until DataStore has been read. */
    val settings: StateFlow<AppSettings> =
        settingsRepo.settings.stateIn(scope, SharingStarted.Eagerly, AppSettings())

    val runtime = RuntimeState()
    val actions: ActionExecutor by lazy { ActionExecutor(app, this) }
    val input: InputHub by lazy { InputHub(this) }
}

val Context.container: AppContainer
    get() = (applicationContext as VolumeWakeApp).container
