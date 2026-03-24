package qfun.script.ide.ui.components

import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.core.graphics.toColorInt
import qfun.script.ide.core.manager.PreferenceManager

@Composable
fun ColorPickerDialog(
    initialHex: String,
    defaultHex: String? = null,
    onDismiss: () -> Unit,
    onColorSelected: (String) -> Unit
) {
    val context = LocalContext.current
    val prefManager = remember { PreferenceManager(context) }
    
    var initColor = Color.White
    try { initColor = Color(initialHex.toColorInt()) } catch (e: Exception) {}
    
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(initColor.toArgb(), hsv)
    var hue by remember { mutableFloatStateOf(hsv[0]) }
    var saturation by remember { mutableFloatStateOf(hsv[1]) }
    var value by remember { mutableFloatStateOf(hsv[2]) }
    var alpha by remember { mutableFloatStateOf(initColor.alpha) }

    val currentColor = Color.hsv(hue, saturation, value, alpha)
    
    val currentHex = remember(currentColor) {
        val a = (currentColor.alpha * 255).toInt()
        val r = (currentColor.red * 255).toInt()
        val g = (currentColor.green * 255).toInt()
        val b = (currentColor.blue * 255).toInt()
        if (a < 255) String.format("#%02X%02X%02X%02X", a, r, g, b)
        else String.format("#%02X%02X%02X", r, g, b)
    }

    var hexInput by remember { mutableStateOf(currentHex) }
    var isTyping by remember { mutableStateOf(false) }

    LaunchedEffect(currentHex) {
        if (!isTyping) {
            hexInput = currentHex
        }
    }
    
    var recentColors by remember { mutableStateOf(prefManager.getRecentColors()) }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                
                Box(modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color.hsv(hue, 1f, 1f))
                    .pointerInput(Unit) {
                        detectDragGestures(
                            onDragStart = { isTyping = false }
                        ) { change, _ ->
                            change.consume()
                            saturation = (change.position.x / size.width).coerceIn(0f, 1f)
                            value = 1f - (change.position.y / size.height).coerceIn(0f, 1f)
                        }
                    }
                    .pointerInput(Unit) {
                        detectTapGestures { offset ->
                            isTyping = false
                            saturation = (offset.x / size.width).coerceIn(0f, 1f)
                            value = 1f - (offset.y / size.height).coerceIn(0f, 1f)
                        }
                    }
                ) {
                    Canvas(modifier = Modifier.matchParentSize()) {
                        drawRect(brush = Brush.horizontalGradient(listOf(Color.White, Color.Transparent)))
                        drawRect(brush = Brush.verticalGradient(listOf(Color.Transparent, Color.Black)))
                        
                        val cursorX = saturation * size.width
                        val cursorY = (1f - value) * size.height
                        drawCircle(color = Color.White, radius = 12f, center = Offset(cursorX, cursorY), style = Stroke(4f))
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Box(modifier = Modifier
                    .fillMaxWidth()
                    .height(20.dp)
                    .clip(CircleShape)
                    .pointerInput(Unit) {
                        detectDragGestures(onDragStart = { isTyping = false }) { change, _ ->
                            hue = (change.position.x / size.width * 360f).coerceIn(0f, 360f)
                        }
                    }
                    .pointerInput(Unit) {
                        detectTapGestures { offset ->
                            isTyping = false
                            hue = (offset.x / size.width * 360f).coerceIn(0f, 360f)
                        }
                    }
                ) {
                    Canvas(modifier = Modifier.matchParentSize()) {
                        val colors = listOf(Color.Red, Color.Yellow, Color.Green, Color.Cyan, Color.Blue, Color.Magenta, Color.Red)
                        drawRect(brush = Brush.horizontalGradient(colors))
                        val cursorX = (hue / 360f) * size.width
                        drawCircle(color = Color.White, radius = size.height/2f, center = Offset(cursorX, size.height/2f))
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Box(modifier = Modifier
                    .fillMaxWidth()
                    .height(20.dp)
                    .clip(CircleShape)
                    .pointerInput(Unit) {
                        detectDragGestures(onDragStart = { isTyping = false }) { change, _ ->
                            alpha = (change.position.x / size.width).coerceIn(0f, 1f)
                        }
                    }
                    .pointerInput(Unit) {
                        detectTapGestures { offset ->
                            isTyping = false
                            alpha = (offset.x / size.width).coerceIn(0f, 1f)
                        }
                    }
                ) {
                    Canvas(modifier = Modifier.matchParentSize()) {
                        val checkerSize = 20f
                        for (i in 0..(size.height / checkerSize).toInt()) {
                            for (j in 0..(size.width / checkerSize).toInt()) {
                                drawRect(
                                    color = if ((i + j) % 2 == 0) Color.LightGray else Color.White,
                                    topLeft = Offset(j * checkerSize, i * checkerSize),
                                    size = Size(checkerSize, checkerSize)
                                )
                            }
                        }
                        drawRect(brush = Brush.horizontalGradient(listOf(Color.Transparent, Color.hsv(hue, saturation, value))))
                        val cursorX = alpha * size.width
                        drawCircle(color = Color.Black, radius = size.height/2f, center = Offset(cursorX, size.height/2f))
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                // 输入框：白底黑框，可以直接修改十六进制数值
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = hexInput,
                        onValueChange = { newVal -> 
                            hexInput = newVal.uppercase()
                            isTyping = true
                            try {
                                val c = Color(android.graphics.Color.parseColor(if (!newVal.startsWith("#")) "#$newVal" else newVal))
                                val tmpHsv = FloatArray(3)
                                android.graphics.Color.colorToHSV(c.toArgb(), tmpHsv)
                                hue = tmpHsv[0]; saturation = tmpHsv[1]; value = tmpHsv[2]; alpha = c.alpha
                            } catch (e: Exception) {}
                        },
                        modifier = Modifier.weight(1f).height(50.dp),
                        singleLine = true,
                        textStyle = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 14.sp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = Color.White,
                            unfocusedContainerColor = Color.White,
                            focusedBorderColor = Color.Black,
                            unfocusedBorderColor = Color.Black,
                            focusedTextColor = Color.Black,
                            unfocusedTextColor = Color.Black
                        )
                    )
                    
                    Spacer(Modifier.width(8.dp))
                    
                    // 重置按钮（只有传入了defaultHex才会显示，也就是针对高亮自定义）
                    if (defaultHex != null) {
                        Button(
                            onClick = { 
                                prefManager.addRecentColor(currentHex)
                                onColorSelected(defaultHex) 
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                        ) { Text("重置") }
                    } else {
                        Row {
                            TextButton(onClick = onDismiss) { Text("取消", color = MaterialTheme.colorScheme.onSurfaceVariant) }
                            Button(onClick = { 
                                prefManager.addRecentColor(currentHex)
                                onColorSelected(currentHex) 
                            }) { Text("确定") }
                        }
                    }
                }

                // 统一把“确定”按钮放在下面（如果是重置模式，上面会占满空间）
                if (defaultHex != null) {
                    Row(modifier = Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = onDismiss) { Text("取消", color = MaterialTheme.colorScheme.onSurfaceVariant) }
                        Button(onClick = { 
                            prefManager.addRecentColor(currentHex)
                            onColorSelected(currentHex) 
                        }) { Text("确定") }
                    }
                }

                if (recentColors.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(16.dp))
                    Text("最近使用 (长按删除)", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(modifier = Modifier.height(8.dp))
                    
                    Column {
                        val chunked = recentColors.chunked(8)
                        chunked.forEach { rowColors ->
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                rowColors.forEach { hex ->
                                    Box(
                                        modifier = Modifier
                                            .size(32.dp)
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(try{ Color(hex.toColorInt()) } catch(e:Exception){Color.Gray})
                                            .combinedClickable(
                                                onClick = {
                                                    try {
                                                        isTyping = false
                                                        val c = Color(hex.toColorInt())
                                                        android.graphics.Color.colorToHSV(c.toArgb(), hsv)
                                                        hue = hsv[0]; saturation = hsv[1]; value = hsv[2]; alpha = c.alpha
                                                    } catch(e:Exception){}
                                                },
                                                onLongClick = {
                                                    prefManager.removeRecentColor(hex)
                                                    recentColors = prefManager.getRecentColors()
                                                }
                                            )
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                        }
                    }
                }
            }
        }
    }
}