package app.friz.space

import android.graphics.Bitmap
import android.view.WindowInsets
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import app.friz.space.ui.frizspace_theme
import app.friz.space.ui.machine_screen
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class c_fullscreen_test {
    @get:Rule
    val compose = createAndroidComposeRule<c_machine_activity>()

    @Test
    fun fullscreen_boot_surface() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val activity = compose.activity
        compose.runOnUiThread {
            val surface = ComposeView(activity)
            surface.setContent {
                frizspace_theme {
                    machine_screen(null, "Sistem paketleri açılıyor · 3\ntethering\nBu aşamada · 00:06", false, { _, _, _ -> }, {}, {})
                }
            }
            activity.setContentView(surface)
        }

        val menu = compose.onNodeWithContentDescription("Sanal Android menüsü")
        menu.assertIsDisplayed()
        compose.waitForIdle()
        val automation = instrumentation.uiAutomation
        val service = requireNotNull(automation.serviceInfo)
        service.flags = service.flags or android.accessibilityservice.AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS
        automation.serviceInfo = service
        for (attempt in 1..14) {
            val tutorial = automation.windows.mapNotNull { it.root }.flatMap { it.findAccessibilityNodeInfosByText("Got it") }.firstOrNull { it.isClickable && it.text?.toString()?.equals("Got it", true) == true }
            if (tutorial != null) {
                tutorial.performAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_CLICK)
                break
            }
            android.os.SystemClock.sleep(200)
        }
        android.os.SystemClock.sleep(500)
        val bitmap = requireNotNull(instrumentation.uiAutomation.takeScreenshot())
        activity.openFileOutput("fullscreen.png", 0).use { assertTrue(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) }
        compose.runOnUiThread {
            val decor = activity.window.decorView
            val insets = decor.rootWindowInsets
            assertEquals(bitmap.width, decor.width)
            assertEquals(bitmap.height, decor.height)
            assertFalse(insets.isVisible(WindowInsets.Type.statusBars()))
            assertFalse(insets.isVisible(WindowInsets.Type.navigationBars()))
        }
        bitmap.recycle()
        menu.performTouchInput { click() }
        compose.onNodeWithText("Durdur").assertIsDisplayed()
        compose.waitForIdle()
        android.os.SystemClock.sleep(600)
        val controls = requireNotNull(instrumentation.uiAutomation.takeScreenshot())
        activity.openFileOutput("controls.png", 0).use { assertTrue(controls.compress(Bitmap.CompressFormat.PNG, 100, it)) }
        controls.recycle()
        compose.onNodeWithText("Tanılama").performClick()
        compose.onNodeWithText("Oturum raporu").assertIsDisplayed()
        compose.waitForIdle()
        android.os.SystemClock.sleep(500)
        val report = requireNotNull(automation.takeScreenshot())
        activity.openFileOutput("report.png", 0).use { assertTrue(report.compress(Bitmap.CompressFormat.PNG, 100, it)) }
        report.recycle()
    }
}
