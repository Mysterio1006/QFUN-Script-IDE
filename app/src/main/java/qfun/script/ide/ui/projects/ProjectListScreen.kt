package qfun.script.ide.ui.projects

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Favorite
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.automirrored.outlined.Input
import androidx.compose.material.icons.outlined.Output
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import qfun.script.ide.R
import qfun.script.ide.core.manager.PreferenceManager
import qfun.script.ide.core.manager.ToastManager
import qfun.script.ide.core.utils.AntiSpamManager
import qfun.script.ide.core.utils.PermissionManager
import qfun.script.ide.core.utils.QFunBridgeClient
import qfun.script.ide.ui.AppViewModelProvider
import qfun.script.ide.ui.components.MarkdownViewer
import qfun.script.ide.ui.projects.components.CreditScreen
import qfun.script.ide.ui.projects.components.CustomPermissionDialog
import qfun.script.ide.ui.projects.components.EmptyProjectState
import qfun.script.ide.ui.projects.components.ProjectCard
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import qfun.script.ide.CodeEdit
import qfun.script.ide.ScriptStore
import qfun.script.ide.Settings
import qfun.script.ide.NewProject

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProjectListScreen(
    navController: NavController,
    viewModel: ProjectViewModel = viewModel(factory = AppViewModelProvider.Factory)
) {
    val uiState by viewModel.uiState.collectAsState()
    var showChangelog by remember { mutableStateOf(false) }
    var showCredits by remember { mutableStateOf(false) }
    var sponsorType by remember { mutableIntStateOf(0) } 
    var showManualAccountDialog by remember { mutableStateOf(false) }
    var isAccountMenuOpen by remember { mutableStateOf(false) }
    
    // 底部更多功能界面状态
    var isMoreMenuOpen by remember { mutableStateOf(false) }

    // 独立菜单弹窗状态
    var showContactDialog by remember { mutableStateOf(false) }
    var showSponsorSelectionDialog by remember { mutableStateOf(false) }

    // 多选状态
    var multiSelectMode by remember { mutableStateOf(false) }
    var selectedProjects by remember { mutableStateOf(setOf<String>()) }

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val prefManager = remember { PreferenceManager(context) }
    val scope = rememberCoroutineScope()

    val isDarkTheme = MaterialTheme.colorScheme.background.luminance() < 0.5f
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

    val permissionState = PermissionManager.rememberPermissionRequest(onPermissionGranted = { checkAndLoad() }, onPermissionDenied = { showPermissionDialog = true })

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
            if (currentVersionCode > lastVersion) { showChangelog = true; prefManager.setLastChangelogVersion(currentVersionCode) }
        } catch (e: Exception) {}
        checkAndLoad()
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_RESUME) { if (showPermissionDialog && PermissionManager.hasRequiredPermissions(context)) checkAndLoad() } }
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

    // 拦截返回键
    BackHandler(enabled = isAccountMenuOpen || isMoreMenuOpen || multiSelectMode) {
        if (isAccountMenuOpen) isAccountMenuOpen = false
        else if (isMoreMenuOpen) isMoreMenuOpen = false
        else if (multiSelectMode) {
            multiSelectMode = false
            selectedProjects = emptySet()
        }
    }

    if (showPermissionDialog) CustomPermissionDialog(onConfirm = { permissionState.requestPermissions() }, onDismiss = {})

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

    // 使用 BoxWithConstraints 来动态获取屏幕尺寸，完美适配任意机型
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surfaceContainerLowest) 
    ) {
        val slideOffset = with(density) { 260.dp.toPx() } 
        // 增加底部区域高度至 380dp，给分页和指示器留足空间
        val bottomSlideOffsetPx = with(density) { 380.dp.toPx() }
        val bottomSlideOffsetDp = 380.dp

        // 1. 底层侧边账号栏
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

        // 2. 底层更多功能界面 (横向分页网格)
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

        // 3. 表层主列表界面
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
                onRefresh = { scope.launch { isRefreshing = true; viewModel.loadProjects(); delay(600); isRefreshing = false } },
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
                            colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background, scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainerLow),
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
                                    IconButton(onClick = {
                                        val (allow, cooldown) = AntiSpamManager.checkAccess()
                                        if (allow) navController.navigate(ScriptStore) 
                                        else ToastManager.show("访问频繁，等待 $cooldown 秒") 
                                    }) { 
                                        Icon(Icons.Default.Extension, "在线脚本商店", tint = LocalContentColor.current) 
                                    }
                                    
                                    // 独立的设置按钮
                                    IconButton(onClick = { navController.navigate(Settings) }) {
                                        Icon(Icons.Default.Settings, "设置", tint = LocalContentColor.current)
                                    }
                                    
                                    // 展开底部抽屉界面的更多按钮
                                    IconButton(onClick = { 
                                        isMoreMenuOpen = !isMoreMenuOpen
                                        if (isMoreMenuOpen) isAccountMenuOpen = false
                                    }) {
                                        Icon(Icons.Default.MoreVert, "更多选项", tint = LocalContentColor.current)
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

    // 各种弹窗保留
    if (showContactDialog) {
        AlertDialog(
            onDismissRequest = { showContactDialog = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text("联系我们", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Card(
                        onClick = { showContactDialog = false; joinQQGroup(context, "1067198087") },
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("QFUN 交流群", modifier = Modifier.padding(16.dp), fontWeight = FontWeight.Medium)
                    }
                    Card(
                        onClick = { showContactDialog = false; joinQQGroup(context, "1091311972") },
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Qfun Script 交流群", modifier = Modifier.padding(16.dp), fontWeight = FontWeight.Medium)
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showContactDialog = false }) { Text("关闭") } }
        )
    }

    if (showSponsorSelectionDialog) {
        AlertDialog(
            onDismissRequest = { showSponsorSelectionDialog = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text("赞助支持", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Card(
                        onClick = { showSponsorSelectionDialog = false; sponsorType = 1 },
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("微信赞赏", modifier = Modifier.padding(16.dp), fontWeight = FontWeight.Medium)
                    }
                    Card(
                        onClick = { showSponsorSelectionDialog = false; sponsorType = 2 },
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("支付宝赞助", modifier = Modifier.padding(16.dp), fontWeight = FontWeight.Medium)
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showSponsorSelectionDialog = false }) { Text("关闭") } }
        )
    }

    if (showChangelog) {
        val markdownContent = remember { try { context.assets.open("changelog.md").bufferedReader().use { it.readText() } } catch (e: Exception) { "无法读取更新日志" } }
        AlertDialog(
            onDismissRequest = { showChangelog = false }, containerColor = MaterialTheme.colorScheme.surfaceContainerHigh, shape = RoundedCornerShape(28.dp),
            title = { Text("更新日志", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.headlineSmall) },
            text = { Box(modifier = Modifier.fillMaxWidth().fillMaxHeight(0.6f)) { MarkdownViewer(content = markdownContent, modifier = Modifier.fillMaxSize()) } },
            confirmButton = { TextButton(onClick = { showChangelog = false }) { Text("知道了", fontWeight = FontWeight.Bold) } }
        )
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
        var qqInput by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showManualAccountDialog = false },
            title = { Text("手动添加账号", fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = qqInput,
                    onValueChange = { qqInput = it.filter { char -> char.isDigit() } },
                    label = { Text("请输入有效 QQ 号") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    if (qqInput.isNotBlank()) {
                        prefManager.setSelectedAccount(qqInput)
                        accounts = accounts + qqInput
                        showManualAccountDialog = false
                        isAccountMenuOpen = false
                        scope.launch {
                            delay(250)
                            viewModel.loadProjects()
                        }
                    }
                }) { Text("确定") }
            },
            dismissButton = {
                TextButton(onClick = { showManualAccountDialog = false }) { Text("取消", color = MaterialTheme.colorScheme.outline) }
            },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
        )
    }
}

