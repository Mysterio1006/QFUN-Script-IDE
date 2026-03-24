package qfun.script.ide.ui.ai

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.*
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import qfun.script.ide.core.model.AIChatMessage
import org.commonmark.node.*
import org.commonmark.parser.Parser
import java.text.SimpleDateFormat
import java.util.*

// ── 主界面 ────────────────────────────────────────────────────────────────────

@Composable
fun AIChatScreen(
    viewModel: AIViewModel,
    onClose: () -> Unit,
    onApplyCode: ((String) -> Unit)? = null
) {
    val messages by viewModel.messages.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val config by viewModel.config.collectAsState()
    val isAgentMode by viewModel.isAgentMode.collectAsState()
    val attachments by viewModel.attachments.collectAsState()
    val sessions by viewModel.sessions.collectAsState()

    val context = LocalContext.current
    var inputText by remember { mutableStateOf("") }
    val listState = rememberLazyListState()
    var showHistoryDrawer by remember { mutableStateOf(false) }

    val filePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris -> if (uris.isNotEmpty()) viewModel.addAttachments(uris) }

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) listState.animateScrollToItem(messages.size - 1)
    }

    BackHandler {
        if (showHistoryDrawer) showHistoryDrawer = false else onClose()
    }

    val bgColor = MaterialTheme.colorScheme.background
    val surfaceColor = MaterialTheme.colorScheme.surface
    val onBgColor = MaterialTheme.colorScheme.onBackground

    Box(modifier = Modifier.fillMaxSize().background(bgColor)) {

        Column(modifier = Modifier.fillMaxSize()) {

            // ── 顶栏 ──────────────────────────────────────────────
            Surface(
                color = surfaceColor,
                shadowElevation = 2.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .height(56.dp)
                        .padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onClose) {
                        Icon(
                            Icons.Outlined.Close, "关闭",
                            tint = onBgColor.copy(alpha = 0.7f),
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Text(
                        text = config.modelName.substringAfterLast("/"),
                        modifier = Modifier.weight(1f),
                        textAlign = TextAlign.Center,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = onBgColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(modifier = Modifier.width(88.dp), horizontalArrangement = Arrangement.End) {
                        IconButton(onClick = { viewModel.createNewSession() }) {
                            Icon(Icons.Default.Add, "新建对话", tint = onBgColor.copy(alpha = 0.7f), modifier = Modifier.size(22.dp))
                        }
                        IconButton(onClick = { showHistoryDrawer = true }) {
                            Icon(Icons.Outlined.Forum, "历史对话", tint = onBgColor.copy(alpha = 0.7f), modifier = Modifier.size(22.dp))
                        }
                    }
                }
            }

            // ── 对话流（外层唯一 LazyColumn）────────────────────────
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxWidth().weight(1f),
                contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 120.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                if (messages.isEmpty()) {
                    item { WelcomeHints(isAgentMode = isAgentMode, onQuickSend = { inputText = it }) }
                }
                items(messages, key = { it.id }) { msg ->
                    MessageBubble(msg)
                }
                if (isLoading) {
                    item { TypingIndicator() }
                }
            }
        }

        // ── 底部输入区 ──────────────────────────────────────────────
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(bgColor.copy(alpha = 0.97f))
                .navigationBarsPadding()
                .padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            // 附件预览
            if (attachments.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    attachments.forEach { uri ->
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            modifier = Modifier.height(30.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 8.dp)
                            ) {
                                Icon(Icons.Outlined.AttachFile, null, modifier = Modifier.size(13.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    uri.path?.substringAfterLast("/") ?: "文件",
                                    fontSize = 11.sp, maxLines = 1,
                                    modifier = Modifier.widthIn(max = 90.dp),
                                    overflow = TextOverflow.Ellipsis
                                )
                                Box(
                                    Modifier.size(20.dp).clickable { viewModel.removeAttachment(uri) },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Default.Close, null, modifier = Modifier.size(12.dp))
                                }
                            }
                        }
                    }
                }
            }

            // Agent 模式标签
            AnimatedVisibility(visible = isAgentMode) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Outlined.AutoAwesome, null, modifier = Modifier.size(13.dp), tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(5.dp))
                            Text("Agent 模式 · 自动改写代码", fontSize = 11.sp, color = MaterialTheme.colorScheme.onPrimaryContainer, fontWeight = FontWeight.Medium)
                        }
                    }
                }
            }

            // 输入框
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
                colors = CardDefaults.cardColors(containerColor = surfaceColor)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.Bottom
                ) {
                    IconButton(onClick = { filePicker.launch(arrayOf("*/*")) }, modifier = Modifier.size(40.dp)) {
                        Icon(Icons.Outlined.AttachFile, "添加附件", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
                    }
                    IconButton(onClick = { viewModel.toggleAgentMode() }, modifier = Modifier.size(40.dp)) {
                        Icon(
                            imageVector = if (isAgentMode) Icons.Outlined.AutoAwesome else Icons.AutoMirrored.Outlined.Chat,
                            contentDescription = "切换模式",
                            tint = if (isAgentMode) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    BasicTextField(
                        value = inputText,
                        onValueChange = { inputText = it },
                        modifier = Modifier.weight(1f).padding(vertical = 10.dp),
                        textStyle = TextStyle(color = MaterialTheme.colorScheme.onSurface, fontSize = 15.sp, lineHeight = 21.sp),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        maxLines = 5,
                        decorationBox = { inner ->
                            Box(contentAlignment = Alignment.CenterStart) {
                                if (inputText.isEmpty()) {
                                    Text(
                                        if (isAgentMode) "描述你想要的修改..." else "向 AI 提问...",
                                        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
                                        fontSize = 15.sp
                                    )
                                }
                                inner()
                            }
                        }
                    )
                    val canSend = inputText.isNotBlank() && !isLoading
                    Box(
                        modifier = Modifier
                            .padding(end = 4.dp, bottom = 4.dp)
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(if (canSend) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f))
                            .clickable(enabled = canSend) {
                                viewModel.sendMessage(context, inputText, onApplyCode)
                                inputText = ""
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Outlined.ArrowUpward, "发送",
                            tint = if (canSend) Color.White else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }

        // ── 历史记录侧边栏 ──────────────────────────────────────────
        AnimatedVisibility(
            visible = showHistoryDrawer,
            enter = fadeIn(tween(200)),
            exit = fadeOut(tween(150)),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.45f))
                    .clickable { showHistoryDrawer = false }
            ) {
                AnimatedVisibility(
                    visible = showHistoryDrawer,
                    enter = slideInHorizontally(tween(280)) { it },
                    exit = slideOutHorizontally(tween(220)) { it },
                    modifier = Modifier.align(Alignment.CenterEnd)
                ) {
                    HistoryDrawerContent(
                        sessions = sessions,
                        onSwitchSession = { id -> viewModel.switchSession(id); showHistoryDrawer = false },
                        onDeleteSession = { id -> viewModel.deleteSession(id) },
                        onDismiss = { showHistoryDrawer = false }
                    )
                }
            }
        }
    }
}

