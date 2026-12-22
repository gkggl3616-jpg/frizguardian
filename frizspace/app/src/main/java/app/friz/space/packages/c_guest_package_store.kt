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
    private val verifier = c_archive_verifier(package_manager)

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

    fun import_files(uris: List<Uri>): guest_package_t {
        require(uris.size in 1..maximum_parts && uris.distinct().size == uris.size && uris.all { it.scheme == "content" })
        return stage { directory ->
            var remaining = maximum_transfer
            for ((index, uri) in uris.withIndex()) {
                val stream = requireNotNull(context.contentResolver.openInputStream(uri))
                remaining -= stream.use { copy_apk(it, File(directory, "part_$index.apk"), remaining) }
            }
        }
    }

    @Suppress("DEPRECATION")
    fun import_installed(package_name: String): guest_package_t {
        require(package_name != context.packageName && package_name != guardian_package)
        require(installed_packages().any { it.package_name == package_name })

        val application = package_manager.getApplicationInfo(package_name, 0)
        val paths = listOf(application.sourceDir) + application.splitSourceDirs.orEmpty()

        require(paths.size in 1..maximum_parts)
        return stage { directory ->
            var remaining = maximum_transfer
            for ((index, path) in paths.withIndex()) {
                val destination = File(directory, if (index == 0) base_apk else "split_$index.apk")
                remaining -= File(path).inputStream().use { copy_apk(it, destination, remaining) }
            }
        }
    }

    private fun copy_apk(source: InputStream, destination: File, remaining: Long): Long {
        val available = minOf(remaining, requireNotNull(destination.parentFile).usableSpace - reserve_bytes)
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
        return copied
    }

    fun remove(package_name: String) = synchronized(slot_lock) {
        val directory = preferences.getString(package_name, null)?.let(::stored_directory)

        if (preferences.edit().remove(package_name).commit())
            directory?.takeUnless { it == mounted }?.deleteRecursively()
    }

    fun selected_media(): String? = synchronized(slot_lock) { preferences.all.values.singleOrNull() as? String }

    fun prepare_transfer(expected: String): File = synchronized(slot_lock) {
        check(selected_media() == expected)
        val selected = preferences.all.entries.single()
        val source = requireNotNull(stored_directory(selected.value as String))
        val files = requireNotNull(source.listFiles())
        require(files.size in 1..maximum_parts && files.sumOf { it.length() } in 1L..maximum_transfer)
        require(verifier.verify(source).packageName == selected.key)
        check(mounted == null)
        if (files.size == 1) {
            mounted = source
            return@synchronized source
        }
        val transfer = File(context.noBackupFilesDir, "guest_usb")
        transfer.deleteRecursively()
        check(transfer.mkdir())
        try {
            for (file in files)
                file.inputStream().use { copy_apk(it, File(transfer, file.name), file.length()) }
            context.assets.open("frizloader.apk").use { input ->
                File(transfer, "FrizLoader.apk").outputStream().use { input.copyTo(it) }
            }
            mounted = transfer
            transfer
        } catch (exception: Exception) {
            transfer.deleteRecursively()
            throw exception
        }
    }

    fun release_transfer(directory: File) = synchronized(slot_lock) {
        if (directory != mounted)
            return@synchronized
        mounted = null
        if (directory.name !in preferences.all.values)
            directory.deleteRecursively()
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

            val verified = verifier.verify(directory)
            val application = read_package(directory) ?: throw IllegalArgumentException("Invalid APK")
            require(application.package_name != context.packageName && application.package_name != guardian_package && application.package_name != loader_package)

            check(preferences.all.keys.all { it == application.package_name }) { "Önce mevcut paketi kaldır." }
            val previous = preferences.getString(application.package_name, null)?.let(::stored_directory)
            if (previous != null)
                require(verifier.same_signers(verified, verifier.verify(previous)))
            check(preferences.edit().putString(application.package_name, directory.name).commit())

            committed = true
            previous?.takeIf { it != directory && it != mounted }?.deleteRecursively()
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
        private var mounted: File? = null
        const val guardian_package = "app.friz.guardian"
        private const val loader_package = "app.friz.loader"
        private const val maximum_parts = 128
        private const val maximum_transfer = 480L * 1024 * 1024
        private const val reserve_bytes = 128L * 1024 * 1024
        private const val copy_buffer_size = 64 * 1024
        private const val base_apk = "base.apk"
    }
}
