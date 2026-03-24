package qfun.script.ide.ui.settings.components

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import qfun.script.ide.core.model.AIConfig

// ── 重启应用确认对话框 ──────────────────────────────────────────────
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

// ── AI 配置对话框 ───────────────────────────────────────────────────
@Composable
fun AIConfigDialog(
    initialConfig: AIConfig,
    onDismiss: () -> Unit,
    onSave: (AIConfig) -> Unit
) {
    var config by remember { mutableStateOf(initialConfig) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = RoundedCornerShape(20.dp),
        title = { Text("配置云端 AI 助手", fontWeight = FontWeight.Bold, fontSize = 18.sp) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxHeight(0.85f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text("基础配置", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                OutlinedTextField(
                    value = config.baseUrl,
                    onValueChange = { config = config.copy(baseUrl = it) },
                    label = { Text("完整接口地址 (Base URL)") },
                    placeholder = { Text("如 https://api.deepseek.com/v1/chat/completions") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )
                OutlinedTextField(
                    value = config.apiKey,
                    onValueChange = { config = config.copy(apiKey = it) },
                    label = { Text("API Key") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )
                OutlinedTextField(
                    value = config.modelName,
                    onValueChange = { config = config.copy(modelName = it) },
                    label = { Text("模型名称 (Model Name)") },
                    placeholder = { Text("如 deepseek-chat") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        "提示：人设/系统指令方案管理功能现已升级，请前往「新建脚本」->「AI 助手」模式中直接进行多套方案的新增、编辑与切换。",
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(12.dp),
                        lineHeight = 18.sp
                    )
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                Text("高级参数", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold, fontSize = 14.sp)

                Column {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("随机性 (Temperature)", fontSize = 13.sp)
                        Text(String.format("%.2f", config.temperature), fontSize = 13.sp, color = MaterialTheme.colorScheme.primary)
                    }
                    Slider(value = config.temperature, onValueChange = { config = config.copy(temperature = it) }, valueRange = 0f..2f)
                }

                Column {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("核采样 (Top P)", fontSize = 13.sp)
                        Text(String.format("%.2f", config.topP), fontSize = 13.sp, color = MaterialTheme.colorScheme.primary)
                    }
                    Slider(value = config.topP, onValueChange = { config = config.copy(topP = it) }, valueRange = 0f..1f)
                }

                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = config.maxTokens.toString(),
                        onValueChange = { config = config.copy(maxTokens = it.toIntOrNull() ?: 4096) },
                        label = { Text("最大回复长度") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f), singleLine = true, shape = RoundedCornerShape(12.dp)
                    )
                    OutlinedTextField(
                        value = config.historyLimit.toString(),
                        onValueChange = { config = config.copy(historyLimit = it.toIntOrNull() ?: 10) },
                        label = { Text("记忆轮数") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f), singleLine = true, shape = RoundedCornerShape(12.dp)
                    )
                }
            }
        },
        confirmButton = { Button(onClick = { onSave(config) }) { Text("保存配置") } },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消", color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
    )
}

// ── 字体选择对话框（仅系统默认 / 自定义文件，无内置字体）─────────────
@Composable
fun FontPickerDialog(
    currentFontPath: String,
    onDismiss: () -> Unit,
    onSelectSystem: () -> Unit,
    onSelectCustomFile: () -> Unit
) {
    // 0 = 系统默认, 1 = 自定义文件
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

// ── 语法高亮方案对话框（显示实际文件名）────────────────────────────
@Composable
fun SyntaxThemeDialog(
    currentType: Int,
    slotFileNames: Map<Int, String?>,    // slot(1/2) -> 文件名或 null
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

// ── 打包导出路径对话框 ──────────────────────────────────────────────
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

// ── 主题模式对话框 ──────────────────────────────────────────────────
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
