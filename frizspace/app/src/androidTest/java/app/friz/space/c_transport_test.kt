package app.friz.space

import android.graphics.Color
import android.os.PowerManager
import androidx.test.platform.app.InstrumentationRegistry
import app.friz.space.vm.*
import java.io.ByteArrayOutputStream
import java.io.File
import org.junit.Assert.*
import org.junit.Test

class c_transport_test {
    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun multiplexed_frames() {
        val connected = """{"QMP":{}}
{"return":{}}
{"event":"RESUME"}
"""
        val frame = "P6\n2 1\n255\n".toByteArray() + byteArrayOf(-1, 0, 0, 0, 0, -1) + "{\"return\":{}}\r\n".toByteArray()
        val output = ByteArrayOutputStream()
        val monitor = c_monitor((connected.toByteArray() + frame + frame).inputStream(), output, context.cacheDir)
        monitor.connect()
        val image = requireNotNull(monitor.capture())
        assertEquals(Color.RED, image.getPixel(0, 0))
        assertEquals(Color.BLUE, image.getPixel(1, 0))
        assertSame(image, monitor.capture())
        assertTrue(monitor.streaming)
        assertFalse(monitor.blank)
    }

    @Test
    fun fallback_deletes_frame() {
        val replies = """{"QMP":{}}
{"return":{}}
{"error":{"desc":"Permission denied"}}
{"return":{}}
"""
        val monitor = c_monitor(replies.byteInputStream(), ByteArrayOutputStream(), context.cacheDir)
        val file = File(context.cacheDir, "frame.ppm")
        file.writeBytes("P6\n1 1\n255\n".toByteArray() + ByteArray(3))
        monitor.connect()
        assertNotNull(monitor.capture())
        assertTrue(monitor.blank)
        assertFalse(monitor.streaming)
        assertFalse(file.exists())
    }

    @Test
    fun preserve_pointer_edges() {
        val queue = c_pointer_queue()
        queue.submit(-1f, 0f, true)
        repeat(200) { queue.submit(0.5f, 0.5f, true) }
        queue.submit(1f, 2f, false)
        assertEquals(pointer_t(0, 0, true), queue.take())
        assertEquals(pointer_t(16383, 16383, true), queue.take())
        assertEquals(pointer_t(32767, 32767, false), queue.take())
        assertNull(queue.take())
    }

    @Test
    fun restart_after_boot() {
        val file = File.createTempFile("guest", ".log", context.cacheDir)
        try {
            val progress = c_boot_progress()
            file.writeText("started service 'zygote'\nprocessing action (sys.boot_completed=1)\n")
            progress.update(file)
            assertTrue(progress.completed)
            file.appendText("Service 'zygote' (pid 2) received SIGKILL\nstarted service 'zygote'\n")
            progress.update(file)
            assertFalse(progress.completed)
            assertEquals(1, progress.restarts)
        } finally {
            file.delete()
        }
    }

    @Test
    fun wait_for_guest_animation() {
        val file = File.createTempFile("boot", ".log", context.cacheDir)
        try {
            val progress = c_boot_progress()
            file.writeText("init: ... started service 'bootanim' has pid 654\nprocessing action (sys.boot_completed=1)\n")
            progress.update(file)
            assertTrue(progress.completed)
            assertFalse(progress.display_ready)
            file.appendText("init: Service 'bootanim' (pid 654) exited with status 0\n")
            progress.update(file)
            assertTrue(progress.display_ready)
        } finally {
            file.delete()
        }
    }

    @Test
    fun thermal_limit() {
        val device = vm_probe_t("16", 36, "arm64-v8a", 8L shl 30, 6L shl 30, 16L shl 30, 8, null, thermal = PowerManager.THERMAL_STATUS_SEVERE)
        assertEquals("Lite", machine_profile_t.select(device).name)
    }
}
