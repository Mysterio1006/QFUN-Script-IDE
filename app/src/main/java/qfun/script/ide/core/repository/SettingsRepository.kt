package qfun.script.ide.core.repository

import qfun.script.ide.core.manager.PreferenceManager
import qfun.script.ide.ui.editor.viewmodel.EditorConfig

class SettingsRepository(private val preferenceManager: PreferenceManager) {

    fun getEditorConfig(): EditorConfig = preferenceManager.getEditorConfig()

    fun updateConfig(
        wordWrap: Boolean? = null,
        showInvisibles: Boolean? = null,
        showIndentLines: Boolean? = null, 
        fontPath: String? = null,
        customSymbols: String? = null,
        fontSize: Float? = null // 新增 fontSize 参数
    ) {
        preferenceManager.updateConfig { editor ->
            wordWrap?.let { editor.putBoolean("editor_word_wrap", it) }
            showInvisibles?.let { editor.putBoolean("editor_show_invisibles", it) }
            showIndentLines?.let { editor.putBoolean("editor_show_indent_lines", it) } 
            fontPath?.let { editor.putString("editor_font_path", it) }
            customSymbols?.let { editor.putString("editor_custom_symbols", it) }
            fontSize?.let { editor.putFloat("editor_font_size", it) } // 存入字体大小
        }
    }
}