package qfun.script.ide.ui.editor.viewmodel

import android.graphics.Typeface
import qfun.script.ide.core.manager.PreferenceManager
import io.github.rosemoe.sora.langs.textmate.TextMateColorScheme
import io.github.rosemoe.sora.langs.textmate.registry.ThemeRegistry
import io.github.rosemoe.sora.langs.textmate.registry.model.ThemeModel
import io.github.rosemoe.sora.widget.CodeEditor
import io.github.rosemoe.sora.widget.schemes.EditorColorScheme
import org.eclipse.tm4e.core.registry.IThemeSource
import java.io.ByteArrayInputStream
import java.io.File

class EditorVisualManager {
    
    fun applyConfig(editor: CodeEditor, config: EditorConfig, isDark: Boolean) {
        val prefManager = PreferenceManager(editor.context)

        if (editor.textSizePx != config.fontSize) editor.setTextSize(config.fontSize)
        if (editor.isWordwrap != config.wordWrap) editor.isWordwrap = config.wordWrap
        if (editor.tabWidth != 4) editor.tabWidth = 4
        if (editor.isBlockLineEnabled != config.showIndentLines) editor.isBlockLineEnabled = config.showIndentLines
        
        val flags = if (config.showInvisibles) {
            CodeEditor.FLAG_DRAW_WHITESPACE_LEADING or CodeEditor.FLAG_DRAW_WHITESPACE_INNER or CodeEditor.FLAG_DRAW_WHITESPACE_TRAILING
        } else 0
        if (editor.nonPrintablePaintingFlags != flags) editor.nonPrintablePaintingFlags = flags

        val typeface = try {
            when (config.fontPath) {
                "default" -> Typeface.MONOSPACE
                "" -> Typeface.createFromAsset(editor.context.assets, "fonts/editor_font.ttf")
                else -> Typeface.createFromFile(File(config.fontPath))
            }
        } catch (e: Exception) {
            Typeface.MONOSPACE
        }
        if (editor.typefaceText != typeface) {
            editor.typefaceText = typeface
            editor.typefaceLineNumber = typeface
        }

        val registry = ThemeRegistry.getInstance()
        
        val syntaxType = prefManager.getSyntaxThemeType()
        var customJsonContent: String? = null
        if (syntaxType == 1 || syntaxType == 2) {
            val path = prefManager.getCustomSyntaxThemePath(syntaxType)
            if (path != null) {
                try {
                    customJsonContent = File(path).readText()
                } catch (e: Exception) { e.printStackTrace() }
            }
        }

        val jsonTheme = customJsonContent ?: generateThemeJson(prefManager, isDark)
        val themeName = "current_active_theme_${config.themeVersion}_${isDark}"
        
        try {
            val stream = ByteArrayInputStream(jsonTheme.toByteArray(Charsets.UTF_8))
            val themeSource = IThemeSource.fromInputStream(stream, "$themeName.json", null)
            registry.loadTheme(ThemeModel(themeSource, themeName))
            registry.setTheme(themeName)
        } catch (e: Exception) {
            e.printStackTrace()
        }

        val scheme = TextMateColorScheme.create(registry)
        val textColorHex = prefManager.getHighlightColor("text", isDark, if (isDark) "#E4E2E6" else "#1A1B20")
        val textColor = try { android.graphics.Color.parseColor(textColorHex) } catch(e:Exception){ android.graphics.Color.WHITE }
        
        val bgArgb = if (isDark) android.graphics.Color.parseColor("#141414") else android.graphics.Color.parseColor("#FAFAFA")

        scheme.setColor(EditorColorScheme.TEXT_NORMAL, textColor)
        scheme.setColor(EditorColorScheme.WHOLE_BACKGROUND, bgArgb)
        scheme.setColor(EditorColorScheme.LINE_NUMBER_BACKGROUND, bgArgb)
        
        // === 【核心修复点：为分割线赋予真实可见的高级灰颜色】 ===
        scheme.setColor(
            EditorColorScheme.LINE_DIVIDER, 
            if (isDark) android.graphics.Color.parseColor("#333333") 
            else android.graphics.Color.parseColor("#E0E0E0")
        )
        
        scheme.setColor(EditorColorScheme.LINE_NUMBER, if (isDark) android.graphics.Color.parseColor("#495162") else android.graphics.Color.parseColor("#9D9D9F"))
        scheme.setColor(EditorColorScheme.LINE_NUMBER_CURRENT, textColor)
        
        // 这一行高亮色加上面配置好的分割线色，会让选中行显得无比精致，无缝过渡
        scheme.setColor(EditorColorScheme.CURRENT_LINE, if (isDark) android.graphics.Color.parseColor("#1E1E1E") else android.graphics.Color.parseColor("#F0F0F0"))

        // 配置滑轨和滑条 (将透明度大幅提高)
        // 浅色滑轨背景
        scheme.setColor(EditorColorScheme.SCROLL_BAR_TRACK, if (isDark) android.graphics.Color.parseColor("#15FFFFFF") else android.graphics.Color.parseColor("#12000000"))
        // 加深滑块本身
        scheme.setColor(EditorColorScheme.SCROLL_BAR_THUMB, if (isDark) android.graphics.Color.parseColor("#60FFFFFF") else android.graphics.Color.parseColor("#4D000000"))
        // 拖拽时的按压颜色
        scheme.setColor(EditorColorScheme.SCROLL_BAR_THUMB_PRESSED, if (isDark) android.graphics.Color.parseColor("#A0FFFFFF") else android.graphics.Color.parseColor("#80000000"))

        editor.colorScheme = scheme
        editor.setBackgroundColor(bgArgb)
        editor.invalidate()
    }

