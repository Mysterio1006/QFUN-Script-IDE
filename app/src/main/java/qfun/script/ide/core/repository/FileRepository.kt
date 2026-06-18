package qfun.script.ide.core.repository

import android.content.Context
import qfun.script.ide.core.utils.QFunBridgeClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.charset.Charset

data class SearchResult(val file: File, val line: Int, val content: String)

class FileRepository {

    private fun isProtectedPath(path: String): Boolean {
        return path.contains("/Android/data/") || path.contains("/Android/obb/")
    }

    suspend fun loadFileContent(file: File): Result<String> = withContext(Dispatchers.IO) {
        val path = file.absolutePath

        if (isProtectedPath(path)) {
            return@withContext try {
                val content = QFunBridgeClient.readFile(path)
                Result.success(content)
            } catch (e: Exception) {
                Result.failure(Exception("读取文件失败: ${e.message}"))
            }
        }

        // 普通目录正常读取
        return@withContext try {
            if (!file.exists()) {
                return@withContext Result.failure(Exception("文件不存在: ${file.name}"))
            }
            if (file.isDirectory) {
                return@withContext Result.failure(Exception("目标是文件夹"))
            }
            val content = file.readText(Charset.defaultCharset())
            Result.success(content)
        } catch (e: Exception) {
            e.printStackTrace()
            Result.failure(Exception("读取错误: ${e.message}"))
        }
    }
    
    suspend fun saveFileContent(context: Context, file: File, content: String): Result<Unit> = withContext(Dispatchers.IO) {
        val path = file.absolutePath

        if (isProtectedPath(path)) {
            return@withContext try {
                val success = QFunBridgeClient.writeFile(path, content)
                if (success) Result.success(Unit) else Result.failure(Exception("伴生模块写入失败"))
            } catch (e: Exception) {
                Result.failure(Exception("网络/服务请求异常: ${e.message}"))
            }
        }

        return@withContext try {
            file.writeText(content)
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun createFile(parentPath: String, name: String, isFile: Boolean): Result<File> = withContext(Dispatchers.IO) {
        try {
            val newItem = File(parentPath, name)
            val targetPath = newItem.absolutePath
            
            if (isProtectedPath(targetPath)) {
                val success = QFunBridgeClient.createFile(targetPath, isDirectory = !isFile)
                if (success) {
                    return@withContext Result.success(newItem)
                } else {
                    return@withContext Result.failure(Exception("文件或文件夹已存在，或创建失败"))
                }
            }

            if (newItem.exists()) {
                return@withContext Result.failure(Exception("文件或文件夹已存在"))
            }

            val success = if (isFile) {
                newItem.parentFile?.mkdirs()
                newItem.createNewFile()
            } else {
                newItem.mkdirs()
            }

            if (success) {
                Result.success(newItem)
            } else {
                Result.failure(Exception("创建失败，请检查权限"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun searchInDirectory(root: File, query: String): Flow<SearchResult> {
        val path = root.absolutePath
        
        if (isProtectedPath(path)) {
            // 通过 HTTP 让伴生模块去搜索，然后把结果通过 Flow 发出来
            return flow {
                try {
                    val results = QFunBridgeClient.searchInDirectory(path, query)
                    results.forEach { emit(it) }
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }.flowOn(Dispatchers.IO)
        }

        return flow {
            if (!root.exists() || query.isBlank()) return@flow
            val supportedExtensions = setOf("java", "bsh", "xml", "json", "txt", "prop", "properties", "gradle", "kts", "md")
            
            root.walk().forEach { file ->
                if (file.isFile && file.extension.lowercase() in supportedExtensions) {
                    try {
                        file.useLines { lines ->
                            lines.forEachIndexed { index, line ->
                                if (line.contains(query, ignoreCase = true)) {
                                    emit(SearchResult(file, index + 1, line.trim()))
                                }
                            }
                        }
                    } catch (e: Exception) {  }
                }
            }
        }.flowOn(Dispatchers.IO)
    }
}
