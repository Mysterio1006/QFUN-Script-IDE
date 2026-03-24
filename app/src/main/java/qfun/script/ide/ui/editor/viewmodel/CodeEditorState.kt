package qfun.script.ide.ui.editor.viewmodel

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.io.File

data class CodeEditorState(
    val file: File,
    val languageScopeName: String,
) {
    var initialContent by mutableStateOf("")
    var version by mutableLongStateOf(0L)

    var isModified by mutableStateOf(false)
    var canUndo by mutableStateOf(false)
    var canRedo by mutableStateOf(false)
    var isImage by mutableStateOf(false)
    
    var contentProvider: (() -> String)? = null

    fun onContentLoaded(loadedContent: String) {
        initialContent = loadedContent
        isModified = false
        version++
    }

    fun onUserEdit() {
        if (!isModified) isModified = true
    }

    fun onContentSaved() {
        initialContent = getCurrentContent()
        isModified = false
    }

    fun updateUndoRedoState(undo: Boolean, redo: Boolean) {
        if (canUndo != undo) canUndo = undo
        if (canRedo != redo) canRedo = redo
    }

    fun getCurrentContent(): String {
        return contentProvider?.invoke() ?: initialContent
    }
}