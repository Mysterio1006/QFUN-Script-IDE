package qfun.script.ide.core.repository

import com.google.gson.Gson
import com.google.gson.JsonParser
import qfun.script.ide.core.model.AIConfig
import qfun.script.ide.core.model.AIChatMessage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit

class AIRepository {
    // 标准会话客户端（120s）
    private val client = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    // Agent 专用客户端（240s，适配大型代码生成任务）
    private val agentClient = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(240, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    private val gson = Gson()
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    /** 发送消息，出错时返回错误字符串（适合聊天场景） */
    suspend fun sendMessage(
        messages: List<AIChatMessage>,
        config: AIConfig,
        systemPrompt: String? = null
    ): String = withContext(Dispatchers.IO) {
        try {
            sendMessageInternal(messages, config, systemPrompt, useAgentClient = false)
        } catch (e: Exception) {
            e.printStackTrace()
            "请求失败: ${e.message}"
        }
    }

    /** 发送消息，出错时直接抛出异常（适合 Agent 工作流，调用方需显式处理） */
    suspend fun sendMessageOrThrow(
        messages: List<AIChatMessage>,
        config: AIConfig,
        systemPrompt: String? = null
    ): String = withContext(Dispatchers.IO) {
        sendMessageInternal(messages, config, systemPrompt, useAgentClient = true)
    }

    private fun sendMessageInternal(
        messages: List<AIChatMessage>,
        config: AIConfig,
        systemPrompt: String?,
        useAgentClient: Boolean
    ): String {
        val url = config.baseUrl.ifBlank { throw Exception("API 地址不能为空，请前往设置配置") }
        if (config.apiKey.isBlank()) throw Exception("API Key 不能为空，请前往设置配置")

        val apiMessages = mutableListOf<Map<String, String>>()
        val finalSystemPrompt = systemPrompt ?: config.getActivePersona().prompt
        if (finalSystemPrompt.isNotBlank()) {
            apiMessages.add(mapOf("role" to "system", "content" to finalSystemPrompt))
        }
        messages.forEach {
            val role = if (it.role == "model") "assistant" else it.role
            apiMessages.add(mapOf("role" to role, "content" to it.content))
        }

        val bodyMap = mutableMapOf<String, Any>(
            "model" to config.modelName,
            "messages" to apiMessages,
            "temperature" to config.temperature,
            "top_p" to config.topP
        )
        if (config.maxTokens > 0) bodyMap["max_tokens"] = config.maxTokens

        val request = Request.Builder()
            .url(url)
            .addHeader("Authorization", "Bearer ${config.apiKey}")
            .addHeader("Content-Type", "application/json")
            .post(gson.toJson(bodyMap).toRequestBody(jsonMediaType))
            .build()

        val httpClient = if (useAgentClient) agentClient else client
val response = httpClient.newCall(request).execute()
return try {
    val respBody = response.body?.string() ?: ""
    if (!response.isSuccessful) {
        val hint = when (response.code) {
            401 -> "API Key 无效或已过期"
            429 -> "请求过于频繁，请稍后重试"
            503 -> "服务暂时不可用，请稍后重试"
            else -> "HTTP ${response.code}"
        }
        throw Exception("$hint: $respBody")
    }
    try {
        val json = JsonParser.parseString(respBody).asJsonObject
        json.getAsJsonArray("choices")
            .get(0).asJsonObject
            .getAsJsonObject("message")
            .get("content").asString
    } catch (e: Exception) {
        throw Exception("响应解析失败: $respBody")
    }
} finally {
    response.close()
        }
    }
}