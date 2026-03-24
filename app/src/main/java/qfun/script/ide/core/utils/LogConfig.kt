package qfun.script.ide.core.utils

import android.content.Context
import android.util.Log
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.io.File
import java.text.SimpleDateFormat
import java.util.*
import java.util.concurrent.Executors

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "qfun_ide_log_config")

data class LogConfigState(
    val isLogEnabled: Boolean = true,
    val logFilePath: String = "",
    val isLoaded: Boolean = false
)

class LogConfigRepository(private val context: Context) {
    private object PreferencesKeys {
        val LOG_ENABLED = booleanPreferencesKey("log_enabled")
        val LOG_FILE_PATH = stringPreferencesKey("log_file_path")
    }

    // 默认路径改为外部存储的 log 文件夹
    private val defaultLogPath = "/storage/emulated/0/log/"

    val logConfigFlow: Flow<LogConfigState> = context.dataStore.data
        .map { preferences ->
            val savedPath = preferences[PreferencesKeys.LOG_FILE_PATH]
            val finalPath = if (savedPath.isNullOrEmpty()) defaultLogPath else savedPath

            LogConfigState(
                isLogEnabled = preferences[PreferencesKeys.LOG_ENABLED] ?: true,
                logFilePath = finalPath,
                isLoaded = true
            )
        }

    suspend fun saveLogConfig(isEnabled: Boolean, filePath: String) {
        context.dataStore.edit { preferences ->
            preferences[PreferencesKeys.LOG_ENABLED] = isEnabled
            if (filePath == defaultLogPath) {
                preferences.remove(PreferencesKeys.LOG_FILE_PATH)
            } else {
                preferences[PreferencesKeys.LOG_FILE_PATH] = filePath
            }
        }
    }

    suspend fun resetLogPath() {
        context.dataStore.edit { it.remove(PreferencesKeys.LOG_FILE_PATH) }
    }
}

object LogCatcher {
    private var logConfig: LogConfigState? = null
    @Volatile private var isInitialized = false

    private val fileWriteDispatcher = Executors.newSingleThreadExecutor().asCoroutineDispatcher()
    private val scope = CoroutineScope(SupervisorJob() + fileWriteDispatcher)

    fun updateConfig(config: LogConfigState) {
        logConfig = config
        isInitialized = true
    }

    fun d(tag: String, message: String) {
        if (shouldLog()) { Log.d(tag, message); writeToFile("DEBUG", tag, message) }
    }
    fun i(tag: String, message: String) {
        if (shouldLog()) { Log.i(tag, message); writeToFile("INFO", tag, message) }
    }
    fun w(tag: String, message: String) {
        if (shouldLog()) { Log.w(tag, message); writeToFile("WARN", tag, message) }
    }
    fun e(tag: String, message: String, exception: Exception? = null) {
        Log.e(tag, message, exception)
        if (shouldLog()) {
            val errorMsg = if (exception != null) "$message\nStacktrace: ${Log.getStackTraceString(exception)}" else message
            writeToFile("ERROR", tag, errorMsg)
        }
    }

    private fun shouldLog(): Boolean = isInitialized && logConfig?.isLogEnabled == true

    private fun writeToFile(level: String, tag: String, message: String) {
        val config = logConfig ?: return
        
        scope.launch {
            try {
                // 确保根目录存在
                val baseDir = File(config.logFilePath)
                if (!baseDir.exists()) baseDir.mkdirs()
                
                // 如果是 ERROR，存入 error 子文件夹
                val targetDir = if (level == "ERROR") {
                    File(baseDir, "error").also { if (!it.exists()) it.mkdirs() }
                } else {
                    baseDir
                }
                
                val dateStr = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
                val logFile = File(targetDir, "qfun_ide_$dateStr.log")
                
                val timeStr = SimpleDateFormat("HH:mm:ss.SSS", Locale.getDefault()).format(Date())
                val logEntry = "$timeStr $level/$tag: $message\n"
                
                logFile.appendText(logEntry)
            } catch (e: Exception) {
                Log.e("LogCatcher", "Failed to write log: ${e.message}")
            }
        }
    }
}