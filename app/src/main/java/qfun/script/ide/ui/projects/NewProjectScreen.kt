package qfun.script.ide.ui.projects

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.AttachFile
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import qfun.script.ide.core.manager.PreferenceManager
import qfun.script.ide.core.manager.ProjectTemplateManager
import qfun.script.ide.core.manager.ToastManager
import qfun.script.ide.core.model.AIChatMessage
import qfun.script.ide.core.model.AIPersona
import qfun.script.ide.core.repository.AIRepository
import qfun.script.ide.core.utils.QFunBridgeClient
import java.io.File
import java.io.InputStreamReader

enum class AiTemplate(val title: String, val fileName: String) {
    OFFICIAL_API("官方 API 文档", "API_Official_Core.md"),
    COMMUNITY_GUIDE("社区避坑指南", "Guide_Community_Practices.md"),
    UI_SPEC("UI 防崩与构建规范", "Guide_UI_Architecture.md"),
    ANIMATION("动效逻辑", "Guide_Animation_Algorithms.md"),
    QQ_CLASSES("QQ 反射路径字典", "API_QQ_Classes_Dict.txt")
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun NewProjectScreen(navController: NavController) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefManager = remember { PreferenceManager(context) }
    val aiRepository = remember { AIRepository() }

    var aiConfig by remember { mutableStateOf(prefManager.getAIConfig()) }

    var isLoading by remember { mutableStateOf(false) }
    var loadingText by remember { mutableStateOf("创建中...") }
    var isAiMode by remember { mutableStateOf(false) } 

    var name by remember { mutableStateOf("") }
    var id by remember { mutableStateOf("") }
    var author by remember { mutableStateOf("") }
    var version by remember { mutableStateOf("1") }
    var desc by remember { mutableStateOf("") }

    var aiPrompt by remember { mutableStateOf("") }
    var selectedTemplates by remember { mutableStateOf(setOf<AiTemplate>()) }
    var selectedUris by remember { mutableStateOf(listOf<Uri>()) }

