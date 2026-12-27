package com.ahmed.exfileexplorer.data.db

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.ahmed.exfileexplorer.data.model.AppSettings
import com.ahmed.exfileexplorer.data.model.CenterAction
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

private val Context.twinTreeDataStore by preferencesDataStore(name = "twintree_prefs")

class PreferencesRepository(private val context: Context) {
    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val ACCENT_KEY = stringPreferencesKey("accent_key")
        val LANGUAGE = stringPreferencesKey("language")
        val FONT_SCALE = floatPreferencesKey("font_scale")
        val ICON_SIZE = intPreferencesKey("icon_size")
        val ROW_DENSITY = intPreferencesKey("row_density")
        val SHOW_HIDDEN = booleanPreferencesKey("show_hidden")
        val SHOW_CLIPBOARD = booleanPreferencesKey("show_clipboard")
        val ROOT_MODE = booleanPreferencesKey("root_mode")
        val APP_LOCK = booleanPreferencesKey("app_lock")
        val HIDDEN_ROOTS = stringSetPreferencesKey("hidden_roots")
        val CENTER_BAR = stringPreferencesKey("center_bar")
        val VOLUME_SCROLL = booleanPreferencesKey("volume_scroll")
        val CLEARED_DEFAULTS = stringSetPreferencesKey("cleared_defaults")
        val LEFT_PATH = stringPreferencesKey("left_path")
        val RIGHT_PATH = stringPreferencesKey("right_path")
        val VAULT_VERIFIER = stringPreferencesKey("vault_verifier")
        val APP_LOCK_PIN = stringPreferencesKey("app_lock_pin")
    }

    val settingsFlow: Flow<AppSettings> = context.twinTreeDataStore.data.map { prefs ->
        val barRaw = prefs[Keys.CENTER_BAR]
        val barIds = if (barRaw.isNullOrBlank()) {
            CenterAction.defaultBar.map { it.id }
        } else {
            barRaw.split(",").filter { CenterAction.fromId(it) != null }.ifEmpty {
                CenterAction.defaultBar.map { it.id }
            }
        }
        AppSettings(
            themeMode = prefs[Keys.THEME_MODE] ?: "DARK",
            accentKey = prefs[Keys.ACCENT_KEY] ?: "cobalt",
            languageCode = prefs[Keys.LANGUAGE] ?: "en",
            fontScale = prefs[Keys.FONT_SCALE] ?: 1.0f,
            iconSizeDp = prefs[Keys.ICON_SIZE] ?: 28,
            rowDensity = prefs[Keys.ROW_DENSITY] ?: 1,
            showHiddenFiles = prefs[Keys.SHOW_HIDDEN] ?: false,
            showClipboardBar = prefs[Keys.SHOW_CLIPBOARD] ?: true,
            rootModeEnabled = prefs[Keys.ROOT_MODE] ?: false,
            appLockEnabled = prefs[Keys.APP_LOCK] ?: false,
            hiddenRootIds = prefs[Keys.HIDDEN_ROOTS] ?: emptySet(),
            centerBarIds = barIds,
            volumeKeyScroll = prefs[Keys.VOLUME_SCROLL] ?: true,
            defaultAppsCleared = prefs[Keys.CLEARED_DEFAULTS] ?: emptySet()
        )
    }.distinctUntilChanged()

    val vaultVerifierFlow: Flow<String?> = context.twinTreeDataStore.data.map { it[Keys.VAULT_VERIFIER] }.distinctUntilChanged()
    val appLockPinFlow: Flow<String?> = context.twinTreeDataStore.data.map { it[Keys.APP_LOCK_PIN] }.distinctUntilChanged()
    val leftPathFlow: Flow<String?> = context.twinTreeDataStore.data.map { it[Keys.LEFT_PATH] }.distinctUntilChanged()
    val rightPathFlow: Flow<String?> = context.twinTreeDataStore.data.map { it[Keys.RIGHT_PATH] }.distinctUntilChanged()

    suspend fun updateTheme(mode: String) = context.twinTreeDataStore.edit { it[Keys.THEME_MODE] = mode }
    suspend fun updateAccent(key: String) = context.twinTreeDataStore.edit { it[Keys.ACCENT_KEY] = key }
    suspend fun updateLanguage(code: String) = context.twinTreeDataStore.edit { it[Keys.LANGUAGE] = code }
    suspend fun updateFontScale(scale: Float) = context.twinTreeDataStore.edit { it[Keys.FONT_SCALE] = scale }
    suspend fun updateIconSize(dp: Int) = context.twinTreeDataStore.edit { it[Keys.ICON_SIZE] = dp }
    suspend fun updateRowDensity(density: Int) = context.twinTreeDataStore.edit { it[Keys.ROW_DENSITY] = density }
    suspend fun updateShowHidden(show: Boolean) = context.twinTreeDataStore.edit { it[Keys.SHOW_HIDDEN] = show }
    suspend fun updateShowClipboard(show: Boolean) = context.twinTreeDataStore.edit { it[Keys.SHOW_CLIPBOARD] = show }
    suspend fun updateRootMode(enabled: Boolean) = context.twinTreeDataStore.edit { it[Keys.ROOT_MODE] = enabled }
    suspend fun updateAppLock(enabled: Boolean) = context.twinTreeDataStore.edit { it[Keys.APP_LOCK] = enabled }
    suspend fun updateVolumeScroll(enabled: Boolean) = context.twinTreeDataStore.edit { it[Keys.VOLUME_SCROLL] = enabled }
    suspend fun updateHiddenRoots(ids: Set<String>) = context.twinTreeDataStore.edit { it[Keys.HIDDEN_ROOTS] = ids }
    suspend fun updateCenterBar(ids: List<String>) = context.twinTreeDataStore.edit { it[Keys.CENTER_BAR] = ids.joinToString(",") }
    suspend fun addClearedDefault(ext: String) = context.twinTreeDataStore.edit {
        val current = it[Keys.CLEARED_DEFAULTS] ?: emptySet()
        it[Keys.CLEARED_DEFAULTS] = current + ext.lowercase()
    }
    suspend fun savePanePaths(left: String, right: String) = context.twinTreeDataStore.edit {
        it[Keys.LEFT_PATH] = left
        it[Keys.RIGHT_PATH] = right
    }
    suspend fun saveVaultVerifier(verifier: String) = context.twinTreeDataStore.edit { it[Keys.VAULT_VERIFIER] = verifier }
    suspend fun saveAppLockPin(verifier: String?) = context.twinTreeDataStore.edit {
        if (verifier == null) it.remove(Keys.APP_LOCK_PIN) else it[Keys.APP_LOCK_PIN] = verifier
    }
}
