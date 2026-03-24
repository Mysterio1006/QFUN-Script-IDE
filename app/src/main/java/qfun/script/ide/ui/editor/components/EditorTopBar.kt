package qfun.script.ide.ui.editor.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.SmartToy
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import qfun.script.ide.ui.editor.viewmodel.EditorViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditorTopBar(
    viewModel: EditorViewModel,
    isDrawerOpen: Boolean,
    onToggleDrawer: () -> Unit,
    onOpenAI: (String, String) -> Unit,
    isLoading: Boolean,
    onJumpClick: () -> Unit,
    onProjectSearchClick: () -> Unit,
    onSettingsClick: () -> Unit,
    onBackupZipClick: () -> Unit
) {
    val barBgColor = Color(0xFF282828)
    val contentColor = Color(0xFFE8E8E8) // 亮色/白色
    val dimContentColor = Color(0xFF6E6E6E) // 灰暗不可用色

    val openFiles = viewModel.openFiles
    val activeIndex = viewModel.activeFileIndex
    
    // 获取当前标签页的状态
    val activeState = openFiles.getOrNull(activeIndex)
    val canUndo = activeState?.canUndo == true
    val canRedo = activeState?.canRedo == true
    val canSave = openFiles.any { it.isModified }

    TopAppBar(
        title = {}, 
        navigationIcon = {
            Box(
                modifier = Modifier
                    .padding(start = 4.dp)
                    .size(44.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onToggleDrawer),
                contentAlignment = Alignment.Center
            ) {
                AnimatedDrawerIcon(isOpen = isDrawerOpen, color = contentColor)
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = barBgColor,
            actionIconContentColor = contentColor,
            navigationIconContentColor = contentColor,
            titleContentColor = contentColor
        ),
        actions = {
            if (isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp).padding(end = 8.dp),
                    strokeWidth = 2.dp,
                    color = contentColor
                )
            }

            IconButton(
                onClick = { viewModel.undo() },
                enabled = canUndo
            ) {
                Icon(
                    Icons.AutoMirrored.Filled.Undo,
                    contentDescription = "撤销",
                    tint = if (canUndo) contentColor else dimContentColor,
                    modifier = Modifier.size(22.dp)
                )
            }
            
            IconButton(
                onClick = { viewModel.redo() },
                enabled = canRedo
            ) {
                Icon(
                    Icons.AutoMirrored.Filled.Redo,
                    contentDescription = "重做",
                    tint = if (canRedo) contentColor else dimContentColor,
                    modifier = Modifier.size(22.dp)
                )
            }
            
            IconButton(
                onClick = { viewModel.saveAllModifiedFiles() },
                enabled = canSave
            ) {
                Icon(
                    Icons.Default.Save,
                    contentDescription = "保存",
                    tint = if (canSave) contentColor else dimContentColor,
                    modifier = Modifier.size(22.dp)
                )
            }

            // AI 机器人的独立入口
            IconButton(
                onClick = {
                    viewModel.requestAIContext { contextStr, fileName ->
                        onOpenAI(contextStr, fileName)
                    }
                }
            ) {
                Icon(
                    Icons.Outlined.SmartToy,
                    contentDescription = "AI 助手",
                    tint = Color(0xFF64B5F6),
                    modifier = Modifier.size(22.dp)
                )
            }

            // 更多菜单恢复到顶部
            CompositionLocalProvider(LocalContentColor provides contentColor) {
                EditorMoreMenu(
                    viewModel = viewModel,
                    onJumpClick = onJumpClick,
                    onProjectSearchClick = onProjectSearchClick,
                    onSettingsClick = onSettingsClick,
                    onBackupZipClick = onBackupZipClick
                )
            }
        }
    )
}