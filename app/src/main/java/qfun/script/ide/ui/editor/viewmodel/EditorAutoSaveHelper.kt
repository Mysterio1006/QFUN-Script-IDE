package qfun.script.ide.ui.editor.viewmodel

import qfun.script.ide.core.manager.PreferenceManager
import kotlinx.coroutines.*

/**
 * 负责管理编辑器的自动备份任务
 */
class EditorAutoSaveHelper(
    private val preferenceManager: PreferenceManager,
    private val onSaveRequested: suspend () -> Unit
) {
    private var autoBackupJob: Job? = null
    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())

    fun start() {
        stop()
        autoBackupJob = scope.launch {
            while (isActive) {
                val intervalMinutes = preferenceManager.getAutoBackupInterval()
                delay(intervalMinutes * 60 * 1000L) // 分钟转毫秒
                onSaveRequested()
            }
        }
    }

    fun stop() {
        autoBackupJob?.cancel()
    }
}