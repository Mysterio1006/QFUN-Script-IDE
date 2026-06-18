package qfun.script.ide.ui.editor.components

import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.FormatAlignLeft
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.FolderZip
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import qfun.script.ide.ui.editor.viewmodel.ActiveDialog
import qfun.script.ide.ui.editor.viewmodel.ActivePanel
import qfun.script.ide.ui.editor.viewmodel.EditorViewModel

private sealed interface MenuPage {
    data object Main   : MenuPage
    data object Search : MenuPage
    data object Backup : MenuPage
}

@Composable
fun EditorMoreMenu(
    viewModel: EditorViewModel,
    onJumpClick: () -> Unit,
    onProjectSearchClick: () -> Unit,
    onSettingsClick: () -> Unit,
    onBackupZipClick: () -> Unit,
    onBackupMarkdownClick: () -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    var menuPage by remember { mutableStateOf<MenuPage>(MenuPage.Main) }

    LaunchedEffect(expanded) {
        if (!expanded) menuPage = MenuPage.Main
    }

    fun closeMenu() { expanded = false }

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
            modifier = Modifier.widthIn(min = 190.dp),
            offset = DpOffset(x = 0.dp, y = (-48).dp)
        ) {
            AnimatedContent(
                targetState = menuPage,
                label = "MenuPageTransition",
                transitionSpec = {
                    val toSub = targetState != MenuPage.Main
                    val enter = if (toSub)
                        slideInHorizontally(tween(180)) { it / 3 } + fadeIn(tween(180))
                    else
                        slideInHorizontally(tween(180)) { -it / 3 } + fadeIn(tween(180))
                    val exit = if (toSub)
                        slideOutHorizontally(tween(180)) { -it / 3 } + fadeOut(tween(120))
                    else
                        slideOutHorizontally(tween(180)) { it / 3 } + fadeOut(tween(120))
                    enter togetherWith exit
                }
            ) { page ->
                when (page) {
                    MenuPage.Main -> Column {
                        MenuItem("最近打开", Icons.Default.History) {
                            viewModel.showDialog(ActiveDialog.RecentProjects)
                            closeMenu()
                        }

                        SubMenuEntry("查找", Icons.Default.Search) {
                            menuPage = MenuPage.Search
                        }

                        MenuItem("跳转到行", Icons.Default.FormatListNumbered) {
                            onJumpClick()
                            closeMenu()
                        }

                        MenuItem("格式化代码", Icons.AutoMirrored.Filled.FormatAlignLeft) {
                            viewModel.formatCode()
                            closeMenu()
                        }

                        SubMenuEntry("备份项目", Icons.Outlined.Archive) {
                            menuPage = MenuPage.Backup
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

                    MenuPage.Search -> Column {
                        BackHeader("查找") { menuPage = MenuPage.Main }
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

                    MenuPage.Backup -> Column {
                        BackHeader("备份项目") { menuPage = MenuPage.Main }
                        HorizontalDivider(Modifier.padding(vertical = 4.dp))
                        
                        DropdownMenuItem(
                            text = { Text("剔除代码注释", fontWeight = FontWeight.Normal) },
                            trailingIcon = {
                                Switch(
                                    checked = viewModel.packRemoveComments,
                                    onCheckedChange = null,
                                    modifier = Modifier.size(width = 40.dp, height = 24.dp)
                                )
                            },
                            onClick = { viewModel.togglePackRemoveComments() }
                        )
                        HorizontalDivider(Modifier.padding(vertical = 4.dp))

                        MenuItem("备份为 Markdown", Icons.Default.Description) {
                            closeMenu()
                            onBackupMarkdownClick()
                        }
                        MenuItem("备份为 ZIP", Icons.Outlined.FolderZip) {
                            closeMenu()
                            onBackupZipClick()
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SubMenuEntry(
    text: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit
) {
    DropdownMenuItem(
        text = { Text(text) },
        leadingIcon = {
            Icon(icon, null, modifier = Modifier.size(20.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant)
        },
        trailingIcon = {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null,
                modifier = Modifier.size(20.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant)
        },
        onClick = onClick
    )
}

@Composable
private fun BackHeader(title: String, onBack: () -> Unit) {
    DropdownMenuItem(
        text = { Text(title, fontWeight = FontWeight.Bold) },
        leadingIcon = {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, null, modifier = Modifier.size(20.dp))
        },
        onClick = onBack
    )
}

@Composable
private fun MenuItem(
    text: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit
) {
    DropdownMenuItem(
        text = { Text(text) },
        leadingIcon = {
            Icon(icon, null, modifier = Modifier.size(20.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant)
        },
        onClick = onClick
    )
}