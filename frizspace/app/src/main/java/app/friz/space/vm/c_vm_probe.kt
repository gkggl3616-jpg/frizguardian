package app.friz.space.vm

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import android.os.StatFs

data class vm_probe_t(
    val android_version: String,
    val sdk_version: Int,
    val architecture: String,
    val memory_total: Long,
    val memory_available: Long,
    val storage_available: Long,
    val processors: Int,
    val kvm_api: Int?
)

object c_vm_probe {
    private val native_loaded: Boolean = runCatching {
        System.loadLibrary("frizvm_probe")
    }.isSuccess

    private external fun kvm_api(): Int

    fun inspect(context: Context): vm_probe_t {
        val activity_manager = context.getSystemService(ActivityManager::class.java)
        val memory = ActivityManager.MemoryInfo()
        activity_manager?.getMemoryInfo(memory)

        return vm_probe_t(
            Build.VERSION.RELEASE,
            Build.VERSION.SDK_INT,
            Build.SUPPORTED_ABIS.firstOrNull().orEmpty(),
            memory.totalMem,
            memory.availMem,
            StatFs(context.filesDir.path).availableBytes,
            Runtime.getRuntime().availableProcessors(),
            if (native_loaded) runCatching { kvm_api() }.getOrNull() else null
        )
    }
}
