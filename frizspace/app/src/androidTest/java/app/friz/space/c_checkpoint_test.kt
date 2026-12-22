package app.friz.space

import androidx.test.platform.app.InstrumentationRegistry
import app.friz.space.vm.*
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.file.Files
import org.junit.Assert.*
import org.junit.Test

class c_checkpoint_test {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val profile = machine_profile_t("Standart", 2816, 4, 486, 864, 192, false)

    @Test
    fun restore_once_with_matching_runtime() {
        val directory = Files.createTempDirectory(context.cacheDir.toPath(), "session").toFile()
        try {
            val checkpoint = c_checkpoint(directory, "runtime")
            checkpoint.remember(profile, "package_123")
            assertEquals(saved_machine_t(profile, "package_123"), checkpoint.read())
            assertNull(c_checkpoint(directory, "different").read())
            val stream = ByteArrayOutputStream()
            val replies = """{"return":"friz_resume"}
{"return":""}
{"return":""}
{"return":{}}
"""
            val monitor = c_monitor(replies.byteInputStream(), stream, directory)
            checkpoint.restore(monitor)
            val requests = stream.toString("UTF-8")
            assertTrue(requests.indexOf("loadvm friz_resume") < requests.indexOf("delvm friz_resume"))
            assertTrue(requests.contains("\"cont\""))
            assertFalse(checkpoint.available)
            assertTrue(runCatching { checkpoint.restore(monitor) }.isFailure)
        } finally {
            directory.deleteRecursively()
        }
    }

    @Test
    fun failed_restore_does_not_start_cpu() {
        val directory = Files.createTempDirectory(context.cacheDir.toPath(), "session").toFile()
        try {
            val checkpoint = c_checkpoint(directory, "runtime")
            checkpoint.remember(profile, "")
            val stream = ByteArrayOutputStream()
            val replies = """{"return":"friz_resume"}
{"return":"Error loading snapshot"}
"""
            val monitor = c_monitor(replies.byteInputStream(), stream, directory)
            assertTrue(runCatching { checkpoint.restore(monitor) }.isFailure)
            assertTrue(checkpoint.available)
            assertFalse(stream.toString("UTF-8").contains("\"cont\""))
            File(directory, "resume.json").writeBytes(byteArrayOf(1, 2, 3))
            assertNull(checkpoint.read())
        } finally {
            directory.deleteRecursively()
        }
    }
}
