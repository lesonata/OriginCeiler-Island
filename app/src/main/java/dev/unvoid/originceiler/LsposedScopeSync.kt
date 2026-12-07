package dev.unvoid.originceiler

object LsposedScopeSync {
    private val modulePackage = BuildConfig.APPLICATION_ID

    private val packages = listOf(
        "com.android.systemui",
        "com.vivo.systemuiplugin"
    )

    fun sync(apkPath: String): Boolean {
        val safeApkPath = apkPath.replace("'", "''")
        val inserts = packages.joinToString(" ") { packageName ->
            "INSERT OR IGNORE INTO scope(module_pkg_name,app_pkg_name,user_id) " +
                "SELECT module_pkg_name,'$packageName',user_id FROM modules_state " +
                "WHERE module_pkg_name='$modulePackage';"
        }
        val script = """
            LSPD_PID=${'$'}(pidof lspd | awk '{print ${'$'}1}')
            [ -n "${'$'}LSPD_PID" ] || exit 0
            DB=/proc/${'$'}LSPD_PID/root/data/adb/lspd/config/modules_config.db
            [ -f "${'$'}DB" ] || exit 0
            sqlite3 "${'$'}DB" "PRAGMA busy_timeout=5000; BEGIN IMMEDIATE; UPDATE modules SET apk_path='$safeApkPath' WHERE module_pkg_name='$modulePackage'; $inserts COMMIT;"
        """.trimIndent()
        return runCatching {
            ProcessBuilder("su", "-c", script)
                .redirectErrorStream(true)
                .start()
                .apply { inputStream.bufferedReader().readText() }
                .waitFor() == 0
        }.getOrDefault(false)
    }
}
