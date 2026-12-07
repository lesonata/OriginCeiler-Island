package dev.unvoid.originceiler

import android.content.ContentResolver
import android.content.Context
import android.provider.Settings

/**
 * 首次安装与升级的一次性设置落盘（独立原子岛命名空间，不改动原版 OriginCeiler 设置）。
 * 全新安装时把所有功能开关显式初始化为默认关闭（隐藏横幅保持默认 1，颜色默认 0 自适应），并授予 WRITE_SECURE_SETTINGS 以便实时调色。
 */
object FirstRun {
    private const val SCHEMA = 1
    private const val KEY_SCHEMA = "originceiler_island_schema"

    private val DEFAULT_OFF_SWITCHES = listOf(
        OriginIslandLiveUpdatesHook.SETTING_ENABLED,
        OriginIslandLiveUpdatesHook.SETTING_ALL_PROGRESS,
        OriginIslandLiveUpdatesHook.SETTING_FLASHLIGHT,
        OriginIslandLiveUpdatesHook.SETTING_CALLS,
        OriginIslandLiveUpdatesHook.SETTING_OTP,
        OriginIslandLiveUpdatesHook.SETTING_MESSAGES,
    )

    fun isFreshInstall(cr: ContentResolver): Boolean =
        DEFAULT_OFF_SWITCHES.none { runCatching { Settings.Global.getString(cr, it) }.getOrNull() != null }

    fun script(context: Context): String? {
        val cr = context.contentResolver
        val done = runCatching { Settings.Global.getInt(cr, KEY_SCHEMA, 0) }.getOrDefault(0)
        if (done >= SCHEMA) return null
        val pkg = context.packageName
        return buildString {
            append("pm grant '$pkg' android.permission.WRITE_SECURE_SETTINGS >/dev/null 2>&1 || true; ")
            append("p(){ v=\$(settings get global \"\$1\"); if [ \"\$v\" = null ] || [ -z \"\$v\" ]; then settings put global \"\$1\" \"\$2\"; fi; }; ")
            DEFAULT_OFF_SWITCHES.forEach { append("p $it 0; ") }
            append("p ${OriginIslandLiveUpdatesHook.SETTING_HIDE_BANNER} 1; ")
            append("p ${OriginIslandLiveUpdatesHook.SETTING_MSG_BG_COLOR} 0; ")
            append("p ${OriginIslandLiveUpdatesHook.SETTING_MSG_TEXT_COLOR} 0; ")
            append("settings put global $KEY_SCHEMA $SCHEMA")
        }
    }
}
