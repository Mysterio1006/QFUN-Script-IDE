package qfun.script.ide.ui.settings

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import org.json.JSONObject
import qfun.script.ide.core.manager.PreferenceManager
import qfun.script.ide.core.manager.ToastManager
import qfun.script.ide.core.utils.LogConfigState
import qfun.script.ide.core.utils.ThemeState
import qfun.script.ide.ui.AppViewModelProvider
import qfun.script.ide.ui.components.ColorPickerDialog
import qfun.script.ide.ui.settings.components.*
import java.io.File
import java.io.FileOutputStream
import java.io.InputStreamReader
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    navController: NavController,
    currentThemeState: ThemeState,
    logConfigState: LogConfigState,
    onThemeChange: (Int, Int, String, String, Boolean, Boolean, Boolean) -> Unit,
    onLogConfigChange: (Boolean, String) -> Unit,
    viewModel: SettingsViewModel = viewModel(factory = AppViewModelProvider.Factory)
) {
    val editorConfig by viewModel.config.collectAsState()
    val randomIdLength by viewModel.randomIdLength.collectAsState()
    val isFontGlobal by viewModel.isFontGlobal.collectAsState()
    val needsRestartForFont by viewModel.needsRestartForFont.collectAsState()

    val context = LocalContext.current
    val prefManager = remember { PreferenceManager(context) }

    LaunchedEffect(Unit) { viewModel.initPrefs(prefManager) }

    // ── 对话框可见状态 ────────────────────────────────────────────
    var showFontDialog by remember { mutableStateOf(false) }
    var showBackupDialog by remember { mutableStateOf(false) }
    var showResetDialog by remember { mutableStateOf(false) }
    var showSyntaxDialog by remember { mutableStateOf(false) }
    var showPackModeDialog by remember { mutableStateOf(false) }

    var pickingColorKey by remember { mutableStateOf<String?>(null) }
    var pickingColorInitial by remember { mutableStateOf("") }
    var pickingColorDefault by remember { mutableStateOf<String?>(null) }

    var colorUpdateTrigger by remember { mutableIntStateOf(0) }
    var editHighlightModeDark by remember { mutableStateOf(false) }

    // ── 字体文件选择器（仅 .ttf / .otf，无内置字体选项）────────────
    val fontPickerLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        uri?.let {
            try {
                val inputStream = context.contentResolver.openInputStream(it)
                val outFile = File(context.filesDir, "custom_font.ttf")
                FileOutputStream(outFile).use { out -> inputStream?.copyTo(out) }
                inputStream?.close()
                viewModel.updateFontPath(outFile.absolutePath)
                viewModel.reloadConfig()
            } catch (e: Exception) {
                ToastManager.show("字体文件导入失败")
            }
        }
    }

    // ── 语法主题文件选择器（仅 .json）────────────────────────────
    var importingSlot by remember { mutableIntStateOf(1) }
    val syntaxThemeLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        uri?.let {
            try {
                val inputStream = context.contentResolver.openInputStream(it)
                val fileName = context.contentResolver.query(it, null, null, null, null)?.use { c ->
                    val idx = c.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                    c.moveToFirst(); if (idx >= 0) c.getString(idx) else "custom_theme_$importingSlot.json"
                } ?: "custom_theme_$importingSlot.json"
                val outFile = File(context.filesDir, "custom_syntax_theme_${importingSlot}_$fileName")
                FileOutputStream(outFile).use { out -> inputStream?.copyTo(out) }
                inputStream?.close()
                prefManager.setCustomSyntaxThemePath(importingSlot, outFile.absolutePath)
                prefManager.setSyntaxThemeType(importingSlot)
                viewModel.reloadConfig()
                ToastManager.show("语法主题「$fileName」导入成功！")
            } catch (e: Exception) {
                ToastManager.show("导入失败")
            }
        }
    }

    val docTreeLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        uri?.let {
            val path = it.path ?: "/storage/emulated/0/log/"
            val realPath = if (path.contains("primary:"))
                "/storage/emulated/0/" + path.substringAfter("primary:")
            else "/storage/emulated/0/log/"
            onLogConfigChange(logConfigState.isLogEnabled, realPath)
        }
    }

    val packCustomDirLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        uri?.let {
            prefManager.setPackCustomUri(it.toString())
            ToastManager.show("自定义导出目录已保存")
        }
    }

    val exportConfigLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        uri?.let {
            try {
                val prefsMap = context.getSharedPreferences("qfun_ide_editor_settings", android.content.Context.MODE_PRIVATE).all
                val json = JSONObject().apply { prefsMap.forEach { (k, v) -> put(k, v) } }
                context.contentResolver.openOutputStream(it)?.use { out -> out.write(json.toString(4).toByteArray()) }
                ToastManager.show("配置导出成功")
            } catch (e: Exception) { ToastManager.show("导出失败") }
        }
    }

    val importConfigLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        uri?.let {
            try {
                context.contentResolver.openInputStream(it)?.use { input ->
                    val json = JSONObject(InputStreamReader(input).readText())
                    val editor = context.getSharedPreferences("qfun_ide_editor_settings", android.content.Context.MODE_PRIVATE).edit()
                    json.keys().forEach { key ->
                        when (val value = json.get(key)) {
                            is Boolean -> editor.putBoolean(key, value)
                            is Int     -> editor.putInt(key, value)
                            is Long    -> editor.putLong(key, value)
                            is Float   -> editor.putFloat(key, value)
                            is String  -> editor.putString(key, value)
                        }
                    }
                    editor.apply()
                    ToastManager.show("配置导入成功，生效中")
                    viewModel.initPrefs(prefManager)
                    viewModel.reloadConfig()
                    colorUpdateTrigger++
                    onThemeChange(currentThemeState.selectedModeIndex, 0,
                        currentThemeState.customColorLightHex, currentThemeState.customColorDarkHex,
                        false, false, currentThemeState.isStatusBarHidden)
                }
            } catch (e: Exception) { ToastManager.show("导入失败，文件格式不正确") }
        }
    }

    val listState = rememberLazyListState()

    // ── 主界面 ────────────────────────────────────────────────────
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("设置", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "返回")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(innerPadding),
            state = listState,
            contentPadding = PaddingValues(bottom = 24.dp)
        ) {

            // ── 导入 / 导出配置 ─────────────────────────────────
            item(key = "config_buttons") {
                AnimatedImportExportRow(
                    onImport = { importConfigLauncher.launch("application/json") },
                    onExport = { exportConfigLauncher.launch("theme_config.json") }
                )
            }

            // ── 外观设置 ─────────────────────────────────────────
            item(key = "cat_appearance") { PreferenceCategory("外观设置") }
            item(key = "appearance_group") {
                PreferenceGroup {
                    val hexLight = remember(colorUpdateTrigger) { currentThemeState.customColorLightHex }
                    val hexDark  = remember(colorUpdateTrigger) { currentThemeState.customColorDarkHex }
                    ColorPreviewItem("浅色模式主色调", hexLight) {
                        pickingColorKey = "theme_primary_color_light"
                        pickingColorInitial = hexLight
                        pickingColorDefault = "#3B71FE"
                    }
                    PreferenceDivider()
                    ColorPreviewItem("深色模式主色调", hexDark) {
                        pickingColorKey = "theme_primary_color_dark"
                        pickingColorInitial = hexDark
                        pickingColorDefault = "#80CBC4"
                    }
                    PreferenceDivider()
                    PreferenceSwitch("隐藏状态栏", "开启沉浸模式", currentThemeState.isStatusBarHidden) {
                        onThemeChange(currentThemeState.selectedModeIndex, 0,
                            currentThemeState.customColorLightHex, currentThemeState.customColorDarkHex,
                            false, false, it)
                    }
                }
            }

            // ── 字体与排版 ───────────────────────────────────────
            item(key = "cat_font") { PreferenceCategory("字体与排版") }
            item(key = "font_group") {
                PreferenceGroup {
                    PreferenceSlider(
                        "编辑器字体大小", "${editorConfig.fontSize.toInt()} px",
                        editorConfig.fontSize, 10f..30f
                    ) { viewModel.updateFontSize(it) }
                    PreferenceDivider()
                    val fontSubtitle = if (editorConfig.fontPath == "default") "系统默认"
                                       else editorConfig.fontPath.substringAfterLast("/")
                    PreferenceItem("更换字体", fontSubtitle) { showFontDialog = true }
                    PreferenceDivider()
                    PreferenceSwitch("字体全局生效", "将字体应用到整个 App 界面，变更后需重启生效", isFontGlobal) {
                        viewModel.updateFontGlobal(it, prefManager)
                    }
                    PreferenceDivider()
                    PreferenceSwitch("自动换行", null, editorConfig.wordWrap, viewModel::updateWordWrap)
                    PreferenceDivider()
                    PreferenceSwitch("显示缩进辅助线", null, editorConfig.showIndentLines, viewModel::updateShowIndentLines)
                    PreferenceDivider()
                    PreferenceSwitch("显示空白字符", null, editorConfig.showInvisibles, viewModel::updateShowInvisibles)
                }
            }

            // ── 高亮与语法方案 ───────────────────────────────────
            item(key = "cat_syntax") { PreferenceCategory("高亮与语法方案") }
            item(key = "syntax_group") {
                PreferenceGroup {
                    val type = prefManager.getSyntaxThemeType()
                    val names = listOf("默认动态高亮", "自定义方案 1", "自定义方案 2")
                    PreferenceItem("当前高亮方案", names[type]) { showSyntaxDialog = true }
                }
            }

            // 默认方案颜色调整（仅当选择动态方案时显示，带动画）
            item(key = "highlight_section") {
                AnimatedVisibility(
                    visible = prefManager.getSyntaxThemeType() == 0,
                    enter = expandVertically(animationSpec = spring(stiffness = Spring.StiffnessMediumLow)) + fadeIn(),
                    exit = shrinkVertically() + fadeOut()
                ) {
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("自定义默认方案颜色", fontWeight = FontWeight.Bold, fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = RoundedCornerShape(50)) {
                                Row {
                                    listOf("浅" to false, "深" to true).forEach { (label, isDark) ->
                                        Text(
                                            label, fontSize = 12.sp,
                                            color = if (editHighlightModeDark == isDark) MaterialTheme.colorScheme.onPrimary
                                                    else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier
                                                .background(
                                                    if (editHighlightModeDark == isDark) MaterialTheme.colorScheme.primary
                                                    else Color.Transparent,
                                                    RoundedCornerShape(50)
                                                )
                                                .clickable { editHighlightModeDark = isDark }
                                                .padding(horizontal = 12.dp, vertical = 6.dp)
                                        )
                                    }
                                }
                            }
                        }

                        val highlightItems = listOf(
                            Triple("comment", "注释",    if (editHighlightModeDark) "#5C6370" else "#A0A1A7"),
                            Triple("string",  "字符串",  if (editHighlightModeDark) "#98C379" else "#50A14F"),
                            Triple("keyword", "关键字",  if (editHighlightModeDark) "#C678DD" else "#A626A4"),
                            Triple("number",  "数字",    if (editHighlightModeDark) "#D19A66" else "#986801"),
                            Triple("import",  "导入包名", if (editHighlightModeDark) "#ABB2BF" else "#383A42"),
                            Triple("class",   "类名",    if (editHighlightModeDark) "#E5C07B" else "#C18401"),
                            Triple("method",  "方法调用", if (editHighlightModeDark) "#61AFEF" else "#4078F2"),
                            Triple("qfun_api","内置 API", if (editHighlightModeDark) "#E06C75" else "#E45649"),
                            Triple("variable","变量",    if (editHighlightModeDark) "#56B6C2" else "#0184BC"),
                            Triple("text",    "普通文本", if (editHighlightModeDark) "#ABB2BF" else "#383A42")
                        )
                        PreferenceGroup {
                            highlightItems.forEachIndexed { index, (key, name, defaultHex) ->
                                val hex = remember(colorUpdateTrigger, editHighlightModeDark) {
                                    prefManager.getHighlightColor(key, editHighlightModeDark, defaultHex)
                                }
                                ColorPreviewItem(name, hex) {
                                    pickingColorKey = "hl_${if (editHighlightModeDark) "dark" else "light"}_$key"
                                    pickingColorInitial = hex
                                    pickingColorDefault = defaultHex
                                }
                                if (index < highlightItems.lastIndex) PreferenceDivider()
                            }
                        }
                    }
                }
            }

            // ── 全局文件设置 ─────────────────────────────────────
            item(key = "cat_global_file") { PreferenceCategory("全局文件设置") }
            item(key = "global_file_group") {
                PreferenceGroup {
                    val modeText = when (prefManager.getPackExportMode()) {
                        0 -> "保存到项目根目录"; 2 -> "保存到自定义目录"; else -> "每次询问"
                    }
                    PreferenceItem("默认导出路径", modeText) { showPackModeDialog = true }
                }
            }

            // ── 文件与数据 ───────────────────────────────────────
            item(key = "cat_data") { PreferenceCategory("文件与数据") }
            item(key = "data_group") {
                PreferenceGroup {
                    PreferenceSlider(
                        "新建脚本随机 ID 长度", "$randomIdLength 位",
                        randomIdLength.toFloat(), 4f..32f
                    ) { viewModel.updateRandomIdLength(it.roundToInt(), prefManager) }
                    PreferenceDivider()
                    PreferenceItem("自动备份间隔", "${prefManager.getAutoBackupInterval()} 分钟") {
                        showBackupDialog = true
                    }
                }
            }

            // ── 高级与调试 ───────────────────────────────────────
            item(key = "cat_debug") { PreferenceCategory("高级与调试") }
            item(key = "debug_group") {
                PreferenceGroup {
                    PreferenceSwitch("启用运行日志", null, logConfigState.isLogEnabled) {
                        onLogConfigChange(it, logConfigState.logFilePath)
                    }
                    AnimatedVisibility(
                        visible = logConfigState.isLogEnabled,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut()
                    ) {
                        Column {
                            PreferenceDivider()
                            PreferenceItem(
                                "日志保存目录",
                                logConfigState.logFilePath.ifEmpty { "/storage/emulated/0/log/" }
                            ) { docTreeLauncher.launch(null) }
                        }
                    }
                }
            }

            // ── 重置 ─────────────────────────────────────────────
            item(key = "reset") {
                Spacer(Modifier.height(32.dp))
                AnimatedResetButton { showResetDialog = true }
                Spacer(Modifier.height(40.dp))
            }
        }
    }

    // ═══════════════════════════════════════════════════════════════
    // 对话框
    // ═══════════════════════════════════════════════════════════════

    if (needsRestartForFont) {
        RestartDialog(
            onDismiss = { viewModel.dismissRestartDialog() },
            onConfirm = {
                val pm = context.packageManager
                val intent = pm.getLaunchIntentForPackage(context.packageName)
                val mainIntent = Intent.makeRestartActivityTask(intent?.component)
                context.startActivity(mainIntent)
                Runtime.getRuntime().exit(0)
            }
        )
    }

    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text("确认恢复", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "确定要恢复全部默认设置吗？（包括编辑器配置、高亮颜色和主题颜色）",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        prefManager.resetSettings()
                        viewModel.initPrefs(prefManager)
                        viewModel.reloadConfig()
                        colorUpdateTrigger++
                        onThemeChange(0, 0, "#3B71FE", "#80CBC4", false, false, false)
                        showResetDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("确定重置") }
            },
            dismissButton = {
                TextButton(onClick = { showResetDialog = false }) {
                    Text("取消", color = MaterialTheme.colorScheme.onSurface)
                }
            }
        )
    }

    if (pickingColorKey != null) {
        ColorPickerDialog(
            initialHex = pickingColorInitial, defaultHex = pickingColorDefault,
            onDismiss = { pickingColorKey = null },
            onColorSelected = { hex ->
                when (pickingColorKey) {
                    "theme_primary_color_light" -> onThemeChange(
                        currentThemeState.selectedModeIndex, 0, hex,
                        currentThemeState.customColorDarkHex, false, false, currentThemeState.isStatusBarHidden
                    )
                    "theme_primary_color_dark" -> onThemeChange(
                        currentThemeState.selectedModeIndex, 0,
                        currentThemeState.customColorLightHex, hex, false, false, currentThemeState.isStatusBarHidden
                    )
                    else -> {
                        prefManager.updateConfig(commit = true) {
                            it.putString(pickingColorKey, hex)
                                .putLong("theme_version", System.currentTimeMillis())
                        }
                        viewModel.reloadConfig()
                    }
                }
                colorUpdateTrigger++
                pickingColorKey = null
            }
        )
    }

    if (showSyntaxDialog) {
        val slotFileNames = mapOf(
            1 to prefManager.getCustomSyntaxThemePath(1)?.substringAfterLast("/"),
            2 to prefManager.getCustomSyntaxThemePath(2)?.substringAfterLast("/")
        )
        SyntaxThemeDialog(
            currentType = prefManager.getSyntaxThemeType(),
            slotFileNames = slotFileNames,
            onDismiss = { showSyntaxDialog = false },
            onSelectDefault = {
                prefManager.setSyntaxThemeType(0)
                viewModel.reloadConfig()
            },
            onImportSlot = { slot ->
                importingSlot = slot
                syntaxThemeLauncher.launch("application/json")
            }
        )
    }

    if (showFontDialog) {
        FontPickerDialog(
            currentFontPath = editorConfig.fontPath,
            onDismiss = { showFontDialog = false },
            onSelectSystem = {
                viewModel.updateFontPath("default")
                viewModel.reloadConfig()
                showFontDialog = false
            },
            onSelectCustomFile = {
                fontPickerLauncher.launch("*/*")
                showFontDialog = false
            }
        )
    }

    if (showPackModeDialog) {
        PackModeDialog(
            currentMode = prefManager.getPackExportMode(),
            onDismiss = { showPackModeDialog = false },
            onSelect = { index ->
                prefManager.setPackExportMode(index)
                if (index == 2) packCustomDirLauncher.launch(null)
                showPackModeDialog = false
            }
        )
    }

    if (showBackupDialog) {
        InputDialog(
            title = "自动备份（分钟）", hint = "输入数字",
            initialValue = prefManager.getAutoBackupInterval().toString(),
            keyboardType = androidx.compose.ui.text.input.KeyboardType.Number,
            onDismiss = { showBackupDialog = false },
            onConfirm = { v ->
                v.toIntOrNull()?.let { prefManager.setAutoBackupInterval(it) }
                showBackupDialog = false
            }
        )
    }
}

