package app.friz.space.vm

data class machine_profile_t(
    val name: String,
    val memory: Int,
    val cores: Int,
    val width: Int,
    val height: Int,
    val cache: Int,
    val hardware: Boolean
) {
    val acceleration: List<String>
        get() {
            val software = listOf("-accel", "tcg,thread=multi,tb-size=$cache")
            return if (hardware) listOf("-accel", "kvm") + software else software
        }

    companion object {
        private const val mib = 1024L * 1024
        private const val kvm_version = 12

        fun select(device: vm_probe_t): machine_profile_t {
            val total = device.memory_total / mib
            val free = device.memory_available / mib
            val hardware = device.kvm_api == kvm_version
            val cores = device.processors.coerceIn(1, 4)
            if (device.thermal >= android.os.PowerManager.THERMAL_STATUS_MODERATE)
                return machine_profile_t("Lite", 2048, minOf(cores, 2), 432, 768, 128, hardware)
            return when {
                total >= 7500 && free >= 4608 && cores == 4 -> machine_profile_t("Performans", 3584, cores, 540, 960, 256, hardware)
                total >= 5500 && free >= 3456 -> machine_profile_t("Standart", 2816, cores, 486, 864, 192, hardware)
                else -> machine_profile_t("Lite", 2048, minOf(cores, 2), 432, 768, 128, hardware)
            }
        }
    }
}
