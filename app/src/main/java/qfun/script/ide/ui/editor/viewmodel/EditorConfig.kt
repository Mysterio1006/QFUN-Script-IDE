package qfun.script.ide.ui.editor.viewmodel

data class EditorConfig(
    val fontSize: Float = 14f,
    val wordWrap: Boolean = false,
    val codeCompletion: Boolean = true,
    val showInvisibles: Boolean = false,
    val showIndentLines: Boolean = true,
    val fontPath: String = "",
    val customSymbols: String = "Tab, {, }, (, ), ;, \", =, +, -, *, /, &&, ||, !",
    val themeVersion: Long = 0L // 用于强迫重绘高亮配置的关键属性
)