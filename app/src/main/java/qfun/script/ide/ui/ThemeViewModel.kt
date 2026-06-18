package qfun.script.ide.ui

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import qfun.script.ide.core.utils.ThemeDataStoreRepository
import qfun.script.ide.core.utils.ThemeState
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class ThemeViewModel(private val repository: ThemeDataStoreRepository) : ViewModel() {

    val themeState: StateFlow<ThemeState> = repository.themeStateFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = ThemeState(
            selectedModeIndex = 0, 
            selectedThemeIndex = 0,
            isMonetEnabled = false,
            isCustomTheme = false,
            customColorLightHex = "#3B71FE", 
            customColorDarkHex = "#80CBC4",
            isStatusBarHidden = false, 
            isLoaded = false
        )
    )

    fun saveThemeConfig(
        selectedModeIndex: Int,
        selectedThemeIndex: Int,
        customColorLightHex: String,
        customColorDarkHex: String,
        isMonetEnabled: Boolean,
        isCustom: Boolean,
        isStatusBarHidden: Boolean 
    ) {
        viewModelScope.launch {
            repository.saveThemeConfig(
                selectedModeIndex,
                selectedThemeIndex,
                customColorLightHex,
                customColorDarkHex,
                isMonetEnabled,
                isCustom,
                isStatusBarHidden
            )
        }
    }
}