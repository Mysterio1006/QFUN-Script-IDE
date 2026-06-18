package qfun.script.ide.ui.projects.components

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.automirrored.outlined.Input
import androidx.compose.material.icons.outlined.Favorite
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Output
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

data class MenuItemInfo(
    val title: String,
    val icon: ImageVector,
    val tint: Color? = null,
    val onClick: () -> Unit
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MoreBottomMenu(
    onImport: () -> Unit,
    onExport: () -> Unit,
    onChangelog: () -> Unit,
    onCredits: () -> Unit,
    onContact: () -> Unit,
    onSponsor: () -> Unit
) {
    val defaultTint = MaterialTheme.colorScheme.onSurface
    val primaryTint = MaterialTheme.colorScheme.primary

    val allItems = remember(defaultTint, primaryTint) {
        listOf(
            MenuItemInfo("导入", Icons.AutoMirrored.Outlined.Input, defaultTint, onImport),
            MenuItemInfo("导出", Icons.Outlined.Output, defaultTint, onExport),
            MenuItemInfo("日志", Icons.Outlined.History, defaultTint, onChangelog),
            MenuItemInfo("鸣谢", Icons.Outlined.Group, defaultTint, onCredits),
            MenuItemInfo("联系", Icons.AutoMirrored.Outlined.Chat, defaultTint, onContact),
            MenuItemInfo("赞助", Icons.Outlined.Favorite, primaryTint, onSponsor)
        )
    }

    val pages = allItems.chunked(6)
    val pagerState = rememberPagerState(pageCount = { pages.size })

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp)
            .padding(top = 32.dp, bottom = 16.dp)
    ) {
        Text(
            text = "更多功能",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.ExtraBold,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = "项目管理与高级支持",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.outline,
            modifier = Modifier.padding(top = 4.dp, bottom = 16.dp)
        )

        HorizontalPager(
            state = pagerState,
            modifier = Modifier.weight(1f).fillMaxWidth()
        ) { pageIndex ->
            val pageItems = pages[pageIndex]
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // 第一行 (前3个)
                Row(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    for (i in 0..2) {
                        if (i < pageItems.size) {
                            val item = pageItems[i]
                            MenuGridCard(
                                title = item.title,
                                icon = item.icon,
                                tint = item.tint ?: defaultTint,
                                modifier = Modifier.weight(1f).aspectRatio(1f),
                                onClick = item.onClick
                            )
                        } else {
                            Spacer(modifier = Modifier.weight(1f).aspectRatio(1f))
                        }
                    }
                }
                
                // 第二行 (后3个)
                Row(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    for (i in 3..5) {
                        if (i < pageItems.size) {
                            val item = pageItems[i]
                            MenuGridCard(
                                title = item.title,
                                icon = item.icon,
                                tint = item.tint ?: defaultTint,
                                modifier = Modifier.weight(1f).aspectRatio(1f),
                                onClick = item.onClick
                            )
                        } else {
                            Spacer(modifier = Modifier.weight(1f).aspectRatio(1f))
                        }
                    }
                }
            }
        }

        // 分页指示器
        if (pages.size > 1) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 16.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                repeat(pages.size) { iteration ->
                    val color = if (pagerState.currentPage == iteration) 
                        MaterialTheme.colorScheme.primary 
                    else 
                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.3f)
                    
                    val width = if (pagerState.currentPage == iteration) 16.dp else 6.dp
                    
                    Box(
                        modifier = Modifier
                            .padding(horizontal = 3.dp)
                            .clip(CircleShape)
                            .background(color)
                            .height(6.dp)
                            .animateContentSize()
                            .width(width)
                    )
                }
            }
        }
    }
}

@Composable
fun MenuGridCard(
    title: String, 
    icon: ImageVector, 
    tint: Color, 
    modifier: Modifier = Modifier, 
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(icon, contentDescription = title, modifier = Modifier.size(28.dp), tint = tint)
            Spacer(modifier = Modifier.height(10.dp))
            Text(title, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = tint)
        }
    }
}