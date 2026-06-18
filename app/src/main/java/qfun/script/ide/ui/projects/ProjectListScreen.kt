package qfun.script.ide.ui.projects

import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import qfun.script.ide.CodeEdit
import qfun.script.ide.NewProject
import qfun.script.ide.Settings
import qfun.script.ide.core.manager.PreferenceManager
import qfun.script.ide.core.manager.ToastManager
import qfun.script.ide.core.utils.PermissionManager
import qfun.script.ide.core.utils.QFunBridgeClient
import qfun.script.ide.core.utils.ThemeState
import qfun.script.ide.ui.AppViewModelProvider
import qfun.script.ide.ui.theme.SunIcon
import qfun.script.ide.ui.theme.MoonIcon

import qfun.script.ide.ui.projects.components.MoreBottomMenu
import qfun.script.ide.ui.projects.components.AccountDrawerMenu
import qfun.script.ide.ui.projects.components.ContactDialog
import qfun.script.ide.ui.projects.components.SponsorSelectionDialog
import qfun.script.ide.ui.projects.components.ChangelogDialog
import qfun.script.ide.ui.projects.components.CreditScreen
import qfun.script.ide.ui.projects.components.SponsorImageDialog
import qfun.script.ide.ui.projects.components.ManualAccountDialog
import qfun.script.ide.ui.projects.components.ProjectCard
import qfun.script.ide.ui.projects.components.EmptyProjectState
import qfun.script.ide.ui.projects.components.CustomPermissionDialog

