package qfun.script.ide.core.engine

import androidx.compose.ui.graphics.vector.ImageVector
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.UUID

/**
 * 全局 UI 引擎门面
 * 用于在任意地方无状态地触发全局复杂的 UI 组件
 */
object QUIEngine {

    // ====================================================================
    // 1. 全局 Loading 状态 (支持进度条)
    // ====================================================================
    private val _loadingState = MutableStateFlow(LoadingData())
    val loadingState = _loadingState.asStateFlow()

    data class LoadingData(
        val isShowing: Boolean = false,
        val message: String = "",
        val progress: Float? = null, // null 表示无限圈圈，0.0~1.0 表示进度条
        val cancelable: Boolean = false
    )

    /** 显示全局 Loading */
    fun showLoading(message: String = "请稍候...", cancelable: Boolean = false) {
        _loadingState.update { it.copy(isShowing = true, message = message, progress = null, cancelable = cancelable) }
    }

    /** 显示带进度的全局 Loading */
    fun showProgressLoading(message: String = "处理中...", progress: Float = 0f, cancelable: Boolean = false) {
        _loadingState.update { it.copy(isShowing = true, message = message, progress = progress.coerceIn(0f, 1f), cancelable = cancelable) }
    }

    /** 更新 Loading 进度和文本 */
    fun updateLoading(message: String? = null, progress: Float? = null) {
        _loadingState.update { current ->
            current.copy(
                message = message ?: current.message,
                progress = progress?.coerceIn(0f, 1f) ?: current.progress
            )
        }
    }

    /** 隐藏全局 Loading */
    fun hideLoading() {
        _loadingState.update { it.copy(isShowing = false) }
    }

    // ====================================================================
    // 2. 全局复杂 Dialog/Sheet 状态队列
    // ====================================================================
    private val _dialogQueue = MutableStateFlow<List<DialogData>>(emptyList())
    val dialogQueue = _dialogQueue.asStateFlow()

    data class ActionItem(
        val title: String,
        val icon: ImageVector? = null,
        val isDestructive: Boolean = false, // 是否为危险操作（红色高亮）
        val onClick: () -> Unit
    )

    sealed interface DialogData {
        val id: String

        data class Alert(
            override val id: String = UUID.randomUUID().toString(),
            val title: String,
            val message: String,
            val confirmText: String = "确定",
            val cancelText: String? = "取消",
            val isDestructive: Boolean = false,
            val onConfirm: () -> Unit,
            val onCancel: (() -> Unit)? = null
        ) : DialogData

        data class Input(
            override val id: String = UUID.randomUUID().toString(),
            val title: String,
            val hint: String = "请输入...",
            val initialValue: String = "",
            val confirmText: String = "确定",
            val cancelText: String = "取消",
            val onConfirm: (String) -> Unit,
            val onCancel: (() -> Unit)? = null
        ) : DialogData

        data class ActionSheet(
            override val id: String = UUID.randomUUID().toString(),
            val title: String? = null,
            val subtitle: String? = null,
            val actions: List<ActionItem>,
            val cancelText: String = "取消"
        ) : DialogData

        data class SingleChoice(
            override val id: String = UUID.randomUUID().toString(),
            val title: String,
            val options: List<String>,
            val selectedIndex: Int = 0,
            val confirmText: String = "确定",
            val cancelText: String = "取消",
            val onConfirm: (Int) -> Unit
        ) : DialogData
    }

    /** 弹出标准确认/警告对话框 */
    fun showAlert(
        title: String,
        message: String,
        confirmText: String = "确定",
        cancelText: String? = "取消",
        isDestructive: Boolean = false,
        onCancel: (() -> Unit)? = null,
        onConfirm: () -> Unit
    ) {
        _dialogQueue.update { it + DialogData.Alert(title = title, message = message, confirmText = confirmText, cancelText = cancelText, isDestructive = isDestructive, onConfirm = onConfirm, onCancel = onCancel) }
    }

    /** 弹出单行文本输入对话框 */
    fun showInput(
        title: String,
        hint: String = "请输入内容",
        initialValue: String = "",
        confirmText: String = "确定",
        cancelText: String = "取消",
        onCancel: (() -> Unit)? = null,
        onConfirm: (String) -> Unit
    ) {
        _dialogQueue.update { it + DialogData.Input(title = title, hint = hint, initialValue = initialValue, confirmText = confirmText, cancelText = cancelText, onConfirm = onConfirm, onCancel = onCancel) }
    }

    /** 弹出底部操作菜单 (Action Sheet) */
    fun showActionSheet(
        title: String? = null,
        subtitle: String? = null,
        cancelText: String = "取消",
        actions: List<ActionItem>
    ) {
        _dialogQueue.update { it + DialogData.ActionSheet(title = title, subtitle = subtitle, actions = actions, cancelText = cancelText) }
    }

    /** 弹出单选列表对话框 */
    fun showSingleChoice(
        title: String,
        options: List<String>,
        selectedIndex: Int = 0,
        confirmText: String = "确定",
        cancelText: String = "取消",
        onConfirm: (Int) -> Unit
    ) {
        _dialogQueue.update { it + DialogData.SingleChoice(title = title, options = options, selectedIndex = selectedIndex, confirmText = confirmText, cancelText = cancelText, onConfirm = onConfirm) }
    }

    internal fun dismissDialog(id: String) {
        _dialogQueue.update { list -> list.filterNot { it.id == id } }
    }
}