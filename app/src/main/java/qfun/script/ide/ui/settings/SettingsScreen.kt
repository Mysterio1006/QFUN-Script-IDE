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
    val aiConfig by viewModel.aiConfig.collectAsState()
    val needsRestartForFont by viewModel.needsRestartForFont.collectAsState()

    val context = LocalContext.current
    val prefManager = remember { PreferenceManager(context) }

    LaunchedEffect(Unit) { viewModel.initPrefs(prefManager) }

    // ── 对话框可见状态 ────────────────────────────────────────────
    var showThemeModeDialog by remember { mutableStateOf(false) }
    var showFontDialog by remember { mutableStateOf(false) }
    var showBackupDialog by remember { mutableStateOf(false) }
    var showResetDialog by remember { mutableStateOf(false) }
    var showSyntaxDialog by remember { mutableStateOf(false) }
    var showPackModeDialog by remember { mutableStateOf(false) }
    var showAIConfigDialog by remember { mutableStateOf(false) }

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
                // needsRestartForFont 由 updateFontPath 内部触发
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

    // ── 打包 Pack 设置（提升状态以修复 LazyColumn item 中的 mutableStateOf bug）
    var packUseNativeIO by remember { mutableStateOf(prefManager.getPackUseNativeIO()) }
    var packSmartConcurrency by remember { mutableStateOf(prefManager.getPackSmartConcurrency()) }
    var packRemoveComments by remember { mutableStateOf(prefManager.getPackRemoveComments()) }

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
            state = listState
        ) {

            // ── 导入 / 导出配置 ─────────────────────────────────
            item(key = "config_buttons") {
                AnimatedImportExportRow(
                    onImport = { importConfigLauncher.launch("application/json") },
                    onExport = { exportConfigLauncher.launch("theme_config.json") }
                )
            }

            // ── AI 助手配置 ─────────────────────────────────────
            item(key = "cat_ai") { PreferenceCategory("AI 助手配置") }
            item(key = "ai_config") {
                PreferenceItem("大模型接口与秘钥", "自定义兼容 OpenAI 格式的云端模型与高级参数") {
                    showAIConfigDialog = true
                }
            }

            // ── 外观设置 ─────────────────────────────────────────
            item(key = "cat_appearance") { PreferenceCategory("外观设置") }
            item(key = "color_light") {
                val hex = remember(colorUpdateTrigger) { currentThemeState.customColorLightHex }
                ColorPreviewItem("浅色模式主色调", hex) {
                    pickingColorKey = "theme_primary_color_light"
                    pickingColorInitial = hex
                    pickingColorDefault = "#3B71FE"
                }
            }
            item(key = "color_dark") {
                val hex = remember(colorUpdateTrigger) { currentThemeState.customColorDarkHex }
                ColorPreviewItem("深色模式主色调", hex) {
                    pickingColorKey = "theme_primary_color_dark"
                    pickingColorInitial = hex
                    pickingColorDefault = "#80CBC4"
                }
            }
            item(key = "theme_mode") {
                PreferenceItem("主题模式", listOf("跟随系统", "强制浅色", "强制深色")[currentThemeState.selectedModeIndex]) {
                    showThemeModeDialog = true
                }
            }
            item(key = "status_bar") {
                PreferenceSwitch("隐藏状态栏", "开启沉浸模式", currentThemeState.isStatusBarHidden) {
                    onThemeChange(currentThemeState.selectedModeIndex, 0,
                        currentThemeState.customColorLightHex, currentThemeState.customColorDarkHex,
                        false, false, it)
                }
            }

            // ── 字体与排版 ───────────────────────────────────────
            item(key = "cat_font") { PreferenceCategory("字体与排版") }
            item(key = "font_size") {
                PreferenceSlider(
                    "编辑器字体大小", "${editorConfig.fontSize.toInt()} px",
                    editorConfig.fontSize, 10f..30f
                ) { viewModel.updateFontSize(it) }
            }
            item(key = "font_pick") {
                // 显示实际文件名：系统默认 or 文件名
                val fontSubtitle = if (editorConfig.fontPath == "default") "系统默认"
                                   else editorConfig.fontPath.substringAfterLast("/")
                PreferenceItem("更换字体", fontSubtitle) { showFontDialog = true }
            }
            item(key = "font_global") {
                PreferenceSwitch("字体全局生效", "将字体应用到整个 App 界面，变更后需重启生效", isFontGlobal) {
                    viewModel.updateFontGlobal(it, prefManager)
                }
            }
            item(key = "word_wrap") {
                PreferenceSwitch("自动换行", null, editorConfig.wordWrap, viewModel::updateWordWrap)
            }
            item(key = "indent_lines") {
                PreferenceSwitch("显示缩进辅助线", null, editorConfig.showIndentLines, viewModel::updateShowIndentLines)
            }
            item(key = "invisibles") {
                PreferenceSwitch("显示空白字符", null, editorConfig.showInvisibles, viewModel::updateShowInvisibles)
            }

            // ── 高亮与语法方案 ───────────────────────────────────
            item(key = "cat_syntax") { PreferenceCategory("高亮与语法方案") }
            item(key = "syntax_theme") {
                val type = prefManager.getSyntaxThemeType()
                val names = listOf("默认动态高亮", "自定义方案 1", "自定义方案 2")
                PreferenceItem("当前高亮方案", names[type]) { showSyntaxDialog = true }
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
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("自定义默认方案颜色", fontWeight = FontWeight.Bold, fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.onSurface)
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
                        highlightItems.forEach { (key, name, defaultHex) ->
                            val hex = remember(colorUpdateTrigger, editHighlightModeDark) {
                                prefManager.getHighlightColor(key, editHighlightModeDark, defaultHex)
                            }
                            ColorPreviewItem(name, hex) {
                                pickingColorKey = "hl_${if (editHighlightModeDark) "dark" else "light"}_$key"
                                pickingColorInitial = hex
                                pickingColorDefault = defaultHex
                            }
                        }
                    }
                }
            }

            // ── 归一打包设置 ─────────────────────────────────────
            item(key = "cat_pack") { PreferenceCategory("归一打包设置") }
            item(key = "pack_native_io") {
                PreferenceSwitch("使用原生 IO（极速模式）", "直接读写文件系统，速度极快", packUseNativeIO) {
                    packUseNativeIO = it; prefManager.setPackUseNativeIO(it)
                }
            }
            item(key = "pack_concurrency") {
                PreferenceSwitch("智能协程调度", "自动根据 CPU 核心数分配线程", packSmartConcurrency) {
                    packSmartConcurrency = it; prefManager.setPackSmartConcurrency(it)
                }
            }
            item(key = "pack_comments") {
                PreferenceSwitch("去除代码注释", "打包时剔除注释以减小体积", packRemoveComments) {
                    packRemoveComments = it; prefManager.setPackRemoveComments(it)
                }
            }
            item(key = "pack_export_mode") {
                val modeText = when (prefManager.getPackExportMode()) {
                    0 -> "保存到项目根目录"; 2 -> "保存到自定义目录"; else -> "每次询问"
                }
                PreferenceItem("默认导出路径", modeText) { showPackModeDialog = true }
            }

            // ── 自动化与数据 ─────────────────────────────────────
            item(key = "cat_data") { PreferenceCategory("自动化与数据") }
            item(key = "random_id") {
                PreferenceSlider(
                    "新建脚本随机 ID 长度", "$randomIdLength 位",
                    randomIdLength.toFloat(), 4f..32f
                ) { viewModel.updateRandomIdLength(it.roundToInt(), prefManager) }
            }
            item(key = "backup_interval") {
                PreferenceItem("自动备份间隔", "${prefManager.getAutoBackupInterval()} 分钟") {
                    showBackupDialog = true
                }
            }

            // ── 高级与调试 ───────────────────────────────────────
            item(key = "cat_debug") { PreferenceCategory("高级与调试") }
            item(key = "log_enabled") {
                PreferenceSwitch("启用运行日志", null, logConfigState.isLogEnabled) {
                    onLogConfigChange(it, logConfigState.logFilePath)
                }
            }
            item(key = "log_path") {
                AnimatedVisibility(
                    visible = logConfigState.isLogEnabled,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut()
                ) {
                    PreferenceItem(
                        "日志保存目录",
                        logConfigState.logFilePath.ifEmpty { "/storage/emulated/0/log/" }
                    ) { docTreeLauncher.launch(null) }
                }
            }

            // ── 重置 ─────────────────────────────────────────────
            item(key = "reset") {
                Spacer(Modifier.height(24.dp))
                AnimatedResetButton { showResetDialog = true }
                Spacer(Modifier.height(40.dp))
            }
        }
    }

    // ═══════════════════════════════════════════════════════════════
    // 对话框
    // ═══════════════════════════════════════════════════════════════

    // 字体变更重启提示（统一由 ViewModel 状态驱动）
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

    if (showAIConfigDialog) {
        AIConfigDialog(
            initialConfig = aiConfig,
            onDismiss = { showAIConfigDialog = false },
            onSave = { newConfig ->
                viewModel.updateAIConfig(newConfig, prefManager)
                showAIConfigDialog = false
                ToastManager.show("AI 配置已保存")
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
        // 读取已导入文件的实际文件名用于展示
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

    if (showThemeModeDialog) {
        ThemeModeDialog(
            currentMode = currentThemeState.selectedModeIndex,
            onDismiss = { showThemeModeDialog = false },
            onSelect = { index ->
                onThemeChange(index, 0, currentThemeState.customColorLightHex,
                    currentThemeState.customColorDarkHex, false, false, currentThemeState.isStatusBarHidden)
                showThemeModeDialog = false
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
                // 过滤 font/ttf，回落到 */*（Android MIME 支持不一致）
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
            modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 12.dp),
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
    // 释放缩放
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
        modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp).scale(scale),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error)
    ) {
        Text("恢复全部默认设置", fontWeight = FontWeight.Bold)
    }
    LaunchedEffect(pressed) {
        if (pressed) { kotlinx.coroutines.delay(150); pressed = false }
    }
}
