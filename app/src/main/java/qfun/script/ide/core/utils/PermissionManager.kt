package qfun.script.ide.core.utils

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat

object PermissionManager {

    // 检查是否有最高文件权限 (Android 11+)
    fun hasAllFilesAccess(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Environment.isExternalStorageManager()
        } else {
            true // 旧版本不需要这个权限
        }
    }

    // 检查是否有普通读写权限 (Android 10-)
    fun hasBasicStoragePermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            true // 新版本不看这个
        } else {
            val read = ContextCompat.checkSelfPermission(context, Manifest.permission.READ_EXTERNAL_STORAGE)
            val write = ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_EXTERNAL_STORAGE)
            read == PackageManager.PERMISSION_GRANTED && write == PackageManager.PERMISSION_GRANTED
        }
    }

    // 综合检查
    fun hasRequiredPermissions(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            hasAllFilesAccess()
        } else {
            hasBasicStoragePermission(context)
        }
    }

    // --- 修复：补回此方法，解决编译报错 ---
    fun isSystemPermissionRequiredForPath(context: Context, path: String): Boolean {
        // 对于 IDE 类应用，无论路径是什么，只要没有全部权限，就需要申请
        return !hasRequiredPermissions(context)
    }

    @Composable
    fun rememberPermissionRequest(
        onPermissionGranted: () -> Unit = {},
        onPermissionDenied: () -> Unit = {}
    ): PermissionRequestState {
        val context = LocalContext.current
        var showRationale by remember { mutableStateOf(false) }

        // 1. Android 11+ 的跳转设置回调
        val allFilesLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
            if (hasAllFilesAccess()) {
                onPermissionGranted()
            } else {
                onPermissionDenied()
            }
        }

        // 2. Android 10- 的弹窗回调
        val basicLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { perms ->
            val allGranted = perms.values.all { it }
            if (allGranted) {
                onPermissionGranted()
            } else {
                onPermissionDenied()
                showRationale = true
            }
        }

        return remember(context) {
            PermissionRequestState(
                requestPermissions = {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        if (!hasAllFilesAccess()) {
                            try {
                                val intent = Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION).apply {
                                    data = Uri.parse("package:${context.packageName}")
                                }
                                allFilesLauncher.launch(intent)
                            } catch (e: Exception) {
                                val intent = Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION)
                                allFilesLauncher.launch(intent)
                            }
                        } else {
                            onPermissionGranted()
                        }
                    } else {
                        if (!hasBasicStoragePermission(context)) {
                            basicLauncher.launch(arrayOf(
                                Manifest.permission.READ_EXTERNAL_STORAGE, 
                                Manifest.permission.WRITE_EXTERNAL_STORAGE
                            ))
                        } else {
                            onPermissionGranted()
                        }
                    }
                }
            )
        }
    }

    data class PermissionRequestState(
        val requestPermissions: () -> Unit
    )
}