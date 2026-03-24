package qfun.script.ide.ui.editor.viewmodel

sealed interface EditorEvent {
    data class InsertText(val text: String) : EditorEvent
    data class ReplaceWholeText(val text: String) : EditorEvent // 新增事件
    data object Undo : EditorEvent
    data object Redo : EditorEvent
    data object FormatCode : EditorEvent
    data class JumpToLine(val line: Int) : EditorEvent
    
    data class SearchInFile(val query: String, val ignoreCase: Boolean) : EditorEvent
    data object SearchNext : EditorEvent
    data object SearchPrev : EditorEvent
    data class ReplaceCurrent(val text: String) : EditorEvent
    data class ReplaceAll(val text: String) : EditorEvent
    data object StopSearch : EditorEvent
}