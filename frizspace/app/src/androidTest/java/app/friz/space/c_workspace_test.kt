package app.friz.space

import androidx.activity.compose.setContent
import android.content.Intent
import android.view.WindowInsets
import app.friz.space.ui.frizspace_theme
import app.friz.space.ui.machine_screen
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
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class c_workspace_test {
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
    fun fullscreen_boot_surface() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val screenshot = instrumentation.uiAutomation
        val intent = Intent(context, c_machine_activity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val activity = instrumentation.startActivitySync(intent) as c_machine_activity
        try {
            instrumentation.runOnMainSync {
                activity.setContent {
                    frizspace_theme {
                        machine_screen(null, "Sistem paketleri açılıyor · 3\ntethering\nBu aşamada · 00:06", false, { _, _, _ -> }, {}, {})
                    }
                }
            }
            instrumentation.waitForIdleSync()
            val deadline = android.os.SystemClock.elapsedRealtime() + 8000
            var hidden = false
            while (!hidden && android.os.SystemClock.elapsedRealtime() < deadline) {
                instrumentation.runOnMainSync {
                    val insets = activity.window.decorView.rootWindowInsets
                    hidden = insets != null && !insets.isVisible(WindowInsets.Type.statusBars()) && !insets.isVisible(WindowInsets.Type.navigationBars())
                }
                android.os.SystemClock.sleep(100)
            }
            android.os.SystemClock.sleep(900)
            val bitmap = requireNotNull(screenshot.takeScreenshot())
            context.openFileOutput("fullscreen.png", 0).use { assertTrue(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) }
            instrumentation.runOnMainSync {
                val insets = activity.window.decorView.rootWindowInsets
                assertEquals(bitmap.width, activity.window.decorView.width)
                assertEquals(bitmap.height, activity.window.decorView.height)
                assertFalse("Durum çubuğu açık", insets.isVisible(WindowInsets.Type.statusBars()))
                assertFalse("Gezinme çubuğu açık", insets.isVisible(WindowInsets.Type.navigationBars()))
            }
            bitmap.recycle()
            val density = activity.resources.displayMetrics.density
            val margin = (36 * density).toInt()
            val decor = activity.window.decorView
            val cutout = decor.rootWindowInsets.displayCutout
            val x = decor.width - margin - (cutout?.safeInsetRight ?: 0)
            val y = margin + (cutout?.safeInsetTop ?: 0)
            val tap = screenshot.executeShellCommand("input tap $x $y")
            android.os.ParcelFileDescriptor.AutoCloseInputStream(tap).use { it.readBytes() }
            val timeout = android.os.SystemClock.elapsedRealtime() + 5000
            var opened = false
            while (!opened && android.os.SystemClock.elapsedRealtime() < timeout) {
                android.os.SystemClock.sleep(200)
                opened = screenshot.rootInActiveWindow?.findAccessibilityNodeInfosByText("Durdur")?.isNotEmpty() == true
            }
            assertTrue("Dokununca sanal Android menüsü açılmalı", opened)
        } finally {
            instrumentation.runOnMainSync { activity.finish() }
        }
    }

    @Test
    fun live_filter() {
        val readings = listOf("Coins 91\nXP 191", "Coins 91\nXP 191", "Coins 91")
        val result = app.friz.guardian.ocr.ocr_result_t(readings, app.friz.guardian.ocr.c_numeric_text.candidates(readings), 3)
        val filter = app.friz.space.ui.c_live_results
        assertEquals(listOf("Altın · 91 · %100"), filter.matches(result, "91", 90))
        assertTrue(filter.matches(result, "191", 90).isEmpty())
        assertEquals("Deneyim · 191 · %66", filter.matches(result, "", 60).last())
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
