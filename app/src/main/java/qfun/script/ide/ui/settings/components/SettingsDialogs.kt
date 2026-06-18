package qfun.script.ide.ui.settings.components

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun RestartDialog(
    message: String = "字体设置已更改。是否立即重启应用以使新字体彻底生效？",
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { visible = true }

    AnimatedVisibility(
        visible = visible,
        enter = scaleIn(
            initialScale = 0.85f,
            animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium)
        ) + fadeIn(animationSpec = tween(200)),
        exit = scaleOut(targetScale = 0.9f) + fadeOut()
    ) {
        AlertDialog(
            onDismissRequest = onDismiss,
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = RoundedCornerShape(20.dp),
            icon = {
                Icon(
                    Icons.Default.RestartAlt,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(32.dp)
                )
            },
            title = { Text("重启应用", fontWeight = FontWeight.Bold) },
            text = { Text(message, color = MaterialTheme.colorScheme.onSurfaceVariant) },
            confirmButton = {
                Button(
                    onClick = onConfirm,
                    shape = RoundedCornerShape(12.dp)
                ) { Text("立即重启") }
            },
            dismissButton = {
                TextButton(onClick = onDismiss) {
                    Text("稍后", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        )
    }
}

@Composable
fun FontPickerDialog(
    currentFontPath: String,
    onDismiss: () -> Unit,
    onSelectSystem: () -> Unit,
    onSelectCustomFile: () -> Unit
) {
    val selectedIndex = if (currentFontPath == "default") 0 else 1
    val customFileName = if (currentFontPath != "default" && currentFontPath.isNotEmpty()) {
        currentFontPath.substringAfterLast("/")
    } else null

    val options = listOf(
        "系统默认字体",
        if (customFileName != null) "自定义文件：$customFileName" else "自定义文件 (选择 .ttf / .otf)"
    )

    SingleChoiceDialog(
        title = "更换字体",
        options = options,
        selectedIndex = selectedIndex,
        onDismiss = onDismiss,
        onSelect = { index ->
            when (index) {
                0 -> onSelectSystem()
                1 -> onSelectCustomFile()
            }
        }
    )
}

@Composable
fun SyntaxThemeDialog(
    currentType: Int,
    slotFileNames: Map<Int, String?>,    
    onDismiss: () -> Unit,
    onSelectDefault: () -> Unit,
    onImportSlot: (Int) -> Unit
) {
    val options = listOf(
        "默认动态高亮（可独立调色）",
        slotFileNames[1]?.let { "自定义方案 1：$it" } ?: "自定义方案 1（选择 .json）",
        slotFileNames[2]?.let { "自定义方案 2：$it" } ?: "自定义方案 2（选择 .json）"
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = { Text("语法高亮方案", fontWeight = FontWeight.Bold) },
        text = {
            Column {
                options.forEachIndexed { index, title ->
                    val isSelected = index == currentType
                    val rowBg by animateColorAsState(
                        targetValue = if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.08f)
                                      else androidx.compose.ui.graphics.Color.Transparent,
                        animationSpec = tween(200), label = "syntaxRowBg"
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .animateContentSize()
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            color = rowBg,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        when (index) {
                                            0 -> onSelectDefault()
                                            else -> onImportSlot(index)
                                        }
                                        onDismiss()
                                    }
                                    .padding(vertical = 12.dp, horizontal = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(
                                    selected = isSelected, onClick = null,
                                    colors = RadioButtonDefaults.colors(selectedColor = MaterialTheme.colorScheme.primary)
                                )
                                Spacer(Modifier.width(12.dp))
                                Text(
                                    title,
                                    color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                    fontSize = 14.sp
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("关闭") } }
    )
}

@Composable
fun PackModeDialog(
    currentMode: Int,
    onDismiss: () -> Unit,
    onSelect: (Int) -> Unit
) {
    SingleChoiceDialog(
        title = "默认导出路径",
        options = listOf("保存到项目根目录", "每次询问", "自定义目录"),
        selectedIndex = currentMode,
        onDismiss = onDismiss,
        onSelect = onSelect
    )
}

@Composable
fun ThemeModeDialog(
    currentMode: Int,
    onDismiss: () -> Unit,
    onSelect: (Int) -> Unit
) {
    SingleChoiceDialog(
        title = "主题模式",
        options = listOf("跟随系统", "强制浅色", "强制深色"),
        selectedIndex = currentMode,
        onDismiss = onDismiss,
        onSelect = onSelect
    )
}