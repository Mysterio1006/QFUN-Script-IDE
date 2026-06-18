package qfun.script.ide.core.repository

import android.content.Context
import qfun.script.ide.core.model.ProjectItem
import qfun.script.ide.core.model.SortOrder
import qfun.script.ide.core.utils.QFunBridgeClient
import qfun.script.ide.core.utils.WorkspaceManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Properties
import java.io.StringReader

class ProjectRepository(private val context: Context) {

    suspend fun getProjects(
        sortOrder: SortOrder, 
        pinnedProjects: Set<String>
    ): List<ProjectItem> = withContext(Dispatchers.IO) {
        
        val workspacePath = WorkspaceManager.getWorkspacePath(context)
        val isProtected = workspacePath.contains("/Android/data/")

        val projectItems = if (isProtected) {
            try {
                val nodes = QFunBridgeClient.listFiles(workspacePath)
                    .filter { it.isDirectory && it.file.name != "logs" && !it.file.name.startsWith(".") }
                
                nodes.map { node ->
                    async {
                        val path = node.file.absolutePath
                        val children = try { QFunBridgeClient.listFiles(path) } catch (e: Exception) { emptyList() }
                        
                        var id = ""
                        var version = "1.0"
                        var author = "未知"
                        var desc = "暂无简介"
                        
                        try {
                            val propContent = QFunBridgeClient.readFile("$path/info.prop")
                            val props = Properties()
                            props.load(StringReader(propContent))
                            id = props.getProperty("id", "")
                            version = props.getProperty("version", props.getProperty("versionCode", "1.0"))
                            author = props.getProperty("author", "未知")
                            desc = props.getProperty("description", "暂无简介")
                        } catch (e: Exception) {}

                        if (desc == "暂无简介") {
                            try {
                                val descContent = QFunBridgeClient.readFile("$path/desc.txt")
                                if (descContent.isNotBlank()) desc = descContent
                            } catch (e: Exception) {}
                        }

                        val size = if (node.size > 1024 * 10) node.size else children.sumOf { it.size }

                        val lastModified = maxOf(
                            node.lastModified, 
                            children.maxOfOrNull { it.lastModified } ?: 0L
                        )

                        ProjectItem(
                            name = node.file.name,
                            absolutePath = path,
                            lastModified = lastModified,
                            size = size,
                            id = id,
                            author = author,
                            version = version,
                            description = desc
                        )
                    }
                }.awaitAll()
            } catch (e: Exception) {
                emptyList()
            }
        } else {
            emptyList()
        }

        projectItems.sortedWith(
            compareByDescending<ProjectItem> { it.name in pinnedProjects }
                .then(
                    when (sortOrder) {
                        SortOrder.NAME_ASC -> compareBy { it.name.lowercase() }
                        SortOrder.NAME_DESC -> compareByDescending { it.name.lowercase() }
                        SortOrder.DATE_NEWEST -> compareByDescending { it.lastModified }
                        SortOrder.DATE_OLDEST -> compareBy { it.lastModified }
                    }
                )
        )
    }

    suspend fun deleteProject(projectName: String): Boolean = withContext(Dispatchers.IO) {
        try {
            val workspacePath = WorkspaceManager.getWorkspacePath(context)
            val targetFile = File(workspacePath, projectName)
            val targetPath = targetFile.absolutePath

            if (targetPath.contains("/Android/data/")) {
                QFunBridgeClient.deleteFile(targetPath)
            } else {
                if (targetFile.exists()) targetFile.deleteRecursively() else false
            }
        } catch (e: Exception) {
            false
        }
    }
}