import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProjectListScreen(
    navController: NavController,
    themeState: ThemeState,
    onThemeChange: (Int) -> Unit,
    viewModel: ProjectViewModel = viewModel(factory = AppViewModelProvider.Factory)
) {
    val uiState by viewModel.uiState.collectAsState()
    
    var showChangelog by remember { mutableStateOf(false) }
    var showCredits by remember { mutableStateOf(false) }
    var sponsorType by remember { mutableIntStateOf(0) } 
    var showManualAccountDialog by remember { mutableStateOf(false) }
    var showContactDialog by remember { mutableStateOf(false) }
    var showSponsorSelectionDialog by remember { mutableStateOf(false) }

    var isAccountMenuOpen by remember { mutableStateOf(false) }
    var isMoreMenuOpen by remember { mutableStateOf(false) }

    var multiSelectMode by remember { mutableStateOf(false) }
    var selectedProjects by remember { mutableStateOf(setOf<String>()) }

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val prefManager = remember { PreferenceManager(context) }
    val scope = rememberCoroutineScope()

    val isSysDark = isSystemInDarkTheme()
    val isDarkTheme = themeState.selectedModeIndex == 2 || (themeState.selectedModeIndex == 0 && isSysDark)
    val cardBgColor = if (isDarkTheme) MaterialTheme.colorScheme.surfaceContainer else MaterialTheme.colorScheme.surface
    val cardContentColor = MaterialTheme.colorScheme.onSurface

    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val listState = rememberLazyListState()
    val isFabExpanded by remember { derivedStateOf { listState.firstVisibleItemIndex == 0 } }

    var isRefreshing by remember { mutableStateOf(false) }
    val pullRefreshState = rememberPullToRefreshState()
    var showPermissionDialog by remember { mutableStateOf(false) }

    var accounts by remember { mutableStateOf<List<String>>(emptyList()) }
    
    fun fetchAccounts() {
        scope.launch { accounts = QFunBridgeClient.getAccounts() }
    }

    LaunchedEffect(Unit) { fetchAccounts() }

    fun checkAndLoad() {
        if (PermissionManager.hasRequiredPermissions(context)) {
            showPermissionDialog = false
            viewModel.loadProjects()
        } else {
            showPermissionDialog = true
        }
    }

    val permissionState = PermissionManager.rememberPermissionRequest(
        onPermissionGranted = { checkAndLoad() }, 
        onPermissionDenied = { showPermissionDialog = true }
    )

    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) viewModel.importProject(context, uri)
    }

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        if (uri != null) viewModel.exportWorkspace(context, uri)
    }

    LaunchedEffect(Unit) {
        try {
            val pInfo = context.packageManager.getPackageInfo(context.packageName, 0)
            val currentVersionCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) pInfo.longVersionCode.toInt() else @Suppress("DEPRECATION") pInfo.versionCode
            val lastVersion = prefManager.getLastChangelogVersion()
            if (currentVersionCode > lastVersion) { 
                showChangelog = true; prefManager.setLastChangelogVersion(currentVersionCode) 
            }
        } catch (e: Exception) {}
        checkAndLoad()
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event -> 
            if (event == Lifecycle.Event.ON_RESUME) { 
                if (showPermissionDialog && PermissionManager.hasRequiredPermissions(context)) checkAndLoad() 
            } 
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(uiState.userMessage) {
        uiState.userMessage?.let { ToastManager.show(it); viewModel.clearMessage() }
    }

    LaunchedEffect(prefManager.getSelectedAccount()) {
        scrollBehavior.state.heightOffset = 0f
        scrollBehavior.state.contentOffset = 0f
        listState.scrollToItem(0)
    }

    BackHandler(enabled = isAccountMenuOpen || isMoreMenuOpen || multiSelectMode) {
        if (isAccountMenuOpen) isAccountMenuOpen = false
        else if (isMoreMenuOpen) isMoreMenuOpen = false
        else if (multiSelectMode) {
            multiSelectMode = false
            selectedProjects = emptySet()
        }
    }

    if (showPermissionDialog) {
        CustomPermissionDialog(onConfirm = { permissionState.requestPermissions() }, onDismiss = {})
    }

    val animatedSideProgress by animateFloatAsState(
        targetValue = if (isAccountMenuOpen) 1f else 0f,
        animationSpec = spring(stiffness = Spring.StiffnessLow, dampingRatio = Spring.DampingRatioLowBouncy),
        label = "drawer_progress"
    )

    val animatedBottomProgress by animateFloatAsState(
        targetValue = if (isMoreMenuOpen) 1f else 0f,
        animationSpec = spring(stiffness = Spring.StiffnessLow, dampingRatio = Spring.DampingRatioLowBouncy),
        label = "bottom_progress"
    )

    val density = LocalDensity.current

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surfaceContainerLowest) 
    ) {
        val slideOffset = with(density) { 260.dp.toPx() } 
        val bottomSlideOffsetPx = with(density) { 380.dp.toPx() }
        val bottomSlideOffsetDp = 380.dp

        if (animatedSideProgress > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .width(260.dp)
                    .align(Alignment.CenterStart)
                    .graphicsLayer {
                        alpha = animatedSideProgress.coerceIn(0f, 1f)
                        translationX = -50f * (1f - animatedSideProgress)
                    }
            ) {
                AccountDrawerMenu(
                    accounts = accounts,
                    selectedAccount = prefManager.getSelectedAccount(),
                    onAccountSelect = { acc ->
                        prefManager.setSelectedAccount(acc)
                        isAccountMenuOpen = false
                        scope.launch { delay(250); viewModel.loadProjects() }
                    },
                    prefManager = prefManager,
                    onRetry = { fetchAccounts() },
                    onManualAdd = { showManualAccountDialog = true }
                )
            }
        }

        if (animatedBottomProgress > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(bottomSlideOffsetDp)
                    .align(Alignment.BottomCenter)
                    .graphicsLayer {
                        alpha = animatedBottomProgress.coerceIn(0f, 1f)
                        translationY = 50f * (1f - animatedBottomProgress)
                    }
            ) {
                MoreBottomMenu(
                    onImport = {
                        isMoreMenuOpen = false
                        if (!PermissionManager.hasRequiredPermissions(context)) permissionState.requestPermissions()
                        else importLauncher.launch(arrayOf("*/*"))
                    },
                    onExport = {
                        isMoreMenuOpen = false
                        if (!PermissionManager.hasRequiredPermissions(context)) permissionState.requestPermissions()
                        else {
                            val sdf = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault())
                            exportLauncher.launch("QFun_Workspace_Backup_${sdf.format(Date())}.zip")
                        }
                    },
                    onChangelog = { isMoreMenuOpen = false; showChangelog = true },
                    onCredits = { isMoreMenuOpen = false; showCredits = true },
                    onContact = { isMoreMenuOpen = false; showContactDialog = true },
                    onSponsor = { isMoreMenuOpen = false; showSponsorSelectionDialog = true }
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val safeSide = animatedSideProgress.coerceAtLeast(0f)
                    val safeBottom = animatedBottomProgress.coerceAtLeast(0f)

                    translationX = safeSide * slideOffset
                    translationY = -(safeBottom * bottomSlideOffsetPx)

                    val maxProgress = maxOf(safeSide, safeBottom)
                    scaleX = 1f - (0.15f * maxProgress)
                    scaleY = 1f - (0.15f * maxProgress)
                    shape = RoundedCornerShape(32.dp * maxProgress)
                    clip = true
                    shadowElevation = 24.dp.toPx() * maxProgress
                }
                .then(
                    if (isAccountMenuOpen || isMoreMenuOpen) {
                        Modifier.clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {
                            isAccountMenuOpen = false
                            isMoreMenuOpen = false
                        }
                    } else Modifier
                )
        ) {
            PullToRefreshBox(
                isRefreshing = isRefreshing,
                onRefresh = { 
                    scope.launch { 
                        isRefreshing = true; viewModel.loadProjects(); delay(600); isRefreshing = false 
                    } 
                },
                state = pullRefreshState, 
                modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)
            ) {
                Scaffold(
                    modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
                    topBar = {
                        MediumTopAppBar(
                            title = { 
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable { 
                                            isAccountMenuOpen = !isAccountMenuOpen
                                            if (isAccountMenuOpen) isMoreMenuOpen = false
                                        }
                                        .padding(horizontal = 4.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = if (multiSelectMode) "已选择 ${selectedProjects.size} 项" else "工作区", 
                                        style = MaterialTheme.typography.headlineSmall, 
                                        fontWeight = FontWeight.ExtraBold, 
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    if (!multiSelectMode) {
                                        Spacer(modifier = Modifier.width(2.dp))
                                        Icon(
                                            imageVector = Icons.Default.ArrowDropDown, 
                                            contentDescription = "切换", 
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(24.dp)
                                        )
                                    }
                                }
                            },
                            scrollBehavior = scrollBehavior,
                            colors = TopAppBarDefaults.topAppBarColors(
                                containerColor = MaterialTheme.colorScheme.background, 
                                scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainerLow
                            ),
                            actions = {
                                if (multiSelectMode) {
                                    IconButton(onClick = {
                                        if (selectedProjects.size == uiState.projects.size) {
                                            selectedProjects = emptySet()
                                            multiSelectMode = false
                                        } else {
                                            selectedProjects = uiState.projects.map { it.name }.toSet()
                                        }
                                    }) {
                                        Icon(Icons.Default.SelectAll, "全选")
                                    }
                                } else {
                                    // 1. 主题切换放在第一位
                                    IconButton(onClick = {
                                        val newMode = if (isDarkTheme) 1 else 2
                                        onThemeChange(newMode)
                                    }) {
                                        Icon(
                                            if (isDarkTheme) SunIcon else MoonIcon, 
                                            contentDescription = "切换主题", 
                                            tint = LocalContentColor.current
                                        )
                                    }
                                    
                                    // 2. 更改为新的图标的“更多选项”
                                    IconButton(onClick = { 
                                        isMoreMenuOpen = !isMoreMenuOpen
                                        if (isMoreMenuOpen) isAccountMenuOpen = false
                                    }) {
                                        Icon(Icons.Default.Widgets, "更多选项", tint = LocalContentColor.current)
                                    }

                                    // 3. 设置放在最后一位
                                    IconButton(onClick = { navController.navigate(Settings) }) {
                                        Icon(Icons.Default.Settings, "设置", tint = LocalContentColor.current)
                                    }
                                }
                            }
                        )
                    },
                    floatingActionButton = {
                        AnimatedContent(
                            targetState = multiSelectMode,
                            transitionSpec = {
                                (scaleIn(initialScale = 0.82f, animationSpec = spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium)) +
                                 fadeIn(tween(200))).togetherWith(
                                    scaleOut(targetScale = 0.82f, animationSpec = tween(160)) +
                                    fadeOut(tween(160))
                                )
                            },
                            label = "fabSwitch"
                        ) { isMultiSelect ->
                            if (isMultiSelect) {
                                ExtendedFloatingActionButton(
                                    onClick = {
                                        if (selectedProjects.isNotEmpty()) {
                                            selectedProjects.forEach { viewModel.deleteProject(it) }
                                            multiSelectMode = false
                                            selectedProjects = emptySet()
                                            ToastManager.show("已删除选中的脚本")
                                        } else {
                                            multiSelectMode = false
                                        }
                                    },
                                    expanded = isFabExpanded,
                                    icon = { Icon(Icons.Default.Delete, "删除脚本") },
                                    text = { Text(if (selectedProjects.isEmpty()) "取消选择" else "删除脚本 (${selectedProjects.size})", fontWeight = FontWeight.SemiBold) },
                                    containerColor = MaterialTheme.colorScheme.error,
                                    contentColor = MaterialTheme.colorScheme.onError,
                                    elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 4.dp, pressedElevation = 8.dp)
                                )
                            } else {
                                ExtendedFloatingActionButton(
                                    onClick = { navController.navigate(NewProject) },
                                    expanded = isFabExpanded,
                                    icon = { Icon(Icons.Default.Add, "新建脚本") },
                                    text = { Text("新建脚本", fontWeight = FontWeight.SemiBold) },
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary,
                                    elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 4.dp, pressedElevation = 8.dp)
                                )
                            }
                        }
                    },
                    containerColor = Color.Transparent
                ) { innerPadding ->
                    if (!showPermissionDialog) {
                        Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                            LazyColumn(
                                state = listState, 
                                modifier = Modifier.fillMaxSize(), 
                                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 88.dp), 
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                items(items = uiState.projects, key = { it.name }) { item ->
                                    ProjectCard(
                                        modifier = Modifier.animateItem(
                                            fadeInSpec = tween(300),
                                            placementSpec = spring(
                                                dampingRatio = Spring.DampingRatioMediumBouncy,
                                                stiffness = Spring.StiffnessMediumLow
                                            ),
                                            fadeOutSpec = tween(200)
                                        ),
                                        item = item, 
                                        cardBgColor = cardBgColor, 
                                        contentColor = cardContentColor, 
                                        isPinned = uiState.pinnedProjects.contains(item.name),
                                        isMultiSelectMode = multiSelectMode,
                                        isSelected = selectedProjects.contains(item.name),
                                        onSwipeRight = {
                                            multiSelectMode = true
                                            selectedProjects = setOf(item.name)
                                        },
                                        onClick = { 
                                            if (multiSelectMode) {
                                                if (selectedProjects.contains(item.name)) {
                                                    selectedProjects = selectedProjects - item.name
                                                    if (selectedProjects.isEmpty()) multiSelectMode = false
                                                } else {
                                                    selectedProjects = selectedProjects + item.name
                                                }
                                            } else {
                                                navController.navigate(CodeEdit(item.name)) 
                                            }
                                        }, 
                                        onDelete = { viewModel.deleteProject(item.name) }, 
                                        onRename = { old, new -> viewModel.renameProject(old, new) }, 
                                        onPin = { viewModel.togglePin(item.name) }
                                    )
                                }
                            }

                            if (uiState.isLoading && !isRefreshing) {
                                Box(
                                    modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background), 
                                    contentAlignment = Alignment.Center
                                ) {
                                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                                }
                            } 
                            else if (uiState.projects.isEmpty()) {
                                Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
                                    EmptyProjectState("本地")
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showContactDialog) {
        ContactDialog(onDismiss = { showContactDialog = false })
    }

    if (showSponsorSelectionDialog) {
        SponsorSelectionDialog(
            onDismiss = { showSponsorSelectionDialog = false },
            onSelect = { sponsorType = it }
        )
    }

    if (showChangelog) {
        ChangelogDialog(onDismiss = { showChangelog = false })
    }

    if (showCredits) {
        CreditScreen(onDismiss = { showCredits = false })
    }

    if (sponsorType != 0) {
        SponsorImageDialog(
            type = sponsorType,
            onDismiss = { sponsorType = 0 }
        )
    }

    if (showManualAccountDialog) {
        ManualAccountDialog(
            onDismiss = { showManualAccountDialog = false },
            onConfirm = { qqInput ->
                prefManager.setSelectedAccount(qqInput)
                accounts = accounts + qqInput
                showManualAccountDialog = false
                isAccountMenuOpen = false
                scope.launch {
                    delay(250)
                    viewModel.loadProjects()
                }
            }
        )
    }
}