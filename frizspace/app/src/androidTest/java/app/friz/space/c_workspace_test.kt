package app.friz.space

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import androidx.test.platform.app.InstrumentationRegistry
import app.friz.guardian.ocr.c_screen_ocr
import app.friz.guardian.scanner.c_native_scanner
import app.friz.guardian.scanner.value_type
import app.friz.space.packages.c_guest_package_store
import app.friz.space.ui.*
import app.friz.space.vm.machine_profile_t
import app.friz.space.vm.vm_probe_t
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class c_workspace_test {
    @Test
    fun adaptive_machine_settings() {
        val gib = 1024L * 1024 * 1024
        val device = vm_probe_t("16", 36, "arm64-v8a", 8 * gib, 5 * gib, 12 * gib, 8, 12)
        val fast = machine_profile_t.select(device)
        assertEquals(3584, fast.memory)
        assertEquals(listOf("-accel", "kvm", "-accel", "tcg,thread=multi,tb-size=256"), fast.acceleration)
        val standard = machine_profile_t.select(device.copy(memory_available = 4 * gib, kvm_api = -1))
        assertFalse(standard.hardware)
        assertEquals(2816, standard.memory)
        val lite = machine_profile_t.select(device.copy(memory_available = 2 * gib, processors = 2, kvm_api = null))
        assertEquals(2, lite.cores)
        assertEquals(2048, lite.memory)
        assertFalse(lite.acceleration.contains("kvm"))
    }

    @Test
    fun boot_progress_handles_partial_lines() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val log = java.io.File.createTempFile("boot", ".log", context.cacheDir)
        val progress = app.friz.space.vm.c_boot_progress()
        try {
            log.writeText("Decompressing/system/apex/com.android.bt.capex to /data\nprocessing action (sys.boot_")
            progress.update(log)
            assertTrue(progress.description().contains("bt"))
            assertFalse(progress.completed)
            log.appendText("completed=1) from init.rc\n")
            progress.update(log)
            assertTrue(progress.completed)
        } finally {
            log.delete()
        }
    }

    @Test
    fun live_filter() {
        val readings = listOf("Coins 91\nXP 191", "Coins 91\nXP 191", "Coins 91")
        val result = app.friz.guardian.ocr.ocr_result_t(readings, app.friz.guardian.ocr.c_numeric_text.candidates(readings), 3)
        val rows = c_live_results.readings(result)
        val exact = search_t("91")
        assertEquals("Altın", rows.single(exact::accepts).label)
        assertFalse(rows.any(exact.copy(input = "191")::accepts))
        assertEquals("Deneyim", rows.single(exact.copy(comparison = comparison_t.greater, threshold = 60)::accepts).label)
        assertEquals(66, rows.last().percent)
    }

    @Test
    fun keypad_filters_and_history() {
        val session = c_scan_session()
        val decimal = search_t().press("±").press("9").press(",").press(",").press("5")
        assertEquals("-9,5", decimal.input)
        assertEquals("9,", decimal.press("Sil").press("±").input)
        assertEquals("", decimal.press("C").input)
        val item = reading_t("Can", "-9.5", false, 3, "HP -9.5")
        assertTrue(decimal.accepts(item))
        assertFalse(decimal.copy(type = value_type.dword).accepts(item))
        assertTrue(decimal.copy(type = value_type.float).accepts(item))
        assertFalse(decimal.accepts(item.copy(approximate = true)))
        assertTrue(search_t("9", comparison_t.smaller).accepts(item))
        assertFalse(search_t("9", comparison_t.at_least).accepts(item))
        assertTrue(decimal.copy(comparison = comparison_t.at_most).accepts(item))
        assertFalse(decimal.copy(comparison = comparison_t.different).accepts(item))
        assertFalse(search_t("-").valid)
        repeat(12) { session.apply_search(search_t(it.toString())) }
        session.apply_search(search_t("8"))
        assertEquals(10, session.history.size)
        assertEquals("8", session.history.first().input)
        session.save(listOf(item, item.copy(agreement = 2)))
        assertEquals(1, session.saved.size)
    }

    @Test
    fun scan_all_types_and_boundaries() {
        for (type in value_type.entries) {
            val pattern = requireNotNull(type.encode("73"))
            val data = pattern + byteArrayOf(-1) + pattern
            assertArrayEquals(intArrayOf(0, pattern.size + 1), c_native_scanner.scan(data, pattern))
            assertTrue(c_native_scanner.scan(ByteArray(0), pattern).isEmpty())
        }

        assertArrayEquals(intArrayOf(0, 1, 2), c_native_scanner.scan(ByteArray(4), ByteArray(2)))
        assertTrue(c_native_scanner.scan(ByteArray(4), byteArrayOf(1)).isEmpty())
    }

    @Test
    fun crop_numeric_label() {
        val bitmap = Bitmap.createBitmap(900, 360, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.WHITE)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 112f
        }
        canvas.drawText("24580", 42f, 148f, paint)
        canvas.drawText("99999", 42f, 320f, paint)
        val result = runBlocking { c_screen_ocr().read(bitmap, Rect(0, 0, 500, 185)) }
        assertTrue(result.candidates.any { it.value == "24580" })
        assertFalse(result.candidates.any { it.value == "99999" })
    }

    @Test
    fun replace_and_remove_import() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val store = c_guest_package_store(context)
        val name = "com.android.settings"
        assertTrue(store.guardian_bundled())
        assertTrue(store.packages().isEmpty())
        assertFalse(store.installed_packages().any { it.package_name == context.packageName })
        try {
            repeat(2) { store.import_installed(name) }
            val transfer = store.prepare_transfer(requireNotNull(store.selected_media()))
            assertTrue(java.io.File(transfer, "base.apk").isFile)
            store.release_transfer(transfer)
            assertEquals(name, store.packages().single().package_name)
            val other = store.installed_packages().first { it.package_name != name }.package_name
            val second = runCatching { c_guest_package_store(context).import_installed(other) }
            assertEquals("Önce mevcut paketi kaldır.", second.exceptionOrNull()?.message)
            assertEquals(name, store.packages().single().package_name)
        } finally {
            store.remove(name)
        }
        assertTrue(store.packages().isEmpty())
        assertTrue(store.installed_packages().any { it.package_name == name })
    }

    @Test
    fun decode_virtio_screen() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val file = java.io.File.createTempFile("frame", ".ppm", context.cacheDir)
        try {
            file.writeBytes("P6\n2 1\n255\n".toByteArray() + byteArrayOf(-1, 0, 0, 0, 0, -1))
            val reader = app.friz.space.vm.c_frame_reader()
            val bitmap = reader.read(file)
            assertEquals(android.graphics.Color.RED, bitmap.getPixel(0, 0))
            assertEquals(android.graphics.Color.BLUE, bitmap.getPixel(1, 0))
            file.writeText("P6\n99999 99999\n255\n")
            assertTrue(runCatching { reader.read(file) }.isFailure)
        } finally {
            file.delete()
        }
    }

    @Test
    fun verify_firmware() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val digest = java.security.MessageDigest.getInstance("SHA-256")
        context.assets.open("firmware.fd").use { stream ->
            val buffer = ByteArray(65536)
            while (true) {
                val count = stream.read(buffer)
                if (count < 0)
                    break
                digest.update(buffer, 0, count)
            }
        }
        assertEquals("5d3147294c56ce8cb636c57c181776a89bc7ba254274c35698dc5795758052d3", digest.digest().joinToString("") { "%02x".format(it) })
    }
}
