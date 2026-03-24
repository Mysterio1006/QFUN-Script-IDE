package qfun.script.ide.ui.store

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import qfun.script.ide.core.manager.ToastManager
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.pow

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScriptStoreScreen(
    navController: NavController,
    viewModel: ScriptStoreViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val coroutineScope = rememberCoroutineScope()
    val context = LocalContext.current

    var isSearchActive by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }

    var sortOptionIndex by remember { mutableIntStateOf(0) } 
    var isDescending by remember { mutableStateOf(true) }
    
    // 多选模式及下载状态
    var isMultiSelectMode by remember { mutableStateOf(false) }
    var selectedRepos by remember { mutableStateOf(setOf<ScriptRepo>()) }
    var isDownloadingMulti by remember { mutableStateOf(false) }
    var downloadedCount by remember { mutableIntStateOf(0) }
    var downloadComplete by remember { mutableStateOf(false) }

    val sortedRepos = remember(uiState.repos, sortOptionIndex, isDescending, uiState.refreshSeed) {
        val dateFormat1 = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())
        val dateFormat2 = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
        
        fun parseDate(dateStr: String?): Long {
            if (dateStr.isNullOrBlank()) return 0L
            return try {
                if (dateStr.length == 10) dateFormat2.parse(dateStr)?.time ?: 0L
                else dateFormat1.parse(dateStr)?.time ?: 0L
            } catch (e: Exception) { 0L }
        }

        val currentTime = System.currentTimeMillis()
        fun getScore(repo: ScriptRepo): Double {
            val time = parseDate(repo.history.firstOrNull()?.date)
            val daysAgo = maxOf(0.0, (currentTime - time) / (1000.0 * 60 * 60 * 24))
            val downloads = repo.totalDownloads.toDouble()
            val baseScore = (downloads + 1.0) / (daysAgo + 2.0).pow(1.5)
            
            // 随机扰动因子 (0.8 ~ 1.2)
            val randomFactor = java.util.Random(repo.name.hashCode() + uiState.refreshSeed).nextDouble() * 0.4 + 0.8
            return baseScore * randomFactor
        }

        val sorted = when (sortOptionIndex) {
            0 -> uiState.repos.sortedBy { getScore(it) }
            1 -> uiState.repos.sortedBy { it.totalDownloads }
            2 -> uiState.repos.sortedBy { parseDate(it.history.firstOrNull()?.date) }
            else -> uiState.repos
        }
        
        if (isDescending) sorted.reversed() else sorted
    }

    val displayedRepos = remember(sortedRepos, searchQuery) {
        if (searchQuery.isBlank()) sortedRepos
        else sortedRepos.filter { it.name.contains(searchQuery, ignoreCase = true) || it.author.contains(searchQuery, ignoreCase = true) }
    }

    var selectedRepo by remember { mutableStateOf<ScriptRepo?>(null) }
    var downloadingRepo by remember { mutableStateOf<String?>(null) }

    val listState = rememberLazyListState()

    LaunchedEffect(sortOptionIndex, isDescending, searchQuery) {
        if (displayedRepos.isNotEmpty()) {
            listState.scrollToItem(0)
        }
    }

    val downloadAction: (ScriptRepo, ScriptVersion) -> Unit = { repo, version ->
        val (allow, cooldown) = qfun.script.ide.core.utils.AntiSpamManager.checkAccess()
        if (!allow) {
            ToastManager.show("操作频繁，请等待 $cooldown 秒")
        } else if (downloadingRepo == null) {
            downloadingRepo = repo.name
            ToastManager.show("开始获取 ${repo.name}...") 
            coroutineScope.launch {
                viewModel.downloadAndInstallScript(context, version, repo.name) { success, msg ->
                    downloadingRepo = null 
                    ToastManager.show(if (success) "脚本获取成功" else "获取失败: $msg") 
                }
            }
        } else {
            ToastManager.show("当前有任务正在下载中，请稍后") 
        }
    }
    
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    if (isSearchActive) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text("搜索脚本或作者...", fontSize = 14.sp) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().height(48.dp),
                            shape = RoundedCornerShape(24.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = Color.Transparent,
                                unfocusedBorderColor = Color.Transparent,
                                focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                            ),
                            trailingIcon = {
                                if (searchQuery.isNotEmpty()) {
                                    IconButton(onClick = { searchQuery = "" }, modifier = Modifier.size(24.dp)) {
                                        Icon(Icons.Default.Clear, "清除", modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                        )
                    } else {
                        Text("在线脚本", fontWeight = FontWeight.Bold)
                    }
                },
                navigationIcon = {
                    if (!isSearchActive) {
                        IconButton(onClick = { navController.popBackStack() }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, "返回")
                        }
                    }
                },
                actions = {
                    if (isSearchActive) {
                        IconButton(onClick = { isSearchActive = false; searchQuery = "" }) {
                            Icon(Icons.Default.Close, "关闭搜索")
                        }
                    } else {
                        IconButton(onClick = { isSearchActive = true }) {
                            Icon(Icons.Default.Search, "搜索")
                        }
                        IconButton(onClick = { 
                            isMultiSelectMode = !isMultiSelectMode
                            if (!isMultiSelectMode) selectedRepos = emptySet()
                        }) {
                            Icon(Icons.Default.Checklist, "多选下载", tint = if (isMultiSelectMode) MaterialTheme.colorScheme.primary else LocalContentColor.current)
                        }
                        IconButton(onClick = {
                            coroutineScope.launch {
                                listState.animateScrollToItem(0)
                                viewModel.fetchScripts()
                            }
                        }) {
                            Icon(Icons.Default.Refresh, "刷新")
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        },
        floatingActionButton = {
            if (isMultiSelectMode && selectedRepos.isNotEmpty()) {
                ExtendedFloatingActionButton(
                    onClick = {
                        val (allow, cooldown) = qfun.script.ide.core.utils.AntiSpamManager.checkAccess()
                        if (!allow) {
                            ToastManager.show("操作频繁，请等待 $cooldown 秒")
                        } else if (!isDownloadingMulti && !downloadComplete) {
                            isDownloadingMulti = true
                            downloadedCount = 0
                            downloadComplete = false
                            coroutineScope.launch {
                                viewModel.downloadMultipleScripts(
                                    context = context,
                                    repos = selectedRepos.toList(),
                                    onProgress = { count -> downloadedCount = count },
                                    onComplete = {
                                        isDownloadingMulti = false
                                        downloadComplete = true
                                        coroutineScope.launch {
                                            delay(1500)
                                            downloadComplete = false
                                            isMultiSelectMode = false
                                            selectedRepos = emptySet()
                                        }
                                    }
                                )
                            }
                        }
                    },
                    icon = {
                        if (isDownloadingMulti) CircularProgressIndicator(Modifier.size(24.dp), color = MaterialTheme.colorScheme.onPrimary)
                        else if (downloadComplete) Icon(Icons.Default.Check, "完成")
                        else Icon(Icons.Default.Download, "下载")
                    },
                    text = { 
                        Text(
                            text = when {
                                downloadComplete -> "下载完成"
                                isDownloadingMulti -> "下载中... ($downloadedCount/${selectedRepos.size})"
                                else -> "下载已选 (${selectedRepos.size}/10)"
                            },
                            fontWeight = FontWeight.Bold
                        ) 
                    },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
            }
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        Column(modifier = Modifier.padding(padding).fillMaxSize()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                SlidingTabBar(
                    tabs = listOf("综合", "下载量", "时间"),
                    selectedIndex = sortOptionIndex,
                    onTabSelected = { sortOptionIndex = it }
                )
                
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.clip(RoundedCornerShape(50)).clickable { isDescending = !isDescending }.padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = if (isDescending) "降序" else "升序",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.width(4.dp))
                    Icon(
                        imageVector = if (isDescending) Icons.Default.ArrowDownward else Icons.Default.ArrowUpward,
                        contentDescription = "切换顺序",
                        modifier = Modifier.size(16.dp),
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }

            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                when {
                    uiState.isLoading -> {
                        Column(
                            modifier = Modifier.align(Alignment.Center),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.height(16.dp))
                            Text("加载中...", color = MaterialTheme.colorScheme.outline, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                    uiState.error != null -> {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.align(Alignment.Center).padding(32.dp)
                        ) {
                            Text(
                                uiState.error!!,
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodyMedium,
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center
                            )
                            Spacer(Modifier.height(20.dp))
                            Button(onClick = { viewModel.fetchScripts() }) {
                                Icon(Icons.Default.Refresh, null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("重试")
                            }
                        }
                    }
                    else -> {
                        RepoList(
                            repos = displayedRepos,
                            listState = listState,
                            downloadingRepo = downloadingRepo,
                            isMultiSelectMode = isMultiSelectMode,
                            selectedRepos = selectedRepos,
                            onToggleSelect = { repo ->
                                if (selectedRepos.contains(repo)) {
                                    selectedRepos = selectedRepos - repo
                                } else {
                                    if (selectedRepos.size < 10) selectedRepos = selectedRepos + repo
                                    else ToastManager.show("最多支持并发拉取 10 个脚本")
                                }
                            },
                            onDownload = downloadAction,
                            onClick = { repo -> selectedRepo = repo }
                        )
                    }
                }
            }
        }
    }

    if (selectedRepo != null) {
        RepoDetailSheet(
            repo = selectedRepo!!,
            downloadingRepo = downloadingRepo,
            onDownload = { version -> downloadAction(selectedRepo!!, version) },
            onDismiss = { selectedRepo = null }
        )
    }
}

@Composable
fun SlidingTabBar(tabs: List<String>, selectedIndex: Int, onTabSelected: (Int) -> Unit) {
    Box(
        modifier = Modifier
            .height(38.dp)
            .clip(RoundedCornerShape(50))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
            .padding(3.dp)
    ) {
        Row(horizontalArrangement = Arrangement.SpaceEvenly) {
            tabs.forEachIndexed { index, title ->
                val isSelected = index == selectedIndex
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(50))
                        .background(if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent)
                        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onTabSelected(index) }
                        .padding(horizontal = 16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = title,
                        fontSize = 13.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                        color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
fun RepoList(
    repos: List<ScriptRepo>, 
    listState: LazyListState,
    downloadingRepo: String?,
    isMultiSelectMode: Boolean,
    selectedRepos: Set<ScriptRepo>,
    onToggleSelect: (ScriptRepo) -> Unit,
    onDownload: (ScriptRepo, ScriptVersion) -> Unit, 
    onClick: (ScriptRepo) -> Unit
) {
    if (repos.isEmpty()) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("暂无匹配的内容", color = MaterialTheme.colorScheme.outline, style = MaterialTheme.typography.bodyLarge)
            }
        }
        return
    }
    LazyColumn(
        state = listState, 
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 88.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        items(repos, key = { "${it.name}_${it.author}" }) { repo ->
            RepoCard(
                repo = repo, 
                isDownloading = downloadingRepo == repo.name,
                isMultiSelectMode = isMultiSelectMode,
                isSelected = selectedRepos.contains(repo),
                onDownload = { repo.history.firstOrNull()?.let { onDownload(repo, it) } },
                onClick = { 
                    if (isMultiSelectMode) onToggleSelect(repo)
                    else onClick(repo) 
                }
            )
        }
    }
}

@Composable
fun RepoCard(
    repo: ScriptRepo, 
    isDownloading: Boolean, 
    isMultiSelectMode: Boolean,
    isSelected: Boolean,
    onDownload: () -> Unit, 
    onClick: () -> Unit
) {
    ElevatedCard(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.elevatedCardElevation(defaultElevation = 1.dp, pressedElevation = 4.dp)
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AnimatedVisibility(visible = isMultiSelectMode) {
                    Checkbox(
                        checked = isSelected,
                        onCheckedChange = null,
                        modifier = Modifier.padding(end = 12.dp)
                    )
                }

                Column(Modifier.weight(1f)) {
                    Text(repo.name, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Spacer(Modifier.height(3.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.Person, null, modifier = Modifier.size(13.dp), tint = MaterialTheme.colorScheme.outline)
                        Spacer(Modifier.width(3.dp))
                        Text(repo.author, fontSize = 12.sp, color = MaterialTheme.colorScheme.outline, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                Spacer(Modifier.width(8.dp))
                Surface(color = MaterialTheme.colorScheme.primary, shape = RoundedCornerShape(8.dp)) {
                    Text(repo.latestVersion, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp), fontSize = 11.sp, color = MaterialTheme.colorScheme.onPrimary, fontWeight = FontWeight.Bold)
                }
            }

            Spacer(Modifier.height(14.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.CloudDownload, null, modifier = Modifier.size(15.dp), tint = MaterialTheme.colorScheme.outline)
                    Spacer(Modifier.width(4.dp))
                    Text("${repo.totalDownloads} 次下载", fontSize = 12.sp, color = MaterialTheme.colorScheme.outline)
                }

                if (!isMultiSelectMode) {
                    Button(
                        onClick = onDownload,
                        enabled = !isDownloading,
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                        modifier = Modifier.height(34.dp),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        )
                    ) {
                        if (isDownloading) {
                            CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                            Spacer(Modifier.width(6.dp))
                            Text("获取中", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                        } else {
                            Icon(Icons.Default.Download, null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("获取", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RepoDetailSheet(
    repo: ScriptRepo, 
    downloadingRepo: String?,
    onDownload: (ScriptVersion) -> Unit, 
    onDismiss: () -> Unit
) {
    val isDownloading = downloadingRepo == repo.name

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        dragHandle = { BottomSheetDefaults.DragHandle() }
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp).padding(bottom = 36.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column {
                    Text(repo.name, fontSize = 22.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                    Text("由 ${repo.author} 开发 · 总下载: ${repo.totalDownloads}", fontSize = 13.sp, color = MaterialTheme.colorScheme.outline)
                }
            }

            Spacer(Modifier.height(24.dp))
            Text("历史版本 (点击卡片展开详情)", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.height(12.dp))

            if (repo.history.isEmpty()) {
                Text("暂无版本记录", color = MaterialTheme.colorScheme.outline, style = MaterialTheme.typography.bodyMedium)
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(repo.history, key = { it.version }) { version ->
                        var expanded by remember { mutableStateOf(false) }

                        Card(
                            onClick = { expanded = !expanded },
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().animateContentSize() 
                        ) {
                            Row(
                                Modifier.fillMaxWidth().padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(version.version, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurface)
                                        Spacer(Modifier.width(8.dp))
                                        Text(version.date, fontSize = 11.sp, color = MaterialTheme.colorScheme.outline)
                                    }
                                    if (version.desc.isNotBlank()) {
                                        Spacer(Modifier.height(5.dp))
                                        Text(
                                            version.desc,
                                            fontSize = 12.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = if (expanded) Int.MAX_VALUE else 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                Spacer(Modifier.width(8.dp))
                                Box(modifier = Modifier.clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null
                                ) {}) {
                                    FilledIconButton(
                                        onClick = { onDownload(version) },
                                        enabled = !isDownloading,
                                        colors = IconButtonDefaults.filledIconButtonColors(
                                            containerColor = MaterialTheme.colorScheme.primary,
                                            contentColor = MaterialTheme.colorScheme.onPrimary
                                        )
                                    ) {
                                        if (isDownloading) {
                                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                                        } else {
                                            Icon(Icons.Default.Download, "下载", modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}