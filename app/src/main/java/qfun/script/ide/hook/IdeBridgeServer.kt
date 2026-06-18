package qfun.script.ide.hook

import android.content.Context
import fi.iki.elonen.NanoHTTPD
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

class IdeBridgeServer(private val context: Context) : NanoHTTPD("127.0.0.1", 10086) {

    // 递归获取文件/文件夹的真实大小和最新修改时间
    private fun getFileOrDirSizeAndModified(file: File): Pair<Long, Long> {
        if (!file.exists()) return Pair(0L, 0L)
        if (file.isFile) return Pair(file.length(), file.lastModified())
        
        var size = 0L
        var lastMod = file.lastModified()
        
        file.listFiles()?.forEach { child ->
            val (childSize, childMod) = getFileOrDirSizeAndModified(child)
            size += childSize
            if (childMod > lastMod) {
                lastMod = childMod
            }
        }
        return Pair(size, lastMod)
    }

    override fun serve(session: IHTTPSession): Response {
        val uri = session.uri
        val params = session.parms

        return try {
            when (uri) {
                "/ping" -> newFixedLengthResponse("pong")
                "/workspace" -> handleWorkspace()
                "/accounts" -> handleAccounts()
                "/list" -> handleList(params["path"])
                "/read" -> handleRead(params["path"])
                "/download" -> handleDownload(params["path"]) 
                "/download_b64" -> handleDownloadBase64(params["path"]) 
                "/write" -> handleWrite(session, params["path"])
                "/delete" -> handleDelete(params["path"])
                "/create" -> handleCreate(params["path"], params["isDirectory"].toBoolean())
                "/rename" -> handleRename(params["oldPath"], params["newPath"])
                "/search" -> handleSearch(params["path"], params["query"])
                else -> newFixedLengthResponse(Response.Status.NOT_FOUND, MIME_PLAINTEXT, "404 Not Found")
            }
        } catch (e: Exception) {
            newFixedLengthResponse(Response.Status.INTERNAL_ERROR, MIME_PLAINTEXT, e.message)
        }
    }

    private fun handleAccounts(): Response {
        val baseDir = File("/storage/emulated/0/Android/data/com.tencent.mobileqq/QFun/")
        val accounts = mutableListOf<String>()
        if (baseDir.exists() && baseDir.isDirectory) {
            baseDir.listFiles { file -> file.isDirectory && file.name.matches(Regex("\\d+")) }?.forEach {
                accounts.add(it.name)
            }
        }
        return newFixedLengthResponse(Response.Status.OK, "application/json", JSONArray(accounts).toString())
    }

    private fun handleSearch(path: String?, query: String?): Response {
        if (path.isNullOrBlank() || query.isNullOrBlank()) return errorResponse("Path or query is empty")
        val root = File(path)
        if (!root.exists() || !root.isDirectory) return errorResponse("Not a valid directory")

        val supportedExtensions = setOf("java", "bsh", "xml", "json", "txt", "prop", "properties", "gradle", "kts", "md")
        val results = JSONArray()

        try {
            root.walkTopDown().forEach { file ->
                if (file.isFile && file.extension.lowercase() in supportedExtensions) {
                    file.useLines { lines ->
                        lines.forEachIndexed { index, line ->
                            if (line.contains(query, ignoreCase = true)) {
                                val obj = JSONObject()
                                obj.put("path", file.absolutePath)
                                obj.put("line", index + 1)
                                obj.put("content", line.trim())
                                results.put(obj)
                            }
                        }
                    }
                }
            }
            return newFixedLengthResponse(Response.Status.OK, "application/json", results.toString())
        } catch (e: Exception) {
            return errorResponse("Search failed: ${e.message}")
        }
    }

    private fun handleWorkspace(): Response {
        val baseDir = File("/storage/emulated/0/Android/data/com.tencent.mobileqq/QFun/")
        var targetPluginDir = "/storage/emulated/0/Android/data/com.tencent.mobileqq/QFun/您的QQ号/plugin/"
        if (baseDir.exists() && baseDir.isDirectory) {
            val qqFolders = baseDir.listFiles { file -> file.isDirectory && file.name.matches(Regex("\\d+")) }
            if (!qqFolders.isNullOrEmpty()) {
                val targetQQ = qqFolders.maxByOrNull { it.lastModified() }
                targetPluginDir = File(targetQQ, "plugin").absolutePath
            }
        }
        return newFixedLengthResponse(Response.Status.OK, MIME_PLAINTEXT, targetPluginDir)
    }

