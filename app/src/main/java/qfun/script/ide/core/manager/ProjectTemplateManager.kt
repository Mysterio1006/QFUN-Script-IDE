package qfun.script.ide.core.manager

import android.content.Context
import qfun.script.ide.core.utils.QFunBridgeClient
import qfun.script.ide.core.utils.WorkspaceManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

object ProjectTemplateManager {

    suspend fun createProject(
        context: Context,
        config: ProjectConfig,
        onResult: (Boolean, String) -> Unit
    ) = withContext(Dispatchers.IO) {
        
        val workspace = WorkspaceManager.getWorkspacePath(context)
        
        // 更改为使用名字作为文件夹名称
        val safeName = config.name.replace(Regex("[\\\\/:*?\"<>|]"), "_").ifBlank { "未命名脚本" }
        val projectDir = File(workspace, safeName)
        val isProtected = workspace.contains("/Android/data/")

        try {
            // 生成模板内容
            val infoContent = """
                id=${config.id}
                pluginName=${config.name}
                author=${config.author}
                versionCode=${config.version}
            """.trimIndent()

            val descContent = config.description

            val mainContent = """
                import android.content.Context;
                import java.util.List;
                import java.util.Map;
                
                public void onMsg(Object msgData) {
                    String msg = msgData.msg;
                    if (msg.equals("测试")) {
                        sendMsg(msgData.peerUin, "脚本正常运行中！", msgData.type);
                    }
                }
                
                public void unLoadPlugin() {
                    log("插件已卸载");
                }
            """.trimIndent()

            if (isProtected) {
                // =============== 走伴生服务端（跨进程）创建 ===============
                
                // 1. 创建根目录和 config 目录
                QFunBridgeClient.createFile(projectDir.absolutePath, isDirectory = true)
                QFunBridgeClient.createFile(File(projectDir, "config").absolutePath, isDirectory = true)

                // 2. 写入文件
                QFunBridgeClient.writeFile(File(projectDir, "info.prop").absolutePath, infoContent)
                QFunBridgeClient.writeFile(File(projectDir, "desc.txt").absolutePath, descContent)
                QFunBridgeClient.writeFile(File(projectDir, "main.java").absolutePath, mainContent)

            } else {
                // =============== 走原生系统接口创建 (兜底) ===============
                if (projectDir.exists()) {
                    withContext(Dispatchers.Main) { onResult(false, "该ID的脚本文件夹已存在，请更换ID") }
                    return@withContext
                }
                
                projectDir.mkdirs()
                File(projectDir, "config").mkdirs() 
                File(projectDir, "info.prop").writeText(infoContent)
                File(projectDir, "desc.txt").writeText(descContent)
                File(projectDir, "main.java").writeText(mainContent)
            }

            // 成功回调
            withContext(Dispatchers.Main) { onResult(true, projectDir.absolutePath) }

        } catch (e: Exception) {
            withContext(Dispatchers.Main) { onResult(false, "创建失败: ${e.message}") }
        }
    }

    data class ProjectConfig(
        val name: String,
        val id: String,
        val author: String,
        val version: String,
        val description: String
    )
}