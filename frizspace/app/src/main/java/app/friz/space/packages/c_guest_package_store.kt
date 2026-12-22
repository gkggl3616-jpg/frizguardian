package app.friz.space.packages

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import java.io.File
import java.io.InputStream
import java.nio.file.Files
import java.util.Locale

class c_guest_package_store(private val context: Context) {
    private val root = File(context.filesDir, "guest_packages").apply { mkdirs() }
    private val preferences = context.getSharedPreferences("guest_packages", Context.MODE_PRIVATE)
    private val package_manager = context.packageManager

    fun packages(): List<guest_package_t> = synchronized(slot_lock) {
        preferences.all.values.mapNotNull { value ->
            val directory = (value as? String)?.let(::stored_directory) ?: return@mapNotNull null
            read_package(directory)
        }.sortedBy { it.display_name.lowercase(Locale.getDefault()) }
    }

    @Suppress("DEPRECATION")
    fun installed_packages(): List<installed_package_t> {
        val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val results = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU)
            package_manager.queryIntentActivities(launcher, PackageManager.ResolveInfoFlags.of(0L))
        else
            package_manager.queryIntentActivities(launcher, 0)

        return results.asSequence()
            .filter { it.activityInfo.packageName != context.packageName && it.activityInfo.packageName != guardian_package }
            .map { installed_package_t(it.activityInfo.packageName, it.loadLabel(package_manager).toString()) }
            .distinctBy { it.package_name }
            .sortedBy { it.display_name.lowercase(Locale.getDefault()) }
            .toList()
    }

    fun import_file(uri: Uri): guest_package_t {
        require(uri.scheme == "content")

        return stage { directory ->
            val stream = context.contentResolver.openInputStream(uri) ?: throw IllegalArgumentException("APK unavailable")

            stream.use { source ->
                copy_apk(source, File(directory, base_apk))
            }
        }
    }

    @Suppress("DEPRECATION")
    fun import_installed(package_name: String): guest_package_t {
        require(package_name != context.packageName && package_name != guardian_package)
        require(installed_packages().any { it.package_name == package_name })

        val application = package_manager.getApplicationInfo(package_name, 0)
        val paths = listOf(application.sourceDir) + application.splitSourceDirs.orEmpty()

        return stage { directory ->
            for ((index, path) in paths.withIndex()) {
                val destination = File(directory, if (index == 0) base_apk else "split_$index.apk")
                File(path).inputStream().use { source ->
                    copy_apk(source, destination)
                }
            }
        }
    }

    private fun copy_apk(source: InputStream, destination: File) {
        val available = requireNotNull(destination.parentFile).usableSpace - reserve_bytes
        require(available > 0)
        val buffer = ByteArray(copy_buffer_size)
        var copied = 0L

        destination.outputStream().buffered().use { output ->
            while (true) {
                val count = source.read(buffer)
                if (count < 0)
                    break

                require(count > 0 && copied + count <= available)
                output.write(buffer, 0, count)
                copied += count
            }
        }
        require(copied > 0)
    }

    fun remove(package_name: String) = synchronized(slot_lock) {
        val directory = preferences.getString(package_name, null)?.let(::stored_directory)

        if (preferences.edit().remove(package_name).commit())
            directory?.deleteRecursively()
    }

    fun transfer_directory(): File? = synchronized(slot_lock) {
        val name = preferences.all.values.singleOrNull() as? String ?: return@synchronized null
        val directory = stored_directory(name) ?: return@synchronized null
        val file = directory.listFiles()?.singleOrNull() ?: return@synchronized null
        directory.takeIf { file.name == base_apk && file.isFile && file.length() in 1L..maximum_transfer }
    }

    fun guardian_bundled(): Boolean =
        runCatching { context.assets.open("frizguardian.apk").use { it.read() >= 0 } }.getOrDefault(false)

    private fun stage(copy: (File) -> Unit): guest_package_t {
        synchronized(slot_lock) { return stage_locked(copy) }
    }

    private fun stage_locked(copy: (File) -> Unit): guest_package_t {
        val directory = Files.createTempDirectory(root.toPath(), "package_").toFile()
        var committed = false

        try {
            copy(directory)

            val application = read_package(directory) ?: throw IllegalArgumentException("Invalid APK")
            require(application.package_name != context.packageName && application.package_name != guardian_package)

            check(preferences.all.keys.all { it == application.package_name }) { "Önce mevcut paketi kaldır." }
            val previous = preferences.getString(application.package_name, null)?.let(::stored_directory)
            check(preferences.edit().putString(application.package_name, directory.name).commit())

            committed = true
            previous?.takeIf { it != directory }?.deleteRecursively()
            return application
        } finally {
            if (!committed)
                directory.deleteRecursively()
        }
    }

    @Suppress("DEPRECATION")
    private fun read_package(directory: File): guest_package_t? {
        val base = File(directory, base_apk)
        val package_info = package_manager.getPackageArchiveInfo(base.path, 0) ?: return null
        val application = package_info.applicationInfo ?: return null

        application.sourceDir = base.path
        application.publicSourceDir = base.path

        val apks = directory.listFiles { file -> file.isFile && file.extension == "apk" }.orEmpty()
        val icon = runCatching { application.loadIcon(package_manager) }.getOrNull()
        val label = runCatching { application.loadLabel(package_manager).toString() }.getOrDefault(package_info.packageName)

        return guest_package_t(package_info.packageName, label, package_info.versionName.orEmpty(), apks.sumOf { it.length() }, apks.size, icon)
    }

    private fun stored_directory(name: String): File? {
        val directory = File(root, name).canonicalFile

        return directory.takeIf { it.parentFile == root.canonicalFile && it.isDirectory && it.name.startsWith("package_") }
    }

    companion object {
        private val slot_lock = Any()
        const val guardian_package = "app.friz.guardian"
        private const val maximum_transfer = 480L * 1024 * 1024
        private const val reserve_bytes = 128L * 1024 * 1024
        private const val copy_buffer_size = 64 * 1024
        private const val base_apk = "base.apk"
    }
}
