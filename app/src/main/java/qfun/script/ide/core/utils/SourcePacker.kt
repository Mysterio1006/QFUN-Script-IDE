package qfun.script.ide.core.utils

import android.content.Context
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.withContext
import java.io.*
import java.util.concurrent.atomic.AtomicInteger

interface FastFile {
    val name: String
    val isDirectory: Boolean
    val length: Long
    fun listFiles(): List<FastFile>
    fun openStream(ctx: Context): InputStream
}

class JavaIoFile(val file: File) : FastFile {
    override val name: String get() = file.name
    override val isDirectory: Boolean get() = file.isDirectory
    override val length: Long get() = file.length()
    override fun listFiles() = file.listFiles()?.map { JavaIoFile(it) } ?: emptyList()
    override fun openStream(ctx: Context) = FileInputStream(file)
}

// 适配 QFun 保护目录的虚拟文件
class BridgeFastFile(private val path: String, private val isDir: Boolean) : FastFile {
    override val name: String = File(path).name
    override val isDirectory: Boolean = isDir
    override val length: Long = 0L
    override fun listFiles(): List<FastFile> = kotlinx.coroutines.runBlocking {
        QFunBridgeClient.listFiles(path).map { BridgeFastFile(it.file.absolutePath, it.isDirectory) }
    }
    override fun openStream(ctx: Context): InputStream = kotlinx.coroutines.runBlocking {
        ByteArrayInputStream(QFunBridgeClient.readFile(path).toByteArray(Charsets.UTF_8))
    }
}

object SourcePacker {
    private val IGNORE_DIRS = setOf(".git", ".svn", ".idea", ".vscode", ".gradle", "build", "target", "logs")
    private val BINARY_EXTS = setOf(
        ".zip", ".7z", ".rar", ".tar", ".gz", ".apk", ".jar", ".png", ".jpg", ".jpeg", ".webp", ".gif", ".ico", ".svg",
        ".so", ".dll", ".exe", ".class", ".dex", ".pdf", ".doc", ".docx", ".xls", ".xlsx", ".ppt", ".pptx",
        ".mp3", ".mp4", ".wav", ".ogg", ".db", ".sqlite", ".ttf", ".woff", ".eot", ".psd"
    )
    private const val MAX_FILE_SIZE = 1024 * 1024L 

    interface ProgressCallback {
        fun onProgress(currentFile: String)
    }

    suspend fun packToStream(
        ctx: Context,
        projectPath: String,
        destUri: Uri,
        useNativeIO: Boolean,
        smartConcurrency: Boolean,
        maxThreads: Int,
        removeComments: Boolean,
        cb: ProgressCallback
    ) = withContext(Dispatchers.IO) {
        val outputStream = ctx.contentResolver.openOutputStream(destUri, "w") ?: throw IOException("无法打开输出文件")
        val writer = BufferedWriter(OutputStreamWriter(outputStream))

        try {
            val isProtected = projectPath.contains("/Android/data/")
            val rootNode: FastFile = if (isProtected) {
                BridgeFastFile(projectPath, true)
            } else {
                JavaIoFile(File(projectPath))
            }

            writer.write("# Project: ${rootNode.name}\n\n")
            cb.onProgress("生成目录树...")
            writer.write("## Project Structure\n\n```text\n")
            val treeBuilder = StringBuilder()
            generateTreeString(rootNode, "", treeBuilder)
            writer.write(treeBuilder.toString())
            writer.write("```\n\n## File Contents\n\n")

            val allFiles = mutableListOf<Pair<String, FastFile>>()
            collectFiles(rootNode, "", allFiles)

            val total = allFiles.size
            val counter = AtomicInteger(0)
            val concurrency = if (smartConcurrency) (Runtime.getRuntime().availableProcessors() * 2).coerceIn(4, 16) else maxThreads

            @OptIn(ExperimentalCoroutinesApi::class)
            allFiles.asFlow().flatMapMerge(concurrency) { (relativePath, file) ->
                flow {
                    val content = processSingleFile(ctx, file, removeComments)
                    emit(Pair(relativePath, content))
                    val c = counter.incrementAndGet()
                    if (c % 5 == 0 || c == total) cb.onProgress("正在打包: $relativePath ($c/$total)")
                }.flowOn(Dispatchers.Default)
            }.collect { (path, content) ->
                writer.write("## $path\n```${path.substringAfterLast('.', "")}\n")
                writer.write(content)
                writer.write("\n```\n\n")
            }
        } finally {
            try { writer.flush(); writer.close(); outputStream.close() } catch (_: Exception) {}
        }
    }

    private fun collectFiles(node: FastFile, relativePath: String, list: MutableList<Pair<String, FastFile>>) {
        if (node.isDirectory) {
            if (node.name in IGNORE_DIRS && relativePath.isNotEmpty()) return
            val children = node.listFiles().sortedWith(compareBy({ !it.isDirectory }, { it.name }))
            for (child in children) {
                val childPath = if (relativePath.isEmpty()) child.name else "$relativePath/${child.name}"
                collectFiles(child, childPath, list)
            }
        } else {
            val isBinExt = BINARY_EXTS.any { node.name.endsWith(it, ignoreCase = true) }
            if (!isBinExt && node.length <= MAX_FILE_SIZE) {
                list.add(relativePath to node)
            }
        }
    }

    private fun processSingleFile(ctx: Context, node: FastFile, removeComments: Boolean): String {
        return try {
            val content = node.openStream(ctx).bufferedReader().use { it.readText() }
            if (removeComments) {
                val ext = node.name.substringAfterLast('.', "").lowercase()
                if (ext in listOf("java", "bsh", "js", "kt", "c", "cpp")) {
                    val noBlock = content.replace(Regex("/\\*[\\s\\S]*?\\*/"), "")
                    noBlock.replace(Regex("(?<!:)//.*"), "")
                } else if (ext in listOf("xml", "html")) {
                    content.replace(Regex("<!--[\\s\\S]*?-->"), "")
                } else content
            } else content
        } catch (e: Exception) {
            "[读取错误: ${e.message}]"
        }
    }

    private fun generateTreeString(node: FastFile, prefix: String, sb: StringBuilder) {
        if (prefix.isEmpty()) sb.append("📦 ${node.name}\n")
        if (node.isDirectory && (node.name !in IGNORE_DIRS || prefix.isEmpty())) {
            val children = node.listFiles().sortedWith(compareBy({ !it.isDirectory }, { it.name }))
            for (child in children) {
                if (child.isDirectory && child.name in IGNORE_DIRS) continue
                val icon = if (child.isDirectory) " 📂 " else " 📄 "
                sb.append(prefix).append(icon).append(child.name).append("\n")
                if (child.isDirectory) generateTreeString(child, "$prefix  ", sb)
            }
        }
    }
}