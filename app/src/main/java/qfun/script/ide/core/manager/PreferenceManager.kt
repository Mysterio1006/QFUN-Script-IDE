package qfun.script.ide.core.manager

import android.content.Context
import androidx.core.content.edit
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import org.json.JSONObject
import qfun.script.ide.core.model.AIChatSession
import qfun.script.ide.core.model.AIConfig
import qfun.script.ide.core.model.AIPersona
import qfun.script.ide.ui.editor.viewmodel.EditorConfig

class PreferenceManager(context: Context) {
    val prefs = context.getSharedPreferences("qfun_ide_editor_settings", Context.MODE_PRIVATE)

    // ─────────────────────────────────────────────────────────────
    // 编辑器配置
    // 默认 fontPath 统一为 "default"（系统字体），去除曾经的内置字体空字符串
    // ─────────────────────────────────────────────────────────────
    fun getEditorConfig(): EditorConfig {
        // 兼容迁移：旧版本保存了空字符串 "" 表示内置字体，现统一视为系统默认
        val rawFontPath = prefs.getString("editor_font_path", "default") ?: "default"
        val fontPath = if (rawFontPath.isEmpty()) "default" else rawFontPath
        return EditorConfig(
            fontSize = prefs.getFloat("editor_font_size", 14f),
            wordWrap = prefs.getBoolean("editor_word_wrap", false),
            codeCompletion = prefs.getBoolean("editor_code_completion", true),
            showInvisibles = prefs.getBoolean("editor_show_invisibles", false),
            showIndentLines = prefs.getBoolean("editor_show_indent_lines", true),
            fontPath = fontPath,
            customSymbols = prefs.getString("editor_custom_symbols",
                "Tab, {, }, (, ), ;, \", =, +, -, *, /, &&, ||, !") ?: "",
            themeVersion = prefs.getLong("theme_version", 0L)
        )
    }

    fun updateConfig(commit: Boolean = false, block: (android.content.SharedPreferences.Editor) -> Unit) {
        prefs.edit(commit = commit) { block(this) }
    }

    // ─────────────────────────────────────────────────────────────
    // QQ 帐号信息缓存
    // ─────────────────────────────────────────────────────────────
    fun getSelectedAccount(): String? = prefs.getString("selected_qq_account", null)
    fun setSelectedAccount(account: String) = prefs.edit { putString("selected_qq_account", account) }

    fun getCachedQqInfo(qq: String): Map<String, String>? {
        val jsonStr = prefs.getString("qq_info_$qq", null) ?: return null
        return try {
            val json = JSONObject(jsonStr)
            mapOf(
                "nickname" to json.optString("nickname", qq),
                "avatar_url" to json.optString("avatar_url", ""),
                "long_nick" to json.optString("long_nick", "")
            )
        } catch (e: Exception) { null }
    }

    fun saveCachedQqInfo(qq: String, info: Map<String, String>) {
        val json = JSONObject().apply { info.forEach { (k, v) -> put(k, v) } }
        prefs.edit(commit = true) { putString("qq_info_$qq", json.toString()) }
    }

    // ─────────────────────────────────────────────────────────────
    // 高亮颜色
    // ─────────────────────────────────────────────────────────────
    fun getHighlightColor(key: String, isDark: Boolean, defaultHex: String): String =
        prefs.getString("hl_${if (isDark) "dark" else "light"}_$key", defaultHex) ?: defaultHex

    fun setHighlightColor(key: String, isDark: Boolean, hex: String) =
        prefs.edit(commit = true) { putString("hl_${if (isDark) "dark" else "light"}_$key", hex) }

    // ─────────────────────────────────────────────────────────────
    // 重置（清除编辑器 / 高亮 / 主题相关 key，保留帐号等数据）
    // ─────────────────────────────────────────────────────────────
    fun resetSettings() {
        prefs.edit(commit = true) {
            prefs.all.keys
                .filter { it.startsWith("editor_") || it.startsWith("hl_") || it.startsWith("theme_") }
                .forEach { remove(it) }
        }
    }

    // ─────────────────────────────────────────────────────────────
    // 最近使用颜色
    // ─────────────────────────────────────────────────────────────
    fun getRecentColors(): List<String> {
        val str = prefs.getString("recent_colors", "") ?: ""
        return if (str.isEmpty()) emptyList() else str.split(",")
    }

    fun addRecentColor(hex: String) {
        val current = getRecentColors().toMutableList()
        current.remove(hex)
        current.add(0, hex)
        if (current.size > 14) current.removeAt(current.lastIndex)
        prefs.edit { putString("recent_colors", current.joinToString(",")) }
    }

    fun removeRecentColor(hex: String) {
        val current = getRecentColors().toMutableList()
        current.remove(hex)
        prefs.edit { putString("recent_colors", current.joinToString(",")) }
    }

    // ─────────────────────────────────────────────────────────────
    // 最近打开项目
    // ─────────────────────────────────────────────────────────────
    fun getRecentProjects(): List<String> {
        val s = prefs.getString("recent_projects", "") ?: ""
        return if (s.isBlank()) emptyList() else s.split(",").filter { it.isNotBlank() }
    }

    fun addRecentProject(projectPath: String) {
        if (projectPath.isBlank()) return
        val current = getRecentProjects().toMutableList()
        current.remove(projectPath)
        current.add(0, projectPath)
        if (current.size > 15) current.removeAt(current.lastIndex)
        prefs.edit { putString("recent_projects", current.joinToString(",")) }
    }

    fun removeRecentProject(projectPath: String) {
        val current = getRecentProjects().toMutableList()
        current.remove(projectPath)
        prefs.edit { putString("recent_projects", current.joinToString(",")) }
    }