// 定义菜单数据结构
data class MenuItemInfo(
    val title: String,
    val icon: ImageVector,
    val tint: Color? = null,
    val onClick: () -> Unit
)

// ── 完美横向分页的底层更多功能菜单 ──
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MoreBottomMenu(
    onImport: () -> Unit,
    onExport: () -> Unit,
    onChangelog: () -> Unit,
    onCredits: () -> Unit,
    onContact: () -> Unit,
    onSponsor: () -> Unit
) {
    val defaultTint = MaterialTheme.colorScheme.onSurface
    val primaryTint = MaterialTheme.colorScheme.primary

    // 若未来增加功能，直接往这里添加即可，会自动生成新页
    val allItems = remember(defaultTint, primaryTint) {
        listOf(
            MenuItemInfo("导入", Icons.AutoMirrored.Outlined.Input, defaultTint, onImport),
            MenuItemInfo("导出", Icons.Outlined.Output, defaultTint, onExport),
            MenuItemInfo("日志", Icons.Outlined.History, defaultTint, onChangelog),
            MenuItemInfo("鸣谢", Icons.Outlined.Group, defaultTint, onCredits),
            MenuItemInfo("联系", Icons.AutoMirrored.Outlined.Chat, defaultTint, onContact),
            MenuItemInfo("赞助", Icons.Outlined.Favorite, primaryTint, onSponsor)
        )
    }

    // 每页 6 个功能 (2行 x 3列)
    val pages = allItems.chunked(6)
    val pagerState = rememberPagerState(pageCount = { pages.size })

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp)
            .padding(top = 32.dp, bottom = 16.dp)
    ) {
        Text(
            text = "更多功能",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.ExtraBold,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = "项目管理与高级支持",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.outline,
            modifier = Modifier.padding(top = 4.dp, bottom = 16.dp)
        )

        // 核心 Pager 区域
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.weight(1f).fillMaxWidth()
        ) { pageIndex ->
            val pageItems = pages[pageIndex]
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // 第一行 (前3个)
                Row(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    for (i in 0..2) {
                        if (i < pageItems.size) {
                            val item = pageItems[i]
                            MenuGridCard(
                                title = item.title,
                                icon = item.icon,
                                tint = item.tint ?: defaultTint,
                                modifier = Modifier.weight(1f).aspectRatio(1f),
                                onClick = item.onClick
                            )
                        } else {
                            // 保持布局对称的占位
                            Spacer(modifier = Modifier.weight(1f).aspectRatio(1f))
                        }
                    }
                }
                
                // 第二行 (后3个)
                Row(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    for (i in 3..5) {
                        if (i < pageItems.size) {
                            val item = pageItems[i]
                            MenuGridCard(
                                title = item.title,
                                icon = item.icon,
                                tint = item.tint ?: defaultTint,
                                modifier = Modifier.weight(1f).aspectRatio(1f),
                                onClick = item.onClick
                            )
                        } else {
                            Spacer(modifier = Modifier.weight(1f).aspectRatio(1f))
                        }
                    }
                }
            }
        }

        // 分页指示器（仅在页数 > 1 时显示）
        if (pages.size > 1) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 16.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                repeat(pages.size) { iteration ->
                    val color = if (pagerState.currentPage == iteration) 
                        MaterialTheme.colorScheme.primary 
                    else 
                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.3f)
                    
                    val width = if (pagerState.currentPage == iteration) 16.dp else 6.dp
                    
                    Box(
                        modifier = Modifier
                            .padding(horizontal = 3.dp)
                            .clip(CircleShape)
                            .background(color)
                            .height(6.dp)
                            .animateContentSize()
                            .width(width)
                    )
                }
            }
        }
    }
}

