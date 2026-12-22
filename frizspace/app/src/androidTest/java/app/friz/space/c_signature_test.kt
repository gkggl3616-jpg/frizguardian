package app.friz.space

import androidx.test.platform.app.InstrumentationRegistry
import app.friz.space.packages.c_archive_verifier
import java.io.File
import java.io.RandomAccessFile
import java.nio.file.Files
import org.junit.Assert.*
import org.junit.Test

class c_signature_test {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val verifier = c_archive_verifier(context.packageManager)

    @Test
    fun split_package_in_reverse_order() {
        val directory = Files.createTempDirectory(context.cacheDir.toPath(), "split").toFile()
        try {
            File(context.dataDir, "split.apk").copyTo(File(directory, "part_0.apk"))
            File(context.dataDir, "loader.apk").copyTo(File(directory, "part_1.apk"))
            val info = verifier.verify(directory)
            assertEquals("app.friz.loader", info.packageName)
            assertEquals("config.friz", info.splitNames?.single())
            assertTrue(File(directory, "base.apk").isFile)
            assertTrue(verifier.same_signers(info, verifier.verify(directory)))
            File(directory, "base.apk").delete()
            assertTrue(runCatching { verifier.verify(directory) }.isFailure)
        } finally {
            directory.deleteRecursively()
        }
    }

    @Test
    fun reject_tampered_apk_and_signer_change() {
        val directory = Files.createTempDirectory(context.cacheDir.toPath(), "sign").toFile()
        try {
            val base = File(directory, "base.apk")
            File(context.dataDir, "loader.apk").copyTo(base)
            val verified = verifier.verify(directory)
            context.assets.open("frizloader.apk").use { input -> base.outputStream().use { input.copyTo(it) } }
            assertFalse(verifier.same_signers(verified, verifier.verify(directory)))
            RandomAccessFile(base, "rw").use { file ->
                file.seek(file.length() / 2)
                val changed = file.read() xor 1
                file.seek(file.length() / 2)
                file.write(changed)
            }
            assertTrue(runCatching { verifier.verify(directory) }.isFailure)
        } finally {
            directory.deleteRecursively()
        }
    }
}
