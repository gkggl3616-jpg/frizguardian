package app.friz.space.vm

import android.os.SystemClock
import android.system.Os
import android.system.OsConstants
import java.io.File

data class metrics_t(
    val frames: Int = 0,
    val memory_mib: Long? = null,
    val cpu_percent: Long? = null,
    val streaming: Boolean = true,
    val hardware: Boolean = false,
    val restarts: Int = 0,
    val warning: String = ""
)

class c_engine_metrics(monitor: c_monitor) {
    private val ticks = Os.sysconf(OsConstants._SC_CLK_TCK).coerceAtLeast(1)
    private val page_size = Os.sysconf(OsConstants._SC_PAGESIZE)
    private val hardware = monitor.request("query-kvm").optJSONObject("return")?.optBoolean("enabled") == true
    private val cpu = monitor.request("query-cpus-fast").optJSONArray("return")?.optJSONObject(0)?.optInt("thread-id")
    private val process = runCatching {
        val group = File("/proc/$cpu/status").useLines { lines -> lines.first { it.startsWith("Tgid:") }.substringAfter(':').trim().toInt() }
        File("/proc/$group/stat")
    }.getOrNull()
    private var previous_ticks: Long? = null
    private var previous_time = SystemClock.elapsedRealtime()
    private var frames = 0

    fun sample(changed: Boolean, streaming: Boolean, restarts: Int, warning: String): metrics_t? {
        if (changed)
            frames++

        val now = SystemClock.elapsedRealtime()
        val elapsed = now - previous_time
        if (elapsed < 1000)
            return null

        val fields = runCatching { process?.readText()?.substringAfterLast(") ")?.split(' ') }.getOrNull()
        val total = fields?.let { it.getOrNull(11)?.toLongOrNull()?.plus(it.getOrNull(12)?.toLongOrNull() ?: 0) }
        val rss = fields?.getOrNull(21)?.toLongOrNull()?.let { it * page_size / 1048576 }
        val cpu_load = previous_ticks?.let { before -> total?.let { (it - before).coerceAtLeast(0) * 100000 / (elapsed * ticks) } }
        val measurement = metrics_t((frames * 1000L / elapsed).toInt(), rss, cpu_load, streaming, hardware, restarts, warning)
        previous_time = now
        previous_ticks = total
        frames = 0
        return measurement
    }
}
