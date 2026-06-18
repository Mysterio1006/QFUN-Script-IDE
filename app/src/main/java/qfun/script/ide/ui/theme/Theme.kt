package qfun.script.ide.ui.theme

import android.app.Activity
import android.content.ContextWrapper
import android.graphics.Typeface
import android.view.ViewTreeObserver
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.Typography
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import qfun.script.ide.core.utils.ThemeState
import java.io.File

// 全局下发状态栏配置
data class AppSystemBarConfig(
    val isStatusBarHidden: Boolean,
    val useDarkTheme: Boolean
)

val LocalSystemBarConfig = compositionLocalOf { AppSystemBarConfig(false, false) }

/**
 * 核心修复组件：可被任意 Window（Activity 或 Compose 弹窗）调用
 * 利用 SDK 30+ 最新特性强力控制状态栏，并通过焦点监听防止下拉通知栏后复位
 */
@Composable
fun ApplySystemBarsTheme() {
    val config = LocalSystemBarConfig.current
    val view = LocalView.current
    
    // 智能获取当前层级的 Window（自动识别主窗口还是弹窗窗口）
    val window = remember(view) {
        (view.parent as? DialogWindowProvider)?.window
            ?: generateSequence(view.context) { (it as? ContextWrapper)?.baseContext }
                .filterIsInstance<Activity>()
                .firstOrNull()?.window
    }

    if (window != null) {
        DisposableEffect(window, config.isStatusBarHidden, config.useDarkTheme) {
            WindowCompat.setDecorFitsSystemWindows(window, false)

            val applyInsets = {
                // 1. 设置状态栏/导航栏的隐藏与显示
                if (config.isStatusBarHidden) {
                    if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
                        window.insetsController?.hide(android.view.WindowInsets.Type.statusBars())
                        window.insetsController?.systemBarsBehavior = android.view.WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                    } else {
                        val insetsController = WindowCompat.getInsetsController(window, view)
                        insetsController.hide(WindowInsetsCompat.Type.statusBars())
                        insetsController.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                    }
                } else {
                    if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
                        window.insetsController?.show(android.view.WindowInsets.Type.statusBars())
                    } else {
                        WindowCompat.getInsetsController(window, view).show(WindowInsetsCompat.Type.statusBars())
                    }
                }
                
                // 2. 设置状态栏图标文字颜色（亮/暗）
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
                    val flag = android.view.WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                    if (!config.useDarkTheme) {
                        window.insetsController?.setSystemBarsAppearance(flag, flag)
                    } else {
                        window.insetsController?.setSystemBarsAppearance(0, flag)
                    }
                } else {
                    val insetsController = WindowCompat.getInsetsController(window, view)
                    insetsController.isAppearanceLightStatusBars = !config.useDarkTheme
                    insetsController.isAppearanceLightNavigationBars = !config.useDarkTheme
                }
            }

            // 初始化应用一次
            applyInsets()

            // 监听窗口焦点：防止用户下拉通知栏或切后台导致状态栏被系统强制复原
            val listener = ViewTreeObserver.OnWindowFocusChangeListener { hasFocus ->
                if (hasFocus) applyInsets()
            }
            view.viewTreeObserver.addOnWindowFocusChangeListener(listener)

            onDispose {
                view.viewTreeObserver.removeOnWindowFocusChangeListener(listener)
            }
        }
    }
}

