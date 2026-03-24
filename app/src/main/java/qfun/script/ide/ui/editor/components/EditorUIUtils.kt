package qfun.script.ide.ui.editor.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp

// 保持兼容性，原来的组件保留，但内部调用新的 Icon
@Composable
fun AnimatedDrawerToggle(
    isOpen: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    IconButton(onClick = onClick, modifier = modifier) {
        AnimatedDrawerIcon(isOpen = isOpen)
    }
}

// 新增：纯图标组件，不包含 Button 交互，不会拦截点击事件
@Composable
fun AnimatedDrawerIcon(
    isOpen: Boolean,
    modifier: Modifier = Modifier,
    color: Color = LocalContentColor.current
) {
    val progress by animateFloatAsState(
        targetValue = if (isOpen) 1f else 0f,
        label = "DrawerToggleProgress",
        animationSpec = tween(durationMillis = 300)
    )

    Canvas(modifier = modifier.size(24.dp)) {
        val strokeWidth = 2.dp.toPx()
        val w = size.width
        val h = size.height
        
        val startY = h * 0.3f
        val endY = h * 0.7f
        val midY = h * 0.5f
        
        val p = progress
        
        // 绘制三条线，带圆角
        drawLine(color, Offset(w*0.2f, midY), Offset(w*0.8f, midY), strokeWidth, cap = StrokeCap.Round) 
        drawLine(color, Offset(w*0.2f, lerp(startY, midY, p)), Offset(w*0.8f, lerp(startY, endY, p)), strokeWidth, cap = StrokeCap.Round) 
        drawLine(color, Offset(w*0.2f, lerp(endY, midY, p)), Offset(w*0.8f, lerp(endY, startY, p)), strokeWidth, cap = StrokeCap.Round) 
    }
}