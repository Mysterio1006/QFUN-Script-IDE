package qfun.script.ide.ui.editor.viewmodel

import android.content.Context
import qfun.script.ide.core.repository.FileRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import java.io.File

class EditorFileManager(
    private val context: Context,
    private val fileRepository: FileRepository,
    private val uiStateFlow: MutableStateFlow<EditorUiState>
) {

    suspend fun openFile(
        file: File,
        currentOpenFiles: List<CodeEditorState>
    ): Pair<List<CodeEditorState>, Int>? {
        
        val existingIndex = currentOpenFiles.indexOfFirst { it.file.absolutePath == file.absolutePath }
        if (existingIndex != -1) {
            return currentOpenFiles to existingIndex
        }

        // 【核心修改】：检测后缀，如果是图片则直接将 isImage 置为 true，跳过转换为字符串的过程
        val ext = file.extension.lowercase()
        val isImage = ext in listOf("png", "jpg", "jpeg", "gif", "webp", "bmp", "ico")

        if (isImage) {
            val newState = CodeEditorState(file = file, languageScopeName = "image")
            newState.isImage = true
            val newList = currentOpenFiles + newState
            return newList to newList.lastIndex
        }

        val result = fileRepository.loadFileContent(file)
        
        return if (result.isSuccess) {
            val content = result.getOrThrow()
            val language = getLanguageScope(file.extension)
            
            val newState = CodeEditorState(file = file, languageScopeName = language)
            newState.onContentLoaded(content)

            val newList = currentOpenFiles + newState
            newList to newList.lastIndex
        } else {
            uiStateFlow.update { it.copy(userMessage = "打开失败: ${result.exceptionOrNull()?.message}") }
            null
        }
    }

    suspend fun saveAllModifiedFiles(openFiles: List<CodeEditorState>) {
        // 过滤掉图片，图片不需要保存代码逻辑
        val modifiedFiles = openFiles.filter { it.isModified && !it.isImage }
        if (modifiedFiles.isEmpty()) return

        var successCount = 0
        modifiedFiles.forEach { state ->
            val contentToSave = state.getCurrentContent()
            fileRepository.saveFileContent(context, state.file, contentToSave)
                .onSuccess {
                    state.onContentSaved()
                    successCount++
                }
                .onFailure { e ->
                    uiStateFlow.update { it.copy(userMessage = "保存 ${state.file.name} 失败: ${e.message}") }
                }
        }
        if (successCount > 0) {
            uiStateFlow.update { it.copy(userMessage = "已保存 $successCount 个文件") }
        }
    }

    suspend fun createNewItem(path: String, name: String, isFile: Boolean): File? {
        val result = fileRepository.createFile(path, name, isFile)
        return if (result.isSuccess) {
            uiStateFlow.update { it.copy(userMessage = "创建成功") }
            result.getOrThrow()
        } else {
            uiStateFlow.update { it.copy(userMessage = "创建失败: ${result.exceptionOrNull()?.message}") }
            null
        }
    }

    private fun getLanguageScope(extension: String): String = when (extension.lowercase()) {
        "java", "bsh" -> "source.java" 
        "json" -> "source.json"
        "xml" -> "text.xml"
        "html", "htm" -> "text.html.basic"
        "js" -> "source.js"
        "css" -> "source.css"
        "prop", "properties" -> "source.java-properties"
        "md", "markdown" -> "text.html.markdown"
        "log", "txt" -> "text.plain" 
        else -> "text.plain"
    }
}