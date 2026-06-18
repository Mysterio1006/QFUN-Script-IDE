# Android 默认混淆规则
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# ============================================
# 1. BeanShell 脚本引擎
# ============================================
-keep class bsh.** { *; }
-dontwarn bsh.**

# ============================================
# 2. TextMate & 编辑器
# ============================================
-keep class org.eclipse.tm4e.** { *; }
-keep class org.jcodings.** { *; }
-keep class org.joni.** { *; }
-keep class io.github.rosemoe.oniguruma.** { *; }

# ============================================
# 3. 其他库 (Gson, Coroutines)
# ============================================
-keep class com.google.gson.** { *; }
-keepnames class kotlinx.coroutines.internal.MainDispatcherFactory {}
-keepnames class kotlinx.coroutines.CoroutineExceptionHandler {}
-keepclassmembers class kotlinx.coroutines.android.AndroidExceptionPreHandler {
    <init>();
}

-keepclassmembers class * extends androidx.compose.runtime.SnapshotMutationPolicy {
    public <init>();
}

# ============================================
# 4. Xposed Hook及核心实体防混淆
# ============================================
# 保持 Xposed 入口不被混淆
-keep class qfun.script.ide.hook.** { *; }

# 保持所有数据模型不被混淆 (Gson 解析、伴生服务 JSON 互转必需)
-keep class qfun.script.ide.core.model.** { *; }

# 保持文件树及搜索结果实体不被混淆
-keep class qfun.script.ide.files.FileNode { *; }
-keep class qfun.script.ide.core.repository.SearchResult { *; }

# 保持 Plugin 暴露给脚本的数据Bean不被混淆（以防部分脚本通过反射调用）
-keep class me.yxp.qfun.plugin.bean.** { *; }