// ── 历史记录抽屉 ──────────────────────────────────────────────────────────────

@Composable
private fun HistoryDrawerContent(
    sessions: List<qfun.script.ide.core.model.AIChatSession>,
    onSwitchSession: (String) -> Unit,
    onDeleteSession: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val sdf = remember { SimpleDateFormat("MM-dd HH:mm", Locale.getDefault()) }
    var searchQuery by remember { mutableStateOf("") }

    Surface(
        modifier = Modifier
            .fillMaxHeight()
            .fillMaxWidth(0.78f)
            .clickable(enabled = false) {},
        color = MaterialTheme.colorScheme.surfaceContainer,
        shadowElevation = 16.dp,
        shape = RoundedCornerShape(topStart = 16.dp, bottomStart = 16.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize().statusBarsPadding().padding(top = 16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("历史对话", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
                IconButton(onClick = onDismiss, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.Default.Close, "关闭", modifier = Modifier.size(20.dp))
                }
            }
            Spacer(Modifier.height(10.dp))

            if (sessions.size > 5) {
                Surface(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp).height(38.dp),
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Row(modifier = Modifier.padding(horizontal = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Search, null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.outline)
                        Spacer(Modifier.width(6.dp))
                        BasicTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            modifier = Modifier.weight(1f),
                            textStyle = TextStyle(fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurface),
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                            singleLine = true,
                            decorationBox = { inner ->
                                Box(contentAlignment = Alignment.CenterStart) {
                                    if (searchQuery.isEmpty()) Text("搜索对话...", fontSize = 13.sp, color = MaterialTheme.colorScheme.outline)
                                    inner()
                                }
                            }
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

            val filtered = if (searchQuery.isBlank()) sessions
                           else sessions.filter { it.title.contains(searchQuery, ignoreCase = true) }

            if (filtered.isEmpty()) {
                Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.AutoMirrored.Outlined.Chat, null, modifier = Modifier.size(36.dp), tint = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                        Spacer(Modifier.height(8.dp))
                        Text(if (searchQuery.isBlank()) "暂无历史记录" else "没有匹配的对话", color = MaterialTheme.colorScheme.outline, fontSize = 14.sp)
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    items(filtered, key = { it.id }) { session ->
                        Surface(
                            onClick = { onSwitchSession(session.id) },
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surface,
                            tonalElevation = 1.dp,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.AutoMirrored.Outlined.Chat, null, modifier = Modifier.size(15.dp), tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f))
                                Spacer(Modifier.width(8.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(session.title, fontWeight = FontWeight.Medium, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurface)
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        "${sdf.format(Date(session.timestamp))}  ·  ${session.messages.size} 条",
                                        fontSize = 11.sp, color = MaterialTheme.colorScheme.outline
                                    )
                                }
                                IconButton(onClick = { onDeleteSession(session.id) }, modifier = Modifier.size(32.dp)) {
                                    Icon(Icons.Default.Delete, "删除", tint = MaterialTheme.colorScheme.error.copy(alpha = 0.6f), modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

// ── 欢迎引导卡片 ──────────────────────────────────────────────────────────────

@Composable
private fun WelcomeHints(isAgentMode: Boolean, onQuickSend: (String) -> Unit) {
    val hints = if (isAgentMode) listOf(
        "🔧" to "优化当前代码的性能",
        "🐛" to "帮我找出代码中的 Bug",
        "📝" to "为当前代码添加注释"
    ) else listOf(
        "💡" to "解释这段代码的逻辑",
        "🚀" to "这个 Hook 怎么写？",
        "📖" to "介绍 QFun 脚本开发规范"
    )
    Column(
        modifier = Modifier.fillMaxWidth().padding(vertical = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(Icons.Outlined.AutoAwesome, null, modifier = Modifier.size(40.dp), tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f))
        Spacer(Modifier.height(12.dp))
        Text("AI 编程助手", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onBackground)
        Spacer(Modifier.height(4.dp))
        Text(if (isAgentMode) "Agent 模式：直接修改你的代码" else "随时提问或切换 Agent 模式", fontSize = 13.sp, color = MaterialTheme.colorScheme.outline)
        Spacer(Modifier.height(24.dp))
        hints.forEach { (emoji, hint) ->
            Surface(
                onClick = { onQuickSend(hint) },
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.fillMaxWidth(0.88f).padding(vertical = 4.dp)
            ) {
                Row(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(emoji, fontSize = 16.sp)
                    Spacer(Modifier.width(10.dp))
                    Text(hint, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

// ── 正在输入动画（三点闪烁）────────────────────────────────────────────────────

@Composable
private fun TypingIndicator() {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Start) {
        Surface(
            shape = RoundedCornerShape(16.dp).copy(bottomStart = androidx.compose.foundation.shape.CornerSize(4.dp)),
            color = MaterialTheme.colorScheme.surfaceVariant
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                repeat(3) { i ->
                    val transition = rememberInfiniteTransition(label = "dot$i")
                    val alpha by transition.animateFloat(
                        initialValue = 0.2f, targetValue = 1f,
                        animationSpec = infiniteRepeatable(
                            animation = tween(500, easing = FastOutSlowInEasing),
                            repeatMode = RepeatMode.Reverse,
                            initialStartOffset = StartOffset(i * 170)
                        ), label = "alpha$i"
                    )
                    Box(
                        modifier = Modifier.size(7.dp).clip(CircleShape)
                            .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = alpha))
                    )
                }
            }
        }
    }
}

// ── 消息气泡 ──────────────────────────────────────────────────────────────────

@Composable
fun MessageBubble(message: AIChatMessage) {
    val isUser = message.role == "user"
    val clipboard = LocalClipboard.current

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (isUser) Alignment.End else Alignment.Start
    ) {
        if (isUser) {
            // 用户消息：纯文本气泡
            Surface(
                shape = RoundedCornerShape(18.dp).copy(
                    bottomEnd = androidx.compose.foundation.shape.CornerSize(4.dp)
                ),
                color = if (message.isError) MaterialTheme.colorScheme.errorContainer
                        else MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .widthIn(max = 300.dp)
                    .clickable { clipboard.nativeClipboard.setPrimaryClip(android.content.ClipData.newPlainText("text", message.content)) }
            ) {
                SelectionContainer {
                    Text(
                        text = message.content,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        fontSize = 15.sp,
                        lineHeight = 22.sp,
                        color = if (message.isError) MaterialTheme.colorScheme.onErrorContainer
                                else MaterialTheme.colorScheme.onPrimary
                    )
                }
            }
        } else {
            // AI 消息：内联 Column Markdown 渲染（避免 LazyColumn 嵌套崩溃）
            Column(
                modifier = Modifier.fillMaxWidth(0.96f),
                horizontalAlignment = Alignment.Start
            ) {
                Surface(
                    shape = RoundedCornerShape(18.dp).copy(
                        bottomStart = androidx.compose.foundation.shape.CornerSize(4.dp)
                    ),
                    color = if (message.isError) MaterialTheme.colorScheme.errorContainer
                            else MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (message.isError) {
                        SelectionContainer {
                            Text(
                                text = message.content,
                                modifier = Modifier.padding(14.dp),
                                fontSize = 14.sp,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    } else {
                        // 用 Column 实现的非懒加载 Markdown 渲染
                        InlineMarkdownContent(
                            content = message.content,
                            modifier = Modifier.fillMaxWidth().padding(12.dp)
                        )
                    }
                }
                // 复制按钮
                Box(
                    modifier = Modifier
                        .padding(start = 4.dp, top = 4.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .clickable { clipboard.nativeClipboard.setPrimaryClip(android.content.ClipData.newPlainText("text", message.content)) }
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.ContentCopy, null, modifier = Modifier.size(12.dp), tint = MaterialTheme.colorScheme.outline)
                        Spacer(Modifier.width(4.dp))
                        Text("复制", fontSize = 11.sp, color = MaterialTheme.colorScheme.outline)
                    }
                }
            }
        }
    }
}

// ── 内联 Column Markdown 渲染器（不使用 LazyColumn，避免嵌套崩溃）────────────

@Composable
private fun InlineMarkdownContent(content: String, modifier: Modifier = Modifier) {
    val parser = remember { Parser.builder().build() }
    val document = remember(content) { parser.parse(content) }
    val onSurface = MaterialTheme.colorScheme.onSurface
    val onSurfaceVariant = MaterialTheme.colorScheme.onSurfaceVariant
    val surfaceHighest = MaterialTheme.colorScheme.surfaceContainerHighest
    val primary = MaterialTheme.colorScheme.primary

    SelectionContainer {
        Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            var child = document.firstChild
            while (child != null) {
                InlineMdNode(
                    node = child,
                    textColor = onSurface,
                    variantColor = onSurfaceVariant,
                    codeBackground = surfaceHighest,
                    accentColor = primary
                )
                child = child.next
            }
        }
    }
}

@Composable
private fun InlineMdNode(
    node: Node,
    textColor: Color,
    variantColor: Color,
    codeBackground: Color,
    accentColor: Color
) {
    when (node) {
        is Heading -> {
            val (fontSize, topPad) = when (node.level) {
                1 -> Pair(18.sp, 12.dp)
                2 -> Pair(16.sp, 8.dp)
                else -> Pair(15.sp, 6.dp)
            }
            Text(
                text = buildInlineStyledText(node),
                fontSize = fontSize,
                fontWeight = FontWeight.Bold,
                color = textColor,
                modifier = Modifier.padding(top = topPad, bottom = 2.dp)
            )
            if (node.level <= 2) {
                HorizontalDivider(color = textColor.copy(alpha = 0.15f), modifier = Modifier.padding(bottom = 4.dp))
            }
        }

        is Paragraph -> {
            Text(
                text = buildInlineStyledText(node),
                fontSize = 14.sp,
                lineHeight = 22.sp,
                color = textColor
            )
        }

        is FencedCodeBlock, is IndentedCodeBlock -> {
            val code = if (node is FencedCodeBlock) node.literal else (node as IndentedCodeBlock).literal
            Surface(
                color = codeBackground,
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    Text(
                        text = code.trimEnd(),
                        fontFamily = FontFamily.Monospace,
                        fontSize = 12.sp,
                        color = variantColor,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }
        }

        is BulletList -> {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                var item = node.firstChild
                while (item is ListItem) {
                    Row(modifier = Modifier.fillMaxWidth()) {
                        Text("•", fontWeight = FontWeight.Bold, color = accentColor, modifier = Modifier.width(18.dp), fontSize = 14.sp)
                        Column(modifier = Modifier.weight(1f)) {
                            var itemChild = item.firstChild
                            while (itemChild != null) {
                                InlineMdNode(itemChild, textColor, variantColor, codeBackground, accentColor)
                                itemChild = itemChild.next
                            }
                        }
                    }
                    item = item.next
                }
            }
        }

        is OrderedList -> {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                var item = node.firstChild
                var idx = 1
                while (item is ListItem) {
                    Row(modifier = Modifier.fillMaxWidth()) {
                        Text("$idx.", fontWeight = FontWeight.Bold, color = accentColor, modifier = Modifier.width(22.dp), fontSize = 14.sp)
                        Column(modifier = Modifier.weight(1f)) {
                            var itemChild = item.firstChild
                            while (itemChild != null) {
                                InlineMdNode(itemChild, textColor, variantColor, codeBackground, accentColor)
                                itemChild = itemChild.next
                            }
                        }
                    }
                    item = item.next
                    idx++
                }
            }
        }

        is BlockQuote -> {
            Row(modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
                Box(
                    modifier = Modifier
                        .width(3.dp)
                        .fillMaxHeight()
                        .background(accentColor.copy(alpha = 0.5f), RoundedCornerShape(2.dp))
                )
                Spacer(Modifier.width(8.dp))
                Column {
                    var qChild = node.firstChild
                    while (qChild != null) {
                        InlineMdNode(qChild, textColor.copy(alpha = 0.75f), variantColor, codeBackground, accentColor)
                        qChild = qChild.next
                    }
                }
            }
        }

        is ThematicBreak -> {
            HorizontalDivider(color = textColor.copy(alpha = 0.2f), modifier = Modifier.padding(vertical = 4.dp))
        }
    }
}

private fun buildInlineStyledText(node: Node) = buildAnnotatedString {
    fun visit(n: Node) {
        var child = n.firstChild
        while (child != null) {
            when (child) {
                is Text -> append(child.literal)
                is Emphasis -> withStyle(SpanStyle(fontStyle = FontStyle.Italic)) { visit(child) }
                is StrongEmphasis -> withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { visit(child) }
                is Code -> withStyle(SpanStyle(fontFamily = FontFamily.Monospace, background = Color(0x22888888), fontSize = 12.sp)) {
                    append(" ${child.literal} ")
                }
                is HardLineBreak -> append("\n")
                is SoftLineBreak -> append(" ")
                else -> visit(child)
            }
            child = child.next
        }
    }
    visit(node)
}
