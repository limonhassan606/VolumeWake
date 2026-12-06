package com.volumewake.app.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import com.volumewake.app.core.AppSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import java.io.File

/**
 * Persists [AppSettings] with Jetpack DataStore. Every setting is stored as a string under its
 * field name; [AppSettings.fromMap] validates everything on read, so a damaged file can never
 * crash the app or the service - it just falls back to defaults.
 */
class SettingsRepository(context: Context) {

    private val store: DataStore<Preferences> = PreferenceDataStoreFactory.create(
        corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
        produceFile = { File(context.filesDir, "settings.preferences_pb") },
    )

    val settings: Flow<AppSettings> = store.data
        .catch { emit(emptyPreferences()) }
        .map { it.toSettings() }
        .distinctUntilChanged()

    /** Atomically reads, transforms and writes the settings. */
    suspend fun update(transform: (AppSettings) -> AppSettings) {
        store.edit { prefs ->
            val next = transform(prefs.toSettings())
            for ((key, value) in next.toMap()) {
                prefs[stringPreferencesKey(key)] = value
            }
        }
    }

    private fun Preferences.toSettings(): AppSettings =
        AppSettings.fromMap(asMap().entries.associate { (k, v) -> k.name to v.toString() })
}
