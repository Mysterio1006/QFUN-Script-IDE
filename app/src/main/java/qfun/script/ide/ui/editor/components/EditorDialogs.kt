package qfun.script.ide.ui.editor.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.automirrored.filled.InsertDriveFile
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import qfun.script.ide.ui.editor.viewmodel.ActiveDialog
import qfun.script.ide.ui.editor.viewmodel.EditorViewModel
import qfun.script.ide.ui.theme.ApplySystemBarsTheme // <-- 导入状态栏控制工具
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditorDialogsHandler(
    uiState: qfun.script.ide.ui.editor.viewmodel.EditorUiState,
    viewModel: EditorViewModel,
    navController: androidx.navigation.NavController
) {
    val context = LocalContext.current

    when (uiState.activeDialog) {
        is ActiveDialog.CreateFile -> {
            CreateFileDialog(
                onDismiss = { viewModel.dismissDialog() },
                onCreate = { name, isFile -> viewModel.createNewItem(name, isFile) }
            )
        }
        is ActiveDialog.RecentProjects -> {
            val recentProjects by viewModel.recentProjects.collectAsState()
            ModalBottomSheet(
                onDismissRequest = { viewModel.dismissDialog() },
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                dragHandle = null
            ) {
                // 【核心修复】：为 ModalBottomSheet 独属的全新 Window 应用隐藏状态栏策略
                ApplySystemBarsTheme() 

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 36.dp)
                ) {
                    Text(
                        text = "最近打开",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)
                    )
                    if (recentProjects.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(32.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                "暂无最近打开的项目",
                                color = MaterialTheme.colorScheme.outline,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    } else {
                        LazyColumn {
                            items(items = recentProjects, key = { it }) { path ->
                                ListItem(
                                    headlineContent = {
                                        Text(
                                            File(path).name,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            fontWeight = FontWeight.Medium
                                        )
                                    },
                                    supportingContent = {
                                        Text(
                                            path,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.outline
                                        )
                                    },
                                    leadingContent = {
                                        Icon(
                                            Icons.Default.FolderOpen,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    },
                                    modifier = Modifier.clickable {
                                        viewModel.dismissDialog()
                                        viewModel.openRecentProject(context, path)
                                    }
                                )
                                HorizontalDivider(
                                    thickness = 0.5.dp,
                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                                )
                            }
                        }
                    }
                }
            }
        }
        else -> {}
    }
}

@Composable
fun CreateFileDialog(
    onDismiss: () -> Unit,
    onCreate: (String, Boolean) -> Unit
) {
    var nameInput by remember { mutableStateOf("") }
    var isFileType by remember { mutableStateOf(true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(20.dp),
        title = {
            Text(
                "新建${if (isFileType) "文件" else "文件夹"}",
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                // 类型选择
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    FilterChip(
                        selected = isFileType,
                        onClick = { isFileType = true },
                        label = { Text("文件") },
                        leadingIcon = {
                            Icon(
                                Icons.AutoMirrored.Filled.InsertDriveFile,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        modifier = Modifier.weight(1f)
                    )
                    FilterChip(
                        selected = !isFileType,
                        onClick = { isFileType = false },
                        label = { Text("文件夹") },
                        leadingIcon = {
                            Icon(
                                Icons.Default.CreateNewFolder,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        modifier = Modifier.weight(1f)
                    )
                }

                OutlinedTextField(
                    value = nameInput,
                    onValueChange = { nameInput = it },
                    label = {
                        Text(if (isFileType) "文件名（如 Main.bsh）" else "文件夹名")
                    },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp)
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (nameInput.isNotBlank()) onCreate(nameInput, isFileType)
                },
                enabled = nameInput.isNotBlank(),
                shape = RoundedCornerShape(10.dp)
            ) {
                Text("创建", fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("取消")
            }
        }
    )
}