    // ─────────────────────────────────────────────────────────────
    // 杂项整数 / 布尔设置
    // ─────────────────────────────────────────────────────────────
    fun getRandomIdLength(): Int = prefs.getInt("random_id_length", 16)
    fun setRandomIdLength(length: Int) = prefs.edit { putInt("random_id_length", length.coerceIn(4, 32)) }

    fun getLastChangelogVersion(): Int = prefs.getInt("last_changelog_version", 0)
    fun setLastChangelogVersion(versionCode: Int) = prefs.edit { putInt("last_changelog_version", versionCode) }

    fun getAutoBackupInterval(): Int = prefs.getInt("auto_backup_interval", 15)
    fun setAutoBackupInterval(minutes: Int) = prefs.edit { putInt("auto_backup_interval", minutes) }

    fun getExitSaveStrategy(): Int = prefs.getInt("exit_save_strategy", 0)
    fun setExitSaveStrategy(strategy: Int) = prefs.edit { putInt("exit_save_strategy", strategy) }

    // ─────────────────────────────────────────────────────────────
    // AI 配置
    // ─────────────────────────────────────────────────────────────
    fun getAIConfig(): AIConfig {
        val jsonStr = prefs.getString("ai_config", null)
        if (jsonStr == null) {
            val defPersona = AIPersona(
                name = "QFun 默认专家",
                prompt = "你是一个专业的 Android 开发助手，精通 Java，专门为 QFun 编写 BeanShell 插件。请用中文简明扼要地回答。"
            )
            return AIConfig(personas = listOf(defPersona), activePersonaId = defPersona.id)
        }
        return try {
            val jsonObj = JSONObject(jsonStr)
            var config = Gson().fromJson(jsonStr, AIConfig::class.java)
            if (config.personas.isEmpty()) {
                val oldPrompt = jsonObj.optString("systemPrompt", "你是一个专业的 Android 开发助手，精通 Java。")
                val migratedPersona = AIPersona(name = "默认方案 (已迁移)", prompt = oldPrompt)
                config = config.copy(personas = listOf(migratedPersona), activePersonaId = migratedPersona.id)
            }
            if (config.activePersonaId.isEmpty() && config.personas.isNotEmpty()) {
                config = config.copy(activePersonaId = config.personas.first().id)
            }
            config
        } catch (e: Exception) {
            val defPersona = AIPersona(
                name = "QFun 默认专家",
                prompt = "你是一个专业的 Android 开发助手，精通 Java，专门为 QFun 编写 BeanShell 插件。请用中文简明扼要地回答。"
            )
            AIConfig(personas = listOf(defPersona), activePersonaId = defPersona.id)
        }
    }

    fun saveAIConfig(config: AIConfig) = prefs.edit { putString("ai_config", Gson().toJson(config)) }

    fun getAIChatSessions(): List<AIChatSession> {
        val jsonStr = prefs.getString("ai_chat_sessions", null) ?: return emptyList()
        return try {
            Gson().fromJson(jsonStr, object : TypeToken<List<AIChatSession>>() {}.type)
        } catch (e: Exception) { emptyList() }
    }

    fun saveAIChatSessions(sessions: List<AIChatSession>) =
        prefs.edit(commit = true) { putString("ai_chat_sessions", Gson().toJson(sessions)) }

    // ─────────────────────────────────────────────────────────────
    // 打包设置
    // ─────────────────────────────────────────────────────────────
    fun getPackUseNativeIO(): Boolean = prefs.getBoolean("pack_native_io", true)
    fun setPackUseNativeIO(use: Boolean) = prefs.edit { putBoolean("pack_native_io", use) }

    fun getPackSmartConcurrency(): Boolean = prefs.getBoolean("pack_smart_concurrency", true)
    fun setPackSmartConcurrency(use: Boolean) = prefs.edit { putBoolean("pack_smart_concurrency", use) }

    fun getPackThreads(): Int = prefs.getInt("pack_threads", 8)
    fun setPackThreads(threads: Int) = prefs.edit { putInt("pack_threads", threads) }

    fun getPackRemoveComments(): Boolean = prefs.getBoolean("pack_remove_comments", false)
    fun setPackRemoveComments(remove: Boolean) = prefs.edit { putBoolean("pack_remove_comments", remove) }

    fun getPackExportMode(): Int = prefs.getInt("pack_export_mode", 1)
    fun setPackExportMode(mode: Int) = prefs.edit { putInt("pack_export_mode", mode) }

    fun getPackCustomUri(): String? = prefs.getString("pack_custom_uri", null)
    fun setPackCustomUri(uri: String?) = prefs.edit { putString("pack_custom_uri", uri) }

    // ─────────────────────────────────────────────────────────────
    // 字体全局设置
    // ─────────────────────────────────────────────────────────────
    fun isFontGlobal(): Boolean = prefs.getBoolean("font_global", false)
    fun setFontGlobal(isGlobal: Boolean) = prefs.edit { putBoolean("font_global", isGlobal) }

    // ─────────────────────────────────────────────────────────────
    // 语法高亮主题
    // ─────────────────────────────────────────────────────────────
    fun getSyntaxThemeType(): Int = prefs.getInt("syntax_theme_type", 0)
    fun setSyntaxThemeType(type: Int) = prefs.edit { putInt("syntax_theme_type", type) }

    /** 返回用户导入的语法主题文件的完整路径（含文件名）*/
    fun getCustomSyntaxThemePath(slot: Int): String? = prefs.getString("syntax_theme_path_$slot", null)
    fun setCustomSyntaxThemePath(slot: Int, path: String) =
        prefs.edit { putString("syntax_theme_path_$slot", path) }
}
