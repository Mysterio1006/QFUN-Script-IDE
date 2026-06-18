package qfun.script.ide.core.engine

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.widget.Toast

/**
 * 系统与设备交互引擎
 */
object QSystemEngine {

    /**
     * 复制文本到剪贴板，并自动吐司提示
     */
    fun copyToClipboard(text: String, toastMsg: String? = "已复制到剪贴板") {
        val clipboard = QEngine.app.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val clip = ClipData.newPlainText("QFunIDE", text)
        clipboard.setPrimaryClip(clip)
        toastMsg?.let { Toast.makeText(QEngine.app, it, Toast.LENGTH_SHORT).show() }
    }

    /**
     * 读取剪贴板文本
     */
    fun getClipboardText(): String {
        val clipboard = QEngine.app.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        if (clipboard.hasPrimaryClip() && (clipboard.primaryClip?.itemCount ?: 0) > 0) {
            return clipboard.primaryClip?.getItemAt(0)?.text?.toString() ?: ""
        }
        return ""
    }

    /**
     * 触发设备震动反馈 (用于编辑器重要操作的 Haptic 反馈)
     */
    @Suppress("DEPRECATION")
    fun vibrate(duration: Long = 30L) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vibratorManager = QEngine.app.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
                vibratorManager.defaultVibrator.vibrate(VibrationEffect.createOneShot(duration, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                val vibrator = QEngine.app.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    vibrator.vibrate(VibrationEffect.createOneShot(duration, VibrationEffect.DEFAULT_AMPLITUDE))
                } else {
                    vibrator.vibrate(duration)
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    /**
     * 安全地打开浏览器链接
     */
    fun openUrl(url: String, context: Context = QEngine.app) {
        try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (e: Exception) {
            Toast.makeText(QEngine.app, "无法打开链接", Toast.LENGTH_SHORT).show()
        }
    }
}