// ── 导入 / 导出配置按钮行（带入场动画）─────────────────────────────
@Composable
private fun AnimatedImportExportRow(
    onImport: () -> Unit,
    onExport: () -> Unit
) {
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { visible = true }

    AnimatedVisibility(
        visible = visible,
        enter = slideInVertically(
            initialOffsetY = { -it / 2 },
            animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium)
        ) + fadeIn(animationSpec = tween(300))
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            AnimatedButton(
                onClick = onImport,
                modifier = Modifier.weight(1f).height(48.dp),
                icon = Icons.Default.FileDownload,
                label = "导入配置"
            )
            AnimatedButton(
                onClick = onExport,
                modifier = Modifier.weight(1f).height(48.dp),
                icon = Icons.Default.FileUpload,
                label = "导出配置"
            )
        }
    }
}

// ── 带缩放动画的 OutlinedButton ──────────────────────────────────
@Composable
private fun AnimatedButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String
) {
    var pressed by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.94f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessHigh),
        label = "btnScale"
    )
    OutlinedButton(
        onClick = { pressed = true; onClick() },
        modifier = modifier.scale(scale),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.onSurface)
        Spacer(Modifier.width(8.dp))
        Text(label, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
    }
    LaunchedEffect(pressed) {
        if (pressed) {
            kotlinx.coroutines.delay(150)
            pressed = false
        }
    }
}

// ── 带波纹和颜色动画的重置按钮 ──────────────────────────────────
@Composable
private fun AnimatedResetButton(onClick: () -> Unit) {
    var pressed by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.96f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "resetScale"
    )
    OutlinedButton(
        onClick = { pressed = true; onClick() },
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).scale(scale),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error)
    ) {
        Text("恢复全部默认设置", fontWeight = FontWeight.Bold)
    }
    LaunchedEffect(pressed) {
        if (pressed) { kotlinx.coroutines.delay(150); pressed = false }
    }
}