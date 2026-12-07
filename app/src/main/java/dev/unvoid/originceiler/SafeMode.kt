package dev.unvoid.originceiler

/**
 * 安全模式：一条系统属性决定模块是否完全停摆。
 * 同时响应独立属性 `persist.originceiler.island.safe` 与总紧急属性 `persist.originceiler.safe`。
 */
object SafeMode {
    private const val PROPERTY = "persist.originceiler.island.safe"
    private const val GLOBAL_SAFE_PROPERTY = "persist.originceiler.safe"

    @Volatile
    private var cached: Boolean? = null

    val enabled: Boolean
        get() = cached ?: read().also { cached = it }

    fun invalidate() {
        cached = null
    }

    private fun readProperty(key: String): Boolean = runCatching {
        val cls = Class.forName("android.os.SystemProperties")
        val get = cls.getMethod("get", String::class.java, String::class.java)
        (get.invoke(null, key, "0") as? String)?.trim() == "1"
    }.getOrDefault(false)

    private fun read(): Boolean = readProperty(PROPERTY) || readProperty(GLOBAL_SAFE_PROPERTY)

    fun write(enabled: Boolean): Boolean = runCatching {
        val process = ProcessBuilder(
            "su", "-c", "setprop $PROPERTY ${if (enabled) 1 else 0}"
        ).redirectErrorStream(true).start()
        process.inputStream.bufferedReader().readText()
        process.waitFor()
        cached = null
        readProperty(PROPERTY) == enabled
    }.getOrDefault(false)
}
