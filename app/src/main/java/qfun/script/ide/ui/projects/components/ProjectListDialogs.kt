package qfun.script.ide.ui.projects.components

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.toBitmap
import qfun.script.ide.core.manager.ToastManager
import qfun.script.ide.ui.components.MarkdownViewer

@Composable
fun ContactDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = { Text("联系我们", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Card(
                    onClick = { onDismiss(); joinQQGroup(context, "1067198087") },
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("QFUN 交流群", modifier = Modifier.padding(16.dp), fontWeight = FontWeight.Medium)
                }
                Card(
                    onClick = { onDismiss(); joinQQGroup(context, "1091311972") },
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Qfun Script 交流群", modifier = Modifier.padding(16.dp), fontWeight = FontWeight.Medium)
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("关闭") } }
    )
}

@Composable
fun SponsorSelectionDialog(
    onDismiss: () -> Unit,
    onSelect: (Int) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = { Text("赞助支持", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Card(
                    onClick = { onDismiss(); onSelect(1) },
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("微信赞赏", modifier = Modifier.padding(16.dp), fontWeight = FontWeight.Medium)
                }
                Card(
                    onClick = { onDismiss(); onSelect(2) },
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("支付宝赞助", modifier = Modifier.padding(16.dp), fontWeight = FontWeight.Medium)
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("关闭") } }
    )
}

@Composable
fun ChangelogDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val markdownContent = remember { 
        try { 
            context.assets.open("changelog.md").bufferedReader().use { it.readText() } 
        } catch (e: Exception) { 
            "无法读取更新日志" 
        } 
    }
    AlertDialog(
        onDismissRequest = onDismiss, 
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh, 
        shape = RoundedCornerShape(28.dp),
        title = { Text("更新日志", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.headlineSmall) },
        text = { 
            Box(modifier = Modifier.fillMaxWidth().fillMaxHeight(0.6f)) { 
                MarkdownViewer(content = markdownContent, modifier = Modifier.fillMaxSize()) 
            } 
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("知道了", fontWeight = FontWeight.Bold) } }
    )
}

@Composable
fun ManualAccountDialog(
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var qqInput by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("手动添加账号", fontWeight = FontWeight.Bold) },
        text = {
            OutlinedTextField(
                value = qqInput,
                onValueChange = { qqInput = it.filter { char -> char.isDigit() } },
                label = { Text("请输入有效 QQ 号") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            Button(onClick = {
                if (qqInput.isNotBlank()) onConfirm(qqInput)
            }) { Text("确定") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消", color = MaterialTheme.colorScheme.outline) }
        },
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SponsorImageDialog(type: Int, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val isWechat = type == 1
    val title = if (isWechat) "微信赞赏" else "支付宝赞助"
    val resName = if (isWechat) "wechat_pay" else "alipay"
    val resId = remember { context.resources.getIdentifier(resName, "drawable", context.packageName) }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(
            modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.9f)).clickable { onDismiss() }, 
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(title, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                Text("长按二维码保存图片", color = Color.Gray, fontSize = 14.sp)
                Spacer(Modifier.height(32.dp))
                
                if (resId != 0) {
                    Image(
                        painter = painterResource(id = resId),
                        contentDescription = title,
                        modifier = Modifier
                            .fillMaxWidth(0.85f)
                            .aspectRatio(1f)
                            .clip(RoundedCornerShape(16.dp))
                            .combinedClickable(
                                onClick = {}, 
                                onLongClick = {
                                    saveImageToGallery(context, resId, "${resName}_qrcode.jpg")
                                }
                            )
                    )
                } else {
                    Box(
                        modifier = Modifier.fillMaxWidth(0.85f).aspectRatio(1f).background(Color.DarkGray, RoundedCornerShape(16.dp)), 
                        contentAlignment = Alignment.Center
                    ) {
                        Text("图片资源丢失", color = Color.White)
                    }
                }
            }
        }
    }
}

fun saveImageToGallery(context: Context, resId: Int, filename: String) {
    try {
        val bitmap = ContextCompat.getDrawable(context, resId)?.toBitmap() ?: return
        val resolver = context.contentResolver
        val contentValues = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, filename)
            put(MediaStore.MediaColumns.MIME_TYPE, "image/jpeg")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/QFun")
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
        }
        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        } else {
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        }
        val imageUri = resolver.insert(collection, contentValues)
        if (imageUri != null) {
            resolver.openOutputStream(imageUri).use { out ->
                if (out != null) {
                    bitmap.compress(Bitmap.CompressFormat.JPEG, 100, out)
                }
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                contentValues.clear()
                contentValues.put(MediaStore.MediaColumns.IS_PENDING, 0)
                resolver.update(imageUri, contentValues, null, null)
            }
            ToastManager.show("已保存到相册")
        } else {
            ToastManager.show("保存失败，请检查存储权限")
        }
    } catch (e: Exception) {
        ToastManager.show("保存失败: ${e.message}")
    }
}

fun joinQQGroup(context: Context, key: String) {
    val intent = Intent().apply {
        data = Uri.parse("mqqapi://card/show_pslcard?src_type=internal&version=1&uin=$key&card_type=group&source=qrcode")
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    try {
        context.startActivity(intent)
    } catch (e: Exception) {
        ToastManager.show("未安装QQ或无法启动")
    }
}