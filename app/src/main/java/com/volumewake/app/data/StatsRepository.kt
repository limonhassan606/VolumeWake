package com.volumewake.app.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import com.volumewake.app.core.GestureType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.File

/** Simple on-device usage counters. They never leave the phone. */
data class Stats(
    val total: Int = 0,
    val single: Int = 0,
    val double: Int = 0,
    val long: Int = 0,
    val both: Int = 0,
    val failed: Int = 0,
    val backupWakes: Int = 0,
    val lastAtMs: Long = 0L,
)

class StatsRepository(context: Context) {

    private val store: DataStore<Preferences> = PreferenceDataStoreFactory.create(
        corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
        produceFile = { File(context.filesDir, "stats.preferences_pb") },
    )

    private object K {
        val total = intPreferencesKey("total")
        val single = intPreferencesKey("single")
        val double = intPreferencesKey("double")
        val long = intPreferencesKey("long")
        val both = intPreferencesKey("both")
        val failed = intPreferencesKey("failed")
        val backup = intPreferencesKey("backup")
        val last = longPreferencesKey("last")
    }

    val stats: Flow<Stats> = store.data
        .catch { emit(emptyPreferences()) }
        .map { p ->
            Stats(
                total = p[K.total] ?: 0,
                single = p[K.single] ?: 0,
                double = p[K.double] ?: 0,
                long = p[K.long] ?: 0,
                both = p[K.both] ?: 0,
                failed = p[K.failed] ?: 0,
                backupWakes = p[K.backup] ?: 0,
                lastAtMs = p[K.last] ?: 0L,
            )
        }

    suspend fun record(type: GestureType, success: Boolean) {
        store.edit { p ->
            val key = when (type) {
                GestureType.SINGLE -> K.single
                GestureType.DOUBLE -> K.double
                GestureType.LONG -> K.long
                GestureType.BOTH -> K.both
            }
            if (success) {
                p[K.total] = (p[K.total] ?: 0) + 1
                p[key] = (p[key] ?: 0) + 1
                p[K.last] = System.currentTimeMillis()
            } else {
                p[K.failed] = (p[K.failed] ?: 0) + 1
            }
        }
    }

    suspend fun recordBackupWake() {
        store.edit { p ->
            p[K.backup] = (p[K.backup] ?: 0) + 1
            p[K.last] = System.currentTimeMillis()
        }
    }

    suspend fun reset() {
        store.edit { it.clear() }
    }
}
