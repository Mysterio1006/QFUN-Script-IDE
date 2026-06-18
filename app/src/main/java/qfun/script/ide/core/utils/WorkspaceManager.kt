package qfun.script.ide.core.utils

import android.content.Context
import qfun.script.ide.core.manager.PreferenceManager
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

object WorkspaceManager {
    
    suspend fun getWorkspacePath(context: Context): String {
        return try {
            val prefManager = PreferenceManager(context)
            val selectedAccount = prefManager.getSelectedAccount()
            val baseDir = "/storage/emulated/0/Android/data/com.tencent.mobileqq/QFun"
            
            // 如果用户主动选择了账号并且 QFun 桥接可用，优先定向到选择的账号
            if (selectedAccount != null) {
                val accPath = "$baseDir/$selectedAccount/plugin/"
                if (java.io.File(accPath).exists() || QFunBridgeClient.ping()) { 
                     return accPath
                }
            }
            
            // 没有选择时，退回到默认抓取最晚修改的那一个
            val path = QFunBridgeClient.getWorkspacePath()
            if (path.isNotBlank()) path else "$baseDir/未连接/plugin/"
        } catch (e: Exception) {
            "/storage/emulated/0/Android/data/com.tencent.mobileqq/QFun/未连接/plugin/"
        }
    }

    fun getWorkspacePathFlow(context: Context): Flow<String> = flow {
        emit(getWorkspacePath(context))
    }

    fun getDefaultPath(context: Context): String {
        return context.getExternalFilesDir(null)?.absolutePath ?: context.filesDir.absolutePath
    }
}