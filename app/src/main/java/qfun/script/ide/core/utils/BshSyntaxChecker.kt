package qfun.script.ide.core.utils

import bsh.Parser
import bsh.ParseException
// 修改点 1: 更改导入
import bsh.TokenMgrException
import java.io.StringReader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object BshSyntaxChecker {
    data class CheckResult(
        val isSuccess: Boolean,
        val message: String,
        val errorLine: Int = -1
    )

    suspend fun checkSyntax(code: String): CheckResult {
        return withContext(Dispatchers.Default) {
            if (code.isBlank()) return@withContext CheckResult(false, "代码为空")
            
            val parser = Parser(StringReader(code))
            try {
                while (!parser.Line()) {
                    parser.popNode()
                }
                CheckResult(true, "语法检查通过")
            } catch (e: ParseException) {
                // 之前的 Lambda 修复逻辑保持不变
                if (e.message?.contains("->") == true || e.message?.contains("- >") == true) {
                    return@withContext CheckResult(true, "检测到 Lambda 表达式 (暂不支持完整语法检查，但可尝试运行)", -1)
                }

                val line = try { e.errorLineNumber } catch(_: Throwable) { -1 }
                val msg = e.message?.replace("bsh.ParseException:", "")?.trim() ?: "解析错误"
                CheckResult(false, msg, line)
            } catch (e: TokenMgrException) { // 修改点 2: 更改捕获的异常类型
                CheckResult(false, "词法错误: ${e.message}", 1)
            } catch (e: Exception) {
                CheckResult(false, "检查器内部错误: ${e.message}")
            }
        }
    }
}