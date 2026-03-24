package qfun.script.ide.ui.editor

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment 
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import qfun.script.ide.core.manager.PreferenceManager
import qfun.script.ide.core.manager.ToastManager
import qfun.script.ide.core.utils.WorkspaceManager
import qfun.script.ide.ui.AppViewModelProvider
import qfun.script.ide.ui.ai.AIChatScreen
import qfun.script.ide.ui.ai.AIViewModel
import qfun.script.ide.ui.ai.AIViewModelFactory
import qfun.script.ide.ui.editor.components.*
import qfun.script.ide.ui.editor.viewmodel.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import qfun.script.ide.ProjectSearch
import qfun.script.ide.Settings

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CodeEditScreen(folderName: String, navController: NavController, viewModel: EditorViewModel) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsState()
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f

    val currentProjectPath by viewModel.currentProjectPath.collectAsState()
    val currentProjectName by viewModel.currentProjectName.collectAsState()
    val allProjects by viewModel.allProjects.collectAsState()
    val prefManager = remember { PreferenceManager(context) }
    
    // 从 SharedPreferences 中读取侧边栏的相关设置
    val sidebarPrefs = remember { context.getSharedPreferences("sidebar_prefs", Context.MODE_PRIVATE) }
    var drawerWidthDp by remember { mutableFloatStateOf(sidebarPrefs.getFloat("sidebar_width", 300f)) }
    var fileFontSize by remember { mutableFloatStateOf(sidebarPrefs.getFloat("file_font_size", 15f)) }
    var fileIconSize by remember { mutableFloatStateOf(sidebarPrefs.getFloat("file_icon_size", 24f)) }
    
    // 侧边栏展开状态与动画进度
    var isDrawerOpen by remember { mutableStateOf(false) }
    val animatedProgress by animateFloatAsState(
        targetValue = if (isDrawerOpen) 1f else 0f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = 0.8f),
        label = "drawer_progress"
    )
    
    val density = LocalDensity.current
    val slideOffsetPx = with(density) { drawerWidthDp.dp.toPx() } 

    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current

    val aiViewModel: AIViewModel = viewModel(factory = AIViewModelFactory(prefManager))
    var showAIChat by remember { mutableStateOf(false) }
    var showExitDialog by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) { viewModel.reloadEditorConfig(context) }

    LaunchedEffect(folderName) {
        if (viewModel.currentProjectName.value != folderName) {
            viewModel.closeAllFiles()
        }
        delay(350) 
        viewModel.addToRecent(folderName)
        val workspacePath = WorkspaceManager.getWorkspacePath(context)
        val projectPath = File(workspacePath, folderName).absolutePath
        viewModel.loadInitialFile(projectPath)
    }

    LaunchedEffect(isDrawerOpen) {
        if (isDrawerOpen) {
            keyboardController?.hide()
            focusManager.clearFocus()
        }
    }

    LaunchedEffect(uiState.userMessage) {
        uiState.userMessage?.let {
            ToastManager.show(it)
            viewModel.clearUserMessage()
        }
    }

    fun handleExit() {
        val strategy = prefManager.getExitSaveStrategy()
        if (strategy == 1) { 
            viewModel.saveAllModifiedFiles()
            navController.popBackStack()
        } else if (strategy == 2) { 
            navController.popBackStack()
        } else {
            if (viewModel.openFiles.any { it.isModified }) {
                showExitDialog = true
            } else {
                navController.popBackStack()
            }
        }
    }
    
    BackHandler {
        if (isDrawerOpen) isDrawerOpen = false
        else if (showAIChat) showAIChat = false 
        else if (uiState.activePanel != null) viewModel.closePanel() 
        else handleExit()
    }

    // Markdown 打包 Launcher
    val packCreateDocLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/markdown")) { uri ->
        if (uri != null) viewModel.executePackScript(context, uri)
    }
    val packOpenDirLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            prefManager.setPackCustomUri(uri.toString())
            viewModel.executePackScriptToDir(context, uri)
        }
    }

    // ZIP 备份 Launcher
    val zipBackupLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        if (uri != null) {
            viewModel.backupProjectAsZip(context, uri)
        }
    }
    
    var pendingPackTrigger by remember { mutableStateOf(false) }
    if (pendingPackTrigger) {
        pendingPackTrigger = false
        val mode = prefManager.getPackExportMode()
        val defaultName = "${currentProjectName}_source.md"
        when (mode) {
            0 -> viewModel.executePackScriptToProjectRoot(context) 
            1 -> packCreateDocLauncher.launch(defaultName) 
            2 -> { 
                val customUri = prefManager.getPackCustomUri()
                if (customUri != null) viewModel.executePackScriptToDir(context, android.net.Uri.parse(customUri))
                else packOpenDirLauncher.launch(null)
            }
        }
    }

    viewModel.onPackRequested = { pendingPackTrigger = true }

    var fileSearchInput by remember { mutableStateOf("") }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surfaceContainerLowest)
    ) {
        // 1. 底层侧边栏视图
        Box(
            modifier = Modifier
                .width(drawerWidthDp.dp)
                .fillMaxHeight()
                .graphicsLayer {
                    translationX = -slideOffsetPx * 0.3f * (1f - animatedProgress)
                    alpha = 0.4f + (0.6f * animatedProgress)
                }
        ) {
            currentProjectPath?.let { path ->
                FileManagerDrawer(
                    currentProjectPath = path,
                    currentProjectName = currentProjectName, 
                    allProjects = allProjects, 
                    drawerWidthDp = drawerWidthDp,
                    fileFontSize = fileFontSize,
                    fileIconSize = fileIconSize,
                    onUpdateSettings = { w, f, i ->
                        drawerWidthDp = w
                        fileFontSize = f
                        fileIconSize = i
                        sidebarPrefs.edit().putFloat("sidebar_width", w).putFloat("file_font_size", f).putFloat("file_icon_size", i).apply()
                    },
                    onFileClick = {
                        viewModel.openFile(it)
                        isDrawerOpen = false
                    },
                    onProjectSelect = { newProject ->
                        isDrawerOpen = false
                        viewModel.switchProject(context, newProject)
                    }
                )
            }
        }

        // 2. 表层主编辑器视图 (平移)
        Box(
            modifier = Modifier
                .fillMaxSize()
            .graphicsLayer {
                val safeProgress = animatedProgress.coerceAtLeast(0f)
                translationX = safeProgress * slideOffsetPx
                shape = RoundedCornerShape(
                    topStart = 24.dp * safeProgress,
                    bottomStart = 24.dp * safeProgress
                )
                clip = safeProgress > 0f
                shadowElevation = 24.dp.toPx() * safeProgress
            }
            .then(
                if (isDrawerOpen) {
                    Modifier.clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { isDrawerOpen = false }
                } else Modifier
            )
        ) {
            Scaffold(
                modifier = Modifier.fillMaxSize(),
                containerColor = MaterialTheme.colorScheme.background,
                topBar = {
                    Column {
                        EditorTopBar(
                            viewModel = viewModel,
                            isDrawerOpen = isDrawerOpen,
                            onToggleDrawer = { isDrawerOpen = !isDrawerOpen },
                            onOpenAI = { contextStr, fileName -> aiViewModel.initConversation(contextStr, fileName); showAIChat = true },
                            isLoading = uiState.isLoading,
                            onJumpClick = { viewModel.showPanel(ActivePanel.JumpLine) },
                            onProjectSearchClick = { navController.navigate(ProjectSearch) },
                            onSettingsClick = { navController.navigate(Settings) },
                            onBackupZipClick = {
                                val defaultName = "${currentProjectName}_backup.zip"
                                zipBackupLauncher.launch(defaultName)
                            }
                        )
                    }
                },
                bottomBar = {
                    val barBgColor = remember(isDark, viewModel.editorConfig.themeVersion) {
                        val hex = prefManager.getHighlightColor("background", isDark, if (isDark) "#141414" else "#FAFAFA")
                        try { Color(android.graphics.Color.parseColor(hex)) } catch (e: Exception) {
                            if (isDark) Color(0xFF141414) else Color(0xFFFAFAFA)
                        }
                    }
                    val dividerColor = if (isDark) Color(0xFF2B2B2B) else Color(0xFFE0E0E0)
                    
                    Column(modifier = Modifier.fillMaxWidth().imePadding().navigationBarsPadding()) {
                        
                        EditorBottomBar(
                            viewModel = viewModel, 
                            isDark = isDark
                        )
                        
                        AnimatedVisibility(visible = uiState.activePanel is ActivePanel.SearchInFile) {
                            Column {
                                HorizontalDivider(thickness = 0.5.dp, color = dividerColor)
                                SearchPanel(
                                    viewModel = viewModel,
                                    searchText = fileSearchInput,
                                    onSearchTextChange = { fileSearchInput = it; viewModel.search(it) },
                                    onClose = { viewModel.closePanel() },
                                    barBgColor = barBgColor
                                )
                            }
                        }

                        AnimatedVisibility(visible = uiState.activePanel is ActivePanel.JumpLine) {
                            Column {
                                HorizontalDivider(thickness = 0.5.dp, color = dividerColor)
                                JumpLinePanel(
                                    onJump = { viewModel.jumpToLine(it) },
                                    onClose = { viewModel.closePanel() },
                                    barBgColor = barBgColor
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Box(Modifier.fillMaxSize().padding(innerPadding)) {
                    EditorTabs(modifier = Modifier.fillMaxSize(), viewModel = viewModel, isDark = isDark)
                }
            }

            if (animatedProgress > 0f) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.45f * animatedProgress))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { isDrawerOpen = false }
                )
            }
        }

        // 3. 全局顶层覆盖物
        EditorDialogsHandler(uiState, viewModel, navController)

        if (showExitDialog) {
            AlertDialog(
                onDismissRequest = { showExitDialog = false },
                title = { Text("未保存的更改") },
                text = { Text("您有未保存的更改，要保存后再退出吗？") },
                confirmButton = {
                    Button(onClick = {
                        viewModel.saveAllModifiedFiles()
                        showExitDialog = false
                        navController.popBackStack()
                    }) { Text("保存并退出") }
                },
                dismissButton = {
                    TextButton(onClick = { showExitDialog = false; navController.popBackStack() }) {
                        Text("不保存直接退出")
                    }
                }
            )
        }

        AnimatedVisibility(
            visible = showAIChat,
            enter = slideInHorizontally(initialOffsetX = { it }) + fadeIn(),
            exit = slideOutHorizontally(targetOffsetX = { it }) + fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                AIChatScreen(
                    viewModel = aiViewModel, 
                    onClose = { showAIChat = false },
                    onApplyCode = { newCode -> 
                        viewModel.replaceWholeText(newCode)
                    }
                )
            }
        }
    }
}