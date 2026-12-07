package dev.unvoid.originceiler

import android.app.Application
import java.util.concurrent.TimeUnit

class OriginIconsApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        Thread { LsposedScopeSync.sync(applicationInfo.sourceDir) }.start()

        val preferences = getSharedPreferences("module_runtime", 0)
        if (preferences.getInt("version_code", -1) == BuildConfig.VERSION_CODE) return
        preferences.edit().putInt("version_code", BuildConfig.VERSION_CODE).apply()
        Thread {
            FirstRun.script(this)?.let { shell(it, 0) }
        }.start()
    }

    private fun shell(command: String, timeoutMs: Long) {
        runCatching {
            val process = ProcessBuilder("su", "-c", command).redirectErrorStream(true).start()
            if (timeoutMs > 0) {
                if (!process.waitFor(timeoutMs, TimeUnit.MILLISECONDS)) process.destroyForcibly()
            } else {
                process.inputStream.bufferedReader().readText()
                process.waitFor()
            }
        }
    }
}
