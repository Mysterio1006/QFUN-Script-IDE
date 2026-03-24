package qfun.script.ide.core.utils

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

object ZipUtils {
    
    // 用于导入时的解压
    fun unzip(inputStream: InputStream, targetDir: File) {
        if (!targetDir.exists()) targetDir.mkdirs()
        
        ZipInputStream(inputStream).use { zis ->
            var entry: ZipEntry? = zis.nextEntry
            while (entry != null) {
                val newFile = File(targetDir, entry.name)
                
                if (!newFile.canonicalPath.startsWith(targetDir.canonicalPath)) {
                     throw SecurityException("Zip Path Traversal Vulnerability detected")
                }

                if (entry.isDirectory) {
                    newFile.mkdirs()
                } else {
                    newFile.parentFile?.mkdirs()
                    FileOutputStream(newFile).use { fos ->
                        zis.copyTo(fos)
                    }
                }
                entry = zis.nextEntry
            }
        }
    }

    // 新增：用于将整个项目打包备份为 ZIP
    suspend fun zipProject(context: Context, projectPath: String, destUri: Uri) = withContext(Dispatchers.IO) {
        val isProtected = projectPath.contains("/Android/data/")
        context.contentResolver.openOutputStream(destUri)?.use { os ->
            ZipOutputStream(BufferedOutputStream(os)).use { zos ->
                if (isProtected) {
                    // 若在保护目录，需通过桥接递归读取
                    zipBridgeDirectory(projectPath, "", zos)
                } else {
                    // 常规目录直接通过 File API 打包
                    val rootFile = File(projectPath)
                    zipLocalDirectory(rootFile, rootFile.name, zos)
                }
            }
        } ?: throw Exception("无法打开目标文件的输出流")
    }

    private suspend fun zipBridgeDirectory(path: String, parentZipEntryPath: String, zos: ZipOutputStream) {
        val nodes = QFunBridgeClient.listFiles(path)
        for (node in nodes) {
            val entryName = if (parentZipEntryPath.isEmpty()) node.file.name else "$parentZipEntryPath/${node.file.name}"
            if (node.isDirectory) {
                val entry = ZipEntry("$entryName/")
                zos.putNextEntry(entry)
                zos.closeEntry()
                zipBridgeDirectory(node.file.absolutePath, entryName, zos)
            } else {
                val entry = ZipEntry(entryName)
                zos.putNextEntry(entry)
                val content = QFunBridgeClient.downloadFileBytes(node.file.absolutePath)
                zos.write(content)
                zos.closeEntry()
            }
        }
    }
    
    private fun zipLocalDirectory(fileToZip: File, fileName: String, zos: ZipOutputStream) {
        if (fileToZip.isHidden) return
        if (fileToZip.isDirectory) {
            if (fileName.endsWith("/")) {
                zos.putNextEntry(ZipEntry(fileName))
            } else {
                zos.putNextEntry(ZipEntry("$fileName/"))
            }
            zos.closeEntry()
            fileToZip.listFiles()?.forEach { child ->
                zipLocalDirectory(child, "$fileName/${child.name}", zos)
            }
            return
        }
        FileInputStream(fileToZip).use { fis ->
            val zipEntry = ZipEntry(fileName)
            zos.putNextEntry(zipEntry)
            val bytes = ByteArray(4096)
            var length: Int
            while (fis.read(bytes).also { length = it } >= 0) {
                zos.write(bytes, 0, length)
            }
        }
    }
}