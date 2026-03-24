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
import kotlinx.coroutines.withContext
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

    fun requestAIContext(onContextReady: (String, String) -> Unit) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            val contextStr = projectSession.getProjectContext(openFiles, activeFileIndex)
            val currentFileName = openFiles.getOrNull(activeFileIndex)?.file?.name ?: "Unknown"
            
            _uiState.update { it.copy(isLoading = false) }
            onContextReady(contextStr, currentFileName)
        }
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
    
    fun evaluateCode() {
        val projectPath = currentProjectPath.value ?: return
        
        viewModelScope.launch(Dispatchers.IO) {
            _uiState.update { it.copy(isLoading = true, userMessage = "正在深度扫描项目代码...") }

            val codeExts = setOf("java", "bsh", "kt", "js") // 只评测代码逻辑文件的结构
            var totalSizeBytes = 0L
            val contentBuilder = java.lang.StringBuilder()
            val isProtected = projectPath.contains("/Android/data/")

            // 递归遍历文件：计算总大小，并合并所有代码文件的内容
            suspend fun collectFiles(path: String) {
                if (isProtected) {
                    val nodes = try { qfun.script.ide.core.utils.QFunBridgeClient.listFiles(path) } catch (e: Exception) { emptyList() }
                    for (node in nodes) {
                        if (node.isDirectory && node.file.name !in setOf("logs", "build", ".git")) {
                            collectFiles(node.file.absolutePath)
                        } else if (!node.isDirectory) {
                            totalSizeBytes += node.size // 累加项目内所有真实文件的大小
                            if (node.file.extension.lowercase() in codeExts) {
                                val opened = openFiles.find { it.file.absolutePath == node.file.absolutePath }
                                if (opened != null) {
                                    contentBuilder.append(opened.getCurrentContent()).append("\n")
                                } else {
                                    val contentRes = fileRepository.loadFileContent(node.file)
                                    if (contentRes.isSuccess) {
                                        contentBuilder.append(contentRes.getOrThrow()).append("\n")
                                    }
                                }
                            }
                        }
                    }
                } else {
                    val root = File(path)
                    if (root.exists() && root.isDirectory) {
                        val allFiles = root.walkTopDown().onEnter { it.name !in setOf("logs", "build", ".git") }.filter { it.isFile }.toList()
                        for (file in allFiles) {
                            totalSizeBytes += file.length()
                            if (file.extension.lowercase() in codeExts) {
                                val opened = openFiles.find { it.file.absolutePath == file.absolutePath }
                                if (opened != null) {
                                    contentBuilder.append(opened.getCurrentContent()).append("\n")
                                } else {
                                    val contentRes = fileRepository.loadFileContent(file)
                                    if (contentRes.isSuccess) {
                                        contentBuilder.append(contentRes.getOrThrow()).append("\n")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            collectFiles(projectPath)
            
            val content = contentBuilder.toString()
            // 如果因为某些原因未能算出版权大小，以文本大小兜底
            if (totalSizeBytes == 0L) {
                totalSizeBytes = content.toByteArray(Charsets.UTF_8).size.toLong()
            }
            
            val sizeKb = totalSizeBytes / 1024.0
            val category = when {
                sizeKb <= 10 -> "微型"
                sizeKb <= 50 -> "小型"
                sizeKb <= 120 -> "中型"
                sizeKb <= 300 -> "大型"
                sizeKb <= 600 -> "超大型"
                else -> "巨型"
            }

            // 移除多行注释、单行注释和字符串，避免干扰结构分析
            val cleanContent = try {
                content.replace(Regex("""(?s)/\*.*?\*/"""), "")
                       .replace(Regex("""//.*"""), "")
                       .replace(Regex(""""(?:\\.|[^"\\])*""""), "\"\"")
            } catch (e: Exception) {
                content // 防止超大文件正则栈溢出兜底
            }

            val lines = cleanContent.lines()
            val loc = lines.size.coerceAtLeast(1)
            
            var deepNestingCount = 0
            var longLineCount = 0
            var currentIndent = 0
            
            for (line in lines) {
                val trimmed = line.trim()
                if (trimmed.length > 120) longLineCount++
                
                val openBraces = trimmed.count { it == '{' }
                val closeBraces = trimmed.count { it == '}' }
                currentIndent += openBraces
                currentIndent -= closeBraces
                if (currentIndent < 0) currentIndent = 0
                if (currentIndent > 4) deepNestingCount++
            }
            
            // 空 catch 块 (支持跨行) - 修复崩溃：使用字符集绕过转义解析异常
            val emptyCatchRegex = Regex("""catch\s*\([^)]*\)\s*[{]\s*[}]""")
            val emptyCatchCount = emptyCatchRegex.findAll(cleanContent).count()
            
            // 魔法数字检测 (查找三位数及以上的不在变量名中的数字)
            val magicNumberRegex = Regex("""\b\d{3,}\b""")
            val magicNumberCount = magicNumberRegex.findAll(cleanContent).count()
            
            // 暴躁老哥检测
            val badWords = listOf("fuck", "shit", "sb", "cnm", "nmsl", "nmb", "草", "妈的")
            val contentLower = content.lowercase()
            var badWordCount = 0
            badWords.forEach { word ->
                if (word.all { it in 'a'..'z' }) {
                    badWordCount += Regex("""\b$word\b""").findAll(contentLower).count()
                } else {
                    badWordCount += contentLower.split(word).size - 1
                }
            }
            
            // 计算扣分惩罚
            val penalty = (deepNestingCount * 3 + longLineCount * 1 + emptyCatchCount * 15 + magicNumberCount * 1 + badWordCount * 20).toDouble()
            // 根据全项目总行数进行缩放，规模越大容忍度越高
            val tolerance = maxOf(1.0, loc / 50.0) 
            
            var finalScore = (penalty / tolerance).toInt()
            finalScore = finalScore.coerceIn(0, 100)
            
            val comments = mutableListOf<String>()
            if (badWordCount > 0) comments.add("🤬 全局发现 $badWordCount 处暴躁词汇，开发者情绪极度不稳定！")
            if (deepNestingCount > loc * 0.05 && deepNestingCount > 3) comments.add("🌀 项目嵌套比俄罗斯套娃还深，满篇回调地狱！")
            if (longLineCount > loc * 0.05 && longLineCount > 5) comments.add("📏 超长代码行过多，简直是不把别人的显示器当屏幕。")
            if (emptyCatchCount > 0) comments.add("🙈 存在 $emptyCatchCount 处空 catch 块，完美掩盖所有异常，掩耳盗铃式编程！")
            if (magicNumberCount > loc * 0.05 && magicNumberCount > 10) comments.add("🔢 魔法数字满天飞，代码里的玄学常数过多。")
            
            if (comments.isEmpty()) {
                if (finalScore < 20) comments.add("✨ 整个项目的代码结构清爽，堪称艺术品！")
                else comments.add("👌 整体代码中规中矩，继续保持！")
            } else if (finalScore >= 80) {
                comments.add(0, "💩 绝世大屎山，建议直接推翻重构，不要尝试修复！")
            }

            withContext(Dispatchers.Main) {
                _uiState.update { 
                    it.copy(
                        isLoading = false,
                        userMessage = null, // 清除 Toast
                        evaluationResult = CodeEvaluationResult(category, sizeKb, finalScore, comments)
                    ) 
                }
            }
        }
    }

    fun dismissEvaluationDialog() {
        _uiState.update { it.copy(evaluationResult = null) }
    }
    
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

    // 新增：备份项目为 ZIP 文件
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

    fun executePackScript(context: Context, destUri: android.net.Uri) {
        val path = currentProjectPath.value ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, userMessage = "正在打包源码...") }
            try {
                SourcePacker.packToStream(
                    ctx = context,
                    projectPath = path,
                    destUri = destUri,
                    useNativeIO = prefManager.getPackUseNativeIO(),
                    smartConcurrency = prefManager.getPackSmartConcurrency(),
                    maxThreads = prefManager.getPackThreads(),
                    removeComments = prefManager.getPackRemoveComments(),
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
                    useNativeIO = prefManager.getPackUseNativeIO(),
                    smartConcurrency = prefManager.getPackSmartConcurrency(),
                    maxThreads = prefManager.getPackThreads(),
                    removeComments = prefManager.getPackRemoveComments(),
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