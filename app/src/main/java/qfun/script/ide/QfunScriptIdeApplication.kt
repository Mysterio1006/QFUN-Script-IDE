package qfun.script.ide

import android.app.Application
import android.util.Log
import qfun.script.ide.core.di.AppContainer
import qfun.script.ide.core.engine.QEngine
import qfun.script.ide.core.manager.TextMateManager
import qfun.script.ide.core.utils.LogCatcher
import java.io.File
import java.io.FileWriter
import java.io.PrintWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class QfunScriptIdeApplication : Application() {
    
    lateinit var container: AppContainer

    override fun onCreate() {
        super.onCreate()
        
        QEngine.init(this)
        
        container = AppContainer(this)
        TextMateManager.initialize(this)
        
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            try {
                // 确保输出到外部存储的 log 目录中
                val logDir = File("/storage/emulated/0/log/crash_fatal")
                if (!logDir.exists()) logDir.mkdirs()
                
                val time = SimpleDateFormat("yyyy-MM-dd_HH-mm-ss", Locale.getDefault()).format(Date())
                val logFile = File(logDir, "CRASH_$time.txt")
                
                val writer = PrintWriter(FileWriter(logFile))
                writer.println("==============================================")
                writer.println("FATAL CRASH LOG - Qfun Script IDE")
                writer.println("Time: $time")
                writer.println("Thread: ${thread.name}")
                writer.println("==============================================\n")
                
                throwable.printStackTrace(writer)
                
                writer.flush()
                writer.close()
                
                // 同时输出到标准 Logcat 以防万一
                Log.e("FATAL_CRASH", "App Crashed!", throwable)
            } catch (e: Exception) {
                // 忽略自身异常，确保能够执行到退出代码
            } finally {
                // 杀死进程
                android.os.Process.killProcess(android.os.Process.myPid())
                System.exit(1)
            }
        }
    }
}