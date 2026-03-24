package qfun.script.ide.core.model

import java.util.UUID

data class AIPersona(
    val id: String = UUID.randomUUID().toString(),
    val name: String = "未命名方案",
    val prompt: String = ""
)

data class AIChatMessage(
    val role: String,
    val content: String,
    val isError: Boolean = false,
    val id: String = java.util.UUID.randomUUID().toString()
)

data class AIChatSession(
    val id: String = UUID.randomUUID().toString(),
    val title: String = "新对话",
    val timestamp: Long = System.currentTimeMillis(),
    val messages: List<AIChatMessage> = emptyList()
)

data class AIConfig(
    val apiKey: String = "",
    val baseUrl: String = "https://api.deepseek.com/v1/chat/completions", 
    val modelName: String = "deepseek-chat", 
    val maxTokens: Int = 8192,
    val temperature: Float = 0.7f,
    val topP: Float = 1.0f,
    val historyLimit: Int = 10,
    val ignoreFiles: String = "build, .gradle, .git",
    val personas: List<AIPersona> = emptyList(),
    val activePersonaId: String = ""
) {
    fun getActivePersona(): AIPersona {
        return personas.find { it.id == activePersonaId }
            ?: personas.firstOrNull()
            ?: AIPersona(
                id = "default", 
                name = "QFun 默认专家", 
                prompt = "你是一个专业的 Android 开发助手，精通 Java 及 Xposed 框架。请用专业且严谨的思路编写 QFun 脚本代码。"
            )
    }
}