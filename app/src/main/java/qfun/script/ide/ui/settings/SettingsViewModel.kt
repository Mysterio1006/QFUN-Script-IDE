package qfun.script.ide.ui.settings

import androidx.lifecycle.ViewModel
import qfun.script.ide.core.manager.PreferenceManager
import qfun.script.ide.core.repository.SettingsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

class SettingsViewModel(private val repository: SettingsRepository) : ViewModel() {

    private val _config = MutableStateFlow(repository.getEditorConfig())
    val config = _config.asStateFlow()

    private val _randomIdLength = MutableStateFlow(16)
    val randomIdLength = _randomIdLength.asStateFlow()

    private val _isFontGlobal = MutableStateFlow(false)
    val isFontGlobal = _isFontGlobal.asStateFlow()

    private val _needsRestartForFont = MutableStateFlow(false)
    val needsRestartForFont = _needsRestartForFont.asStateFlow()

    fun initPrefs(preferenceManager: PreferenceManager) {
        _randomIdLength.update { preferenceManager.getRandomIdLength() }
        _isFontGlobal.update { preferenceManager.isFontGlobal() }
    }

    fun updateFontPath(path: String) {
        _config.update { it.copy(fontPath = path) }
        repository.updateConfig(fontPath = path)
        _needsRestartForFont.update { true }
    }

    fun updateFontGlobal(isGlobal: Boolean, preferenceManager: PreferenceManager) {
        _isFontGlobal.update { isGlobal }
        preferenceManager.setFontGlobal(isGlobal)
        _needsRestartForFont.update { true }
    }

    fun dismissRestartDialog() {
        _needsRestartForFont.update { false }
    }

    fun updateWordWrap(enabled: Boolean) {
        _config.update { it.copy(wordWrap = enabled) }
        repository.updateConfig(wordWrap = enabled)
    }

    fun updateShowInvisibles(enabled: Boolean) {
        _config.update { it.copy(showInvisibles = enabled) }
        repository.updateConfig(showInvisibles = enabled)
    }

    fun updateShowIndentLines(enabled: Boolean) {
        _config.update { it.copy(showIndentLines = enabled) }
        repository.updateConfig(showIndentLines = enabled)
    }

    fun updateCustomSymbols(symbols: String) {
        _config.update { it.copy(customSymbols = symbols) }
        repository.updateConfig(customSymbols = symbols)
    }

    fun updateFontSize(size: Float) {
        _config.update { it.copy(fontSize = size) }
        repository.updateConfig(fontSize = size)
    }

    fun updateRandomIdLength(length: Int, preferenceManager: PreferenceManager) {
        _randomIdLength.update { length }
        preferenceManager.setRandomIdLength(length)
    }

    fun reloadConfig() {
        _config.update { repository.getEditorConfig().copy(themeVersion = System.currentTimeMillis()) }
    }
}