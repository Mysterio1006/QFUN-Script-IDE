package qfun.script.ide.core.utils

import android.content.Context
import qfun.script.ide.core.repository.SearchResult
import qfun.script.ide.files.FileNode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

object QFunBridgeClient {
    private const val BASE_URL = "http://127.0.0.1:10086"
    private val client = OkHttpClient.Builder()
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .build()

    private fun encode(s: String?): String {
        if (s == null) return ""
        return URLEncoder.encode(s, "UTF-8").replace("+", "%20")
    }

    suspend fun ping(): Boolean = withContext(Dispatchers.IO) {
        try {
            val req = Request.Builder().url("$BASE_URL/ping").build()
            client.newCall(req).execute().use { it.isSuccessful }
        } catch (e: Exception) { false }
    }

    suspend fun getWorkspacePath(): String = withContext(Dispatchers.IO) {
        try {
            val req = Request.Builder().url("$BASE_URL/workspace").build()
            client.newCall(req).execute().use { res ->
                if (!res.isSuccessful) throw Exception("获取路径失败: HTTP ${res.code}")
                val bodyStr = res.body?.string()
                if (bodyStr.isNullOrBlank()) "" else bodyStr
            }
        } catch (e: Exception) {
            ""
        }
    }

    suspend fun getAccounts(): List<String> = withContext(Dispatchers.IO) {
        val accountsSet = mutableSetOf<String>()
        
        try {
            val req = Request.Builder().url("$BASE_URL/accounts").build()
            client.newCall(req).execute().use { res ->
                if (res.isSuccessful) {
                    val bodyStr = res.body?.string()
                    if (!bodyStr.isNullOrBlank()) {
                        val jsonArray = JSONArray(bodyStr)
                        for (i in 0 until jsonArray.length()) {
                            accountsSet.add(jsonArray.getString(i))
                        }
                    }
                }
            }
        } catch (e: Exception) { 
        }

        val baseDirs = listOf(
            File("/storage/emulated/0/Android/data/com.tencent.mobileqq/QFun/"),
            File("/storage/emulated/0/Android/data/com.tencent.mobileqq/files/QFun/"),
            File("/storage/emulated/0/QFun/")
        )
        
        for (dir in baseDirs) {
            try {
                if (dir.exists() && dir.isDirectory) {
                    dir.listFiles { file -> file.isDirectory && file.name.matches(Regex("\\d+")) }?.forEach {
                        accountsSet.add(it.name)
                    }
                }
            } catch (e: Exception) { }
        }

        accountsSet.toList().sorted()
    }

    suspend fun listFiles(path: String?): List<FileNode> = withContext(Dispatchers.IO) {
        val req = Request.Builder().url("$BASE_URL/list?path=${encode(path)}").build()
        client.newCall(req).execute().use { res ->
            if (!res.isSuccessful) return@withContext emptyList()
            val bodyStr = res.body?.string()
            val safeJson = if (bodyStr.isNullOrBlank()) { "[" + "]" } else { bodyStr }
            val jsonArray = JSONArray(safeJson)
            val result = mutableListOf<FileNode>()
            for (i in 0 until jsonArray.length()) {
                val obj = jsonArray.getJSONObject(i)
                result.add(
                    FileNode(
                        file = File(obj.getString("absolutePath")),
                        isDirectory = obj.getBoolean("isDirectory"),
                        lastModified = obj.optLong("lastModified", 0L),
                        size = obj.optLong("size", 0L)
                    )
                )
            }
            result
        }
    }

    suspend fun readFile(path: String?): String = withContext(Dispatchers.IO) {
        val req = Request.Builder().url("$BASE_URL/read?path=${encode(path)}").build()
        client.newCall(req).execute().use { res ->
            if (!res.isSuccessful) throw Exception("读取失败: HTTP ${res.code}")
            val bodyStr = res.body?.string()
            if (bodyStr.isNullOrBlank()) "" else bodyStr
        }
    }

