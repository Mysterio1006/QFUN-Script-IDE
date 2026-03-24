package qfun.script.ide.ui.projects

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import qfun.script.ide.core.model.ProjectItem
import qfun.script.ide.core.model.SortOrder
import qfun.script.ide.core.repository.ProjectRepository
import qfun.script.ide.core.utils.QFunBridgeClient
import qfun.script.ide.core.utils.WorkspaceManager
import qfun.script.ide.core.utils.ZipUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import java.io.File
import java.io.FileOutputStream

data class ProjectUiState(
    val projects: List<ProjectItem> = emptyList(),
    val pinnedProjects: Set<String> = emptySet(),
    val sortOrder: SortOrder = SortOrder.DATE_NEWEST, 
    val isLoading: Boolean = false,
    val searchQuery: String = "",
    val userMessage: String? = null
)

class ProjectViewModel(
    application: Application,
    private val projectRepository: ProjectRepository
) : AndroidViewModel(application) {

    private val _uiState = MutableStateFlow(ProjectUiState())
    val uiState = _uiState.asStateFlow()

    private val client = OkHttpClient()

    init { loadProjects() }

    fun loadProjects() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            try {
                val projects = projectRepository.getProjects(_uiState.value.sortOrder, _uiState.value.pinnedProjects)
                _uiState.update { it.copy(projects = projects, isLoading = false) }
                checkUpdatesInBg(projects)
            } catch (e: Exception) {
                _uiState.update { it.copy(userMessage = "加载失败: ${e.message}", isLoading = false, projects = emptyList()) }
            }
        }
    }

    private suspend fun checkUpdatesInBg(localProjects: List<ProjectItem>) = withContext(Dispatchers.IO) {
        try {
            val remoteMap = mutableMapOf<String, Pair<String, String>>() 
            
            val qfReq = Request.Builder().url("http://154.8.170.160:9999/api/store.php?action=get_uploads").build()
            client.newCall(qfReq).execute().use { res ->
                if (res.isSuccessful) {
                    val arr = JSONArray(res.body?.string() ?: "[]")
                    for (i in 0 until arr.length()) {
                        val obj = arr.getJSONObject(i)
                        if (obj.optString("status") == "approved") {
                            val id = obj.optString("id", "")
                            val ver = obj.optString("version", "")
                            val dl = obj.optString("download_url", "")
                            if (id.isNotEmpty()) remoteMap[id] = Pair(ver, dl.replace("\\/", "/"))
                        }
                    }
                }
            }
            val updatedProjects = localProjects.map { local ->
                val remote = remoteMap[local.id]
                if (remote != null && isNewerVersion(local.version, remote.first)) {
                    local.copy(hasUpdate = true, remoteVersion = remote.first, downloadUrl = remote.second)
                } else local
            }
            _uiState.update { it.copy(projects = updatedProjects) }
        } catch (e: Exception) {}
    }

    private fun isNewerVersion(local: String, remote: String): Boolean {
        return try {
            val lv = local.replace(Regex("[^0-9.]"), "").toDouble()
            val rv = remote.replace(Regex("[^0-9.]"), "").toDouble()
            rv > lv
        } catch (e: Exception) {
            remote.trim().compareTo(local.trim()) > 0
        }
    }

    fun togglePin(projectName: String) {
        val current = _uiState.value.pinnedProjects.toMutableSet()
        if (current.contains(projectName)) current.remove(projectName) else current.add(projectName)
        _uiState.update { it.copy(pinnedProjects = current) }
        loadProjects()
    }

    fun renameProject(oldName: String, newName: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            try {
                val workspace = WorkspaceManager.getWorkspacePath(getApplication())
                val oldPath = File(workspace, oldName).absolutePath
                val newPath = File(workspace, newName).absolutePath
                QFunBridgeClient.renameFile(oldPath, newPath)
                loadProjects()
            } catch (e: Exception) {
                _uiState.update { it.copy(isLoading = false, userMessage = "重命名失败") }
            }
        }
    }

    fun deleteProject(name: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            if (projectRepository.deleteProject(name)) {
                loadProjects()
                _uiState.update { it.copy(userMessage = "脚本已删除") }
            } else {
                _uiState.update { it.copy(isLoading = false, userMessage = "删除失败") }
            }
        }
    }
    
    // 【新增】导出所有工作区文件为 ZIP
    fun exportWorkspace(context: Context, destUri: Uri) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, userMessage = "正在打包并导出整个工作区...") }
            try {
                val workspace = WorkspaceManager.getWorkspacePath(context)
                ZipUtils.zipProject(context, workspace, destUri)
                _uiState.update { it.copy(isLoading = false, userMessage = "工作区导出成功！") }
            } catch (e: Exception) {
                _uiState.update { it.copy(isLoading = false, userMessage = "导出失败: ${e.message}") }
            }
        }
    }

    // 双格式导入引擎 (ZIP / Markdown)
    fun importProject(context: Context, uri: Uri) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, userMessage = "正在解析并导入，请稍候...") }
            try {
                val result = performImport(context, uri)
                if (result) {
                    _uiState.update { it.copy(userMessage = "导入成功") }
                    loadProjects()
                } else {
                    _uiState.update { it.copy(isLoading = false, userMessage = "导入失败") }
                }
            } catch (e: Exception) {
                _uiState.update { it.copy(isLoading = false, userMessage = "导入出错: ${e.message}") }
            }
        }
    }

    private suspend fun performImport(context: Context, uri: Uri): Boolean = withContext(Dispatchers.IO) {
        val contentResolver = context.contentResolver
        val mimeType = contentResolver.getType(uri)
        
        var fileName = "imported_project"
        if (uri.scheme == "content") {
            contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val index = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                    if (index != -1) fileName = cursor.getString(index)
                }
            }
        } else {
            fileName = uri.path?.let { File(it).name } ?: fileName
        }

        val isZip = fileName.endsWith(".zip", true) || mimeType?.contains("zip") == true
        val isMd = fileName.endsWith(".md", true) || mimeType?.contains("markdown") == true || fileName.endsWith(".txt", true)

        val tempFile = File(context.cacheDir, "import_temp_${System.currentTimeMillis()}")
        contentResolver.openInputStream(uri)?.use { input ->
            FileOutputStream(tempFile).use { output ->
                input.copyTo(output)
            }
        }
        
        val workspace = WorkspaceManager.getWorkspacePath(context)
        val isProtected = workspace.contains("/Android/data/")
        
        if (isZip) {
            val tempUnzipDir = File(context.cacheDir, "unzip_${System.currentTimeMillis()}")
            tempUnzipDir.mkdirs()
            ZipUtils.unzip(tempFile.inputStream(), tempUnzipDir)
            
            var sourceDirToCopy = tempUnzipDir
            val rootFiles = tempUnzipDir.listFiles()
            if (rootFiles != null && rootFiles.size == 1 && rootFiles[0].isDirectory) {
                sourceDirToCopy = rootFiles[0]
            }
            
            val projectName = sourceDirToCopy.name.replace(Regex("[\\\\/:*?\"<>|]"), "_")
            val finalDestPath = File(workspace, projectName).absolutePath
            
            if (isProtected) {
                QFunBridgeClient.createFile(finalDestPath, isDirectory = true)
                copyToBridgeRecursively(sourceDirToCopy, finalDestPath)
            } else {
                sourceDirToCopy.copyRecursively(File(finalDestPath), overwrite = true)
            }
            tempUnzipDir.deleteRecursively()
            tempFile.delete()
            return@withContext true
        } else if (isMd) {
            val content = tempFile.readText()
            tempFile.delete()
            return@withContext restoreFromMarkdown(content, workspace, isProtected)
        } else {
            tempFile.delete()
            throw Exception("不支持的文件格式，仅支持 .zip 压缩包或 .md 源码包")
        }
    }

    private suspend fun restoreFromMarkdown(mdContent: String, workspace: String, isProtected: Boolean): Boolean {
        val lines = mdContent.split("\n")
        var projectName = "RestoredProject_${System.currentTimeMillis()}"
        
        val projectLine = lines.find { it.startsWith("# Project: ") }
        if (projectLine != null) {
            projectName = projectLine.substringAfter("# Project: ").trim().replace(Regex("[\\\\/:*?\"<>|]"), "_")
        }
        
        val destDir = File(workspace, projectName).absolutePath
        if (isProtected) {
            QFunBridgeClient.createFile(destDir, isDirectory = true)
        } else {
            File(destDir).mkdirs()
        }
        
        var currentFilePath = ""
        var isInsideCodeBlock = false
        val currentFileContent = java.lang.StringBuilder()
        var parsingFiles = false
        
        for (line in lines) {
            if (line.trim() == "## File Contents") {
                parsingFiles = true
                continue
            }
            if (!parsingFiles) continue
            
            if (line.startsWith("## ") && !isInsideCodeBlock) {
                val possiblePath = line.substringAfter("## ").trim()
                if (possiblePath.isNotEmpty() && possiblePath != "Project Structure") {
                    currentFilePath = possiblePath
                    currentFileContent.clear()
                }
            } else if (line.startsWith("```")) {
                if (isInsideCodeBlock) {
                    if (currentFilePath.isNotEmpty()) {
                        val targetFile = File(destDir, currentFilePath).absolutePath
                        val contentToSave = currentFileContent.toString().removeSuffix("\n")
                        if (isProtected) {
                            QFunBridgeClient.createFile(targetFile, isDirectory = false)
                            QFunBridgeClient.writeFile(targetFile, contentToSave)
                        } else {
                            val f = File(targetFile)
                            f.parentFile?.mkdirs()
                            f.writeText(contentToSave)
                        }
                    }
                    isInsideCodeBlock = false
                    currentFilePath = ""
                } else {
                    if (currentFilePath.isNotEmpty()) {
                        isInsideCodeBlock = true
                    }
                }
            } else if (isInsideCodeBlock) {
                currentFileContent.append(line).append("\n")
            }
        }
        return true
    }

    private suspend fun copyToBridgeRecursively(sourceDir: File, bridgeDestPath: String) {
        sourceDir.listFiles()?.forEach { child ->
            val childDestPath = "$bridgeDestPath/${child.name}"
            if (child.isDirectory) {
                QFunBridgeClient.createFile(childDestPath, isDirectory = true)
                copyToBridgeRecursively(child, childDestPath)
            } else {
                try {
                    val content = child.readText()
                    QFunBridgeClient.writeFile(childDestPath, content)
                } catch (e: Exception) { e.printStackTrace() }
            }
        }
    }

    fun updateSearchQuery(query: String) { _uiState.update { it.copy(searchQuery = query) } }
    fun clearMessage() { _uiState.update { it.copy(userMessage = null) } }
}