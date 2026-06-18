package qfun.script.ide.ui.editor.viewmodel

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.documentfile.provider.DocumentFile
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import qfun.script.ide.core.manager.PreferenceManager
import qfun.script.ide.core.repository.FileRepository
import qfun.script.ide.core.repository.ProjectRepository
import qfun.script.ide.core.repository.SettingsRepository
import qfun.script.ide.core.utils.SourcePacker
import qfun.script.ide.core.utils.ZipUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

class EditorViewModel(
    application: Application,
    private val fileRepository: FileRepository,
    private val settingsRepository: SettingsRepository,
    projectRepository: ProjectRepository
) : AndroidViewModel(application) {

    private val _uiState = MutableStateFlow(EditorUiState())
    val uiState = _uiState.asStateFlow()

    private val _editorEvents = MutableSharedFlow<EditorEvent>()
    val editorEvents = _editorEvents.asSharedFlow()

    var openFiles by mutableStateOf<List<CodeEditorState>>(emptyList()); private set
    var activeFileIndex by mutableIntStateOf(-1); private set
    var editorConfig by mutableStateOf(EditorConfig()); private set

    val visualManager = EditorVisualManager()
    private val fileManager = EditorFileManager(application, fileRepository, _uiState)
    private val prefManager = PreferenceManager(application)
    
    // 全局控制是否在备份时剔除注释
    var packRemoveComments by mutableStateOf(prefManager.getPackRemoveComments()); private set
    
    val projectSession = ProjectSessionManager(
        application, 
        prefManager, 
        projectRepository, 
        fileRepository, 
        viewModelScope
    )

    private val autoSaveHelper = EditorAutoSaveHelper(prefManager) {
        if (openFiles.any { it.isModified }) saveAllModifiedFiles()
    }

    private var projectSearchJob: Job? = null

    val currentProjectPath = projectSession.currentProjectPath
    val currentProjectName = projectSession.currentProjectName
    val recentProjects = projectSession.recentProjects
    val allProjects = projectSession.allProjects

    var onPackRequested: (() -> Unit)? = null

    fun reloadEditorConfig(context: Context? = null) {
        editorConfig = settingsRepository.getEditorConfig()
        if (context != null) {
            projectSession.loadRecentProjects()
            projectSession.loadAllProjects()
            autoSaveHelper.start()
        }
    }

    fun togglePackRemoveComments() {
        packRemoveComments = !packRemoveComments
        prefManager.setPackRemoveComments(packRemoveComments)
    }

    fun insertSymbol(s: String) = emitEvent(EditorEvent.InsertText(if (s == "Tab") "\t" else s))
    fun insertText(t: String) = emitEvent(EditorEvent.InsertText(t))
    fun undo() = emitEvent(EditorEvent.Undo)
    fun redo() = emitEvent(EditorEvent.Redo)
    fun replaceWholeText(text: String) = emitEvent(EditorEvent.ReplaceWholeText(text))
    fun formatCode() = emitEvent(EditorEvent.FormatCode)
    fun jumpToLine(l: String) { l.toIntOrNull()?.let { emitEvent(EditorEvent.JumpToLine(it)) } }
    
    fun search(t: String, i: Boolean = true) = emitEvent(EditorEvent.SearchInFile(t, i))
    fun searchNext() = emitEvent(EditorEvent.SearchNext)
    fun searchPrev() = emitEvent(EditorEvent.SearchPrev)
    fun replaceCurrent(t: String) = emitEvent(EditorEvent.ReplaceCurrent(t))
    fun replaceAll(t: String) = emitEvent(EditorEvent.ReplaceAll(t))
    fun stopSearch() = emitEvent(EditorEvent.StopSearch)

    private fun emitEvent(event: EditorEvent) = viewModelScope.launch { _editorEvents.emit(event) }

    fun switchProject(ctx: Context, name: String) = viewModelScope.launch {
        _uiState.update { it.copy(isLoading = true) }
        saveAllModifiedFiles()
        delay(250) 
        projectSession.switchProject(name, { closeAllFiles() }, { openFile(it) })
        _uiState.update { it.copy(isLoading = false) }
    }

    fun openRecentProject(ctx: Context, path: String) = viewModelScope.launch {
        _uiState.update { it.copy(isLoading = true) }
        saveAllModifiedFiles()
        delay(250) 
        projectSession.openRecentProject(
            path,
            onCloseFiles = { closeAllFiles() },
            onOpenFile = { openFile(it) }
        )
        _uiState.update { it.copy(isLoading = false) }
    }

    fun openFile(file: File) = viewModelScope.launch {
        val res = fileManager.openFile(file, openFiles)
        if (res != null) {
            openFiles = res.first
            activeFileIndex = res.second
        }
    }

    fun saveAllModifiedFiles() = viewModelScope.launch { fileManager.saveAllModifiedFiles(openFiles) }
    
    fun createNewItem(name: String, isFile: Boolean) = viewModelScope.launch {
        currentProjectPath.value?.let { path ->
            val f = fileManager.createNewItem(path, name, isFile)
            if (f != null && isFile) openFile(f)
            dismissDialog()
        }
    }

    fun closeFile(idx: Int) {
        if (idx !in openFiles.indices) return
        val list = openFiles.toMutableList().apply { removeAt(idx) }
        openFiles = list
        activeFileIndex = if (list.isEmpty()) -1 else (activeFileIndex - 1).coerceAtLeast(0)
    }

    fun closeAllFiles() { openFiles = emptyList(); activeFileIndex = -1 }
    fun closeOtherFiles(idx: Int) { if (idx in openFiles.indices) { openFiles = listOf(openFiles[idx]); activeFileIndex = 0 } }
    fun changeActiveFileIndex(idx: Int) { if (idx in openFiles.indices) { activeFileIndex = idx } }

    fun searchInProject(query: String) {
        _uiState.update { it.copy(projectSearchQuery = query) }
        projectSearchJob?.cancel()
        
        if (query.isBlank() || currentProjectPath.value == null) {
            _uiState.update { it.copy(projectSearchResults = emptyList(), isProjectSearching = false) }
            return
        }
        
        projectSearchJob = viewModelScope.launch {
            delay(300) 
            _uiState.update { it.copy(isProjectSearching = true, projectSearchResults = emptyList()) }
            
            fileRepository.searchInDirectory(File(currentProjectPath.value!!), query).collect { res ->
                _uiState.update { s -> s.copy(projectSearchResults = s.projectSearchResults + res) }
            }
            _uiState.update { it.copy(isProjectSearching = false) }
        }
    }
    
    fun replaceInProject(replacement: String) {
        val currentState = uiState.value
        val results = currentState.projectSearchResults
        if (results.isEmpty()) return

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            val files = results.map { it.file }.distinct()
            var count = 0
            
            files.forEach { f ->
               try {
                   val contentRes = fileRepository.loadFileContent(f)
                   if (contentRes.isSuccess) {
                       val txt = contentRes.getOrThrow()
                       val newTxt = txt.replace(currentState.projectSearchQuery, replacement, true)
                       if (txt != newTxt) {
                           fileRepository.saveFileContent(getApplication(), f, newTxt)
                           openFiles.find { it.file.absolutePath == f.absolutePath }?.onContentLoaded(newTxt)
                           count++
                       }
                   }
               } catch(e: Exception) {
                   e.printStackTrace()
               }
            }
            searchInProject(currentState.projectSearchQuery)
            _uiState.update { it.copy(isLoading = false, userMessage = "已修改 $count 个文件") }
        }
    }

    fun updateWordWrap(b: Boolean) { settingsRepository.updateConfig(wordWrap = b); editorConfig = editorConfig.copy(wordWrap = b) }
    fun updateCodeCompletion(b: Boolean) { editorConfig = editorConfig.copy(codeCompletion = b) }
    fun updateShowIndentLines(b: Boolean) { settingsRepository.updateConfig(showIndentLines = b); editorConfig = editorConfig.copy(showIndentLines = b) }
    fun updateShowInvisibles(b: Boolean) { settingsRepository.updateConfig(showInvisibles = b); editorConfig = editorConfig.copy(showInvisibles = b) }
    fun updateFontPath(p: String) { settingsRepository.updateConfig(fontPath = p); editorConfig = editorConfig.copy(fontPath = p) }
    fun updateCustomSymbols(s: String) { settingsRepository.updateConfig(customSymbols = s); editorConfig = editorConfig.copy(customSymbols = s) }

    fun showDialog(d: ActiveDialog) = _uiState.update { it.copy(activeDialog = d) }
    fun dismissDialog() = _uiState.update { it.copy(activeDialog = null) }
    fun showPanel(p: ActivePanel) = _uiState.update { it.copy(activePanel = p) }
    
    fun closePanel() = _uiState.update { it.copy(activePanel = null) }
    fun clearUserMessage() = _uiState.update { it.copy(userMessage = null) }
    
    fun loadInitialFile(path: String) {
        _uiState.update { it.copy(isLoading = true) }
        viewModelScope.launch {
            val file = File(path)
            if (file.exists() || path.startsWith("/storage")) {
                projectSession.switchProject(file.name, { closeAllFiles() }, { openFile(it) })
            }
            _uiState.update { it.copy(isLoading = false) }
        }
    }
    
    fun addToRecent(path: String) = viewModelScope.launch { projectSession.addToRecent(path) }
    fun removeRecentProject(path: String) = projectSession.removeRecentProject(path)
    
    fun handleJumpToError(fileName: String, line: Int) {
        val rootPath = currentProjectPath.value ?: return
        val rootFile = File(rootPath)
        val targetFile = rootFile.walk().find { it.name == fileName }
        if (targetFile != null) {
            openFile(targetFile)
            viewModelScope.launch {
                delay(100) 
                jumpToLine(line.toString())
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        autoSaveHelper.stop()
    }

    fun startPackScript() {
        onPackRequested?.invoke()
    }

    fun backupProjectAsZip(context: Context, destUri: Uri) {
        val path = currentProjectPath.value ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, userMessage = "正在打包备份为 ZIP...") }
            try {
                ZipUtils.zipProject(context, path, destUri)
                _uiState.update { it.copy(isLoading = false, userMessage = "ZIP 备份成功！") }
            } catch (e: Exception) {
                _uiState.update { it.copy(isLoading = false, userMessage = "备份失败: ${e.message}") }
            }
        }
    }

    fun backupProjectAsMarkdown(context: Context, destUri: Uri) {
        val path = currentProjectPath.value ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, userMessage = "正在备份为 Markdown...") }
            try {
                SourcePacker.packToStream(
                    ctx = context,
                    projectPath = path,
                    destUri = destUri,
                    useNativeIO = true, 
                    smartConcurrency = true, 
                    maxThreads = 8,
                    removeComments = packRemoveComments,
                    cb = object : SourcePacker.ProgressCallback {
                        override fun onProgress(currentFile: String) {
                            _uiState.update { it.copy(userMessage = currentFile) }
                        }
                    }
                )
                _uiState.update { it.copy(isLoading = false, userMessage = "Markdown 备份成功！") }
            } catch (e: Exception) {
                _uiState.update { it.copy(isLoading = false, userMessage = "备份失败: ${e.message}") }
            }
        }
    }

    fun executePackScript(context: Context, destUri: android.net.Uri) {
        val path = currentProjectPath.value ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, userMessage = "正在打包源码...") }
            try {
                SourcePacker.packToStream(
                    ctx = context,
                    projectPath = path,
                    destUri = destUri,
                    useNativeIO = true,
                    smartConcurrency = true,
                    maxThreads = 8,
                    removeComments = packRemoveComments,
                    cb = object : SourcePacker.ProgressCallback {
                        override fun onProgress(currentFile: String) {}
                    }
                )
                _uiState.update { it.copy(isLoading = false, userMessage = "源码打包成功！") }
            } catch (e: Exception) {
                _uiState.update { it.copy(isLoading = false, userMessage = "打包失败: ${e.message}") }
            }
        }
    }

    fun executePackScriptToDir(context: Context, dirUri: android.net.Uri) {
        val dir = DocumentFile.fromTreeUri(context, dirUri) ?: return
        val fileName = "${currentProjectName.value}_source.md"
        dir.findFile(fileName)?.delete()
        val file = dir.createFile("text/markdown", fileName) ?: return
        executePackScript(context, file.uri)
    }

    fun executePackScriptToProjectRoot(context: Context) {
        val path = currentProjectPath.value ?: return
        val fileName = "${currentProjectName.value}_source.md"
        val outPath = "$path/$fileName"
        
        viewModelScope.launch(Dispatchers.IO) {
            _uiState.update { it.copy(isLoading = true, userMessage = "正在打包源码到根目录...") }
            try {
                val tempFile = File(context.cacheDir, fileName)
                SourcePacker.packToStream(
                    ctx = context,
                    projectPath = path,
                    destUri = android.net.Uri.fromFile(tempFile),
                    useNativeIO = true,
                    smartConcurrency = true,
                    maxThreads = 8,
                    removeComments = packRemoveComments,
                    cb = object : SourcePacker.ProgressCallback { override fun onProgress(c: String) {} }
                )
                
                val content = tempFile.readText()
                if (outPath.contains("/Android/data/")) {
                    qfun.script.ide.core.utils.QFunBridgeClient.writeFile(outPath, content)
                } else {
                    File(outPath).writeText(content)
                }
                tempFile.delete()
                
                _uiState.update { it.copy(isLoading = false, userMessage = "已打包至项目根目录！") }
            } catch (e: Exception) {
                _uiState.update { it.copy(isLoading = false, userMessage = "打包失败: ${e.message}") }
            }
        }
    }
}