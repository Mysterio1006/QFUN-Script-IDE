package qfun.script.ide.hook

import android.app.Application
import android.content.Context
import de.robv.android.xposed.IXposedHookLoadPackage
import de.robv.android.xposed.XC_MethodHook
import de.robv.android.xposed.XposedBridge
import de.robv.android.xposed.XposedHelpers
import de.robv.android.xposed.callbacks.XC_LoadPackage

class MainHook : IXposedHookLoadPackage {
    
    private var isServerStarted = false

    override fun handleLoadPackage(lpparam: XC_LoadPackage.LoadPackageParam) {
        
        if (lpparam.packageName != "com.tencent.mobileqq") return
        if (lpparam.processName != "com.tencent.mobileqq") return

        XposedHelpers.findAndHookMethod(
            Application::class.java,
            "onCreate",
            object : XC_MethodHook() {
                override fun afterHookedMethod(param: MethodHookParam) {
                    val context = param.thisObject as Context
                    
                    if (!isServerStarted) {
                        try {
                            val server = IdeBridgeServer(context)
                            server.start()
                            isServerStarted = true
                            XposedBridge.log("Qfun Script IDE: 伴生 HTTP 服务已在 QQ 主进程内启动 (端口 10086)")
                        } catch (e: Exception) {
                            XposedBridge.log("Qfun Script IDE: 伴生服务启动失败: ${e.message}")
                        }
                    }
                }
            }
        )
    }
}