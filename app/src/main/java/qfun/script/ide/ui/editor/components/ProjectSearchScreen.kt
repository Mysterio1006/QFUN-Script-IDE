package qfun.script.ide.ui.editor.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FindReplace
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import qfun.script.ide.CodeEdit
import qfun.script.ide.ui.editor.viewmodel.EditorViewModel
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProjectSearchScreen(
    navController: NavController,
    viewModel: EditorViewModel
) {
    val uiState by viewModel.uiState.collectAsState()
    // Bug修复：currentProjectName 是 StateFlow，必须用 .collectAsState() 或 .value 获取值
    val currentProjectName by viewModel.currentProjectName.collectAsState()
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current

    var query by remember { mutableStateOf(uiState.projectSearchQuery) }
    var isReplaceMode by remember { mutableStateOf(false) }
    var replaceText by remember { mutableStateOf("") }

    Scaffold(
        topBar = {
            Column {
                TopAppBar(
                    title = {
                        TextField(
                            value = query,
                            onValueChange = {
                                query = it
                                viewModel.searchInProject(it)
                            },
                            placeholder = {
                                Text(
                                    "搜索整个项目...",
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.outline
                                )
                            },
                            singleLine = true,
                            colors = TextFieldDefaults.colors(
                                focusedContainerColor = Color.Transparent,
                                unfocusedContainerColor = Color.Transparent,
                                focusedIndicatorColor = Color.Transparent,
                                unfocusedIndicatorColor = Color.Transparent
                            ),
                            modifier = Modifier.fillMaxWidth(),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(onSearch = {
                                focusManager.clearFocus()
                            }),
                            trailingIcon = {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(onClick = { isReplaceMode = !isReplaceMode }) {
                                        Icon(
                                            Icons.Default.FindReplace,
                                            contentDescription = "替换模式",
                                            tint = if (isReplaceMode) MaterialTheme.colorScheme.primary
                                            else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if (query.isNotEmpty()) {
                                        IconButton(onClick = {
                                            query = ""
                                            viewModel.searchInProject("")
                                        }) {
                                            Icon(Icons.Default.Close, "清除")
                                        }
                                    }
                                }
                            }
                        )
                    },
                    navigationIcon = {
                        IconButton(onClick = { navController.popBackStack() }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, "返回")
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background
                    )
                )

                AnimatedVisibility(visible = isReplaceMode) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        tonalElevation = 2.dp
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = replaceText,
                                onValueChange = { replaceText = it },
                                placeholder = { Text("替换为...") },
                                modifier = Modifier.weight(1f),
                                singleLine = true,
                                shape = RoundedCornerShape(10.dp)
                            )
                            Spacer(Modifier.width(10.dp))
                            FilledTonalButton(
                                onClick = { viewModel.replaceInProject(replaceText) },
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text("全部替换", fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }

                if (uiState.isProjectSearching) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                } else {
                    HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)
                }
            }
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
        ) {
            when {
                query.isEmpty() -> {
                    Column(
                        modifier = Modifier.align(Alignment.Center),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            Icons.Default.FindReplace,
                            contentDescription = null,
                            modifier = Modifier.size(48.dp),
                            tint = MaterialTheme.colorScheme.outlineVariant
                        )
                        Spacer(Modifier.height(12.dp))
                        Text(
                            "输入关键词搜索项目内所有文件",
                            color = MaterialTheme.colorScheme.outline,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
                !uiState.isProjectSearching && uiState.projectSearchResults.isEmpty() -> {
                    Column(
                        modifier = Modifier.align(Alignment.Center),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            Icons.Default.SearchOff,
                            contentDescription = null,
                            modifier = Modifier.size(48.dp),
                            tint = MaterialTheme.colorScheme.outlineVariant
                        )
                        Spacer(Modifier.height(12.dp))
                        Text(
                            "未找到「$query」的相关结果",
                            color = MaterialTheme.colorScheme.outline,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
                else -> {
                    Column {
                        // 结果数量提示
                        if (uiState.projectSearchResults.isNotEmpty()) {
                            Text(
                                "找到 ${uiState.projectSearchResults.size} 处结果",
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        LazyColumn(modifier = Modifier.fillMaxSize()) {
                            items(
                                uiState.projectSearchResults,
                                key = { "${it.file.absolutePath}_${it.line}" }
                            ) { result ->
                                ListItem(
                                    headlineContent = {
                                        Text(
                                            result.file.name,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    supportingContent = {
                                        Column {
                                            Text(
                                                "第 ${result.line} 行",
                                                color = MaterialTheme.colorScheme.primary,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Medium
                                            )
                                            // 高亮显示匹配文本
                                            val content = result.content.trim()
                                            val matchStart = content.indexOf(query, ignoreCase = true)
                                            if (matchStart >= 0) {
                                                Text(
                                                    buildAnnotatedString {
                                                        append(content.substring(0, matchStart))
                                                        withStyle(
                                                            SpanStyle(
                                                                background = MaterialTheme.colorScheme.primaryContainer,
                                                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                                fontWeight = FontWeight.Bold
                                                            )
                                                        ) {
                                                            append(content.substring(matchStart, minOf(matchStart + query.length, content.length)))
                                                        }
                                                        if (matchStart + query.length < content.length) {
                                                            append(content.substring(matchStart + query.length))
                                                        }
                                                    },
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    fontFamily = FontFamily.Monospace,
                                                    fontSize = 12.sp
                                                )
                                            } else {
                                                Text(
                                                    content,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    fontFamily = FontFamily.Monospace,
                                                    fontSize = 12.sp
                                                )
                                            }
                                        }
                                    },
                                    modifier = Modifier.clickable {
                                        viewModel.openFile(result.file)
                                        scope.launch {
                                            kotlinx.coroutines.delay(100)
                                            viewModel.jumpToLine(result.line.toString())
                                            // Bug修复：currentProjectName 是 StateFlow，
                                            // 必须使用 .value 而非直接引用
                                            navController.navigate(CodeEdit(currentProjectName))
                                        }
                                    }
                                )
                                HorizontalDivider(
                                    thickness = 0.5.dp,
                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
