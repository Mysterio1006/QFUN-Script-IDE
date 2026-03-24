package qfun.script.ide.files

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import qfun.script.ide.core.utils.QFunBridgeClient
import java.io.File

// ─── 数据模型
data class FileNode(
    val file: File,
    val isDirectory: Boolean,
    val lastModified: Long = 0L,
    val size: Long = 0L
)

// ─── 文件树入口
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FileTree(
    rootPath: String,
    fileFontSize: Float,
    fileIconSize: Float,
    modifier: Modifier = Modifier,
    onFileClick: (File) -> Unit
) {
    val rootNode = remember(rootPath) { FileNode(File(rootPath), true) }
    var expandedNodes by remember(rootPath) { mutableStateOf(setOf(rootPath)) }
    val scope = rememberCoroutineScope()

    suspend fun getFileList(path: String): List<FileNode>? = withContext(Dispatchers.IO) {
        val isProtected = path.contains("/Android/data/")
        try {
            if (isProtected) {
                QFunBridgeClient.listFiles(path)
                    .sortedWith(compareBy({ !it.isDirectory }, { it.file.name.lowercase() }))
            } else {
                val file = File(path)
                if (file.exists() && file.isDirectory) {
                    file.listFiles()
                        ?.map { FileNode(it, it.isDirectory) }
                        ?.sortedWith(compareBy({ !it.isDirectory }, { it.file.name.lowercase() }))
                } else null
            }
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    fun refreshDirectory(targetPath: String) {
        scope.launch {
            if (expandedNodes.contains(targetPath)) {
                expandedNodes = expandedNodes - targetPath
                kotlinx.coroutines.delay(50)
                expandedNodes = expandedNodes + targetPath
            }
        }
    }

    var showBottomSheet by remember { mutableStateOf(false) }
    var selectedFileNode by remember { mutableStateOf<FileNode?>(null) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var showRenameDialog by remember { mutableStateOf(false) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var createIsFile by remember { mutableStateOf(true) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 80.dp)
    ) {
        item {
            FileNodeItem(
                node = rootNode,
                depth = 0,
                fileFontSize = fileFontSize,
                fileIconSize = fileIconSize,
                expandedNodes = expandedNodes,
                onToggle = {
                    expandedNodes = if (expandedNodes.contains(it.file.path)) {
                        expandedNodes - it.file.path
                    } else {
                        expandedNodes + it.file.path
                    }
                },
                onFileClick = onFileClick,
                onLongClick = {
                    selectedFileNode = it
                    showBottomSheet = true
                },
                getFileList = { getFileList(it) },
                isRoot = true
            )
        }
    }

    fun performOp(action: suspend () -> Unit, parentPath: String) {
        scope.launch {
            try {
                withContext(Dispatchers.IO) { action() }
                refreshDirectory(parentPath)
            } catch (e: Exception) { e.printStackTrace() }
        }
    }

    if (showBottomSheet && selectedFileNode != null) {
        ModalBottomSheet(onDismissRequest = { showBottomSheet = false }, dragHandle = null) {
            FileActionBottomSheet(
                node = selectedFileNode!!,
                onDismiss = { showBottomSheet = false },
                onDeleteRequest = { showDeleteDialog = true },
                onRenameRequest = { showRenameDialog = true },
                onCreateFileRequest = { createIsFile = true; showCreateDialog = true },
                onCreateFolderRequest = { createIsFile = false; showCreateDialog = true }
            )
        }
    }

    if (showDeleteDialog && selectedFileNode != null) {
        val node = selectedFileNode!!
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text("确认删除") },
            text = { Text("确定要删除 ${node.file.name} 吗？") },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteDialog = false; showBottomSheet = false
                        val parent = node.file.parent ?: rootPath
                        performOp({
                            val path = node.file.absolutePath
                            if (path.contains("/Android/data/")) QFunBridgeClient.deleteFile(path)
                            else node.file.deleteRecursively()
                        }, parent)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("删除") }
            },
            dismissButton = { TextButton(onClick = { showDeleteDialog = false }) { Text("取消") } }
        )
    }

    if (showRenameDialog && selectedFileNode != null) {
        val node = selectedFileNode!!
        InputDialog(
            title = "重命名", label = "新名称", initialValue = node.file.name,
            onDismiss = { showRenameDialog = false },
            onConfirm = { newName ->
                showRenameDialog = false; showBottomSheet = false
                val parent = node.file.parent ?: rootPath
                performOp({
                    val oldPath = node.file.absolutePath
                    val newPath = File(node.file.parent, newName).absolutePath
                    if (oldPath.contains("/Android/data/")) QFunBridgeClient.renameFile(oldPath, newPath)
                    else node.file.renameTo(File(newPath))
                }, parent)
            }
        )
    }

    if (showCreateDialog && selectedFileNode != null) {
        val node = selectedFileNode!!
        val targetParent = if (node.isDirectory) node.file else node.file.parentFile ?: File(rootPath)
        InputDialog(
            title = if (createIsFile) "新建文件" else "新建文件夹", label = "名称",
            onDismiss = { showCreateDialog = false },
            onConfirm = { name ->
                showCreateDialog = false; showBottomSheet = false
                performOp({
                    val tPath = File(targetParent, name).absolutePath
                    if (tPath.contains("/Android/data/")) {
                        QFunBridgeClient.createFile(tPath, !createIsFile)
                    } else {
                        if (createIsFile) File(tPath).createNewFile() else File(tPath).mkdirs()
                    }
                }, if (node.isDirectory) node.file.absolutePath else node.file.parent ?: rootPath)
            }
        )
    }
}

