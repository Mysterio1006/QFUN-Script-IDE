package qfun.script.ide

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.lifecycle.viewmodel.compose.viewModel
import qfun.script.ide.core.manager.AppToastOverlay
import qfun.script.ide.core.manager.PreferenceManager
import qfun.script.ide.core.utils.LogCatcher
import qfun.script.ide.core.utils.LogConfigState
import qfun.script.ide.ui.AppViewModelProvider
import qfun.script.ide.ui.ThemeViewModel
import qfun.script.ide.ui.components.QUIOverlay
import qfun.script.ide.ui.settings.SettingsViewModel
import qfun.script.ide.ui.theme.MyComposeApplicationTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        window.isNavigationBarContrastEnforced = false

        val logConfigRepository = (application as QfunScriptIdeApplication).container.logRepository

        setContent {
            val themeViewModel: ThemeViewModel = viewModel(factory = AppViewModelProvider.Factory)
            val settingsViewModel: SettingsViewModel = viewModel(factory = AppViewModelProvider.Factory)
            
            val themeState by themeViewModel.themeState.collectAsState()
            val editorConfig by settingsViewModel.config.collectAsState()
            val isFontGlobal by settingsViewModel.isFontGlobal.collectAsState()
            
            val logConfigState by logConfigRepository.logConfigFlow.collectAsState(initial = LogConfigState(isLoaded = false))

            LaunchedEffect(Unit) {
                val prefManager = PreferenceManager(applicationContext)
                settingsViewModel.initPrefs(prefManager)
            }

            LaunchedEffect(logConfigState) {
                if (logConfigState.isLoaded) LogCatcher.updateConfig(logConfigState)
            }

            val isSysDark = isSystemInDarkTheme()
            val useDark = themeState.selectedModeIndex == 2 || (themeState.selectedModeIndex == 0 && isSysDark)
            val windowBgColor = if (useDark) Color(0xFF141414) else Color(0xFFFAFAFA)
            
            SideEffect { window.decorView.setBackgroundColor(windowBgColor.toArgb()) }

            if (!themeState.isLoaded || !logConfigState.isLoaded) {
                Box(modifier = Modifier.fillMaxSize().background(windowBgColor), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = Color(0xFF3B71FE))
                }
            } else {
                MyComposeApplicationTheme(
                    themeState = themeState,
                    fontPath = editorConfig.fontPath,
                    isFontGlobal = isFontGlobal
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                            App(themeViewModel = themeViewModel, logConfigRepository = logConfigRepository, logConfigState = logConfigState)
                        }
                        
                        // 1. 传统 Toast 层
                        AppToastOverlay()
                        
                        // 2. 全局 UI 引擎渲染层 (Dialogs, BottomSheets, Loading)
                        QUIOverlay()
                    }
                }
            }
        }
    }
}