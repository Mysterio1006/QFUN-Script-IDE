package qfun.script.ide.ui.editor.viewmodel

import android.content.Context
import qfun.script.ide.core.manager.PreferenceManager
import qfun.script.ide.core.repository.FileRepository
import qfun.script.ide.core.repository.ProjectRepository
import qfun.script.ide.core.utils.WorkspaceManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File

class ProjectSessionManager(
    private val context: Context,
    private val preferenceManager: PreferenceManager,
    private val projectRepository: ProjectRepository,
    private val fileRepository: FileRepository,
    private val scope: CoroutineScope 
) {
    private val _currentProjectPath = MutableStateFlow<String?>(null)
    val currentProjectPath = _currentProjectPath.asStateFlow()

    private val _currentProjectName = MutableStateFlow("")
    val currentProjectName = _currentProjectName.asStateFlow()

    private val _recentProjects = MutableStateFlow<List<String>>(emptyList())
    val recentProjects = _recentProjects.asStateFlow()
    
    private val _allProjects = MutableStateFlow<List<qfun.script.ide.core.model.ProjectItem>>(emptyList())
    val allProjects = _allProjects.asStateFlow()

    init {
        loadRecentProjects()
    }

    fun loadRecentProjects() {
        _recentProjects.value = preferenceManager.getRecentProjects()
    }

    fun loadAllProjects() {
        scope.launch {
            val projects = projectRepository.getProjects(qfun.script.ide.core.model.SortOrder.DATE_NEWEST, emptySet())
            _allProjects.value = projects
        }
    }

    suspend fun addToRecent(projectNameOrPath: String) {
        val pathToAdd = if (projectNameOrPath.startsWith("/")) {
            projectNameOrPath
        } else {
            val workspace = WorkspaceManager.getWorkspacePath(context)
            File(workspace, projectNameOrPath).absolutePath
        }
        preferenceManager.addRecentProject(pathToAdd)
        loadRecentProjects()
    }

    fun removeRecentProject(path: String) {
        preferenceManager.removeRecentProject(path)
        loadRecentProjects()
    }

    suspend fun openRecentProject(
        path: String,
        onCloseFiles: () -> Unit,
        onOpenFile: (File) -> Unit
    ) {
        if (path == _currentProjectPath.value) return
        onCloseFiles()
        loadInitialFile(path, onOpenFile)
        addToRecent(path)
    }

    suspend fun switchProject(
        projectName: String,
        onCloseFiles: () -> Unit,
        onOpenFile: (File) -> Unit
    ) {
        if (_currentProjectName.value == projectName) return
        onCloseFiles()
        val workspacePath = WorkspaceManager.getWorkspacePath(context)
        val newPath = File(workspacePath, projectName).absolutePath
        loadInitialFile(newPath, onOpenFile)
        addToRecent(newPath)
    }

    private fun loadInitialFile(projectPath: String, onOpenFile: (File) -> Unit) {
        val dir = File(projectPath)
        if (projectPath == _currentProjectPath.value) return

        _currentProjectPath.value = projectPath
        _currentProjectName.value = dir.name
        
        val candidates = listOf("main.java", "main.bsh", "desc.txt", "info.prop")
        scope.launch {
            for (name in candidates) {
                val file = File(projectPath, name)
                val result = fileRepository.loadFileContent(file)
                if (result.isSuccess) {
                    onOpenFile(file)
                    break
                }
            }
        }
    }
}