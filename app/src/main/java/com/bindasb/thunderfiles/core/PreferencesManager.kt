package com.bindasb.thunderfiles.core

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.bindasb.thunderfiles.model.AppSettings
import com.bindasb.thunderfiles.model.ExpressiveAccent
import com.bindasb.thunderfiles.model.RemoteConnection
import com.bindasb.thunderfiles.model.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "thunder_files_prefs")

class PreferencesManager(private val context: Context) {

    private val json = Json { ignoreUnknownKeys = true }

    companion object {
        val KEY_MONET = booleanPreferencesKey("use_monet")
        val KEY_THEME_MODE = stringPreferencesKey("theme_mode")
        val KEY_AMOLED = booleanPreferencesKey("amoled_dark")
        val KEY_ACCENT = stringPreferencesKey("expressive_accent")
        val KEY_SHOW_HIDDEN = booleanPreferencesKey("show_hidden")
        val KEY_DUAL_PANE = booleanPreferencesKey("dual_pane")
        val KEY_ROOT = booleanPreferencesKey("root_enabled")
        val KEY_TRASH = booleanPreferencesKey("use_recycle_bin")
        val KEY_BIOMETRIC = booleanPreferencesKey("biometric_vault")
        val KEY_BOOKMARKS = stringSetPreferencesKey("bookmarks")
        val KEY_CONNECTIONS = stringPreferencesKey("remote_connections")
    }

    val settingsFlow: Flow<AppSettings> = context.dataStore.data.map { prefs ->
        AppSettings(
            useMonet = prefs[KEY_MONET] ?: true,
            themeMode = runCatching { ThemeMode.valueOf(prefs[KEY_THEME_MODE] ?: ThemeMode.SYSTEM.name) }
                .getOrDefault(ThemeMode.SYSTEM),
            amoledDark = prefs[KEY_AMOLED] ?: false,
            accent = runCatching { ExpressiveAccent.valueOf(prefs[KEY_ACCENT] ?: ExpressiveAccent.THUNDER_PULSE.name) }
                .getOrDefault(ExpressiveAccent.THUNDER_PULSE),
            showHiddenFiles = prefs[KEY_SHOW_HIDDEN] ?: false,
            dualPaneEnabled = prefs[KEY_DUAL_PANE] ?: true,
            rootEnabled = prefs[KEY_ROOT] ?: false,
            useRecycleBin = prefs[KEY_TRASH] ?: true,
            biometricVaultEnabled = prefs[KEY_BIOMETRIC] ?: false
        )
    }

    val bookmarksFlow: Flow<Set<String>> = context.dataStore.data.map { prefs ->
        prefs[KEY_BOOKMARKS] ?: emptySet()
    }

    val connectionsFlow: Flow<List<RemoteConnection>> = context.dataStore.data.map { prefs ->
        val raw = prefs[KEY_CONNECTIONS] ?: return@map emptyList()
        runCatching { json.decodeFromString<List<RemoteConnection>>(raw) }.getOrDefault(emptyList())
    }

    suspend fun updateSettings(transform: (AppSettings) -> AppSettings) {
        context.dataStore.edit { prefs ->
            val current = AppSettings(
                useMonet = prefs[KEY_MONET] ?: true,
                themeMode = runCatching { ThemeMode.valueOf(prefs[KEY_THEME_MODE] ?: ThemeMode.SYSTEM.name) }
                    .getOrDefault(ThemeMode.SYSTEM),
                amoledDark = prefs[KEY_AMOLED] ?: false,
                accent = runCatching { ExpressiveAccent.valueOf(prefs[KEY_ACCENT] ?: ExpressiveAccent.THUNDER_PULSE.name) }
                    .getOrDefault(ExpressiveAccent.THUNDER_PULSE),
                showHiddenFiles = prefs[KEY_SHOW_HIDDEN] ?: false,
                dualPaneEnabled = prefs[KEY_DUAL_PANE] ?: true,
                rootEnabled = prefs[KEY_ROOT] ?: false,
                useRecycleBin = prefs[KEY_TRASH] ?: true,
                biometricVaultEnabled = prefs[KEY_BIOMETRIC] ?: false
            )
            val updated = transform(current)
            prefs[KEY_MONET] = updated.useMonet
            prefs[KEY_THEME_MODE] = updated.themeMode.name
            prefs[KEY_AMOLED] = updated.amoledDark
            prefs[KEY_ACCENT] = updated.accent.name
            prefs[KEY_SHOW_HIDDEN] = updated.showHiddenFiles
            prefs[KEY_DUAL_PANE] = updated.dualPaneEnabled
            prefs[KEY_ROOT] = updated.rootEnabled
            prefs[KEY_TRASH] = updated.useRecycleBin
            prefs[KEY_BIOMETRIC] = updated.biometricVaultEnabled
        }
    }

    suspend fun toggleBookmark(path: String) {
        context.dataStore.edit { prefs ->
            val current = prefs[KEY_BOOKMARKS]?.toMutableSet() ?: mutableSetOf()
            if (current.contains(path)) current.remove(path) else current.add(path)
            prefs[KEY_BOOKMARKS] = current
        }
    }

    suspend fun saveConnections(list: List<RemoteConnection>) {
        context.dataStore.edit { prefs ->
            prefs[KEY_CONNECTIONS] = json.encodeToString(list)
        }
    }
}
