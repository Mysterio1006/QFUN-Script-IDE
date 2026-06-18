package qfun.script.ide.ui.editor.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.max
import qfun.script.ide.core.model.ProjectItem
import qfun.script.ide.files.FileTree
import qfun.script.ide.ui.settings.components.MiuixSlider
import java.io.File
import java.text.SimpleDateFormat
import java.util.*

@Composable
fun FileManagerDrawer(
    currentProjectPath: String,
    currentProjectName: String,
    allProjects: List<ProjectItem>,
    drawerWidthDp: Float,
    fileFontSize: Float,
    fileIconSize: Float,
    onUpdateSettings: (Float, Float, Float) -> Unit,
    onFileClick: (File) -> Unit,
    onProjectSelect: (String) -> Unit
) {
    var isProjectListMode by remember { mutableStateOf(false) }
    var showSettingsDialog by remember { mutableStateOf(false) }

    var tempWidth by remember(showSettingsDialog) { mutableFloatStateOf(drawerWidthDp) }
    var tempFont by remember(showSettingsDialog) { mutableFloatStateOf(fileFontSize) }
    var tempIcon by remember(showSettingsDialog) { mutableFloatStateOf(fileIconSize) }

    if (isProjectListMode) {
        BackHandler { isProjectListMode = false }
    }

    val contentColor = MaterialTheme.colorScheme.onSurface
    val primaryColor = MaterialTheme.colorScheme.primary

    if (showSettingsDialog) {
        AlertDialog(
            onDismissRequest = { showSettingsDialog = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text("侧边栏显示设置", fontWeight = FontWeight.Bold) },
            text = {
                Column {
                    Text("侧边栏宽度: ${tempWidth.toInt()} dp", fontSize = 14.sp)
                    Spacer(Modifier.height(8.dp))
                    MiuixSlider(value = tempWidth, onValueChange = { tempWidth = it }, valueRange = 240f..400f)
                    
                    Spacer(Modifier.height(16.dp))
                    
                    Text("字体大小: ${tempFont.toInt()} sp", fontSize = 14.sp)
                    Spacer(Modifier.height(8.dp))
                    MiuixSlider(value = tempFont, onValueChange = { tempFont = it }, valueRange = 12f..24f)
                    
                    Spacer(Modifier.height(16.dp))
                    
                    Text("图标大小: ${tempIcon.toInt()} dp", fontSize = 14.sp)
                    Spacer(Modifier.height(8.dp))
                    MiuixSlider(value = tempIcon, onValueChange = { tempIcon = it }, valueRange = 16f..36f)
                }
            },
            confirmButton = {
                Button(onClick = {
                    onUpdateSettings(tempWidth, tempFont, tempIcon)
                    showSettingsDialog = false
                }) { Text("保存") }
            },
            dismissButton = {
                TextButton(onClick = { showSettingsDialog = false }) { Text("取消") }
            }
        )
    }

    Column(modifier = Modifier.fillMaxSize()) {

        val statusBarHeight = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
        val cutoutHeight = WindowInsets.displayCutout.asPaddingValues().calculateTopPadding()
        
        val safeTopPadding = max(statusBarHeight, max(cutoutHeight, 32.dp))
        Spacer(modifier = Modifier.height(safeTopPadding))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = if (isProjectListMode) "所有脚本" else currentProjectName,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = contentColor,
                fontSize = 18.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).padding(end = 12.dp)
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(primaryColor.copy(alpha = 0.1f))
                        .clickable { showSettingsDialog = true },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Settings,
                        contentDescription = "设置",
                        tint = primaryColor,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(primaryColor.copy(alpha = 0.1f))
                        .clickable { isProjectListMode = !isProjectListMode },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isProjectListMode) Icons.AutoMirrored.Filled.ArrowBack else Icons.Default.SwapHoriz,
                        contentDescription = "切换",
                        tint = primaryColor,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }

        Box(modifier = Modifier.weight(1f)) {
            AnimatedContent(
                targetState = isProjectListMode,
                label = "DrawerContent",
                transitionSpec = {
                    if (targetState) {
                        slideInHorizontally(tween(220)) { it } + fadeIn(tween(180)) togetherWith
                                slideOutHorizontally(tween(220)) { -it } + fadeOut(tween(150))
                    } else {
                        slideInHorizontally(tween(220)) { -it } + fadeIn(tween(180)) togetherWith
                                slideOutHorizontally(tween(220)) { it } + fadeOut(tween(150))
                    }
                }
            ) { isList ->
                if (isList) {
                    ProjectListContent(
                        projects = allProjects,
                        currentProjectName = currentProjectName,
                        fileFontSize = fileFontSize,
                        fileIconSize = fileIconSize,
                        onSelect = {
                            onProjectSelect(it)
                            isProjectListMode = false
                        }
                    )
                } else {
                    FileTree(
                        rootPath = currentProjectPath,
                        fileFontSize = fileFontSize,
                        fileIconSize = fileIconSize,
                        modifier = Modifier.fillMaxSize(),
                        onFileClick = onFileClick
                    )
                }
            }
        }
    }
}

@Composable
private fun ProjectListContent(
    projects: List<ProjectItem>,
    currentProjectName: String,
    fileFontSize: Float,
    fileIconSize: Float,
    onSelect: (String) -> Unit
) {
    if (projects.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    Icons.Default.Folder,
                    contentDescription = null,
                    modifier = Modifier.size(44.dp),
                    tint = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    "暂无脚本项目",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.outline
                )
            }
        }
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(vertical = 8.dp, horizontal = 12.dp)
    ) {
        items(projects) { item ->
            val isSelected = item.name == currentProjectName
            
            Card(
                onClick = { onSelect(item.name) },
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (isSelected) MaterialTheme.colorScheme.primaryContainer 
                                     else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                    contentColor = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer
                                   else MaterialTheme.colorScheme.onSurface
                ),
                elevation = CardDefaults.cardElevation(0.dp),
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        if (isSelected) Icons.Default.FolderOpen else Icons.Default.Folder, 
                        contentDescription = null, 
                        modifier = Modifier.size(fileIconSize.dp),
                        tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.width(12.dp))
                    Text(
                        item.name, 
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium, 
                        fontSize = fileFontSize.sp, 
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        SimpleDateFormat("MM-dd", Locale.getDefault()).format(Date(item.lastModified)), 
                        style = MaterialTheme.typography.bodySmall, 
                        color = MaterialTheme.colorScheme.outline
                    )
                }
            }
        }
    }
}