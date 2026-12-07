package dev.unvoid.originceiler

import de.robv.android.xposed.IXposedHookLoadPackage
import de.robv.android.xposed.XposedBridge
import de.robv.android.xposed.callbacks.XC_LoadPackage

/**
 * Xposed 模块入口（保持类名与 assets/xposed_init 一致）。
 * 独立原子岛版本仅挂钩 com.android.systemui 与 com.vivo.systemuiplugin，不触碰桌面或其他系统进程。
 */
class CircleToSearchHook : IXposedHookLoadPackage {
    override fun handleLoadPackage(loadPackageParam: XC_LoadPackage.LoadPackageParam) {
        if (SafeMode.enabled) {
            XposedBridge.log("OriginCeiler-Island: safe mode on, skipping ${loadPackageParam.packageName}")
            return
        }
        try {
            when (loadPackageParam.packageName) {
                "com.android.systemui" -> {
                    XposedBridge.log("OriginCeiler-Island loaded: com.android.systemui")
                    val hook = OriginIslandLiveUpdatesHook()
                    runCatching { hook.install(loadPackageParam.classLoader) }
                        .onFailure(XposedBridge::log)
                    runCatching { hook.hookMessageHeadsUp(loadPackageParam.classLoader) }
                        .onFailure(XposedBridge::log)
                }
                "com.vivo.systemuiplugin" -> {
                    XposedBridge.log("OriginCeiler-Island loaded: com.vivo.systemuiplugin")
                    runCatching { OriginIslandLiveUpdatesHook().install(loadPackageParam.classLoader) }
                        .onFailure(XposedBridge::log)
                }
            }
        } catch (error: Throwable) {
            XposedBridge.log("OriginCeiler-Island: hook install failed in ${loadPackageParam.packageName}: $error")
        }
    }
}
