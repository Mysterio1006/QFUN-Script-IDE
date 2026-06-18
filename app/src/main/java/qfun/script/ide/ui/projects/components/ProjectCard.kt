package qfun.script.ide.ui.projects.components

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material.icons.automirrored.outlined.Label
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import qfun.script.ide.core.model.ProjectItem
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

// ── 可复用：带弹跳缩放的 IconButton ────────────────────────────────
@Composable
private fun BouncyIconButton(
    onClick: () -> Unit,
    content: @Composable () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.78f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessHigh
        ),
        label = "iconBounce"
    )
    IconButton(
        onClick = onClick,
        interactionSource = interactionSource,
        modifier = Modifier.scale(scale)
    ) { content() }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProjectCard(
    modifier: Modifier = Modifier,
    item: ProjectItem,
    isPinned: Boolean,
    isMultiSelectMode: Boolean,
    isSelected: Boolean,
    cardBgColor: Color,
    contentColor: Color,
    onSwipeRight: () -> Unit,
    onClick: () -> Unit,
    onDelete: () -> Unit,
    onRename: (String, String) -> Unit,
    onPin: () -> Unit
) {
    var showDetails by remember { mutableStateOf(false) }
    var showRename by remember { mutableStateOf(false) }
    var renameInput by remember { mutableStateOf(item.name) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    val dateString = remember(item.lastModified) {
        if (item.lastModified <= 0L) "未知时间"
        else SimpleDateFormat("MM-dd HH:mm", Locale.getDefault()).format(Date(item.lastModified))
    }

    val sizeString = remember(item.size) {
        val sizeKB = item.size / 1024.0
        if (sizeKB >= 1024) {
            String.format(Locale.getDefault(), "%.2f MB", sizeKB / 1024.0)
        } else {
            String.format(Locale.getDefault(), "%.1f KB", sizeKB)
        }
    }

    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val menuWidthPx = with(density) { 200.dp.toPx() }
    val offsetX = remember { Animatable(0f) }

    // 卡片整体点击缩放反馈
    var isCardPressed by remember { mutableStateOf(false) }
    val cardScale by animateFloatAsState(
        targetValue = if (isCardPressed) 0.975f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessHigh),
        label = "cardScale"
    )

    // 多选时复选框入场动画
    val checkboxAlpha by animateFloatAsState(
        targetValue = if (isMultiSelectMode) 1f else 0f,
        animationSpec = tween(200),
        label = "checkboxAlpha"
    )

    // 选中态背景高亮
    val selectedBg by animateColorAsState(
        targetValue = if (isSelected && isMultiSelectMode)
            MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
        else Color.Transparent,
        animationSpec = tween(200),
        label = "selectedBg"
    )

    // 进入多选模式时强制复位滑动
    LaunchedEffect(isMultiSelectMode) {
        if (isMultiSelectMode && offsetX.value != 0f) offsetX.snapTo(0f)
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .scale(cardScale)
            .clip(RoundedCornerShape(20.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
    ) {
        // 背景操作按钮（非多选时）
        if (!isMultiSelectMode) {
            Row(
                modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                BouncyIconButton(onClick = { scope.launch { offsetX.animateTo(0f) }; onPin() }) {
                    Icon(
                        if (isPinned) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                        "置顶", tint = MaterialTheme.colorScheme.primary
                    )
                }
                BouncyIconButton(onClick = { scope.launch { offsetX.animateTo(0f) }; showRename = true }) {
                    Icon(Icons.Default.Edit, "重命名", tint = MaterialTheme.colorScheme.secondary)
                }
                BouncyIconButton(onClick = { scope.launch { offsetX.animateTo(0f) }; showDeleteConfirm = true }) {
                    Icon(Icons.Default.Delete, "删除", tint = MaterialTheme.colorScheme.error)
                }
                Spacer(Modifier.width(12.dp))
            }
        }

        Card(
            modifier = Modifier
                .offset { IntOffset(offsetX.value.roundToInt(), 0) }
                .fillMaxWidth()
                .background(selectedBg)
                .pointerInput(isMultiSelectMode) {
                    if (isMultiSelectMode) return@pointerInput
                    detectHorizontalDragGestures(
                        onDragEnd = {
                            scope.launch {
                                when {
                                    offsetX.value > 100f -> {
                                        onSwipeRight()
                                        offsetX.animateTo(0f, spring())
                                    }
                                    offsetX.value < -menuWidthPx / 2 ->
                                        offsetX.animateTo(-menuWidthPx, spring())
                                    else ->
                                        offsetX.animateTo(0f, spring())
                                }
                            }
                        },
                        onHorizontalDrag = { _, dragAmount ->
                            scope.launch {
                                offsetX.snapTo((offsetX.value + dragAmount).coerceIn(-menuWidthPx, 200f))
                            }
                        }
                    )
                }
                .pointerInput(isMultiSelectMode) {
                    detectTapGestures(
                        onPress = {
                            isCardPressed = true
                            tryAwaitRelease()
                            isCardPressed = false
                        },
                        onTap = {
                            if (offsetX.value < 0f) scope.launch { offsetX.animateTo(0f) }
                            else onClick()
                        },
                        onLongPress = { if (!isMultiSelectMode) showDetails = true }
                    )
                },
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = cardBgColor, contentColor = contentColor),
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // 复选框（带淡入淡出 + 宽度动画）
                AnimatedVisibility(
                    visible = isMultiSelectMode,
                    enter = expandHorizontally(animationSpec = spring(stiffness = Spring.StiffnessMedium)) + fadeIn(),
                    exit = shrinkHorizontally() + fadeOut()
                ) {
                    Checkbox(
                        checked = isSelected, onCheckedChange = null,
                        modifier = Modifier
                            .padding(end = 12.dp)
                            .graphicsLayer { alpha = checkboxAlpha }
                    )
                }

                // 图标容器 — 选中时微脉冲
                val iconScale by animateFloatAsState(
                    targetValue = if (isSelected && isMultiSelectMode) 0.88f else 1f,
                    animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
                    label = "iconScale"
                )
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .scale(iconScale)
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Default.FolderOpen, null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(24.dp)
                    )
                }

                Spacer(modifier = Modifier.width(16.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        // 置顶图标动画出现
                        AnimatedVisibility(
                            visible = isPinned && !isMultiSelectMode,
                            enter = slideInHorizontally { -it } + fadeIn(),
                            exit = slideOutHorizontally { -it } + fadeOut()
                        ) {
                            Row {
                                Icon(
                                    Icons.Filled.PushPin, null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                            }
                        }
                        Text(
                            text = item.name,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "v${item.version} · ${item.author.ifBlank { "未知" }}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier
                                .background(
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.1f),
                                    RoundedCornerShape(4.dp)
                                )
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = dateString,
                            style = MaterialTheme.typography.bodySmall,
                            fontSize = 12.sp,
                            color = contentColor.copy(alpha = 0.5f),
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }

    // ── 详情对话框（缩放入场）─────────────────────────────────────
    if (showDetails) {
        Dialog(
            onDismissRequest = { showDetails = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            var detailVisible by remember { mutableStateOf(false) }
            LaunchedEffect(Unit) { detailVisible = true }
            AnimatedVisibility(
                visible = detailVisible,
                enter = scaleIn(
                    initialScale = 0.88f,
                    animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium)
                ) + fadeIn(animationSpec = tween(180)),
                exit = scaleOut(targetScale = 0.92f) + fadeOut(animationSpec = tween(120))
            ) {
                Card(
                    modifier = Modifier.fillMaxWidth(0.85f).fillMaxHeight(0.7f),
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(modifier = Modifier.padding(24.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(bottom = 16.dp)
                        ) {
                            Box(
                                modifier = Modifier.size(40.dp).clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Outlined.Description, null, tint = MaterialTheme.colorScheme.primary)
                            }
                            Spacer(Modifier.width(12.dp))
                            Text(
                                "脚本详情", fontWeight = FontWeight.ExtraBold,
                                fontSize = 20.sp, color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            DetailItem(Icons.Outlined.Info,     "名称", item.name)
                            DetailItem(Icons.Outlined.Tag,      "ID",   item.id.ifBlank { "未配置" })
                            DetailItem(Icons.Outlined.Person,   "作者", item.author)
                            DetailItem(Icons.AutoMirrored.Outlined.Label,    "版本", item.version)
                            DetailItem(Icons.Outlined.Schedule, "修改", dateString)
                            DetailItem(Icons.Outlined.SdStorage, "大小", sizeString)
                            HorizontalDivider(
                                Modifier.padding(vertical = 4.dp),
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                            )
                            Text("简介", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                            Text(
                                item.description.ifBlank { "该脚本暂无简介" },
                                fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, lineHeight = 20.sp
                            )
                        }
                        Spacer(Modifier.height(24.dp))
                        Button(
                            onClick = { showDetails = false },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp)
                        ) { Text("关闭") }
                    }
                }
            }
        }
    }

    // ── 重命名对话框 ──────────────────────────────────────────────
    if (showRename) {
        AlertDialog(
            onDismissRequest = { showRename = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = RoundedCornerShape(20.dp),
            title = { Text("重命名", fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = renameInput, onValueChange = { renameInput = it },
                    singleLine = true, label = { Text("新名称") },
                    modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp)
                )
            },
            confirmButton = {
                Button(
                    onClick = { showRename = false; onRename(item.name, renameInput) },
                    shape = RoundedCornerShape(10.dp)
                ) { Text("确定") }
            },
            dismissButton = { TextButton(onClick = { showRename = false }) { Text("取消") } }
        )
    }

    // ── 删除确认对话框（带弹跳缩放）──────────────────────────────
    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = RoundedCornerShape(20.dp),
            title = { Text("删除脚本", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "确定要删除「${item.name}」吗？此操作不可撤销。",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                var delPressed by remember { mutableStateOf(false) }
                val delScale by animateFloatAsState(
                    targetValue = if (delPressed) 0.92f else 1f,
                    animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
                    label = "delBtnScale"
                )
                Button(
                    onClick = { delPressed = true; showDeleteConfirm = false; onDelete() },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.scale(delScale), shape = RoundedCornerShape(10.dp)
                ) { Text("删除", fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text("取消", color = MaterialTheme.colorScheme.onSurface)
                }
            }
        )
    }
}

@Composable
fun DetailItem(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, value: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.outline)
        Spacer(Modifier.width(8.dp))
        Text(label, fontSize = 13.sp, color = MaterialTheme.colorScheme.outline, modifier = Modifier.width(40.dp))
        Text(
            value, fontSize = 14.sp, fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis
        )
    }
}