    var showPersonaSheet by remember { mutableStateOf(false) }
    var editingPersona by remember { mutableStateOf<AIPersona?>(null) }

    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) selectedUris = selectedUris + uris
    }

    fun generateRandomIdStr(): String {
        val length = prefManager.getRandomIdLength()
        val chars = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789"
        return (1..length).map { chars.random() }.joinToString("")
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (isAiMode) "AI 自动工作流" else "手动新建脚本", fontWeight = FontWeight.Bold, fontSize = 18.sp) },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }, enabled = !isLoading) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "返回")
                    }
                },
                actions = {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        shape = CircleShape,
                        modifier = Modifier.padding(end = 16.dp).height(36.dp)
                    ) {
                        Row(modifier = Modifier.padding(2.dp)) {
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(if (!isAiMode) MaterialTheme.colorScheme.primary else Color.Transparent)
                                    .clickable { isAiMode = false }
                                    .padding(horizontal = 16.dp, vertical = 6.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("手动", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = if (!isAiMode) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(if (isAiMode) MaterialTheme.colorScheme.primary else Color.Transparent)
                                    .clickable { isAiMode = true }
                                    .padding(horizontal = 16.dp, vertical = 6.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Outlined.AutoAwesome, null, modifier = Modifier.size(14.dp), tint = if (isAiMode) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant)
                                    Spacer(Modifier.width(4.dp))
                                    Text("AI Agent", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = if (isAiMode) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            AnimatedContent(targetState = isAiMode, label = "Mode") { aiModeActive ->
                if (!aiModeActive) {
                    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("脚本名称") }, leadingIcon = { Icon(Icons.Default.Code, null) }, modifier = Modifier.fillMaxWidth(), singleLine = true, shape = RoundedCornerShape(12.dp))
                        OutlinedTextField(value = author, onValueChange = { author = it }, label = { Text("作者") }, leadingIcon = { Icon(Icons.Default.Person, null) }, modifier = Modifier.fillMaxWidth(), singleLine = true, shape = RoundedCornerShape(12.dp))
                        OutlinedTextField(
                            value = id, onValueChange = { input -> if (input.all { it.isLetterOrDigit() }) id = input },
                            label = { Text("唯一标识 (ID)") }, leadingIcon = { Icon(Icons.Default.Tag, null) },
                            modifier = Modifier.fillMaxWidth(), singleLine = true, shape = RoundedCornerShape(12.dp),
                            trailingIcon = { IconButton(onClick = { id = generateRandomIdStr() }) { Icon(Icons.Default.Casino, null) } }
                        )
                        OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("描述（可选）") }, modifier = Modifier.fillMaxWidth().height(100.dp), shape = RoundedCornerShape(12.dp), maxLines = 3)
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        
                        Card(
                            onClick = { showPersonaSheet = true },
                            colors = CardDefaults.cardColors(containerColor = Color.Transparent),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("当前人设方案", fontSize = 12.sp, color = MaterialTheme.colorScheme.outline)
                                    Spacer(Modifier.height(4.dp))
                                    Text(aiConfig.getActivePersona().name, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = MaterialTheme.colorScheme.onSurface)
                                }
                                Icon(Icons.Default.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.outline)
                            }
                        }

                        OutlinedTextField(
                            value = name, onValueChange = { name = it }, label = { Text("项目名称 (选填, 不填AI自动生成)") }, placeholder = { Text("例如：自动通过好友申请") },
                            leadingIcon = { Icon(Icons.Default.Code, null, tint = MaterialTheme.colorScheme.primary) },
                            modifier = Modifier.fillMaxWidth(), singleLine = true, shape = RoundedCornerShape(12.dp)
                        )

                        OutlinedTextField(
                            value = aiPrompt, onValueChange = { aiPrompt = it },
                            placeholder = { Text("详细描述需求...\n例如：\n1. 监听消息\n2. 回复关键词\n3. 提供图形界面设置") },
                            modifier = Modifier.fillMaxWidth().height(260.dp),
                            shape = RoundedCornerShape(12.dp)
                        )

                        Text("挂载知识库 (将作为上下文一并交给AI)", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            AiTemplate.entries.forEach { template ->
                                val isSelected = selectedTemplates.contains(template)
                                FilterChip(
                                    selected = isSelected,
                                    onClick = { if (isSelected) selectedTemplates -= template else selectedTemplates += template },
                                    label = { Text(template.title, fontSize = 13.sp) },
                                    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = MaterialTheme.colorScheme.primaryContainer),
                                    border = FilterChipDefaults.filterChipBorder(enabled = true, selected = isSelected, borderColor = if (isSelected) Color.Transparent else MaterialTheme.colorScheme.outlineVariant)
                                )
                            }
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            OutlinedButton(onClick = { filePicker.launch(arrayOf("*/*")) }, shape = RoundedCornerShape(12.dp)) {
                                Icon(Icons.Outlined.AttachFile, null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("附加额外文档", fontSize = 13.sp)
                            }
                            Spacer(Modifier.width(12.dp))
                            Text("已选 ${selectedUris.size} 份", fontSize = 12.sp, color = MaterialTheme.colorScheme.outline)
                        }
                    }
                }
            }

            Spacer(Modifier.height(24.dp))

            Button(
                onClick = {
                    if (!isAiMode) {
                        if (name.isBlank() || id.isBlank()) { ToastManager.show("请填全必填项"); return@Button }
                        isLoading = true
                        loadingText = "创建中..."
                        val config = ProjectTemplateManager.ProjectConfig(name, id, author, version, desc)
                        scope.launch {
                            ProjectTemplateManager.createProject(context, config) { success, msg ->
                                isLoading = false
                                if (success) { ToastManager.show("✓ 创建成功"); navController.popBackStack() } 
                                else ToastManager.show(msg)
                            }
                        }
                    } else {
                        if (aiPrompt.isBlank()) { ToastManager.show("请描述需求"); return@Button }
                        isLoading = true
                        
                        scope.launch {
                            try {
                                loadingText = "解析附件..."
                                val attachmentsContent = StringBuilder()
                                withContext(Dispatchers.IO) {
                                    selectedUris.forEach { uri ->
                                        try {
                                            context.contentResolver.openInputStream(uri)?.use { stream ->
                                                attachmentsContent.append("\n【附件：${uri.path?.substringAfterLast("/")}】\n")
                                                attachmentsContent.append(InputStreamReader(stream).readText())
                                                attachmentsContent.append("\n")
                                            }
                                        } catch (e: Exception) { }
                                    }
                                }

                                loadingText = "Agent 构建系统结构中..."
                                val activePersona = aiConfig.getActivePersona()
                                
                                val finalPrompt = withContext(Dispatchers.IO) {
                                    buildString {
                                        append("【System Instructions / 专家人设】\n${activePersona.prompt}\n\n")
                                        append("【开发任务需求】\n$aiPrompt\n\n")
                                        
                                        if (selectedTemplates.isNotEmpty()) {
                                            append("【需要挂载遵循的约束与文档】\n")
                                            selectedTemplates.forEach { template ->
                                                try {
                                                    val content = context.assets.open("ai_templates/${template.fileName}").bufferedReader().use { it.readText() }
                                                    append("--- ${template.title} ---\n")
                                                    append(content)
                                                    append("\n\n")
                                                } catch (e: Exception) {
                                                    append("--- ${template.title} (读取失败: ${e.message}) ---\n\n")
                                                }
                                            }
                                            append("\n")
                                        }
                                        if (attachmentsContent.isNotBlank()) append("【挂载的用户提供文档】\n$attachmentsContent\n\n")
                                        
                                        append("【执行逻辑与强制输出规范】\n")
                                        append("请评估脚本复杂度，自动设计合理的多文件结构（不仅限于 main.java，还可以包含独立的类文件或配置 JSON）。\n")
                                        append("你必须为该项目生成名称（pluginName）和英文标识符（pluginId）。如果用户在任务中指定了，请使用用户的设定；如果未指定（传入的是 \"${name.ifBlank { "未指定" }}\"），请你自行构思。\n")
                                        append("绝对强制要求：你的回答必须 **仅包含** 一段合法的 JSON 文本，使用 ```json ... ``` 包裹，不要包含任何问候语、确认语或其他多余解释！\n")
                                        append("格式如下：\n")
                                        append("```json\n{\n  \"pluginName\": \"自动生成的名称\",\n  \"pluginId\": \"英文数字ID\",\n  \"description\": \"功能描述\",\n  \"files\":[\n    {\"filename\": \"main.java\", \"content\": \"...\"},\n    {\"filename\": \"utils/MyHelper.java\", \"content\": \"...\"}\n  ]\n}\n```\n")
                                    }
                                }

                                // ── Agent 核心修复：使用 sendMessageOrThrow 并加 2 次重试 ──
                                var response = ""
                                var lastException: Exception? = null
                                for (attempt in 1..3) {
                                    try {
                                        loadingText = if (attempt == 1) "Agent 构建系统结构中..." else "重试第 $attempt 次..."
                                        response = aiRepository.sendMessageOrThrow(
                                            listOf(AIChatMessage("user", finalPrompt)), aiConfig
                                        )
                                        lastException = null
                                        break
                                    } catch (e: Exception) {
                                        lastException = e
                                        if (attempt < 3) kotlinx.coroutines.delay(1500L * attempt)
                                    }
                                }
                                if (lastException != null) throw lastException!!

                                // ── 多层次 JSON 提取策略，彻底防止误解析错误字符串 ──
                                fun extractJsonFromResponse(raw: String): String {
                                    // 策略1: ```json ... ``` 块
                                    Regex("```json\\s*([\\s\\S]*?)```").find(raw)
                                        ?.groups?.get(1)?.value?.trim()?.let { if (it.startsWith("{")) return it }
                                    // 策略2: ``` ... ``` 块（内容以 { 开头）
                                    Regex("```\\s*([\\s\\S]*?)```").find(raw)
                                        ?.groups?.get(1)?.value?.trim()?.let { if (it.startsWith("{")) return it }
                                    // 策略3: 找最外层的 { ... }
                                    val start = raw.indexOf('{')
                                    val end = raw.lastIndexOf('}')
                                    if (start != -1 && end > start) return raw.substring(start, end + 1)
                                    throw Exception("AI 未返回有效 JSON，请检查 Prompt 或重试\n原始响应: ${raw.take(200)}")
                                }

                                val jsonStr = extractJsonFromResponse(response)
                                val jsonObj = try {
                                    JSONObject(jsonStr)
                                } catch (e: Exception) {
                                    throw Exception("JSON 解析失败，AI 返回了不规范的格式\n详情: ${e.message}\n内容片段: ${jsonStr.take(200)}")
                                }
                                val aiName = jsonObj.optString("pluginName", name.ifBlank { "AI 自动生成脚本" })
                                val aiId = jsonObj.optString("pluginId", generateRandomIdStr())
                                val aiDesc = jsonObj.optString("description", "Agent 智能生成的复杂脚本")

                                loadingText = "写入本地系统..."
                                val config = ProjectTemplateManager.ProjectConfig(aiName, aiId, "AI Agent", "1.0", aiDesc)

                                ProjectTemplateManager.createProject(context, config) { success, absolutePath ->
                                    if (success) {
                                        scope.launch(Dispatchers.IO) {
                                            try {
                                                val filesArray = jsonObj.optJSONArray("files")
                                                if (filesArray != null) {
                                                    for (i in 0 until filesArray.length()) {
                                                        val fileObj = filesArray.getJSONObject(i)
                                                        val fName = fileObj.optString("filename")
                                                        val fContent = fileObj.optString("content")
                                                        
                                                        val targetFile = File(absolutePath, fName)
                                                        if (absolutePath.contains("/Android/data/")) {
                                                            val parentPath = targetFile.parent
                                                            if (parentPath != null && parentPath != absolutePath) {
                                                                QFunBridgeClient.createFile(parentPath, isDirectory = true)
                                                            }
                                                            QFunBridgeClient.createFile(targetFile.absolutePath, isDirectory = false)
                                                            QFunBridgeClient.writeFile(targetFile.absolutePath, fContent)
                                                        } else {
                                                            targetFile.parentFile?.mkdirs()
                                                            targetFile.writeText(fContent)
                                                        }
                                                    }
                                                }
                                                withContext(Dispatchers.Main) {
                                                    ToastManager.show("✓ AI 自动工作流执行完毕！")
                                                    navController.popBackStack()
                                                }
                                            } catch (e: Exception) {
                                                withContext(Dispatchers.Main) { ToastManager.show("写出文件异常: ${e.message}") }
                                            } finally {
                                                withContext(Dispatchers.Main) { isLoading = false }
                                            }
                                        }
                                    } else {
                                        isLoading = false
                                        ToastManager.show("创建工程目录失败")
                                    }
                                }
                            } catch (e: Exception) {
                                isLoading = false
                                ToastManager.show("Agent 执行中断: ${e.message}")
                            }
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth().height(52.dp), enabled = !isLoading, shape = RoundedCornerShape(14.dp)
            ) {
                if (isLoading) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), color = MaterialTheme.colorScheme.onPrimary, strokeWidth = 2.dp)
                    Spacer(Modifier.width(10.dp))
                    Text(loadingText, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
                } else {
                    Icon(if (isAiMode) Icons.Outlined.AutoAwesome else Icons.Default.Create, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(if (isAiMode) "开始构建" else "创建", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                }
            }

            TextButton(onClick = { navController.popBackStack() }, modifier = Modifier.fillMaxWidth().align(Alignment.CenterHorizontally), enabled = !isLoading) { 
                Text("取消", color = MaterialTheme.colorScheme.outline) 
            }
            Spacer(Modifier.height(40.dp))
        }
    }

    if (showPersonaSheet) {
        ModalBottomSheet(
            onDismissRequest = { showPersonaSheet = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
        ) {
            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp).padding(bottom = 40.dp)) {
                Text("人设与 System Instructions 方案", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 16.dp))
                LazyColumn(modifier = Modifier.weight(1f, fill = false)) {
                    items(aiConfig.personas) { persona ->
                        val isSelected = persona.id == aiConfig.activePersonaId
                        Card(
                            onClick = {
                                aiConfig = aiConfig.copy(activePersonaId = persona.id)
                                prefManager.saveAIConfig(aiConfig)
                                showPersonaSheet = false
                            },
                            colors = CardDefaults.cardColors(containerColor = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    RadioButton(selected = isSelected, onClick = null, modifier = Modifier.padding(end = 12.dp))
                                    Text(persona.name, fontWeight = FontWeight.Bold, color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface)
                                }
                                IconButton(onClick = { editingPersona = persona }) {
                                    Icon(Icons.Default.Edit, "编辑", tint = MaterialTheme.colorScheme.secondary)
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
                Button(
                    onClick = { editingPersona = AIPersona() },
                    modifier = Modifier.fillMaxWidth().height(50.dp),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Default.Add, null)
                    Spacer(Modifier.width(8.dp))
                    Text("新增方案", fontWeight = FontWeight.Bold)
                }
            }
        }
    }

    if (editingPersona != null) {
        val isNew = !aiConfig.personas.any { it.id == editingPersona!!.id }
        AlertDialog(
            onDismissRequest = { editingPersona = null },
            properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false),
            modifier = Modifier.fillMaxWidth(0.9f),
            title = { Text(if (isNew) "新增方案" else "编辑方案", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    OutlinedTextField(
                        value = editingPersona!!.name,
                        onValueChange = { editingPersona = editingPersona!!.copy(name = it) },
                        label = { Text("方案名称") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = editingPersona!!.prompt,
                        onValueChange = { editingPersona = editingPersona!!.copy(prompt = it) },
                        label = { Text("System Instructions (无字数限制)") },
                        placeholder = { Text("注入 AI 的身份设定、全局指令与深层规则...") },
                        modifier = Modifier.fillMaxWidth().height(350.dp) 
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (editingPersona!!.name.isBlank() || editingPersona!!.prompt.isBlank()) {
                        ToastManager.show("名称和指令不能为空")
                        return@Button
                    }
                    val newList = if (!isNew) {
                        aiConfig.personas.map { if (it.id == editingPersona!!.id) editingPersona!! else it }
                    } else {
                        aiConfig.personas + editingPersona!!
                    }
                    aiConfig = aiConfig.copy(personas = newList, activePersonaId = editingPersona!!.id)
                    prefManager.saveAIConfig(aiConfig)
                    editingPersona = null
                }) { Text("保存并使用") }
            },
            dismissButton = {
                if (!isNew && aiConfig.personas.size > 1) {
                    TextButton(
                        onClick = {
                            val newList = aiConfig.personas.filter { it.id != editingPersona!!.id }
                            aiConfig = aiConfig.copy(personas = newList, activePersonaId = newList.first().id)
                            prefManager.saveAIConfig(aiConfig)
                            editingPersona = null
                        },
                        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                    ) { Text("删除此方案") }
                } else {
                    TextButton(onClick = { editingPersona = null }) { Text("取消", color = MaterialTheme.colorScheme.outline) }
                }
            }
        )
    }
}