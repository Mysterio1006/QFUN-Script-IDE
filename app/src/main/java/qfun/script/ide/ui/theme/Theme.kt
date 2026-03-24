package qfun.script.ide.ui.theme

import android.app.Activity
import android.graphics.Typeface
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontFamily
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import qfun.script.ide.core.utils.ThemeState
import java.io.File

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
    val primaryColor = try {
        Color(android.graphics.Color.parseColor(primaryHex))
    } catch (e: Exception) {
        Color(0xFF3B71FE)
    }

    val customDarkColorScheme = darkColorScheme(
        primary = primaryColor,
        onPrimary = Color.White,
        primaryContainer = primaryColor.copy(alpha = 0.25f),
        onPrimaryContainer = primaryColor,
        background = Color(0xFF0D0D0F),
        surface = Color(0xFF141417),
        surfaceVariant = Color(0xFF202024),
        surfaceContainer = Color(0xFF111114),
        surfaceContainerLow = Color(0xFF0F0F11),
        surfaceContainerHigh = Color(0xFF1B1B1F),
        onSurface = Color(0xFFE6E6E6),
        onSurfaceVariant = Color(0xFFA5A5A5)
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
    val view = LocalView.current

    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            WindowCompat.setDecorFitsSystemWindows(window, false)
            val insetsController = WindowCompat.getInsetsController(window, view)
            insetsController.isAppearanceLightStatusBars = !useDarkTheme
            insetsController.isAppearanceLightNavigationBars = !useDarkTheme
            if (themeState.isStatusBarHidden) {
                insetsController.hide(WindowInsetsCompat.Type.statusBars())
                insetsController.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            } else {
                insetsController.show(WindowInsetsCompat.Type.statusBars())
            }
        }
    }

    // 字体：仅支持「系统默认」和「用户自定义文件路径」两种模式
    // fontPath == "default" 或空 → 不修改 typography，使用系统默认
    // fontPath 为绝对路径     → 从文件加载自定义字体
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
            } catch (e: Exception) {
                // 字体文件损坏或被删除时优雅回退到系统字体
                Typography
            }
        } else {
            Typography
        }
    }

    MaterialTheme(colorScheme = colorScheme, typography = typography, content = content)
}
