package qfun.script.ide.ui.projects

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import kotlinx.coroutines.launch
import qfun.script.ide.core.manager.PreferenceManager
import qfun.script.ide.core.manager.ProjectTemplateManager
import qfun.script.ide.core.manager.ToastManager

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NewProjectScreen(navController: NavController) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefManager = remember { PreferenceManager(context) }

    var isLoading by remember { mutableStateOf(false) }

    var name by remember { mutableStateOf("") }
    var id by remember { mutableStateOf("") }
    var author by remember { mutableStateOf("") }
    var version by remember { mutableStateOf("1") }
    var desc by remember { mutableStateOf("") }

    fun generateRandomIdStr(): String {
        val length = prefManager.getRandomIdLength()
        val chars = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789"
        return (1..length).map { chars.random() }.joinToString("")
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("新建脚本", fontWeight = FontWeight.Bold, fontSize = 18.sp) },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }, enabled = !isLoading) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "返回")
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
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                OutlinedTextField(
                    value = name, onValueChange = { name = it },
                    label = { Text("脚本名称") },
                    leadingIcon = { Icon(Icons.Default.Code, null) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp)
                )
                OutlinedTextField(
                    value = author, onValueChange = { author = it },
                    label = { Text("作者") },
                    leadingIcon = { Icon(Icons.Default.Person, null) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp)
                )
                OutlinedTextField(
                    value = id,
                    onValueChange = { input -> if (input.all { it.isLetterOrDigit() }) id = input },
                    label = { Text("唯一标识 (ID)") },
                    leadingIcon = { Icon(Icons.Default.Tag, null) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    trailingIcon = {
                        IconButton(onClick = { id = generateRandomIdStr() }) {
                            Icon(Icons.Default.Casino, null)
                        }
                    }
                )
                OutlinedTextField(
                    value = desc, onValueChange = { desc = it },
                    label = { Text("描述（可选）") },
                    modifier = Modifier.fillMaxWidth().height(100.dp),
                    shape = RoundedCornerShape(12.dp),
                    maxLines = 3
                )
            }

            Spacer(Modifier.height(24.dp))

            Button(
                onClick = {
                    if (name.isBlank() || id.isBlank()) { 
                        ToastManager.show("请填全必填项")
                        return@Button 
                    }
                    isLoading = true
                    val config = ProjectTemplateManager.ProjectConfig(name, id, author, version, desc)
                    scope.launch {
                        ProjectTemplateManager.createProject(context, config) { success, msg ->
                            isLoading = false
                            if (success) { 
                                ToastManager.show("✓ 创建成功")
                                navController.popBackStack() 
                            } else {
                                ToastManager.show(msg)
                            }
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth().height(52.dp),
                enabled = !isLoading,
                shape = RoundedCornerShape(14.dp)
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp
                    )
                    Spacer(Modifier.width(10.dp))
                    Text("创建中...", fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
                } else {
                    Icon(Icons.Default.Create, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("创建", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                }
            }

            TextButton(
                onClick = { navController.popBackStack() },
                modifier = Modifier.fillMaxWidth().align(Alignment.CenterHorizontally),
                enabled = !isLoading
            ) { 
                Text("取消", color = MaterialTheme.colorScheme.outline) 
            }
            Spacer(Modifier.height(40.dp))
        }
    }
}