@Composable
fun MyComposeApplicationTheme(
    themeState: ThemeState,
    fontPath: String = "default",
    isFontGlobal: Boolean = false,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val useDarkTheme = when (themeState.selectedModeIndex) {
        1 -> false
        2 -> true
        else -> isSystemInDarkTheme()
    }

    val primaryHex = if (useDarkTheme) themeState.customColorDarkHex else themeState.customColorLightHex
    val primaryColor = try { Color(android.graphics.Color.parseColor(primaryHex)) } catch (e: Exception) { Color(0xFF3B71FE) }

    val customDarkColorScheme = darkColorScheme(
        primary = primaryColor,
        onPrimary = Color.White,
        primaryContainer = primaryColor.copy(alpha = 0.20f),
        onPrimaryContainer = primaryColor,
        secondary = primaryColor.copy(alpha = 0.7f),
        onSecondary = Color.White,
        background = Color(0xFF13131A),          // 深蓝灰底色，不再是纯黑
        surface = Color(0xFF1C1C26),             // 卡片面板背景
        surfaceVariant = Color(0xFF26263A),      // 交互控件/标签
        surfaceContainer = Color(0xFF181820),    // 列表容器
        surfaceContainerLow = Color(0xFF101019), // 最深凹陷区域
        surfaceContainerHigh = Color(0xFF232334),// 对话框/抬升卡片
        onSurface = Color(0xFFE8E8F4),           // 主文字（略带冷白）
        onSurfaceVariant = Color(0xFFAAA8C2),    // 次要文字
        outline = Color(0xFF4A4860),             // 边框/分割线
        outlineVariant = Color(0xFF2E2C42),      // 轻微分割线
        scrim = Color(0xFF000000)
    )

    val customLightColorScheme = lightColorScheme(
        primary = primaryColor,
        onPrimary = Color.White,
        primaryContainer = primaryColor.copy(alpha = 0.1f),
        onPrimaryContainer = primaryColor,
        background = Color(0xFFF8F9FA),
        surface = Color(0xFFFFFFFF),
        surfaceVariant = Color(0xFFF0F1F3),
        surfaceContainer = Color(0xFFF4F5F7),
        surfaceContainerLow = Color(0xFFF9FAFB),
        surfaceContainerHigh = Color(0xFFEAECEF),
        onSurface = Color(0xFF1A1A1A),
        onSurfaceVariant = Color(0xFF6E6E6E)
    )

    val colorScheme = if (useDarkTheme) customDarkColorScheme else customLightColorScheme

    val typography = remember(fontPath, isFontGlobal) {
        if (isFontGlobal && fontPath != "default" && fontPath.isNotBlank()) {
            try {
                val typeface = Typeface.createFromFile(File(fontPath))
                val fontFamily = FontFamily(androidx.compose.ui.text.font.Typeface(typeface))
                Typography.copy(
                    displayLarge = Typography.displayLarge.copy(fontFamily = fontFamily),
                    displayMedium = Typography.displayMedium.copy(fontFamily = fontFamily),
                    displaySmall = Typography.displaySmall.copy(fontFamily = fontFamily),
                    headlineLarge = Typography.headlineLarge.copy(fontFamily = fontFamily),
                    headlineMedium = Typography.headlineMedium.copy(fontFamily = fontFamily),
                    headlineSmall = Typography.headlineSmall.copy(fontFamily = fontFamily),
                    titleLarge = Typography.titleLarge.copy(fontFamily = fontFamily),
                    titleMedium = Typography.titleMedium.copy(fontFamily = fontFamily),
                    titleSmall = Typography.titleSmall.copy(fontFamily = fontFamily),
                    bodyLarge = Typography.bodyLarge.copy(fontFamily = fontFamily),
                    bodyMedium = Typography.bodyMedium.copy(fontFamily = fontFamily),
                    bodySmall = Typography.bodySmall.copy(fontFamily = fontFamily),
                    labelLarge = Typography.labelLarge.copy(fontFamily = fontFamily),
                    labelMedium = Typography.labelMedium.copy(fontFamily = fontFamily),
                    labelSmall = Typography.labelSmall.copy(fontFamily = fontFamily)
                )
            } catch (e: Exception) { Typography }
        } else Typography
    }

    val config = AppSystemBarConfig(themeState.isStatusBarHidden, useDarkTheme)
    
    // 将状态栏配置注入本地环境，以便于弹窗随地调用
    CompositionLocalProvider(LocalSystemBarConfig provides config) {
        MaterialTheme(colorScheme = colorScheme, typography = typography) {
            // 自动配置主窗口的状态栏
            ApplySystemBarsTheme()
            content()
        }
    }
}