// ─── 文件树节点 ───────────────────────────────────────────────────────────────

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FileNodeItem(
    node: FileNode,
    depth: Int,
    fileFontSize: Float,
    fileIconSize: Float,
    expandedNodes: Set<String>,
    onToggle: (FileNode) -> Unit,
    onFileClick: (File) -> Unit,
    onLongClick: (FileNode) -> Unit,
    getFileList: suspend (String) -> List<FileNode>?,
    isRoot: Boolean = false
) {
    val isExpanded = expandedNodes.contains(node.file.path)
    val arrowRotation by animateFloatAsState(
        targetValue = if (isExpanded) 90f else 0f,
        animationSpec = tween(150),
        label = "arrow"
    )

    val children by produceState<List<FileNode>>(
        initialValue = emptyList(),
        key1 = isExpanded,
        key2 = node.file.path
    ) {
        if (isExpanded && node.isDirectory) {
            value = getFileList(node.file.path) ?: emptyList()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            // 利用 padding 产生层级缩进，去除所有的背景颜色包裹，保持清爽
            .padding(
                start = if (depth > 0) 16.dp else 8.dp, 
                end = 8.dp
            )
    ) {
        // 当前行的内容和点击热区
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 40.dp)
                // 仅给这一行赋予独立的圆角矩形水波纹反馈
                .clip(RoundedCornerShape(8.dp))
                .combinedClickable(
                    onClick = {
                        if (!node.isDirectory) onFileClick(node.file)
                        else onToggle(node)
                    },
                    onLongClick = { onLongClick(node) }
                )
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // 展开箭头
            if (node.isDirectory) {
                Icon(
                    Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    modifier = Modifier
                        .size(fileIconSize.dp * 0.8f) // 箭头稍小于主体图标
                        .rotate(arrowRotation),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Spacer(modifier = Modifier.size(fileIconSize.dp * 0.8f))
            }

            Spacer(Modifier.width(6.dp))

            val icon = if (node.isDirectory) {
                if (isExpanded) Icons.Default.FolderOpen else Icons.Default.Folder
            } else Icons.Outlined.Description
            val tint = if (node.isDirectory) MaterialTheme.colorScheme.primary
                       else MaterialTheme.colorScheme.outline

            // 文件夹/文件 图标
            Icon(
                icon, null,
                modifier = Modifier.size(fileIconSize.dp),
                tint = tint
            )
            
            Spacer(Modifier.width(10.dp))

            // 文件名
            Text(
                text = node.file.name,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                fontSize = fileFontSize.sp,
                fontWeight = if (isRoot) FontWeight.Bold else FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
        }

        // 子节点展开区域
        AnimatedVisibility(
            visible = isExpanded,
            enter = expandVertically(tween(160)) + fadeIn(tween(160)),
            exit = shrinkVertically(tween(160)) + fadeOut(tween(160))
        ) {
            Column {
                children.forEach { child ->
                    FileNodeItem(
                        node = child,
                        depth = depth + 1,
                        fileFontSize = fileFontSize,
                        fileIconSize = fileIconSize,
                        expandedNodes = expandedNodes,
                        onToggle = onToggle,
                        onFileClick = onFileClick,
                        onLongClick = onLongClick,
                        getFileList = getFileList,
                        isRoot = false
                    )
                }
            }
        }
    }
}

// ─── 其他底部操作与输入弹窗 ─────────────────────────────────────────────────────────────
@Suppress("DEPRECATION")
@Composable
fun FileActionBottomSheet(
    node: FileNode,
    onDismiss: () -> Unit,
    onDeleteRequest: () -> Unit,
    onCreateFileRequest: () -> Unit,
    onCreateFolderRequest: () -> Unit,
    onRenameRequest: () -> Unit,
) {
    val clipboardManager = LocalClipboardManager.current
    val context = LocalContext.current

    Column(modifier = Modifier.padding(vertical = 12.dp)) {
        if (node.isDirectory) {
            ActionItem(Icons.Default.Description, "新建文件") { onCreateFileRequest(); onDismiss() }
            ActionItem(Icons.Default.CreateNewFolder, "新建文件夹") { onCreateFolderRequest(); onDismiss() }
        }
        ActionItem(Icons.Default.Edit, "重命名") { onRenameRequest(); onDismiss() }
        ActionItem(Icons.Default.ContentCopy, "复制路径") {
            clipboardManager.setText(AnnotatedString(node.file.absolutePath))
            Toast.makeText(context, "已复制路径", Toast.LENGTH_SHORT).show()
            onDismiss()
        }
        ActionItem(Icons.Default.Delete, "删除", MaterialTheme.colorScheme.error) {
            onDeleteRequest(); onDismiss()
        }
    }
}

@Composable
private fun ActionItem(
    icon: ImageVector,
    text: String,
    color: Color = Color.Unspecified,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(onClick = onClick)
            .padding(horizontal = 24.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = if (color != Color.Unspecified) color else LocalContentColor.current)
        Spacer(Modifier.width(16.dp))
        Text(text, color = if (color != Color.Unspecified) color else LocalContentColor.current)
    }
}

@Composable
fun InputDialog(
    title: String,
    label: String,
    initialValue: String = "",
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var text by remember { mutableStateOf(initialValue) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                label = { Text(label) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = { Button(onClick = { if (text.isNotBlank()) onConfirm(text) }) { Text("确认") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } }
    )
}