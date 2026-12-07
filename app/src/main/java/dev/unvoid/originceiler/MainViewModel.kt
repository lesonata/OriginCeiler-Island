package dev.unvoid.originceiler

import android.app.Application
import android.provider.Settings
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class UiState(
    val moduleActive: Boolean? = null,
    val safeMode: Boolean = false,
    val applying: Boolean = false,
    val status: String = "Ready",
    val success: Boolean? = null,
    val liveUpdatesInOriginIsland: Boolean = false,
    val allProgressInOriginIsland: Boolean = false,
    val flashlightInOriginIsland: Boolean = false,
    val callsInOriginIsland: Boolean = false,
    val otpInOriginIsland: Boolean = false,
    val messagesInOriginIsland: Boolean = false,
    val hideMessageBanners: Boolean = true,
    val messageIslandBgColor: Int = MessageIslandColors.AUTO,
    val messageIslandTextColor: Int = MessageIslandColors.AUTO,
    val appThemeMode: Int = 1,
    val monetColors: Boolean = false,
    val uiScale: Float = 100f,
    val liquidGlassBar: Boolean = true,
    val legacyIconPackMenu: Boolean = false,
    val autoHideBar: Boolean = true,
    val showIntro: Boolean = true
)

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val installer = RootThemeInstaller(application)
    private val preferences = application.getSharedPreferences("settings", 0)
    private val colorJobs = mutableMapOf<String, Job>()

    private val mutableState = MutableStateFlow(
        UiState(
            safeMode = SafeMode.enabled,
            liveUpdatesInOriginIsland = readFlag(application, OriginIslandLiveUpdatesHook.SETTING_ENABLED, 0),
            allProgressInOriginIsland = readFlag(application, OriginIslandLiveUpdatesHook.SETTING_ALL_PROGRESS, 0),
            flashlightInOriginIsland = readFlag(application, OriginIslandLiveUpdatesHook.SETTING_FLASHLIGHT, 0),
            callsInOriginIsland = readFlag(application, OriginIslandLiveUpdatesHook.SETTING_CALLS, 0),
            otpInOriginIsland = readFlag(application, OriginIslandLiveUpdatesHook.SETTING_OTP, 0),
            messagesInOriginIsland = readFlag(application, OriginIslandLiveUpdatesHook.SETTING_MESSAGES, 0),
            hideMessageBanners = readFlag(application, OriginIslandLiveUpdatesHook.SETTING_HIDE_BANNER, 1),
            messageIslandBgColor = MessageIslandColors.readBgColor(application.contentResolver),
            messageIslandTextColor = MessageIslandColors.readTextColor(application.contentResolver),
            appThemeMode = preferences.getInt("app_theme_mode", 1),
            monetColors = preferences.getBoolean("monet_colors", false),
            uiScale = preferences.getFloat("ui_scale", 100f),
            liquidGlassBar = preferences.getBoolean("liquid_glass_bar", true),
            legacyIconPackMenu = preferences.getBoolean("legacy_icon_pack_menu", false),
            autoHideBar = preferences.getBoolean("auto_hide_bar", true),
            showIntro = !preferences.getBoolean("intro_seen", false)
        )
    )
    val state: StateFlow<UiState> = mutableState.asStateFlow()

    init {
        viewModelScope.launch {
            val moduleActive = withContext(Dispatchers.IO) { checkModuleActive() }
            mutableState.value = mutableState.value.copy(moduleActive = moduleActive)
        }
    }

    private fun checkModuleActive(): Boolean {
        val script = "LSPD_PID=\$(pidof lspd | awk '{print \$1}'); [ -n \"\$LSPD_PID\" ] || exit 1; DB=/proc/\$LSPD_PID/root/data/adb/lspd/config/modules_config.db; [ -f \"\$DB\" ] || exit 1; sqlite3 \"\$DB\" \"SELECT enabled FROM modules_state WHERE module_pkg_name='${BuildConfig.APPLICATION_ID}' LIMIT 1;\""
        return runCatching {
            val process = ProcessBuilder("su", "-c", script).redirectErrorStream(true).start()
            val output = process.inputStream.bufferedReader().readText().trim()
            process.waitFor() == 0 && output.lineSequence().lastOrNull()?.trim() == "1"
        }.getOrDefault(false)
    }

    fun setLiveUpdatesInOriginIsland(enabled: Boolean) {
        viewModelScope.launch {
            mutableState.value = mutableState.value.copy(applying = true, status = "Applying Live Updates bridge…", success = null)
            val result = withContext(Dispatchers.IO) { installer.setLiveUpdatesInOriginIsland(enabled) }
            if (result.success) mutableState.value = mutableState.value.copy(liveUpdatesInOriginIsland = enabled)
            mutableState.value = mutableState.value.copy(
                applying = false,
                status = if (result.success) "Live Updates bridge applied" else "Unable to apply Live Updates bridge",
                success = result.success
            )
        }
    }

    fun setAllProgressInOriginIsland(enabled: Boolean) {
        viewModelScope.launch {
            mutableState.value = mutableState.value.copy(applying = true, status = "Applying progress notifications bridge…", success = null)
            val result = withContext(Dispatchers.IO) { installer.setAllProgressInOriginIsland(enabled) }
            if (result.success) mutableState.value = mutableState.value.copy(allProgressInOriginIsland = enabled)
            mutableState.value = mutableState.value.copy(
                applying = false,
                status = if (result.success) "Progress notifications bridge applied" else "Unable to apply progress notifications bridge",
                success = result.success
            )
        }
    }

    fun setFlashlightInOriginIsland(enabled: Boolean) {
        viewModelScope.launch {
            mutableState.value = mutableState.value.copy(applying = true, status = "Applying flashlight island control…", success = null)
            val result = withContext(Dispatchers.IO) { installer.setFlashlightInOriginIsland(enabled) }
            if (result.success) mutableState.value = mutableState.value.copy(flashlightInOriginIsland = enabled)
            mutableState.value = mutableState.value.copy(
                applying = false,
                status = if (result.success) "Flashlight island control applied" else "Unable to apply flashlight island control",
                success = result.success
            )
        }
    }

    fun setCallsInOriginIsland(enabled: Boolean) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) { installer.setCallsInOriginIsland(enabled) }
            if (result.success) mutableState.value = mutableState.value.copy(callsInOriginIsland = enabled)
        }
    }

    fun setOtpInOriginIsland(enabled: Boolean) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) { installer.setOtpInOriginIsland(enabled) }
            if (result.success) mutableState.value = mutableState.value.copy(otpInOriginIsland = enabled)
        }
    }

    fun setMessagesInOriginIsland(enabled: Boolean) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) { installer.setMessagesInOriginIsland(enabled) }
            if (result.success) mutableState.value = mutableState.value.copy(messagesInOriginIsland = enabled)
        }
    }

    fun setHideMessageBanners(enabled: Boolean) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) { installer.setHideMessageBanners(enabled) }
            if (result.success) mutableState.value = mutableState.value.copy(hideMessageBanners = enabled)
        }
    }

    fun setMessageIslandBgColor(color: Int) {
        val normalized = if (color == MessageIslandColors.AUTO) MessageIslandColors.AUTO else MessageIslandColors.ensureMinAlpha(color)
        mutableState.value = mutableState.value.copy(messageIslandBgColor = normalized)
        persistColorSetting(OriginIslandLiveUpdatesHook.SETTING_MSG_BG_COLOR, normalized)
    }

    fun setMessageIslandTextColor(color: Int) {
        val normalized = if (color == MessageIslandColors.AUTO) MessageIslandColors.AUTO else (0xFF000000.toInt() or (color and 0x00FFFFFF))
        mutableState.value = mutableState.value.copy(messageIslandTextColor = normalized)
        persistColorSetting(OriginIslandLiveUpdatesHook.SETTING_MSG_TEXT_COLOR, normalized)
    }

    fun resetMessageIslandColors() {
        setMessageIslandBgColor(MessageIslandColors.AUTO)
        setMessageIslandTextColor(MessageIslandColors.AUTO)
    }

    private fun persistColorSetting(key: String, color: Int) {
        colorJobs.remove(key)?.cancel()
        colorJobs[key] = viewModelScope.launch {
            delay(50)
            withContext(Dispatchers.IO) { installer.setMessageIslandColor(key, color) }
            colorJobs.remove(key)
        }
    }

    fun acceptIntro() {
        preferences.edit().putBoolean("intro_seen", true).apply()
        mutableState.value = mutableState.value.copy(showIntro = false)
        requestRoot()
    }

    fun setAppThemeMode(value: Int) {
        val mode = value.coerceIn(0, 2)
        preferences.edit().putInt("app_theme_mode", mode).apply()
        mutableState.value = mutableState.value.copy(appThemeMode = mode)
    }

    fun setMonetColors(enabled: Boolean) {
        preferences.edit().putBoolean("monet_colors", enabled).apply()
        mutableState.value = mutableState.value.copy(monetColors = enabled)
    }

    fun setUiScale(value: Float) {
        val scale = value.coerceIn(80f, 125f)
        preferences.edit().putFloat("ui_scale", scale).apply()
        mutableState.value = mutableState.value.copy(uiScale = scale)
    }

    fun setLegacyIconPackMenu(enabled: Boolean) {
        preferences.edit().putBoolean("legacy_icon_pack_menu", enabled).apply()
        mutableState.value = mutableState.value.copy(legacyIconPackMenu = enabled)
    }

    fun setLiquidGlassBar(enabled: Boolean) {
        preferences.edit().putBoolean("liquid_glass_bar", enabled).apply()
        mutableState.value = mutableState.value.copy(liquidGlassBar = enabled)
    }

    fun requestRoot() {
        viewModelScope.launch {
            mutableState.value = mutableState.value.copy(status = "Requesting root access…")
            val result = withContext(Dispatchers.IO) { installer.check() }
            val moduleActive = if (result.success) withContext(Dispatchers.IO) { checkModuleActive() } else false
            mutableState.value = mutableState.value.copy(
                status = if (result.success) "Root access granted" else "Root access denied",
                success = result.success,
                moduleActive = moduleActive
            )
        }
    }

    fun restartScope(packageName: String, label: String) {
        viewModelScope.launch {
            mutableState.value = mutableState.value.copy(applying = true, status = "Restarting $label...", success = null)
            val result = withContext(Dispatchers.IO) { installer.restartScope(packageName) }
            mutableState.value = mutableState.value.copy(
                applying = false,
                status = if (result.success) "$label restarted" else "Restart failed",
                success = result.success
            )
        }
    }
}

private fun readFlag(application: Application, key: String, default: Int): Boolean =
    runCatching { Settings.Global.getInt(application.contentResolver, key, default) == 1 }
        .getOrDefault(default == 1)