    private fun generateThemeJson(pref: PreferenceManager, isDark: Boolean): String {
        val type = if (isDark) "dark" else "light"
        
        val bgHex = if (isDark) "#141414" else "#FAFAFA"
        val fgHex = pref.getHighlightColor("text", isDark, if (isDark) "#E4E2E6" else "#1A1B20")
        
        val comment = pref.getHighlightColor("comment", isDark, if(isDark) "#5C6370" else "#A0A1A7")
        val string = pref.getHighlightColor("string", isDark, if(isDark) "#98C379" else "#50A14F")
        val number = pref.getHighlightColor("number", isDark, if(isDark) "#D19A66" else "#986801")
        val keyword = pref.getHighlightColor("keyword", isDark, if(isDark) "#C678DD" else "#A626A4")
        val import = pref.getHighlightColor("import", isDark, if(isDark) "#ABB2BF" else "#383A42")
        val clazz = pref.getHighlightColor("class", isDark, if(isDark) "#E5C07B" else "#C18401")
        val method = pref.getHighlightColor("method", isDark, if(isDark) "#61AFEF" else "#4078F2")
        val qfunApi = pref.getHighlightColor("qfun_api", isDark, if(isDark) "#E06C75" else "#E45649")
        val variable = pref.getHighlightColor("variable", isDark, if(isDark) "#56B6C2" else "#0184BC")
        val xposed = pref.getHighlightColor("xposed", isDark, if(isDark) "#D2A8FF" else "#B73999")

        return """
        {
          "name": "Dynamic Theme",
          "type": "$type",
          "colors": {
            "editor.background": "$bgHex",
            "editor.foreground": "$fgHex"
          },
          "tokenColors":[
            { "scope":["comment", "punctuation.definition.comment"], "settings": { "foreground": "$comment", "fontStyle": "italic" } },
            { "scope":["string", "string.quoted.double.java", "string.quoted.single.java"], "settings": { "foreground": "$string" } },
            { "scope": "constant.numeric", "settings": { "foreground": "$number" } },
            { "scope":["keyword.control.java", "storage.type.primitive.java", "constant.language.java"], "settings": { "foreground": "$keyword" } },
            { "scope":["entity.name.namespace.java", "keyword.control.import.java"], "settings": { "foreground": "$import" } },
            { "scope": "support.class.java", "settings": { "foreground": "$clazz" } },
            { "scope": "entity.name.function.java", "settings": { "foreground": "$method" } },
            { "scope": "support.function.qfun.api", "settings": { "foreground": "$qfunApi", "fontStyle": "bold" } },
            { "scope":["variable.language.qfun.global", "variable.other.java", "variable.other.member.java"], "settings": { "foreground": "$variable" } },
            { "scope": "support.function.xposed", "settings": { "foreground": "$xposed", "fontStyle": "italic" } },
            { "scope": "meta.annotation.java", "settings": { "foreground": "$variable" } }
          ]
        }
        """.trimIndent()
    }
}