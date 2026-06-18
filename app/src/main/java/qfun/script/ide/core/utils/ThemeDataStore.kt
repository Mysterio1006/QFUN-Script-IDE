package qfun.script.ide.core.utils

import android.content.Context
import android.os.Build
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "qfun_ide_theme_settings")

data class ThemeState(
    val selectedModeIndex: Int,
    val selectedThemeIndex: Int,
    val isMonetEnabled: Boolean,
    val isCustomTheme: Boolean,
    val customColorLightHex: String,
    val customColorDarkHex: String,
    val isStatusBarHidden: Boolean, 
    val isLoaded: Boolean = false
)

class ThemeDataStoreRepository(private val context: Context) {

    private object PreferencesKeys {
        val SELECTED_MODE = intPreferencesKey("selected_mode")
        val SELECTED_THEME = intPreferencesKey("selected_theme")
        val IS_MONET_ENABLED = booleanPreferencesKey("is_monet_enabled")
        val IS_CUSTOM = booleanPreferencesKey("is_custom")
        val CUSTOM_COLOR_LIGHT = stringPreferencesKey("custom_color_light")
        val CUSTOM_COLOR_DARK = stringPreferencesKey("custom_color_dark")
        val IS_STATUS_BAR_HIDDEN = booleanPreferencesKey("is_status_bar_hidden") 
    }

    val themeStateFlow: Flow<ThemeState> = context.dataStore.data
        .map { preferences ->
            ThemeState(
                selectedModeIndex = preferences[PreferencesKeys.SELECTED_MODE] ?: 0,
                selectedThemeIndex = preferences[PreferencesKeys.SELECTED_THEME] ?: 0,
                isMonetEnabled = preferences[PreferencesKeys.IS_MONET_ENABLED] ?: (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S),
                isCustomTheme = preferences[PreferencesKeys.IS_CUSTOM] ?: false,
                customColorLightHex = preferences[PreferencesKeys.CUSTOM_COLOR_LIGHT] ?: "#3B71FE",
                customColorDarkHex = preferences[PreferencesKeys.CUSTOM_COLOR_DARK] ?: "#80CBC4",
                isStatusBarHidden = preferences[PreferencesKeys.IS_STATUS_BAR_HIDDEN] ?: false,
                isLoaded = true
            )
        }

    suspend fun saveThemeConfig(
        selectedModeIndex: Int,
        selectedThemeIndex: Int,
        customColorLightHex: String,
        customColorDarkHex: String,
        isMonetEnabled: Boolean,
        isCustom: Boolean,
        isStatusBarHidden: Boolean 
    ) {
        context.dataStore.edit { preferences ->
            preferences[PreferencesKeys.SELECTED_MODE] = selectedModeIndex
            preferences[PreferencesKeys.SELECTED_THEME] = selectedThemeIndex
            preferences[PreferencesKeys.IS_MONET_ENABLED] = isMonetEnabled
            preferences[PreferencesKeys.IS_CUSTOM] = isCustom
            preferences[PreferencesKeys.CUSTOM_COLOR_LIGHT] = customColorLightHex
            preferences[PreferencesKeys.CUSTOM_COLOR_DARK] = customColorDarkHex
            preferences[PreferencesKeys.IS_STATUS_BAR_HIDDEN] = isStatusBarHidden
        }
    }
}