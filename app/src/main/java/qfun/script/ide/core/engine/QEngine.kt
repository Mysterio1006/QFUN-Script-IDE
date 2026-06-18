package qfun.script.ide.core.engine

import android.app.Application

/**
 * QFun 全局工具引擎门面
 *
 * 用法：
 *   QEngine.init(this)          // Application.onCreate() 中调用一次
 *   QEngine.text.md5("hello")
 *   QEngine.time.now()
 *   QEngine.system.vibrate()
 *   QEngine.thread.throttleClick { ... }
 *   QEngine.file.formatSize(1024L)
 */
object QEngine {
    @Volatile private var _app: Application? = null

    /** 全局 ApplicationContext，仅在 init() 后可用 */
    val app: Application
        get() = _app ?: throw IllegalStateException(
            "QEngine 未初始化！请在 Application.onCreate() 中调用 QEngine.init(this)"
        )

    /** 是否已完成初始化 */
    val isInitialized: Boolean get() = _app != null

    /**
     * 线程安全的引擎初始化，重复调用无副作用
     */
    fun init(application: Application) {
        if (_app == null) {
            synchronized(this) {
                if (_app == null) {
                    // 持有 ApplicationContext，而非 Activity Context，避免内存泄漏
                    _app = application.applicationContext as Application
                }
            }
        }
    }

    // ── 子引擎（懒加载单例，直接引用 object，零开销）──────────────
    val text   get() = QTextEngine
    val time   get() = QTimeEngine
    val system get() = QSystemEngine
    val thread get() = QThreadEngine
    val file   get() = QFileEngine
}