package qfun.script.ide.ui.projects.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import qfun.script.ide.core.manager.PreferenceManager
import java.util.concurrent.TimeUnit

private val okHttpClient by lazy {
    OkHttpClient.Builder()
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(5, TimeUnit.SECONDS)
        .build()
}

private suspend fun fetchQqInfo(qq: String): Map<String, String> = withContext(Dispatchers.IO) {
    try {
        val request = Request.Builder()
            .url("https://uapis.cn/api/v1/social/qq/userinfo?qq=$qq")
            .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64)")
            .build()
        okHttpClient.newCall(request).execute().use { response ->
            if (response.isSuccessful) {
                val json = JSONObject(response.body?.string() ?: "{}")
                mapOf(
                    "nickname" to json.optString("nickname", qq),
                    "avatar_url" to json.optString("avatar_url", "http://q1.qlogo.cn/g?b=qq&nk=$qq&s=640"),
                    "long_nick" to json.optString("long_nick", "QQ 账号")
                )
            } else {
                mapOf("nickname" to qq, "avatar_url" to "http://q1.qlogo.cn/g?b=qq&nk=$qq&s=640", "long_nick" to "QQ 账号")
            }
        }
    } catch (e: Exception) {
        mapOf("nickname" to qq, "avatar_url" to "http://q1.qlogo.cn/g?b=qq&nk=$qq&s=640", "long_nick" to "QQ 账号")
    }
}

@Composable
fun AccountDrawerMenu(
    accounts: List<String>,
    selectedAccount: String?,
    onAccountSelect: (String) -> Unit,
    prefManager: PreferenceManager,
    onRetry: () -> Unit,
    onManualAdd: () -> Unit
) {
    val userInfoMap = remember { mutableStateMapOf<String, Map<String, String>>() }

    LaunchedEffect(accounts) {
        accounts.forEach { acc ->
            if (!userInfoMap.containsKey(acc)) {
                launch {
                    val cached = prefManager.getCachedQqInfo(acc)
                    if (cached != null) {
                        userInfoMap[acc] = cached
                    } else {
                        val info = fetchQqInfo(acc)
                        userInfoMap[acc] = info
                        prefManager.saveCachedQqInfo(acc, info)
                    }
                }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxHeight()
            .width(260.dp)
            .padding(top = 64.dp, bottom = 24.dp, start = 20.dp, end = 16.dp)
    ) {
        Text(
            text = "工作账号",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.ExtraBold,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = "管理和切换您的 QFun 运行环境",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.outline,
            modifier = Modifier.padding(top = 4.dp, bottom = 24.dp)
        )

        if (accounts.isEmpty()) {
            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(horizontal = 16.dp)) {
                    Icon(Icons.Outlined.ErrorOutline, null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(48.dp))
                    Spacer(Modifier.height(16.dp))
                    Text("未检测到有效账号", color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    Text("可能由于 QQ 未强行停止导致伴生服务未生效", 
                         color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(24.dp))
                    
                    Row {
                        OutlinedButton(onClick = onRetry, modifier = Modifier.weight(1f)) {
                            Text("重试", fontSize = 13.sp)
                        }
                        Spacer(Modifier.width(8.dp))
                        Button(onClick = onManualAdd, modifier = Modifier.weight(1f)) {
                            Text("手动", fontSize = 13.sp)
                        }
                    }
                }
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier.weight(1f)
            ) {
                items(accounts) { acc ->
                    val isSelected = acc == selectedAccount || (selectedAccount == null && acc == accounts.firstOrNull())
                    val info = userInfoMap[acc]
                    
                    val nickname = info?.get("nickname") ?: acc
                    val avatarUrl = info?.get("avatar_url") ?: "http://q1.qlogo.cn/g?b=qq&nk=$acc&s=640"
                    val desc = info?.get("long_nick")?.takeIf { it.isNotBlank() } ?: "QQ 账号"

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .background(if (isSelected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
                            .clickable { onAccountSelect(acc) }
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AsyncImage(
                            model = avatarUrl,
                            contentDescription = "QQ Avatar",
                            modifier = Modifier
                                .size(50.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                        )
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = nickname, 
                                fontWeight = FontWeight.Bold, 
                                fontSize = 16.sp,
                                color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = desc, 
                                fontSize = 12.sp, 
                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
            
            Button(
                onClick = onManualAdd,
                modifier = Modifier.fillMaxWidth().height(48.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh, 
                    contentColor = MaterialTheme.colorScheme.primary
                )
            ) {
                Icon(Icons.Default.Add, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("添加其他账号", fontWeight = FontWeight.Bold)
            }
        }
    }
}