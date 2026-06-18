package qfun.script.ide

import androidx.compose.animation.*
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import kotlinx.serialization.Serializable
import kotlinx.coroutines.launch
import qfun.script.ide.core.utils.LogConfigRepository
import qfun.script.ide.core.utils.LogConfigState
import qfun.script.ide.ui.AppViewModelProvider
import qfun.script.ide.ui.ThemeViewModel
import qfun.script.ide.ui.editor.CodeEditScreen
import qfun.script.ide.ui.editor.components.ProjectSearchScreen
import qfun.script.ide.ui.editor.viewmodel.EditorViewModel
import qfun.script.ide.ui.projects.NewProjectScreen
import qfun.script.ide.ui.projects.ProjectListScreen
import qfun.script.ide.ui.settings.SettingsScreen

@Serializable object ProjectList
@Serializable object ProjectSearch
@Serializable object NewProject
@Serializable object Settings
@Serializable data class CodeEdit(val folderName: String)

@Composable
fun App(
    themeViewModel: ThemeViewModel,
    logConfigRepository: LogConfigRepository,
    logConfigState: LogConfigState
) {
    val navController = rememberNavController()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val editorViewModel: EditorViewModel = viewModel(factory = AppViewModelProvider.Factory)

    LaunchedEffect(Unit) {
        editorViewModel.reloadEditorConfig(context)
    }

    val themeState by themeViewModel.themeState.collectAsState()

    val predictiveEasing = CubicBezierEasing(0.2f, 0.0f, 0.2f, 1.0f)
    val duration = 350

    val enterTransition: AnimatedContentTransitionScope<*>.() -> EnterTransition = {
        slideInHorizontally(initialOffsetX = { it }, animationSpec = tween(duration, easing = predictiveEasing)) + fadeIn(animationSpec = tween(duration, easing = predictiveEasing))
    }
    val exitTransition: AnimatedContentTransitionScope<*>.() -> ExitTransition = {
        slideOutHorizontally(targetOffsetX = { -(it * 0.3f).toInt() }, animationSpec = tween(duration, easing = predictiveEasing)) + fadeOut(targetAlpha = 1f, animationSpec = tween(duration, easing = predictiveEasing))
    }
    val popEnterTransition: AnimatedContentTransitionScope<*>.() -> EnterTransition = {
        slideInHorizontally(initialOffsetX = { -(it * 0.3f).toInt() }, animationSpec = tween(duration, easing = predictiveEasing)) + fadeIn(initialAlpha = 1f, animationSpec = tween(duration, easing = predictiveEasing))
    }
    val popExitTransition: AnimatedContentTransitionScope<*>.() -> ExitTransition = {
        slideOutHorizontally(targetOffsetX = { it }, animationSpec = tween(duration, easing = predictiveEasing)) + fadeOut(targetAlpha = 0f, animationSpec = tween(duration, easing = predictiveEasing))
    }

    Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        NavHost(
            navController = navController,
            startDestination = ProjectList,
            enterTransition = enterTransition,
            exitTransition = exitTransition,
            popEnterTransition = popEnterTransition,
            popExitTransition = popExitTransition
        ) {
            composable<ProjectList> { 
                ProjectListScreen(
                    navController = navController,
                    themeState = themeState,
                    onThemeChange = { mode ->
                        themeViewModel.saveThemeConfig(
                            mode, 
                            themeState.selectedThemeIndex, 
                            themeState.customColorLightHex, 
                            themeState.customColorDarkHex, 
                            themeState.isMonetEnabled, 
                            themeState.isCustomTheme, 
                            themeState.isStatusBarHidden
                        )
                    }
                ) 
            }

            composable<CodeEdit> { backStackEntry ->
                val route = backStackEntry.toRoute<CodeEdit>()
                CodeEditScreen(route.folderName, navController, editorViewModel)
            }

            composable<ProjectSearch> { ProjectSearchScreen(navController, editorViewModel) }
            composable<NewProject> { NewProjectScreen(navController = navController) }
            composable<Settings> {
                SettingsScreen(
                    navController,
                    currentThemeState = themeState,
                    logConfigState = logConfigState,
                    onThemeChange = { mode, theme, colorLight, colorDark, isMonet, isCustom, isHidden ->
                        themeViewModel.saveThemeConfig(mode, theme, colorLight, colorDark, isMonet, isCustom, isHidden)
                    },
                    onLogConfigChange = { enabled, filePath ->
                        scope.launch { logConfigRepository.saveLogConfig(enabled, filePath) }
                    }
                )
            }
        }
    }
}