    // 新增：提取原始字节，用于 ZIP 无损备份保护目录内的文件
    suspend fun downloadFileBytes(path: String?): ByteArray = withContext(Dispatchers.IO) {
        val req = Request.Builder().url("$BASE_URL/download?path=${encode(path)}").build()
        client.newCall(req).execute().use { res ->
            if (!res.isSuccessful) throw Exception("读取失败: HTTP ${res.code}")
            res.body?.bytes() ?: ByteArray(0)
        }
    }

    suspend fun downloadFileToCache(path: String?, destFile: File): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val req = Request.Builder().url("$BASE_URL/download_b64?path=${encode(path)}").build()
            client.newCall(req).execute().use { res ->
                if (!res.isSuccessful) {
                    if (res.code == 404) return@withContext Result.failure(Exception("接口 404 未找到！模块未生效，请去设置【强行停止】QQ！"))
                    return@withContext Result.failure(Exception("HTTP 请求异常: ${res.code}"))
                }
                
                val bodyStr = res.body?.string()
                val b64 = if (bodyStr.isNullOrBlank()) "" else bodyStr
                
                if (b64.isBlank()) return@withContext Result.failure(Exception("Base64数据为空"))
                if (b64.startsWith("File") || b64.startsWith("Path")) return@withContext Result.failure(Exception("服务端拦截报错: $b64"))
                
                val bytes = android.util.Base64.decode(b64, android.util.Base64.DEFAULT)
                destFile.writeBytes(bytes)
                Result.success(Unit)
            }
        } catch (e: Exception) {
            e.printStackTrace()
            Result.failure(Exception("网络拉取崩溃: ${e.message}"))
        }
    }

    suspend fun writeFile(path: String?, content: String): Boolean = withContext(Dispatchers.IO) {
        val req = Request.Builder()
            .url("$BASE_URL/write?path=${encode(path)}")
            .post(content.toRequestBody())
            .build()
        client.newCall(req).execute().use { it.isSuccessful }
    }

    suspend fun deleteFile(path: String?): Boolean = withContext(Dispatchers.IO) {
        val req = Request.Builder().url("$BASE_URL/delete?path=${encode(path)}").build()
        client.newCall(req).execute().use { it.isSuccessful }
    }

    suspend fun createFile(path: String?, isDirectory: Boolean): Boolean = withContext(Dispatchers.IO) {
        val req = Request.Builder()
            .url("$BASE_URL/create?path=${encode(path)}&isDirectory=$isDirectory")
            .build()
        client.newCall(req).execute().use { it.isSuccessful }
    }

    suspend fun renameFile(oldPath: String?, newPath: String?): Boolean = withContext(Dispatchers.IO) {
        val req = Request.Builder()
            .url("$BASE_URL/rename?oldPath=${encode(oldPath)}&newPath=${encode(newPath)}")
            .build()
        client.newCall(req).execute().use { it.isSuccessful }
    }

    suspend fun searchInDirectory(path: String?, query: String?): List<SearchResult> = withContext(Dispatchers.IO) {
        val req = Request.Builder()
            .url("$BASE_URL/search?path=${encode(path)}&query=${encode(query)}")
            .build()
        
        client.newCall(req).execute().use { res ->
            if (!res.isSuccessful) return@withContext emptyList()
            val bodyStr = res.body?.string()
            val safeJson = if (bodyStr.isNullOrBlank()) { "[" + "]" } else { bodyStr }
            val jsonArray = JSONArray(safeJson)
            val results = mutableListOf<SearchResult>()
            for (i in 0 until jsonArray.length()) {
                val obj = jsonArray.getJSONObject(i)
                results.add(
                    SearchResult(
                        file = File(obj.getString("path")),
                        line = obj.getInt("line"),
                        content = obj.getString("content")
                    )
                )
            }
            results
        }
    }
}