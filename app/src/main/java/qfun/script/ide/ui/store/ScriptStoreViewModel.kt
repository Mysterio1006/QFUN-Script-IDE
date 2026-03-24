package qfun.script.ide.ui.store

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import qfun.script.ide.core.utils.QFunBridgeClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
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
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream

data class ScriptVersion(
    val version: String,
    val desc: String,
    val date: String,
    val downloads: Int,
    val downloadUrl: String
)

data class ScriptRepo(
    val name: String,
    val author: String,
    val totalDownloads: Int,
    val latestVersion: String,
    val latestDesc: String,
    val history: List<ScriptVersion>
)

data class StoreUiState(
    val isLoading: Boolean = true,
    val repos: List<ScriptRepo> = emptyList(),
    val error: String? = null,
    val refreshSeed: Long = 0L // 扰动种子
)

class ScriptStoreViewModel : ViewModel() {
    
    private val client = OkHttpClient.Builder().connectTimeout(10, TimeUnit.SECONDS).build()

    private val _uiState = MutableStateFlow(StoreUiState())
    val uiState = _uiState.asStateFlow()

    init { fetchScripts() }

    fun fetchScripts() {
        viewModelScope.launch(Dispatchers.IO) {
            _uiState.update { it.copy(isLoading = true, error = null) }
            try {
                val qfReq = Request.Builder().url("http://154.8.170.160:9999/api/store.php?action=get_uploads").header("User-Agent", "QFUN-Script-Agent").build()
                client.newCall(qfReq).execute().use { res ->
                    if (!res.isSuccessful) throw Exception("HTTP Error: ${res.code}")
                    val arr = JSONArray(res.body?.string() ?: "[]")
                    val rawList = mutableListOf<ScriptVersionItem>()
                    for (i in 0 until arr.length()) {
                        val obj = arr.getJSONObject(i)
                        if (obj.optString("status") == "approved") {
                            rawList.add(
                                ScriptVersionItem(
                                    name = cleanText(obj.optString("name")),
                                    author = cleanText(obj.optString("author")),
                                    version = cleanText(obj.optString("version")).let { if (!it.uppercase().startsWith("V")) "V$it" else it },
                                    desc = cleanText(obj.optString("description", "暂无介绍")),
                                    date = obj.optString("date"),
                                    downloads = obj.optInt("downloads", 0),
                                    url = obj.optString("download_url").replace("\\/", "/")
                                )
                            )
                        }
                    }
                    
                    val repoMap = rawList.groupBy { "${it.name}_${it.author}" }
                    val repos = repoMap.map { (_, versions) ->
                        val sortedVersions = versions.sortedByDescending { it.date } 
                        val latest = sortedVersions.first()
                        val totalDl = versions.sumOf { it.downloads }
                        
                        ScriptRepo(
                            name = latest.name,
                            author = latest.author,
                            totalDownloads = totalDl,
                            latestVersion = latest.version,
                            latestDesc = latest.desc,
                            history = sortedVersions.map { ScriptVersion(it.version, it.desc, it.date, it.downloads, it.url) }
                        )
                    }.sortedByDescending { it.totalDownloads }

                    _uiState.update { it.copy(isLoading = false, repos = repos, refreshSeed = System.currentTimeMillis()) }
                }
            } catch (e: Exception) {
                _uiState.update { it.copy(isLoading = false, error = "加载失败: ${e.message}") }
            }
        }
    }

    private fun cleanText(input: String?): String {
        if (input == null) return ""
        return input.replace(Regex("[\\ud83c\\udc00-\\ud83c\\udfff]|[\\ud83d\\udc00-\\ud83d\\udfff]|[\\u2600-\\u27ff]"), "")
    }

    private data class ScriptVersionItem(val name: String, val author: String, val version: String, val desc: String, val date: String, val downloads: Int, val url: String)

    suspend fun downloadMultipleScripts(
        context: Context,
        repos: List<ScriptRepo>,
        onProgress: (Int) -> Unit,
        onComplete: () -> Unit
    ) {
        withContext(Dispatchers.IO) {
            val completedCount = AtomicInteger(0)
            val deferreds = repos.mapNotNull { repo ->
                repo.history.firstOrNull()?.let { version ->
                    async {
                        try {
                            downloadAndInstallScriptSuspend(context, version, repo.name)
                        } catch (e: Exception) {
                            e.printStackTrace()
                        } finally {
                            val current = completedCount.incrementAndGet()
                            withContext(Dispatchers.Main) { onProgress(current) }
                        }
                    }
                }
            }
            deferreds.awaitAll()
            withContext(Dispatchers.Main) { onComplete() }
        }
    }

