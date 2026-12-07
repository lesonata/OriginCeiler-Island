package dev.unvoid.originceiler

import android.content.Context
import android.provider.Settings

data class RootResult(val success: Boolean, val message: String)

class RootThemeInstaller(private val context: Context) {
    fun check(): RootResult {
        val pkg = context.packageName
        return execute("pm grant '$pkg' android.permission.WRITE_SECURE_SETTINGS >/dev/null 2>&1 || true; id")
    }

    fun restartScope(packageName: String): RootResult {
        val command = when (packageName) {
            "com.android.systemui" -> RESTART_SYSTEMUI
            "com.vivo.systemuiplugin" -> "am force-stop com.vivo.systemuiplugin; $RESTART_SYSTEMUI"
            else -> "am force-stop '$packageName'"
        }
        return execute(command)
    }

    fun setLiveUpdatesInOriginIsland(enabled: Boolean): RootResult {
        val value = if (enabled) 1 else 0
        return execute("settings put global ${OriginIslandLiveUpdatesHook.SETTING_ENABLED} $value; am force-stop com.vivo.systemuiplugin; $RESTART_SYSTEMUI")
    }

    fun setAllProgressInOriginIsland(enabled: Boolean): RootResult {
        val value = if (enabled) 1 else 0
        return execute("settings put global ${OriginIslandLiveUpdatesHook.SETTING_ALL_PROGRESS} $value; am force-stop com.vivo.systemuiplugin; $RESTART_SYSTEMUI")
    }

    fun setFlashlightInOriginIsland(enabled: Boolean): RootResult {
        val value = if (enabled) 1 else 0
        return execute("settings put global ${OriginIslandLiveUpdatesHook.SETTING_FLASHLIGHT} $value; am force-stop com.vivo.systemuiplugin; $RESTART_SYSTEMUI")
    }

    fun setCallsInOriginIsland(enabled: Boolean): RootResult =
        putFlag(OriginIslandLiveUpdatesHook.SETTING_CALLS, enabled)

    fun setOtpInOriginIsland(enabled: Boolean): RootResult =
        putFlag(OriginIslandLiveUpdatesHook.SETTING_OTP, enabled)

    fun setMessagesInOriginIsland(enabled: Boolean): RootResult =
        putFlag(OriginIslandLiveUpdatesHook.SETTING_MESSAGES, enabled)

    fun setHideMessageBanners(enabled: Boolean): RootResult =
        putFlag(OriginIslandLiveUpdatesHook.SETTING_HIDE_BANNER, enabled)

    fun setMessageIslandColor(key: String, color: Int): RootResult {
        val allowed = setOf(
            OriginIslandLiveUpdatesHook.SETTING_MSG_BG_COLOR,
            OriginIslandLiveUpdatesHook.SETTING_MSG_TEXT_COLOR
        )
        if (key !in allowed) return RootResult(false, "Invalid color setting")
        val encoded = MessageIslandColors.encodeSetting(color)
        val direct = runCatching { Settings.Global.putString(context.contentResolver, key, encoded) }.getOrDefault(false)
        return if (direct) RootResult(true, "Done") else execute("settings put global $key '$encoded'")
    }

    private fun putFlag(key: String, enabled: Boolean): RootResult {
        val v = if (enabled) 1 else 0
        val direct = runCatching { Settings.Global.putInt(context.contentResolver, key, v) }.getOrDefault(false)
        return if (direct) RootResult(true, "Done") else execute("settings put global $key $v")
    }

    private fun execute(command: String): RootResult = runCatching {
        val process = ProcessBuilder("su", "-c", command).redirectErrorStream(true).start()
        val output = process.inputStream.bufferedReader().readText().trim()
        val code = process.waitFor()
        RootResult(code == 0, output.ifBlank { if (code == 0) "Done" else "Error code $code" })
    }.getOrElse { RootResult(false, it.message ?: "Unable to start su") }

    private companion object {
        const val RESTART_SYSTEMUI =
            "killall com.android.systemui 2>/dev/null || true; sleep 1; " +
                "if [ -z \"\$(pidof com.android.systemui)\" ]; then " +
                "am start-service -n com.android.systemui/.SystemUIService >/dev/null 2>&1 || true; fi"
    }
}
