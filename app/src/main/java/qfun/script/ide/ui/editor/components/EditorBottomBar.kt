package qfun.script.ide.ui.editor.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import qfun.script.ide.core.manager.PreferenceManager
import qfun.script.ide.ui.editor.viewmodel.EditorViewModel

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EditorBottomBar(
    viewModel: EditorViewModel,
    isDark: Boolean
) {
    val symbols = viewModel.editorConfig.customSymbols
        .split(",").map { it.trim() }.filter { it.isNotEmpty() }

    val context = LocalContext.current
    val prefManager = remember { PreferenceManager(context) }

    val barBgColor = remember(isDark, viewModel.editorConfig.themeVersion) {
        val hex = prefManager.getHighlightColor("background", isDark, if (isDark) "#141414" else "#FAFAFA")
        try { Color(android.graphics.Color.parseColor(hex)) } catch (e: Exception) {
            if (isDark) Color(0xFF141414) else Color(0xFFFAFAFA)
        }
    }

    val btnTextColor = if (isDark) Color(0xFFD4D4D4) else Color(0xFF333333)
    val dividerColor  = if (isDark) Color(0xFF2B2B2B) else Color(0xFFE0E0E0)

    var isExpanded by remember { mutableStateOf(false) }

    // 展开/收起箭头旋转动画
    val arrowRotation by animateFloatAsState(
        targetValue = if (isExpanded) 0f else 180f,
        animationSpec = tween(durationMillis = 250, easing = FastOutSlowInEasing),
        label = "arrowRotation"
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(barBgColor)
            .animateContentSize(animationSpec = spring(stiffness = Spring.StiffnessMediumLow))
    ) {
        HorizontalDivider(thickness = 0.5.dp, color = dividerColor)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 2.dp),
            verticalAlignment = if (isExpanded) Alignment.Top else Alignment.CenterVertically
        ) {
            FlowRow(
                modifier = Modifier.weight(1f).padding(top = 2.dp),
                maxLines = if (isExpanded) 100 else 1,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                symbols.forEach { symbol ->
                    AnimatedSymbolButton(symbol, btnTextColor) {
                        viewModel.insertSymbol(symbol)
                    }
                }
            }

            IconButton(
                onClick = { isExpanded = !isExpanded },
                modifier = Modifier
                    .size(40.dp)
                    .align(if (isExpanded) Alignment.Bottom else Alignment.CenterVertically)
            ) {
                Icon(
                    imageVector = if (isExpanded) Icons.Default.KeyboardArrowDown else Icons.Default.KeyboardArrowUp,
                    contentDescription = "切换全部符号",
                    tint = btnTextColor,
                    modifier = Modifier.graphicsLayer { rotationZ = arrowRotation }
                )
            }
        }
    }
}

// 每个符号按钮带按压缩放 + 颜色反馈动画
@Composable
private fun AnimatedSymbolButton(symbol: String, textColor: Color, onClick: () -> Unit) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.80f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessHigh
        ),
        label = "symbolScale"
    )
    val bgAlpha by animateFloatAsState(
        targetValue = if (isPressed) 0.18f else 0f,
        animationSpec = tween(80),
        label = "symbolBg"
    )
    val animatedTextColor by animateColorAsState(
        targetValue = if (isPressed) textColor.copy(alpha = 0.6f) else textColor,
        animationSpec = tween(80),
        label = "symbolTextColor"
    )

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .scale(scale)
            .clip(RoundedCornerShape(6.dp))
            .background(textColor.copy(alpha = bgAlpha))
            .then(
                Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
            )
    ) {
        // Use clickable with custom interactionSource for press tracking
        Surface(
            onClick = onClick,
            color = Color.Transparent,
            interactionSource = interactionSource,
            modifier = Modifier.matchParentSize()
        ) {}
        Text(
            text = symbol,
            fontSize = 16.sp,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Medium,
            letterSpacing = 0.sp,
            color = animatedTextColor
        )
    }
}
