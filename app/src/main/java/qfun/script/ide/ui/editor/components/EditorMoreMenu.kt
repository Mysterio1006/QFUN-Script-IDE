package qfun.script.ide.ui.editor.components

import androidx.compose.animation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.FormatAlignLeft
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import qfun.script.ide.ui.editor.viewmodel.ActiveDialog
import qfun.script.ide.ui.editor.viewmodel.ActivePanel
import qfun.script.ide.ui.editor.viewmodel.EditorViewModel

@Composable
fun EditorMoreMenu(
    viewModel: EditorViewModel,
    onJumpClick: () -> Unit,
    onProjectSearchClick: () -> Unit,
    onSettingsClick: () -> Unit,
    onBackupZipClick: () -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    var inSubMenu by remember { mutableStateOf(false) }

    // 在下拉菜单关闭时重置其子状态
    LaunchedEffect(expanded) {
        if (!expanded) {
            inSubMenu = false
        }
    }

    fun closeMenu() {
        expanded = false
    }

    Box {
        IconButton(onClick = { expanded = true }) {
            Icon(
                Icons.Filled.MoreVert,
                contentDescription = "更多",
                modifier = Modifier.size(22.dp)
            )
        }

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { closeMenu() },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier.widthIn(min = 180.dp),
            // 【核心修改】：给菜单增加 Y 轴负偏移量，使其从按钮上方（覆盖按钮）开始展开
            offset = DpOffset(x = 0.dp, y = (-48).dp)
        ) {
            // 使用动画无缝切换同层菜单内容
            AnimatedContent(
                targetState = inSubMenu,
                label = "MenuTransition"
            ) { isSubMenu ->
                if (isSubMenu) {
                    // ======= 查找二级菜单 =======
                    Column {
                        DropdownMenuItem(
                            text = { Text("返回", fontWeight = FontWeight.Bold) },
                            leadingIcon = {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, null, modifier = Modifier.size(20.dp))
                            },
                            onClick = { inSubMenu = false }
                        )
                        HorizontalDivider(Modifier.padding(vertical = 4.dp))
                        MenuItem("在文件中查找", Icons.Outlined.Description) {
                            viewModel.showPanel(ActivePanel.SearchInFile)
                            closeMenu()
                        }
                        MenuItem("在项目中查找", Icons.Outlined.Folder) {
                            onProjectSearchClick()
                            closeMenu()
                        }
                    }
                } else {
                    // ======= 主菜单 =======
                    Column {
                        MenuItem("最近打开", Icons.Default.History) {
                            viewModel.showDialog(ActiveDialog.RecentProjects)
                            closeMenu()
                        }
                        
                        // 查找入口 (带箭头)
                        DropdownMenuItem(
                            text = { Text("查找") },
                            leadingIcon = {
                                Icon(Icons.Default.Search, null, modifier = Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            },
                            trailingIcon = {
                                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, modifier = Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            },
                            onClick = { inSubMenu = true }
                        )
                        
                        MenuItem("跳转到行", Icons.Default.FormatListNumbered) {
                            onJumpClick()
                            closeMenu()
                        }
                        MenuItem("格式化代码", Icons.AutoMirrored.Filled.FormatAlignLeft) {
                            viewModel.formatCode()
                            closeMenu()
                        }
                        
                        MenuItem("打包为 Markdown", Icons.Default.Archive) {
                            closeMenu()
                            viewModel.startPackScript()
                        }

                        MenuItem("备份为 ZIP", Icons.Outlined.Archive) {
                            closeMenu()
                            onBackupZipClick()
                        }
                        
                        MenuItem("代码评测", Icons.Outlined.Analytics) {
                            closeMenu()
                            viewModel.evaluateCode()
                        }

                        HorizontalDivider()

                        DropdownMenuItem(
                            text = { Text("自动换行", fontWeight = FontWeight.Normal) },
                            trailingIcon = {
                                Switch(
                                    checked = viewModel.editorConfig.wordWrap,
                                    onCheckedChange = null,
                                    modifier = Modifier.size(width = 40.dp, height = 24.dp)
                                )
                            },
                            onClick = { viewModel.updateWordWrap(!viewModel.editorConfig.wordWrap) }
                        )

                        DropdownMenuItem(
                            text = { Text("代码补全", fontWeight = FontWeight.Normal) },
                            trailingIcon = {
                                Switch(
                                    checked = viewModel.editorConfig.codeCompletion,
                                    onCheckedChange = null,
                                    modifier = Modifier.size(width = 40.dp, height = 24.dp)
                                )
                            },
                            onClick = { viewModel.updateCodeCompletion(!viewModel.editorConfig.codeCompletion) }
                        )

                        HorizontalDivider()
                        
                        MenuItem("设置", Icons.Default.Settings) {
                            closeMenu()
                            onSettingsClick()
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MenuItem(text: String, icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit) {
    DropdownMenuItem(
        text = { Text(text) },
        leadingIcon = {
            Icon(
                icon,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        },
        onClick = onClick
    )
}