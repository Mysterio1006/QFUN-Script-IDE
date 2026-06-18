package qfun.script.ide.ui.components

import androidx.compose.animation.*
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import qfun.script.ide.core.engine.QUIEngine
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun QUIOverlay() {
    val loadingState by QUIEngine.loadingState.collectAsState()
    val dialogQueue by QUIEngine.dialogQueue.collectAsState()

    // 1. 全局 Loading 遮罩
    AnimatedVisibility(
        visible = loadingState.isShowing,
        enter = fadeIn(tween(250)),
        exit = fadeOut(tween(250))
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.4f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) {
                    if (loadingState.cancelable) QUIEngine.hideLoading()
                },
            contentAlignment = Alignment.Center
        ) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 12.dp
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 32.dp, vertical = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    if (loadingState.progress == null) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(36.dp),
                            strokeWidth = 3.dp,
                            color = MaterialTheme.colorScheme.primary
                        )
                    } else {
                        CircularProgressIndicator(
                            progress = { loadingState.progress!! },
                            modifier = Modifier.size(36.dp),
                            strokeWidth = 3.dp,
                            color = MaterialTheme.colorScheme.primary,
                            trackColor = MaterialTheme.colorScheme.surfaceVariant
                        )
                    }
                    Spacer(Modifier.height(16.dp))
                    Text(
                        text = loadingState.message,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }

    // 2. 渲染队列中的弹窗
    dialogQueue.forEach { dialogData ->
        key(dialogData.id) {
            AnimatedDialogContainer(dialogData)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AnimatedDialogContainer(data: QUIEngine.DialogData) {
    var visible by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) { visible = true }

    fun dismiss() {
        visible = false
        scope.launch {
            delay(250) // 等待退出动画完成
            QUIEngine.dismissDialog(data.id)
        }
    }

    // 区分居中 Dialog 和 底部 Sheet 的不同动画
    val isBottomType = data is QUIEngine.DialogData.ActionSheet

    AnimatedVisibility(
        visible = visible,
        enter = if (isBottomType) {
            slideInVertically(initialOffsetY = { it }, animationSpec = spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMedium)) + fadeIn()
        } else {
            scaleIn(initialScale = 0.85f, animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium)) + fadeIn(tween(200))
        },
        exit = if (isBottomType) {
            slideOutVertically(targetOffsetY = { it }, animationSpec = tween(200)) + fadeOut()
        } else {
            scaleOut(targetScale = 0.9f) + fadeOut(tween(150))
        }
    ) {
        when (data) {
            is QUIEngine.DialogData.Alert -> {
                AlertDialog(
                    onDismissRequest = { data.onCancel?.invoke(); dismiss() },
                    shape = RoundedCornerShape(24.dp),
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    title = { Text(data.title, fontWeight = FontWeight.Bold, fontSize = 19.sp) },
                    text = { Text(data.message, color = MaterialTheme.colorScheme.onSurfaceVariant) },
                    confirmButton = {
                        Button(
                            onClick = { data.onConfirm(); dismiss() },
                            colors = if (data.isDestructive) ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error) else ButtonDefaults.buttonColors()
                        ) { Text(data.confirmText, fontWeight = FontWeight.Bold) }
                    },
                    dismissButton = {
                        if (data.cancelText != null) {
                            TextButton(onClick = { data.onCancel?.invoke(); dismiss() }) {
                                Text(data.cancelText, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                )
            }

            is QUIEngine.DialogData.Input -> {
                var inputText by remember { mutableStateOf(data.initialValue) }
                AlertDialog(
                    onDismissRequest = { data.onCancel?.invoke(); dismiss() },
                    shape = RoundedCornerShape(24.dp),
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    title = { Text(data.title, fontWeight = FontWeight.Bold, fontSize = 19.sp) },
                    text = {
                        OutlinedTextField(
                            value = inputText,
                            onValueChange = { inputText = it },
                            placeholder = { Text(data.hint) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp)
                        )
                    },
                    confirmButton = {
                        Button(
                            onClick = { data.onConfirm(inputText); dismiss() },
                            enabled = inputText.isNotBlank()
                        ) { Text(data.confirmText, fontWeight = FontWeight.Bold) }
                    },
                    dismissButton = {
                        TextButton(onClick = { data.onCancel?.invoke(); dismiss() }) {
                            Text(data.cancelText, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                )
            }

            is QUIEngine.DialogData.SingleChoice -> {
                var selectedIdx by remember { mutableIntStateOf(data.selectedIndex) }
                AlertDialog(
                    onDismissRequest = { dismiss() },
                    shape = RoundedCornerShape(24.dp),
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    title = { Text(data.title, fontWeight = FontWeight.Bold, fontSize = 19.sp) },
                    text = {
                        LazyColumn(modifier = Modifier.fillMaxWidth()) {
                            itemsIndexed(data.options) { index, option ->
                                val isSelected = index == selectedIdx
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(if (isSelected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
                                        .clickable { selectedIdx = index }
                                        .padding(vertical = 12.dp, horizontal = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    RadioButton(selected = isSelected, onClick = null)
                                    Spacer(Modifier.width(12.dp))
                                    Text(
                                        text = option,
                                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                    )
                                }
                            }
                        }
                    },
                    confirmButton = {
                        Button(onClick = { data.onConfirm(selectedIdx); dismiss() }) {
                            Text(data.confirmText, fontWeight = FontWeight.Bold)
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { dismiss() }) {
                            Text(data.cancelText, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                )
            }

            is QUIEngine.DialogData.ActionSheet -> {
                // 使用 Dialog 模拟原生的底部菜单，确保高度自定义且不与焦点打架
                Dialog(
                    onDismissRequest = { dismiss() },
                    properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
                ) {
                    Box(modifier = Modifier.fillMaxSize().clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { dismiss() }) {
                        Surface(
                            modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().clickable(enabled = false) {},
                            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            tonalElevation = 6.dp
                        ) {
                            Column(modifier = Modifier.navigationBarsPadding().padding(bottom = 16.dp)) {
                                if (data.title != null) {
                                    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(data.title, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurface)
                                        if (data.subtitle != null) {
                                            Spacer(Modifier.height(4.dp))
                                            Text(data.subtitle, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                                }

                                data.actions.forEach { action ->
                                    val contentColor = if (action.isDestructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { action.onClick(); dismiss() }
                                            .padding(vertical = 18.dp, horizontal = 24.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center
                                    ) {
                                        if (action.icon != null) {
                                            Icon(action.icon, contentDescription = null, tint = contentColor, modifier = Modifier.size(20.dp))
                                            Spacer(Modifier.width(12.dp))
                                        }
                                        Text(action.title, color = contentColor, fontSize = 17.sp, fontWeight = FontWeight.Medium, textAlign = TextAlign.Center)
                                    }
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                                }

                                // 底部取消按钮，加粗居中
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { dismiss() }
                                        .padding(vertical = 18.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(data.cancelText, fontWeight = FontWeight.Bold, fontSize = 17.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}