@Composable
fun MenuGridCard(
    title: String, 
    icon: ImageVector, 
    tint: Color, 
    modifier: Modifier = Modifier, 
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(icon, contentDescription = title, modifier = Modifier.size(28.dp), tint = tint)
            Spacer(modifier = Modifier.height(10.dp))
            Text(title, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = tint)
        }
    }
}

// 底部账号抽屉组件
@Composable
fun AccountDrawerMenu(
    accounts: List<String>,
    selectedAccount: String?,
    onAccountSelect: (String) -> Unit,
    prefManager: PreferenceManager,
    onRetry: () -> Unit,
    onManualAdd: () -> Unit
) {
    val userInfoMap = remember { mutableStateMapOf<String, Map<String, String>>() }

    LaunchedEffect(accounts) {
        accounts.forEach { acc ->
            if (!userInfoMap.containsKey(acc)) {
                launch {
                    val cached = prefManager.getCachedQqInfo(acc)
                    if (cached != null) {
                        userInfoMap[acc] = cached
                    } else {
                        val info = fetchQqInfo(acc)
                        userInfoMap[acc] = info
                        prefManager.saveCachedQqInfo(acc, info)
                    }
                }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxHeight()
            .width(260.dp) 
            .padding(top = 64.dp, bottom = 24.dp, start = 20.dp, end = 16.dp)
    ) {
        Text(
            text = "工作账号",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.ExtraBold,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = "管理和切换您的 QFun 运行环境",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.outline,
            modifier = Modifier.padding(top = 4.dp, bottom = 24.dp)
        )

        if (accounts.isEmpty()) {
            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(horizontal = 16.dp)) {
                    Icon(Icons.Outlined.ErrorOutline, null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(48.dp))
                    Spacer(Modifier.height(16.dp))
                    Text("未检测到有效账号", color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    Text("可能由于 QQ 未强行停止导致伴生服务未生效", 
                         color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(24.dp))
                    
                    Row {
                        OutlinedButton(onClick = onRetry, modifier = Modifier.weight(1f)) {
                            Text("重试", fontSize = 13.sp)
                        }
                        Spacer(Modifier.width(8.dp))
                        Button(onClick = onManualAdd, modifier = Modifier.weight(1f)) {
                            Text("手动", fontSize = 13.sp)
                        }
                    }
                }
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier.weight(1f)
            ) {
                items(accounts) { acc ->
                    val isSelected = acc == selectedAccount || (selectedAccount == null && acc == accounts.firstOrNull())
                    val info = userInfoMap[acc]
                    
                    val nickname = info?.get("nickname") ?: acc
                    val avatarUrl = info?.get("avatar_url") ?: "http://q1.qlogo.cn/g?b=qq&nk=$acc&s=640"
                    val desc = info?.get("long_nick")?.takeIf { it.isNotBlank() } ?: "QQ 账号"

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .background(if (isSelected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
                            .clickable { onAccountSelect(acc) }
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AsyncImage(
                            model = avatarUrl,
                            contentDescription = "QQ Avatar",
                            modifier = Modifier
                                .size(50.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                        )
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = nickname, 
                                fontWeight = FontWeight.Bold, 
                                fontSize = 16.sp,
                                color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = desc, 
                                fontSize = 12.sp, 
                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
            
            Button(
                onClick = onManualAdd,
                modifier = Modifier.fillMaxWidth().height(48.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh, contentColor = MaterialTheme.colorScheme.primary)
            ) {
                Icon(Icons.Default.Add, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("添加其他账号", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SponsorImageDialog(type: Int, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val isWechat = type == 1
    val title = if (isWechat) "微信赞赏" else "支付宝赞助"
    val resName = if (isWechat) "wechat_pay" else "alipay"
    val resId = remember { context.resources.getIdentifier(resName, "drawable", context.packageName) }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.9f)).clickable { onDismiss() }, contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(title, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                Text("长按二维码保存图片", color = Color.Gray, fontSize = 14.sp)
                Spacer(Modifier.height(32.dp))
                
                if (resId != 0) {
                    Image(
                        painter = painterResource(id = resId),
                        contentDescription = title,
                        modifier = Modifier
                            .fillMaxWidth(0.85f)
                            .aspectRatio(1f)
                            .clip(RoundedCornerShape(16.dp))
                            .combinedClickable(
                                onClick = {}, 
                                onLongClick = {
                                    saveImageToGallery(context, resId, "${resName}_qrcode.jpg")
                                }
                            )
                    )
                } else {
                    Box(modifier = Modifier.fillMaxWidth(0.85f).aspectRatio(1f).background(Color.DarkGray, RoundedCornerShape(16.dp)), contentAlignment = Alignment.Center) {
                        Text("图片资源丢失", color = Color.White)
                    }
                }
            }
        }
    }
}

private fun saveImageToGallery(context: Context, resId: Int, filename: String) {
    try {
        val bitmap = ContextCompat.getDrawable(context, resId)?.toBitmap() ?: return
        val resolver = context.contentResolver
        val contentValues = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, filename)
            put(MediaStore.MediaColumns.MIME_TYPE, "image/jpeg")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/QFun")
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
        }
        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        } else {
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        }
        val imageUri = resolver.insert(collection, contentValues)
        if (imageUri != null) {
            resolver.openOutputStream(imageUri).use { out ->
                if (out != null) {
                    bitmap.compress(Bitmap.CompressFormat.JPEG, 100, out)
                }
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                contentValues.clear()
                contentValues.put(MediaStore.MediaColumns.IS_PENDING, 0)
                resolver.update(imageUri, contentValues, null, null)
            }
            ToastManager.show("已保存到相册")
        } else {
            ToastManager.show("保存失败，请检查存储权限")
        }
    } catch (e: Exception) {
        ToastManager.show("保存失败: ${e.message}")
    }
}

private fun joinQQGroup(context: Context, key: String) {
    val intent = Intent().apply {
        data = Uri.parse("mqqapi://card/show_pslcard?src_type=internal&version=1&uin=$key&card_type=group&source=qrcode")
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    try {
        context.startActivity(intent)
    } catch (e: Exception) {
        ToastManager.show("未安装QQ或无法启动")
    }
}

private val okHttpClient by lazy {
    OkHttpClient.Builder().connectTimeout(5, TimeUnit.SECONDS).readTimeout(5, TimeUnit.SECONDS).build()
}

private suspend fun fetchQqInfo(qq: String): Map<String, String> = withContext(Dispatchers.IO) {
    try {
        val request = Request.Builder().url("https://uapis.cn/api/v1/social/qq/userinfo?qq=$qq").header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64)").build()
        okHttpClient.newCall(request).execute().use { response ->
            if (response.isSuccessful) {
                val json = JSONObject(response.body?.string() ?: "{}")
                mapOf("nickname" to json.optString("nickname", qq), "avatar_url" to json.optString("avatar_url", "http://q1.qlogo.cn/g?b=qq&nk=$qq&s=640"), "long_nick" to json.optString("long_nick", "QQ 账号"))
            } else {
                mapOf("nickname" to qq, "avatar_url" to "http://q1.qlogo.cn/g?b=qq&nk=$qq&s=640", "long_nick" to "QQ 账号")
            }
        }
    } catch (e: Exception) {
        mapOf("nickname" to qq, "avatar_url" to "http://q1.qlogo.cn/g?b=qq&nk=$qq&s=640", "long_nick" to "QQ 账号")
    }
}