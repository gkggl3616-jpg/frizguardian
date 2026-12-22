package app.friz.space.vm

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import java.io.File
import java.io.InputStream
import java.net.URL
import javax.net.ssl.HttpsURLConnection
import java.security.MessageDigest
import java.util.zip.ZipFile

class c_image_store(private val context: Context) {
    val directory = File(context.noBackupFilesDir, "virtio")
    val engine = File(context.applicationInfo.nativeLibraryDir, "libfrizqemu.so")
    private val staging = File(context.noBackupFilesDir, "virtio-staging")
    private val images = mapOf("vda.qcow2" to 2230976512L, "vdb.qcow2" to 196864L, "efi_vars.fd" to 334848L)

    fun ready() = images.keys.all { File(directory, it).isFile } && File(directory, "firmware.fd").length() == firmware_size

    suspend fun install(uri: Uri?, progress: (Int) -> Unit) {
        require((uri == null || uri.scheme == "content") && !directory.exists())
        staging.deleteRecursively()
        check(staging.mkdir())
        try {
            check(staging.usableSpace >= required_space) { "Kurulum için 6 GiB boş alan gerekiyor." }
            val archive = File(staging, "image.zip")
            val buffer = ByteArray(256 * 1024)
            var copied = 0L
            val total = archive_size + images.values.sum() + firmware_size

            suspend fun transfer(input: InputStream, target: File, length: Long, expected: String? = null) {
                val digest = expected?.let { MessageDigest.getInstance("SHA-256") }
                var size = 0L
                target.outputStream().use { output ->
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val count = input.read(buffer)
                        if (count < 0)
                            break

                        require(count > 0 && size + count <= length)
                        output.write(buffer, 0, count)
                        digest?.update(buffer, 0, count)
                        size += count
                        copied += count
                        progress((copied * 100 / total).toInt())
                    }
                }
                require(size == length)
                if (digest != null)
                    require(digest.digest().joinToString("") { "%02x".format(it) } == expected)
            }

            if (uri == null) {
                val connection = URL(source).openConnection() as HttpsURLConnection
                try {
                    connection.connectTimeout = 20000
                    connection.readTimeout = 45000
                    connection.setRequestProperty("Accept-Encoding", "identity")
                    check(connection.responseCode == 200)
                    connection.inputStream.use { transfer(it, archive, archive_size, archive_hash) }
                } finally {
                    connection.disconnect()
                }
            } else
                requireNotNull(context.contentResolver.openInputStream(uri)).use { transfer(it, archive, archive_size, archive_hash) }

            ZipFile(archive).use { zip ->
                for ((name, length) in images) {
                    val entry = requireNotNull(zip.getEntry("LineageOS_on_arm64.utm/Data/$name"))
                    zip.getInputStream(entry).use { transfer(it, File(staging, name), length) }
                }
            }
            check(archive.delete())
            context.assets.open("firmware.fd").use { transfer(it, File(staging, "firmware.fd"), firmware_size, firmware_hash) }
            check(staging.renameTo(directory))
        } finally {
            staging.deleteRecursively()
        }
    }

    companion object {
        const val source = "https://github.com/jqssun/android-lineage-qemu/releases/download/v2026.12.17/UTM-VM-lineage-24.0-20261217-jqssun-virtio_arm64only.zip"
        private const val archive_hash = "0368b4352f31998647d48e1ddb6a907ac455fa4167751993f562070e669791a4"
        private const val firmware_hash = "5d3147294c56ce8cb636c57c181776a89bc7ba254274c35698dc5795758052d3"
        private const val archive_size = 1123468373L
        private const val firmware_size = 67108864L
        private const val required_space = 6L * 1024 * 1024 * 1024
    }
}
