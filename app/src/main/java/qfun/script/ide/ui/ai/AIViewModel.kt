package qfun.script.ide.ui.ai

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import qfun.script.ide.core.manager.PreferenceManager
import qfun.script.ide.core.model.AIChatMessage
import qfun.script.ide.core.model.AIChatSession
import qfun.script.ide.core.model.AIConfig
import qfun.script.ide.core.repository.AIRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.InputStreamReader
import java.util.UUID

class AIViewModel(
    private val preferenceManager: PreferenceManager
) : ViewModel() {

    private val repository = AIRepository()

    private val _config = MutableStateFlow(AIConfig())
    val config = _config.asStateFlow()

    private val _messages = MutableStateFlow<List<AIChatMessage>>(emptyList())
    val messages = _messages.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading = _isLoading.asStateFlow()

    private val _isAgentMode = MutableStateFlow(false)
    val isAgentMode = _isAgentMode.asStateFlow()

    private val _attachments = MutableStateFlow<List<Uri>>(emptyList())
    val attachments = _attachments.asStateFlow()

    private val _sessions = MutableStateFlow<List<AIChatSession>>(emptyList())
    val sessions = _sessions.asStateFlow()

    private var currentSessionId: String = UUID.randomUUID().toString()
    private var currentContext: String = ""

    init {
        loadConfig()
        loadSessions()
    }

    fun loadConfig() { _config.update { preferenceManager.getAIConfig() } }

    private fun loadSessions() {
        val loaded = preferenceManager.getAIChatSessions()
        _sessions.update { loaded }
        if (loaded.isNotEmpty()) {
            val last = loaded.first()
            currentSessionId = last.id
            _messages.update { last.messages }
        }
    }

    private fun saveCurrentSession() {
        if (_messages.value.isEmpty()) return
        val title = _messages.value.firstOrNull { it.role == "user" }?.content?.take(20) ?: "新对话"
        val newSession = AIChatSession(
            id = currentSessionId,
            title = title,
            timestamp = System.currentTimeMillis(),
            messages = _messages.value
        )
        val currentList = _sessions.value.toMutableList()
        val idx = currentList.indexOfFirst { it.id == currentSessionId }
        if (idx != -1) currentList[idx] = newSession else currentList.add(0, newSession)
        val trimmed = if (currentList.size > 50) currentList.take(50) else currentList
        _sessions.update { trimmed }
        preferenceManager.saveAIChatSessions(trimmed)
    }

    fun createNewSession() {
        currentSessionId = UUID.randomUUID().toString()
        _messages.update { emptyList() }
        _attachments.update { emptyList() }
        // 保留 currentContext：新建对话时编辑器仍停留在同一文件
    }

    fun switchSession(id: String) {
        val target = _sessions.value.find { it.id == id } ?: return
        currentSessionId = target.id
        _messages.update { target.messages }
        _attachments.update { emptyList() }
    }

    fun deleteSession(id: String) {
        val newList = _sessions.value.filter { it.id != id }
        _sessions.update { newList }
        preferenceManager.saveAIChatSessions(newList)
        if (id == currentSessionId) createNewSession()
    }

    fun toggleAgentMode() { _isAgentMode.value = !_isAgentMode.value }
    fun addAttachments(uris: List<Uri>) { _attachments.update { it + uris } }
    fun removeAttachment(uri: Uri) { _attachments.update { it - uri } }

    fun initConversation(contextStr: String, @Suppress("UNUSED_PARAMETER") fileName: String) {
        if (contextStr.isNotBlank()) currentContext = contextStr
    }

    fun sendMessage(context: Context, text: String, onApplyCode: ((String) -> Unit)? = null) {
        if (text.isBlank() || _isLoading.value) return

        _messages.update { it + AIChatMessage("user", text) }
        _isLoading.value = true

        viewModelScope.launch {
            try {
                val attachmentsText = StringBuilder()
                withContext(Dispatchers.IO) {
                    _attachments.value.forEach { uri ->
                        try {
                            context.contentResolver.openInputStream(uri)?.use { stream ->
                                attachmentsText.append("\n【附加文件：${uri.path?.substringAfterLast("/")}】\n")
                                attachmentsText.append(InputStreamReader(stream).readText())
                                attachmentsText.append("\n")
                            }
                        } catch (_: Exception) {}
                    }
                }

                val history = _messages.value.takeLast(_config.value.historyLimit * 2)
                val messagesToSend = history.toMutableList()

                if (messagesToSend.isNotEmpty()) {
                    var modifiedText = text
                    if (attachmentsText.isNotEmpty()) {
                        modifiedText += "\n\n【用户提供的附件参考】\n$attachmentsText"
                    }
                    if (_isAgentMode.value) {
                        modifiedText += "\n\n【Agent 自动工作流指令】\n你处于 Agent 模式。" +
                            "请直接输出修改后的完整代码，必须用 ```java 和 ``` 包裹。" +
                            "代码块之外，用中文简短说明改动（不超过3条）。禁止输出确认语。"
                    }
                    messagesToSend[messagesToSend.lastIndex] = messagesToSend.last().copy(content = modifiedText)
                }

                val activePersona = _config.value.getActivePersona()
                val combinedSystemPrompt = if (currentContext.isNotBlank()) {
                    "${activePersona.prompt}\n\n====================\n" +
                        "【IDE 当前代码上下文（你必须以此为基础回答）】\n$currentContext\n===================="
                } else {
                    activePersona.prompt
                }

                val rawResponse = repository.sendMessage(messagesToSend, _config.value, combinedSystemPrompt)

                var displayResponse = rawResponse
                if (_isAgentMode.value && !rawResponse.startsWith("请求失败")) {
                    val match = Regex("""```(?:java|bsh|kotlin)?\s*([\s\S]*?)```""").find(rawResponse)
                    val extracted = match?.groups?.get(1)?.value?.trim()
                    if (!extracted.isNullOrBlank() && extracted.length > 10) {
                        withContext(Dispatchers.Main) { onApplyCode?.invoke(extracted) }
                        displayResponse = rawResponse.replace(match.value, "\n\n✅ **代码已自动写入编辑器**\n")
                    }
                }

                _messages.update { it + AIChatMessage("model", displayResponse) }
                _attachments.update { emptyList() }
                saveCurrentSession()
            } catch (e: Exception) {
                _messages.update { it + AIChatMessage("model", "❌ 请求失败: ${e.message}", true) }
            } finally {
                _isLoading.value = false
            }
        }
    }
}

class AIViewModelFactory(private val preferenceManager: PreferenceManager) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(AIViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return AIViewModel(preferenceManager) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
