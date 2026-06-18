package qfun.script.ide.core.engine

import android.webkit.MimeTypeMap
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException

/**
 * 文件操作工具引擎
 * 提供常用的文件读写、路径处理与格式化工具方法
 */
object QFileEngine {

    // ── 读写 ─────────────────────────────────────────────────────

    /**
     * 安全读取文本文件，失败返回 Result.failure
     */
    fun readText(file: File, charset: java.nio.charset.Charset = Charsets.UTF_8): Result<String> =
        runCatching { file.readText(charset) }

    /**
     * 安全写入文本文件，自动创建父目录
     */
    fun writeText(file: File, content: String, charset: java.nio.charset.Charset = Charsets.UTF_8): Result<Unit> =
        runCatching {
            file.parentFile?.mkdirs()
            file.writeText(content, charset)
        }

    /**
     * 追加文本到文件末尾
     */
    fun appendText(file: File, content: String): Result<Unit> =
        runCatching {
            file.parentFile?.mkdirs()
            file.appendText(content)
        }

    // ── 目录操作 ─────────────────────────────────────────────────

    /**
     * 确保目录存在，不存在则递归创建，返回创建是否成功
     */
    fun ensureDir(dir: File): Boolean = dir.exists() || dir.mkdirs()

    /**
     * 递归删除目录或文件，返回是否成功
     */
    fun deleteRecursively(target: File): Boolean = target.deleteRecursively()

    /**
     * 复制文件到目标路径，目标目录不存在时自动创建
     */
    fun copyFile(src: File, dest: File): Result<Unit> = runCatching {
        dest.parentFile?.mkdirs()
        FileInputStream(src).use { input ->
            FileOutputStream(dest).use { output ->
                input.copyTo(output)
            }
        }
    }

    /**
     * 递归复制目录到目标目录
     */
    fun copyDir(src: File, dest: File): Result<Unit> = runCatching {
        if (!src.isDirectory) throw IOException("源路径不是目录: ${src.absolutePath}")
        src.copyRecursively(dest, overwrite = true)
    }

    // ── 路径与名称 ───────────────────────────────────────────────

    /**
     * 获取文件扩展名（不含点，小写）
     */
    fun extension(file: File): String = file.extension.lowercase()

    /**
     * 去掉扩展名的文件名
     */
    fun nameWithoutExtension(file: File): String = file.nameWithoutExtension

    /**
     * 获取文件的 MIME 类型，未知类型返回 "application/octet-stream"
     */
    fun mimeType(file: File): String =
        MimeTypeMap.getSingleton()
            .getMimeTypeFromExtension(extension(file))
            ?: "application/octet-stream"

    /**
     * 对文件名进行安全处理，去除不合法字符
     */
    fun sanitizeFileName(name: String): String =
        name.replace(Regex("""[\\/:*?"<>|]"""), "_").trim()

    // ── 大小与格式化 ─────────────────────────────────────────────

    /**
     * 将字节数格式化为人类可读字符串（B / KB / MB / GB）
     */
    fun formatSize(bytes: Long): String = when {
        bytes < 1024L           -> "$bytes B"
        bytes < 1024L * 1024    -> String.format("%.1f KB", bytes / 1024.0)
        bytes < 1024L * 1024 * 1024 -> String.format("%.2f MB", bytes / (1024.0 * 1024))
        else                    -> String.format("%.2f GB", bytes / (1024.0 * 1024 * 1024))
    }

    /**
     * 递归统计目录或文件的总字节大小
     */
    fun sizeOf(file: File): Long =
        if (file.isDirectory) file.walkTopDown().filter { it.isFile }.sumOf { it.length() }
        else file.length()

    // ── 文件收集 ─────────────────────────────────────────────────

    /**
     * 在给定目录下递归收集所有指定扩展名的文件（忽略 .git / build / logs 目录）
     */
    fun collectByExtension(
        root: File,
        extensions: Set<String>,
        ignoreDirs: Set<String> = setOf(".git", "build", "logs", ".gradle")
    ): List<File> =
        root.walkTopDown()
            .onEnter { it.name !in ignoreDirs }
            .filter { it.isFile && it.extension.lowercase() in extensions }
            .toList()
}
