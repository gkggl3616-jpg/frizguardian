package app.friz.space.vm

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import android.os.StatFs
import android.os.PowerManager
import android.content.pm.PackageManager

data class vm_probe_t(
    val android_version: String,
    val sdk_version: Int,
    val architecture: String,
    val memory_total: Long,
    val memory_available: Long,
    val storage_available: Long,
    val processors: Int,
    val kvm_api: Int?,
    val gpu: String = "",
    val graphics: String = "",
    val thermal: Int = PowerManager.THERMAL_STATUS_NONE
)

object c_vm_probe {
    private val native_loaded: Boolean = runCatching {
        System.loadLibrary("frizvm_probe")
    }.isSuccess

    private external fun kvm_api(): Int

    fun inspect(context: Context, graphics: Boolean = true): vm_probe_t {
        val activity_manager = context.getSystemService(ActivityManager::class.java)
        val memory = ActivityManager.MemoryInfo()
        activity_manager?.getMemoryInfo(memory)

        val vulkan = context.packageManager.systemAvailableFeatures.firstOrNull { it.name == PackageManager.FEATURE_VULKAN_HARDWARE_VERSION }?.version
        val api = if (vulkan != null) "Vulkan ${vulkan ushr 22}.${(vulkan ushr 12) and 1023}" else "Vulkan yok"
        val gles = activity_manager?.deviceConfigurationInfo?.glEsVersion ?: "?"
        return vm_probe_t(
            Build.VERSION.RELEASE,
            Build.VERSION.SDK_INT,
            Build.SUPPORTED_ABIS.firstOrNull().orEmpty(),
            memory.totalMem,
            memory.availMem,
            StatFs(context.filesDir.path).availableBytes,
            Runtime.getRuntime().availableProcessors(),
            if (native_loaded) runCatching { kvm_api() }.getOrNull() else null,
            if (graphics) runCatching { c_graphics_probe.renderer() }.getOrDefault("Bilinmiyor") else "",
            "GLES $gles · $api",
            context.getSystemService(PowerManager::class.java)?.currentThermalStatus ?: PowerManager.THERMAL_STATUS_NONE
        )
    }
}
