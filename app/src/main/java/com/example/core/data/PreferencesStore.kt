package com.example.core.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.core.model.AppLanguage
import com.example.core.model.AppPreferences
import com.example.core.model.CursorStyle
import com.example.core.model.TerminalSchemeId
import com.example.core.model.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.tuxDataStore by preferencesDataStore(name = "tux_preferences")

class PreferencesStore(private val context: Context) {

    private object Keys {
        val SETUP_COMPLETE = booleanPreferencesKey("setup_complete")
        val LINUX_USERNAME = stringPreferencesKey("linux_username")
        val LANGUAGE = stringPreferencesKey("language")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val TERMINAL_SCHEME = stringPreferencesKey("terminal_scheme")
        val FONT_SIZE_SP = floatPreferencesKey("font_size_sp")
        val CURSOR_STYLE = stringPreferencesKey("cursor_style")
        val SHOW_EXTRA_KEYS = booleanPreferencesKey("show_extra_keys")
        val AUTO_START_ENV = booleanPreferencesKey("auto_start_env")
        val BACKGROUND_SERVICE = booleanPreferencesKey("background_service")
        val HAPTICS_ENABLED = booleanPreferencesKey("haptics_enabled")
        val GRANTED_STORAGE_URI = stringPreferencesKey("granted_storage_uri")
        val GRANTED_STORAGE_LABEL = stringPreferencesKey("granted_storage_label")
    }

    val preferencesFlow: Flow<AppPreferences> = context.tuxDataStore.data.map { prefs ->
        AppPreferences(
            isSetupComplete = prefs[Keys.SETUP_COMPLETE] ?: false,
            linuxUsername = prefs[Keys.LINUX_USERNAME] ?: "ubuntu",
            language = AppLanguage.entries.firstOrNull { it.code == prefs[Keys.LANGUAGE] }
                ?: AppLanguage.SYSTEM,
            themeMode = ThemeMode.entries.firstOrNull { it.key == prefs[Keys.THEME_MODE] }
                ?: ThemeMode.DARK,
            terminalScheme = TerminalSchemeId.entries.firstOrNull { it.key == prefs[Keys.TERMINAL_SCHEME] }
                ?: TerminalSchemeId.UBUNTU_DARK,
            fontSizeSp = (prefs[Keys.FONT_SIZE_SP] ?: 13.5f).coerceIn(11f, 22f),
            cursorStyle = CursorStyle.entries.firstOrNull { it.key == prefs[Keys.CURSOR_STYLE] }
                ?: CursorStyle.BLOCK,
            showExtraKeys = prefs[Keys.SHOW_EXTRA_KEYS] ?: true,
            autoStartEnv = prefs[Keys.AUTO_START_ENV] ?: true,
            backgroundServiceEnabled = prefs[Keys.BACKGROUND_SERVICE] ?: false,
            hapticsEnabled = prefs[Keys.HAPTICS_ENABLED] ?: true,
            grantedStorageUri = prefs[Keys.GRANTED_STORAGE_URI],
            grantedStorageLabel = prefs[Keys.GRANTED_STORAGE_LABEL]
        )
    }

    suspend fun setSetupComplete(complete: Boolean, username: String? = null) {
        context.tuxDataStore.edit { prefs ->
            prefs[Keys.SETUP_COMPLETE] = complete
            if (username != null) prefs[Keys.LINUX_USERNAME] = username
        }
    }

    suspend fun setLinuxUsername(username: String) {
        context.tuxDataStore.edit { it[Keys.LINUX_USERNAME] = username }
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.tuxDataStore.edit { it[Keys.LANGUAGE] = language.code }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.tuxDataStore.edit { it[Keys.THEME_MODE] = mode.key }
    }

    suspend fun setTerminalScheme(scheme: TerminalSchemeId) {
        context.tuxDataStore.edit { it[Keys.TERMINAL_SCHEME] = scheme.key }
    }

    suspend fun setFontSize(sizeSp: Float) {
        context.tuxDataStore.edit { it[Keys.FONT_SIZE_SP] = sizeSp.coerceIn(11f, 22f) }
    }

    suspend fun setCursorStyle(style: CursorStyle) {
        context.tuxDataStore.edit { it[Keys.CURSOR_STYLE] = style.key }
    }

    suspend fun setShowExtraKeys(show: Boolean) {
        context.tuxDataStore.edit { it[Keys.SHOW_EXTRA_KEYS] = show }
    }

    suspend fun setAutoStartEnv(autoStart: Boolean) {
        context.tuxDataStore.edit { it[Keys.AUTO_START_ENV] = autoStart }
    }

    suspend fun setBackgroundServiceEnabled(enabled: Boolean) {
        context.tuxDataStore.edit { it[Keys.BACKGROUND_SERVICE] = enabled }
    }

    suspend fun setHapticsEnabled(enabled: Boolean) {
        context.tuxDataStore.edit { it[Keys.HAPTICS_ENABLED] = enabled }
    }

    suspend fun setGrantedStorage(uri: String?, label: String?) {
        context.tuxDataStore.edit { prefs ->
            if (uri.isNullOrBlank()) {
                prefs.remove(Keys.GRANTED_STORAGE_URI)
                prefs.remove(Keys.GRANTED_STORAGE_LABEL)
            } else {
                prefs[Keys.GRANTED_STORAGE_URI] = uri
                prefs[Keys.GRANTED_STORAGE_LABEL] = label ?: uri
            }
        }
    }
}