    suspend fun downloadAndInstallScript(context: Context, item: ScriptVersion, repoName: String, onResult: (Boolean, String) -> Unit) {
        withContext(Dispatchers.IO) {
            try {
                downloadAndInstallScriptSuspend(context, item, repoName)
                withContext(Dispatchers.Main) { onResult(true, "安装成功") }
            } catch (e: Exception) {
                e.printStackTrace()
                withContext(Dispatchers.Main) { onResult(false, "出错: ${e.message}") }
            }
        }
    }

    private suspend fun downloadAndInstallScriptSuspend(context: Context, item: ScriptVersion, repoName: String) {
        val baseDirStr = QFunBridgeClient.getWorkspacePath()
        val safeName = repoName.replace(Regex("[\\\\/:*?\"<>|]"), "_")
        val zipFilename = "temp_${System.currentTimeMillis()}_${(Math.random()*1000).toInt()}.zip"
        val tempZipFile = File(context.cacheDir, zipFilename)
        
        val request = Request.Builder().url(item.downloadUrl).header("User-Agent", "QFUN-Script-Agent").build()

        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw Exception("下载失败: HTTP ${response.code}")
            val inputStream = response.body?.byteStream() ?: throw Exception("空的数据流")
            val outputStream = FileOutputStream(tempZipFile)
            val buffer = ByteArray(4096)
            var len: Int
            while (inputStream.read(buffer).also { len = it } != -1) { outputStream.write(buffer, 0, len) }
            outputStream.flush()
            outputStream.close()
        }

        val tempUnzipDir = File(context.cacheDir, "unzip_${System.currentTimeMillis()}_${(Math.random()*1000).toInt()}")
        if (tempUnzipDir.exists()) tempUnzipDir.deleteRecursively()
        tempUnzipDir.mkdirs()

        ZipInputStream(tempZipFile.inputStream()).use { zis ->
            var entry: ZipEntry? = zis.nextEntry
            val buffer = ByteArray(1024)
            while (entry != null) {
                val newFile = File(tempUnzipDir, entry.name)
                if (!newFile.canonicalPath.startsWith(tempUnzipDir.canonicalPath)) {
                    zis.closeEntry()
                    entry = zis.nextEntry
                    continue
                }
                if (entry.isDirectory) {
                    newFile.mkdirs()
                } else {
                    newFile.parentFile?.mkdirs()
                    FileOutputStream(newFile).use { fos ->
                        var len: Int
                        while (zis.read(buffer).also { len = it } > 0) { fos.write(buffer, 0, len) }
                    }
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }
        tempZipFile.delete() 

        var sourceDirToCopy = tempUnzipDir
        val rootFiles = tempUnzipDir.listFiles()
        if (rootFiles != null && rootFiles.size == 1 && rootFiles[0].isDirectory) {
            sourceDirToCopy = rootFiles[0]
        }

        val finalDestPath = File(baseDirStr, safeName).absolutePath
        val isProtected = baseDirStr.contains("/Android/data/")

        if (isProtected) {
            QFunBridgeClient.createFile(finalDestPath, isDirectory = true)
            copyToBridgeRecursively(sourceDirToCopy, finalDestPath)
        } else {
            val finalDestFile = File(finalDestPath)
            sourceDirToCopy.copyRecursively(finalDestFile, overwrite = true)
        }

        tempUnzipDir.deleteRecursively() 
    }

    private suspend fun copyToBridgeRecursively(sourceDir: File, bridgeDestPath: String) {
        sourceDir.listFiles()?.forEach { child ->
            val childDestPath = "$bridgeDestPath/${child.name}"
            if (child.isDirectory) {
                QFunBridgeClient.createFile(childDestPath, isDirectory = true)
                copyToBridgeRecursively(child, childDestPath)
            } else {
                val content = child.readText() 
                QFunBridgeClient.writeFile(childDestPath, content)
            }
        }
    }
}