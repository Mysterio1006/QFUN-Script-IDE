package qfun.script.ide.core.engine

import kotlinx.coroutines.*

/**
 * 线程与异步防抖引擎
 */
object QThreadEngine {

    /**
     * 防抖器 (Debounce)
     * 多次频繁调用时，只有最后一次调用并在等待指定时间后才会执行。
     * 非常适合：搜索框输入监听
     */
    fun <T> debounce(
        waitMs: Long = 300L,
        scope: CoroutineScope,
        destinationFunction: (T) -> Unit
    ): (T) -> Unit {
        var debounceJob: Job? = null
        return { param: T ->
            debounceJob?.cancel()
            debounceJob = scope.launch {
                delay(waitMs)
                destinationFunction(param)
            }
        }
    }

    /**
     * 节流器 (Throttle)
     * 在指定时间窗口内，不管触发多少次，只执行第一次。
     * 非常适合：防止按钮连续快速点击
     */
    fun <T> throttleFirst(
        skipMs: Long = 500L,
        scope: CoroutineScope,
        destinationFunction: (T) -> Unit
    ): (T) -> Unit {
        var throttleJob: Job? = null
        return { param: T ->
            if (throttleJob?.isCompleted != false) {
                throttleJob = scope.launch {
                    destinationFunction(param)
                    delay(skipMs)
                }
            }
        }
    }

    /**
     * 无参版防点击抖动扩展 (供普通 Compose onClick 直接使用)
     */
    fun throttleClick(
        skipMs: Long = 500L,
        action: () -> Unit
    ): () -> Unit {
        var lastTime = 0L
        return {
            val now = System.currentTimeMillis()
            if (now - lastTime >= skipMs) {
                lastTime = now
                action()
            }
        }
    }
}