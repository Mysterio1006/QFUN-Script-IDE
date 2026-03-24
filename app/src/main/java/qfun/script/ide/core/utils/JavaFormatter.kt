package qfun.script.ide.core.utils

import java.util.Stack

object JavaFormatter {

    private const val INDENT_SIZE = 4
    private const val INDENT_CHAR = ' ' // 使用空格而不是制表符，避免不同设备显示不一致

    /**
     * Java 代码格式化核心逻辑
     * 解决“代码变斜”问题：
     * 1. 忽略字符串、字符、注释中的 { }
     * 2. 正确处理 switch-case 缩进
     * 3. 统一使用空格缩进
     */
    fun format(code: String): String {
        val lines = code.split("\n")
        val sb = StringBuilder()
        var indentLevel = 0

        // 用于处理 switch case 的特殊缩进
        // 0: 正常, 1: 在 switch 内部
        val switchStack = Stack<Boolean>() 

        for (rawLine in lines) {
            val line = rawLine.trim()
            if (line.isEmpty()) {
                sb.append("\n")
                continue
            }

            // 1. 获取去除字符串和注释后的“纯代码行”，用于计算缩进逻辑
            val cleanLineCode = removeStringsAndComments(line)

            // 2. 预判当前行是否需要减少缩进 (例如以 } 开头)
            var currentIndent = indentLevel
            
            // 统计大括号变化
            val openBraces = countOccurrences(cleanLineCode, '{')
            val closeBraces = countOccurrences(cleanLineCode, '}')
            
            // 处理 } 开头的情况，先减少缩进再打印
            if (line.startsWith("}") || line.startsWith("]") || line.startsWith(")")) {
                currentIndent = (indentLevel - 1).coerceAtLeast(0)
            }
            
            // 处理 switch-case
            // case 和 default 通常比 switch 缩进深一层，但比 case 内容浅一层
            // 这里采用标准写法：case 与 switch 内部代码同级，或者比 switch 多一级
            // 简单处理：如果当前是 case/default，临时减少一级缩进（如果之前因为 { 增加过）
            val isCaseOrDefault = line.startsWith("case ") || line.startsWith("default:")
            if (isCaseOrDefault) {
                 currentIndent = (indentLevel - 1).coerceAtLeast(0)
            }

            // 3. 构建缩进字符串
            val indentString = buildIndent(currentIndent)
            sb.append(indentString).append(line).append("\n")

            // 4. 计算下一行的缩进级别
            val netBraceChange = openBraces - closeBraces
            indentLevel += netBraceChange

            // 处理 switch 结构的特殊标记（可选，如果需要更精细控制）
            if (cleanLineCode.contains("switch") && cleanLineCode.endsWith("{")) {
                // switch 开始
            }
            
            if (indentLevel < 0) indentLevel = 0
        }

        return sb.toString().trim()
    }

    private fun buildIndent(level: Int): String {
        val sb = StringBuilder()
        repeat(level * INDENT_SIZE) {
            sb.append(INDENT_CHAR)
        }
        return sb.toString()
    }

    private fun countOccurrences(str: String, char: Char): Int {
        return str.count { it == char }
    }

    /**
     * 关键修复：移除代码行中的字符串、字符字面量和注释
     * 例如：String s = "{"; -> String s = "";
     * 这样统计 { 数量时就不会算错
     */
    private fun removeStringsAndComments(source: String): String {
        val sb = StringBuilder()
        var i = 0
        val len = source.length
        
        while (i < len) {
            val c = source[i]
            
            // 检查双引号字符串 "..."
            if (c == '"') {
                i++
                while (i < len) {
                    if (source[i] == '"' && source[i - 1] != '\\') break
                    i++
                }
                i++ // 跳过结束的 "
                continue
            }
            
            // 检查单引号字符 '...'
            if (c == '\'') {
                i++
                while (i < len) {
                    if (source[i] == '\'' && source[i - 1] != '\\') break
                    i++
                }
                i++ // 跳过结束的 '
                continue
            }

            // 检查单行注释 //... (注意：因为是按行处理，这里直接忽略到最后)
            if (c == '/' && i + 1 < len && source[i + 1] == '/') {
                break // 这一行后面都是注释，直接忽略
            }

            // 检查块注释 /*...*/ (注意：这里只处理行内的块注释，跨行注释由调用者分割行逻辑决定，
            // 但因为我们是逐行处理 indent，跨行注释的大括号如果不匹配可能会导致问题，
            // 这是一个简易格式化器的局限，但处理行内 /* { */ 是没问题的)
            if (c == '/' && i + 1 < len && source[i + 1] == '*') {
                i += 2
                while (i + 1 < len) {
                    if (source[i] == '*' && source[i+1] == '/') {
                        i += 2
                        break
                    }
                    i++
                }
                continue
            }

            sb.append(c)
            i++
        }
        return sb.toString()
    }
}