package app.friz.space.vm

import android.content.Context
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import java.io.File
import java.io.InputStream
import java.security.MessageDigest
import java.util.zip.ZipInputStream

class c_image_store(private val context: Context) {
    val directory = File(context.noBackupFilesDir, "virtio")
    val engine = File(context.applicationInfo.nativeLibraryDir, "libfrizqemu.so")
    val checkpoint by lazy { c_checkpoint(directory, "${context.applicationInfo.sourceDir}:${engine.length()}") }
    private val staging = File(context.noBackupFilesDir, "virtio-staging")
    private val images = mapOf("vda.qcow2" to 2230976512L, "vdb.qcow2" to 196864L, "efi_vars.fd" to 334848L)

    private val checksums = mapOf(
        "vda.qcow2" to "39a5f985757bf53b02198e97f13b69f85e4f9b99b0e11b8e3156251abd647e6b",
        "vdb.qcow2" to "de001102cbc8ff7aa8eb6c69d750cf22b94104935a0de6277ec5f24509927745",
        "efi_vars.fd" to "f5b7f83db14d73152824a5d79f8f42050c4ed196705a0e759730f43a2ec13f23"
    )

    fun ready() = images.keys.all { File(directory, it).isFile } && File(directory, "firmware.fd").length() == firmware_size

    suspend fun install(progress: (Int) -> Unit) {
        require(!directory.exists())
        staging.deleteRecursively()
        check(staging.mkdir())
        try {
            check(staging.usableSpace >= required_space) { "Kurulum için 5 GiB boş alan gerekiyor." }
            val buffer = ByteArray(256 * 1024)
            var copied = 0L
            val total = images.values.sum() + firmware_size

            suspend fun transfer(input: InputStream, target: File, length: Long, expected: String) {
                val digest = MessageDigest.getInstance("SHA-256")
                var size = 0L
                target.outputStream().use { output ->
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val count = input.read(buffer)
                        if (count < 0)
                            break

                        require(count > 0 && size + count <= length)
                        output.write(buffer, 0, count)
                        digest.update(buffer, 0, count)
                        size += count
                        copied += count
                        progress((copied * 100 / total).toInt())
                    }
                }
                require(size == length)
                require(digest.digest().joinToString("") { "%02x".format(it) } == expected)
            }

            val pending = images.toMutableMap()
            context.assets.open("system.zip").buffered(buffer.size).use { source ->
                ZipInputStream(source).use { archive ->
                    while (pending.isNotEmpty()) {
                        val entry = requireNotNull(archive.nextEntry)
                        val name = entry.name.removePrefix("LineageOS_on_arm64.utm/Data/")
                        val length = requireNotNull(pending.remove(name))
                        transfer(archive, File(staging, name), length, checksums.getValue(name))
                        archive.closeEntry()
                    }
                }
            }
            context.assets.open("firmware.fd").use { transfer(it, File(staging, "firmware.fd"), firmware_size, firmware_hash) }
            check(staging.renameTo(directory))
        } finally {
            staging.deleteRecursively()
        }
    }

    companion object {
        private const val firmware_hash = "5d3147294c56ce8cb636c57c181776a89bc7ba254274c35698dc5795758052d3"
        private const val firmware_size = 67108864L
        private const val required_space = 5L * 1024 * 1024 * 1024
    }
}
