package qfun.script.ide.core.engine

import android.util.Base64
import java.security.MessageDigest
import java.util.UUID

/**
 * 文本与加密处理引擎
 */
object QTextEngine {
    
    /**
     * 生成去划线的 UUID
     */
    fun generateUUID(): String = UUID.randomUUID().toString().replace("-", "")

    /**
     * 获取字符串的 MD5
     */
    fun md5(input: String): String {
        return try {
            val digest = MessageDigest.getInstance("MD5")
            val bytes = digest.digest(input.toByteArray(Charsets.UTF_8))
            bytes.joinToString("") { "%02x".format(it) }
        } catch (e: Exception) {
            input.hashCode().toString() // 极端降级
        }
    }

    /**
     * Base64 编码
     */
    fun base64Encode(input: String): String {
        return Base64.encodeToString(input.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
    }

    /**
     * Base64 解码
     */
    fun base64Decode(input: String): String {
        return try {
            String(Base64.decode(input, Base64.DEFAULT), Charsets.UTF_8)
        } catch (e: Exception) {
            ""
        }
    }

    /**
     * 从文本中提取所有匹配的正则组
     */
    fun extractAll(regex: Regex, text: String, groupIndex: Int = 1): List<String> {
        return regex.findAll(text).mapNotNull {
            if (it.groups.size > groupIndex) it.groups[groupIndex]?.value else null
        }.toList()
    }

    /**
     * 限制字符串最大长度，超出部分用省略号代替
     */
    fun ellipsize(text: String, maxLength: Int): String {
        return if (text.length > maxLength) "${text.take(maxLength)}..." else text
    }
}