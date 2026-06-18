package qfun.script.ide.ui.editor.components

import androidx.compose.animation.*
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BrokenImage
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.SubcomposeAsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import qfun.script.ide.ui.editor.viewmodel.EditorViewModel
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditorTabs(
    modifier: Modifier = Modifier,
    viewModel: EditorViewModel,
    isDark: Boolean
) {
    val openFiles = viewModel.openFiles
    val activeFileIndex = viewModel.activeFileIndex
    val scope = rememberCoroutineScope()
    var expandedTabIndex by remember { mutableStateOf<Int?>(null) }

    val editorBgColor = if (isDark) Color(0xFF141414) else Color(0xFFFAFAFA)
    val tabBarColor   = Color(0xFF282828)
    val activeTabColor   = Color(0xFFE8E8E8)
    val inactiveTabColor = Color(0xFF7A7A7A)
    val indicatorColor   = Color(0xFF64B5F6)

    val pagerState = rememberPagerState(
        initialPage = activeFileIndex.coerceIn(0, maxOf(0, openFiles.size - 1)),
        pageCount = { openFiles.size }
    )

    LaunchedEffect(activeFileIndex) {
        if (openFiles.isNotEmpty() &&
            activeFileIndex in openFiles.indices &&
            pagerState.currentPage != activeFileIndex
        ) pagerState.scrollToPage(activeFileIndex)
    }

    LaunchedEffect(pagerState.currentPage) {
        if (openFiles.isNotEmpty() && pagerState.currentPage != activeFileIndex)
            viewModel.changeActiveFileIndex(pagerState.currentPage)
    }

    Column(modifier = modifier) {
        if (openFiles.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize().background(editorBgColor))
        } else {
            SecondaryScrollableTabRow(
                selectedTabIndex = activeFileIndex.coerceIn(0, openFiles.size - 1),
                modifier = Modifier.height(40.dp), // 适当降低整体栏高度，避免空间过分占用
                edgePadding = 0.dp,
                divider = {},
                containerColor = tabBarColor,
                contentColor = activeTabColor,
                indicator = {
                    val safeIndex = activeFileIndex.coerceIn(0, maxOf(0, openFiles.size - 1))
                    // Compose M3 1.3.0+: tabIndicatorOffset 现在直接接收 selectedTabIndex Int 索引
                    TabRowDefaults.SecondaryIndicator(
                        modifier = Modifier.tabIndicatorOffset(safeIndex),
                        height = 2.dp,
                        color = indicatorColor
                    )
                }
            ) {
                openFiles.forEachIndexed { index, editorState ->
                    val isActive = activeFileIndex == index
                    val isModified = editorState.isModified

                    // 仅采用指示点脉冲来标注未保存状态
                    val dotAlpha by animateFloatAsState(
                        targetValue = if (isModified) 1f else 0f,
                        animationSpec = tween(300),
                        label = "dotAlpha_$index"
                    )

                    Box {
                        Tab(
                            selected = isActive,
                            onClick = {
                                if (isActive) expandedTabIndex = index
                                else scope.launch { pagerState.animateScrollToPage(index) }
                            },
                            modifier = Modifier.height(40.dp) // 自定义 Tab 高度覆盖默认最小值
                        ) {
                            // 通过在一行中摆放名称和绿点，防止默认 icon+text 布局占高过大
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Text(
                                    text = editorState.file.name,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    fontSize = 13.sp,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Normal,
                                    color = if (isActive) activeTabColor else inactiveTabColor
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .graphicsLayer(alpha = dotAlpha)
                                        .background(Color(0xFF4CAF50), CircleShape)
                                )
                            }
                        }

                        DropdownMenu(
                            expanded = expandedTabIndex == index,
                            onDismissRequest = { expandedTabIndex = null },
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                        ) {
                            DropdownMenuItem(
                                text = { Text("关闭此标签", fontSize = 14.sp) },
                                leadingIcon = { Icon(Icons.Default.Close, null, modifier = Modifier.size(18.dp)) },
                                onClick = { expandedTabIndex = null; viewModel.closeFile(index) }
                            )
                            DropdownMenuItem(
                                text = { Text("关闭其他标签", fontSize = 14.sp) },
                                onClick = { expandedTabIndex = null; viewModel.closeOtherFiles(index) }
                            )
                            DropdownMenuItem(
                                text = { Text("关闭全部标签", fontSize = 14.sp) },
                                onClick = { expandedTabIndex = null; viewModel.closeAllFiles() }
                            )
                        }
                    }
                }
            }

            HorizontalDivider(thickness = 0.5.dp, color = Color(0xFF1A1A1A))

            HorizontalPager(
                state = pagerState,
                modifier = Modifier.weight(1f).fillMaxWidth().background(editorBgColor),
                userScrollEnabled = false,
                key = { index ->
                    if (index < openFiles.size) openFiles[index].file.absolutePath else "empty_$index"
                }
            ) { page ->
                if (page in openFiles.indices) {
                    val state = openFiles[page]
                    if (state.isImage) {
                        ImagePreviewView(file = state.file, modifier = Modifier.fillMaxSize())
                    } else {
                        CodeEditorView(
                            modifier = Modifier.fillMaxSize(),
                            state = state,
                            viewModel = viewModel,
                            isDark = isDark
                        )
                    }
                } else {
                    Box(modifier = Modifier.fillMaxSize().background(editorBgColor))
                }
            }
        }
    }
}

@Composable
private fun ImagePreviewView(file: java.io.File, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val isProtected = file.absolutePath.contains("/Android/data/")
    var imageFileToLoad by remember { mutableStateOf<java.io.File?>(null) }
    var loadErrorMsg    by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(file) {
        if (isProtected) {
            loadErrorMsg = "此文件位于 Android/data 受保护目录"
        } else {
            if (file.exists() && file.length() > 0) imageFileToLoad = file
            else loadErrorMsg = "本地文件不存在或无权访问"
        }
    }

    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        when {
            imageFileToLoad == null && loadErrorMsg == null ->
                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
            loadErrorMsg != null ->
                ErrorImageUI(file.name, loadErrorMsg!!)
            else ->
                SubcomposeAsyncImage(
                    model = ImageRequest.Builder(context).data(imageFileToLoad).crossfade(true).build(),
                    contentDescription = file.name,
                    modifier = Modifier.fillMaxSize(0.9f),
                    loading = { Box(contentAlignment = Alignment.Center) { CircularProgressIndicator(color = MaterialTheme.colorScheme.primary) } },
                    error = { ErrorImageUI(file.name, "数据存在，但格式不支持或解析损坏") }
                )
        }
    }
}

@Composable
private fun ErrorImageUI(fileName: String, reason: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Icon(Icons.Default.BrokenImage, "图片损坏",
            modifier = Modifier.size(64.dp), tint = MaterialTheme.colorScheme.error.copy(alpha = 0.8f))
        Spacer(Modifier.height(16.dp))
        Text("无法加载图片", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.error)
        Spacer(Modifier.height(8.dp))
        Text(fileName, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(6.dp))
        Text(reason, style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.error.copy(alpha = 0.8f),
            modifier = Modifier.padding(horizontal = 32.dp))
    }
}