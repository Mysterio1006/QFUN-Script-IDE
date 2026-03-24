```markdown
# QFun BeanShell 脚本开发避坑与最佳实践指南

【AI Agent 核心指令】
当用户要求你编写 QFun 脚本时，请严格遵守以下所有规范。脚本的入口与全量代码必须全部包含在 `main.java` 中。

## 1. 核心运行环境规范
- **运行引擎**：Modern BeanShell (完全兼容 Java 8 语法，支持 Lambda 表达式、Stream API)。
- **全局变量**：`context` (Context), `pluginId` (String), `classLoader` (ClassLoader), `pluginPath` (String), `myUin` (String)。这 5 个变量无需声明，在脚本任意位置（包括内部类、Lambda）直接可用。
- **ID 命名**：脚本的 `pluginId` 允许与文件夹名称不一致，不要纠结于此。

## 2. 生命周期与 Hook 规范 (极度重要)
【强制】必须在脚本中声明全局 `HashSet` 收集所有 Hook，并**必须重写 `unLoadPlugin()` 进行卸载**，否则会导致 QQ 崩溃！

```java
import me.yxp.qfun.utils.hook.HookExtensionsKt;
import me.yxp.qfun.utils.reflect.ReflectDSLKt;
import java.util.HashSet;

// 1. 全局 Hook 收集器
Object unhookSet = new HashSet();

// 2. 核心 Hook 范式 (禁止使用硬编码的 Method 名称，必须使用 ReflectDSLKt 特征搜索)
ReflectDSLKt.findMethods(com.tencent.mobileqq.app.QQAppInterface.class, s -> {
    s.setReturnType(void.class);
    s.paramTypes(new Class[]{String.class, String.class}); // 依据参数类型定位
    return kotlin.Unit.INSTANCE;
}).stream().forEach(m -> {
    // HookExtensionsKt 提供了 hookReplace, hookBefore, hookAfter, returnConstant
    unhookSet.add(HookExtensionsKt.hookBefore(m, null, p -> {
        // p.args[0] = "修改参数"; 
        // p.setResult(null); // 拦截执行
        return kotlin.Unit.INSTANCE;
    }));
});

// 3. 必须实现的卸载回调
void unLoadPlugin() {
    unhookSet.stream().forEach(u -> u.unhook());
    unhookSet.clear();
}
```

## 3. QQ 内部类与反射规范
- 【强制】寻找 QQ 内部类时，**绝不能使用原生的 `Class.forName("xxx")`**。
- 【正确做法】必须显式传入全局 `classLoader`：`Class.forName("com.tencent.xxx", true, classLoader);`
- 【推荐做法】绝大部分常用的 QQ 类已经被 QFun HostClassLoader 捕获，你可以直接 `import com.tencent.mobileqq.xxx;` 然后使用。

## 4. 线程切换规范
- 【强制】`onMsg` 等回调函数默认运行在**异步 IO 线程**。
- 【强制】如果需要弹出自定义 UI、Dialog，必须切换到主线程：
```java
android.app.Activity act = getNowActivity();
if (act != null) {
    act.runOnUiThread(() -> {
        // 在这里执行 UI 操作
    });
}
```
- 注意：内置 API `toast()` 和 `qqToast()` 已自动处理线程切换，可以直接调用。
```

---
