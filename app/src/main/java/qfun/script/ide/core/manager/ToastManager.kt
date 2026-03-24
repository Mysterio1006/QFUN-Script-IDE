package qfun.script.ide.core.manager

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.UUID

data class ToastMessage(
    val id: String = UUID.randomUUID().toString(),
    val message: String,
    val duration: Long = 2000L 
)

object ToastManager {
    private val _messages = MutableStateFlow<List<ToastMessage>>(emptyList())
    val messages = _messages.asStateFlow()

    fun show(message: String, duration: Long = 2000L) {
        val toast = ToastMessage(message = message, duration = duration)
        _messages.update { it + toast }
    }

    fun dismiss(id: String) {
        _messages.update { list -> list.filter { it.id != id } }
    }
}

@Composable
fun AppToastOverlay() {
    val messages by ToastManager.messages.collectAsState()
    
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(bottom = 120.dp), 
        contentAlignment = Alignment.BottomCenter
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Top 
        ) {
            messages.forEach { msg ->
                key(msg.id) {
                    ToastItem(msg)
                }
            }
        }
    }
}

@Composable
fun ToastItem(toast: ToastMessage) {
    var isVisible by remember { mutableStateOf(false) }

    LaunchedEffect(toast.id) {
        isVisible = true
        delay(toast.duration)
        isVisible = false
        delay(300) 
        ToastManager.dismiss(toast.id)
    }

    AnimatedVisibility(
        visible = isVisible,
        enter = slideInVertically(
            animationSpec = spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMediumLow),
            initialOffsetY = { it }
        ) + scaleIn(
            animationSpec = spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMediumLow),
            initialScale = 0.8f
        ),
        exit = slideOutVertically(
            animationSpec = tween(250, easing = FastOutLinearInEasing),
            targetOffsetY = { it }
        ) + scaleOut(
            animationSpec = tween(250, easing = FastOutLinearInEasing),
            targetScale = 0.8f
        )
    ) {
        Box(modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp)) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 8.dp,
                tonalElevation = 2.dp
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 32.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = toast.message,
                        style = MaterialTheme.typography.bodyLarge, 
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Medium,
                        fontSize = 15.sp
                    )
                }
            }
        }
    }
}