    private fun handleList(path: String?): Response {
        if (path.isNullOrBlank()) return errorResponse("Path is empty")
        val dir = File(path)
        if (!dir.exists() || !dir.isDirectory) return errorResponse("Not a directory")

        val jsonArray = JSONArray()
        dir.listFiles()?.forEach { file ->
            val obj = JSONObject()
            obj.put("name", file.name)
            obj.put("isDirectory", file.isDirectory)
            obj.put("absolutePath", file.absolutePath)
            
            // 获取递归计算后的真实大小和修改时间
            val (size, lastMod) = getFileOrDirSizeAndModified(file)
            
            obj.put("lastModified", lastMod) 
            obj.put("size", size)               
            jsonArray.put(obj)
        }
        return newFixedLengthResponse(Response.Status.OK, "application/json", jsonArray.toString())
    }

    private fun handleRead(path: String?): Response {
        if (path.isNullOrBlank()) return errorResponse("Path is empty")
        val file = File(path)
        if (!file.exists()) return errorResponse("File not found")
        return newFixedLengthResponse(Response.Status.OK, MIME_PLAINTEXT, file.readText())
    }

    private fun handleDownload(path: String?): Response {
        if (path.isNullOrBlank()) return errorResponse("Path is empty")
        val file = File(path)
        if (!file.exists()) return errorResponse("File not found")
        return try {
            newFixedLengthResponse(Response.Status.OK, "application/octet-stream", file.inputStream(), file.length())
        } catch (e: Throwable) {
            errorResponse(e.message ?: "Failed to open stream")
        }
    }

    private fun handleDownloadBase64(path: String?): Response {
        if (path.isNullOrBlank()) return errorResponse("Path is empty")
        val file = File(path)
        if (!file.exists()) return errorResponse("File not found")
        if (!file.canRead()) return errorResponse("File cannot be read")
        return try {
            val bytes = file.readBytes() 
            val b64 = android.util.Base64.encodeToString(bytes, android.util.Base64.NO_WRAP)
            newFixedLengthResponse(Response.Status.OK, MIME_PLAINTEXT, b64)
        } catch (e: OutOfMemoryError) {
            errorResponse("File is too large to preview")
        } catch (e: Throwable) {
            errorResponse(e.message ?: "Failed to encode file")
        }
    }

    private fun handleWrite(session: IHTTPSession, path: String?): Response {
        if (path.isNullOrBlank()) return errorResponse("Path is empty")
        val map = HashMap<String, String>()
        session.parseBody(map)
        val content = map["postData"] ?: "" 
        val file = File(path)
        file.parentFile?.mkdirs()
        file.writeText(content)
        return newFixedLengthResponse(Response.Status.OK, MIME_PLAINTEXT, "Success")
    }

    private fun handleDelete(path: String?): Response {
        if (path.isNullOrBlank()) return errorResponse("Path is empty")
        val success = File(path).deleteRecursively()
        return if (success) newFixedLengthResponse("Success") else errorResponse("Delete failed")
    }

    private fun handleCreate(path: String?, isDirectory: Boolean): Response {
        if (path.isNullOrBlank()) return errorResponse("Path is empty")
        val file = File(path)
        val success = if (isDirectory) file.mkdirs() else {
            file.parentFile?.mkdirs()
            file.createNewFile()
        }
        return if (success) newFixedLengthResponse("Success") else errorResponse("Create failed")
    }

    private fun handleRename(oldPath: String?, newPath: String?): Response {
        if (oldPath.isNullOrBlank() || newPath.isNullOrBlank()) return errorResponse("Path is empty")
        val success = File(oldPath).renameTo(File(newPath))
        return if (success) newFixedLengthResponse("Success") else errorResponse("Rename failed")
    }

    private fun errorResponse(msg: String) = newFixedLengthResponse(Response.Status.BAD_REQUEST, MIME_PLAINTEXT, msg)
}