package qfun.script.ide.core.engine

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

/**
 * 时间与日期处理引擎
 */
object QTimeEngine {
    // ThreadLocal 保证多线程下 SimpleDateFormat 的安全与复用性能
    private val formatters = object : ThreadLocal<MutableMap<String, SimpleDateFormat>>() {
        override fun initialValue() = mutableMapOf<String, SimpleDateFormat>()
    }

    private fun getFormatter(pattern: String): SimpleDateFormat {
        val map = formatters.get()!!
        return map.getOrPut(pattern) { SimpleDateFormat(pattern, Locale.getDefault()) }
    }

    /**
     * 格式化当前时间
     */
    fun now(pattern: String = "yyyy-MM-dd HH:mm:ss"): String {
        return getFormatter(pattern).format(Date())
    }

    /**
     * 格式化指定时间戳
     */
    fun format(timestampMillis: Long, pattern: String = "yyyy-MM-dd HH:mm:ss"): String {
        if (timestampMillis <= 0) return "未知时间"
        return getFormatter(pattern).format(Date(timestampMillis))
    }

    /**
     * 友好的时间显示 (例如：刚刚，3分钟前，昨天)
     */
    fun toFriendlyTime(timestampMillis: Long): String {
        if (timestampMillis <= 0) return "未知时间"
        val diff = abs(System.currentTimeMillis() - timestampMillis)
        
        return when {
            diff < 60_000L -> "刚刚"
            diff < 3600_000L -> "${diff / 60_000L} 分钟前"
            diff < 86400_000L -> "${diff / 3600_000L} 小时前"
            diff < 172800_000L -> "昨天 ${format(timestampMillis, "HH:mm")}"
            diff < 259200_000L -> "前天 ${format(timestampMillis, "HH:mm")}"
            diff < 31536000_000L -> format(timestampMillis, "MM-dd HH:mm")
            else -> format(timestampMillis, "yyyy-MM-dd")
        }
    }
}