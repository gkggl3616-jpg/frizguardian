package app.friz.space

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import androidx.compose.runtime.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import app.friz.space.ui.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class c_overlay_test {
    @get:Rule
    val compose = createAndroidComposeRule<c_machine_activity>()

    private fun capture(name: String) {
        compose.waitForIdle()
        val bitmap = compose.onRoot().captureToImage().asAndroidBitmap()
        compose.activity.openFileOutput(name, 0).use { assertTrue(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) }
    }

    private fun test_image(): Bitmap {
        val image = Bitmap.createBitmap(540, 960, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(image)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        canvas.drawColor(Color.rgb(20, 34, 48))
        paint.color = Color.rgb(246, 251, 255)
        canvas.drawRoundRect(38f, 76f, 502f, 226f, 20f, 20f, paint)
        paint.color = Color.BLACK
        paint.textSize = 70f
        canvas.drawText("Coins 91", 115f, 176f, paint)
        paint.color = Color.LTGRAY
        paint.textSize = 26f
        canvas.drawText("FrizSpace  /  OCR testi", 110f, 367f, paint)
        return image
    }

    @Test
    fun select_filter_and_save() {
        val image = test_image()
        val session = c_scan_session()
        val activity = compose.activity
        compose.runOnUiThread {
            activity.setContentView(ComposeView(activity).apply {
                setContent {
                    frizspace_theme {
                        var open by remember { mutableStateOf(false) }
                        if (open)
                            live_scan(image, session) { open = false }
                        else
                            machine_screen(image, "Test", true, { _, _, _ -> }, { open = true }, {})
                    }
                }
            })
        }
        val toggle = compose.onNodeWithContentDescription("FrizGuardian aramasını aç")
        toggle.performClick()
        compose.onNodeWithContentDescription("Sanal ekranda alan seç").performTouchInput {
            swipe(Offset(width * 0.08f, height * 0.083f), Offset(width * 0.914f, height * 0.23f), 500)
        }
        compose.onNodeWithContentDescription("Tuş 9").performClick()
        compose.onNodeWithContentDescription("Tuş 1").performClick()
        compose.onNodeWithText("91").assertIsDisplayed()
        capture("search.png")
        compose.onNodeWithText("Otomatik").performClick()
        compose.onNodeWithContentDescription("DWORD hakkında bilgi").performClick()
        compose.onNodeWithText("DWORD").assertExists()
        compose.onNodeWithText("Kapat").performClick()
        compose.onNodeWithText("DWORD", substring = true).performClick()
        compose.onNodeWithText("Ara").performClick()
        compose.waitUntil(30000) { compose.onAllNodesWithContentDescription("Seç 91").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithContentDescription("Seç 91").performClick()
        capture("matches.png")
        compose.onNodeWithText("Kaydet").performClick()
        compose.onNodeWithContentDescription("Küçült").performClick()
        toggle.performClick()
        compose.onNodeWithText("Kayıt · 1").performClick()
        compose.onNodeWithContentDescription("Kaydı kaldır 91").assertIsDisplayed()
        compose.runOnIdle { assertEquals("91", session.saved.single().value) }
    }

    @Test
    fun practice_bulk_save_and_details() {
        val activity = compose.activity
        compose.runOnUiThread {
            activity.setContentView(ComposeView(activity).apply {
                setContent { frizspace_theme { guardian_practice({}, {}) } }
            })
        }
        compose.waitUntil(30000) { compose.onAllNodesWithContentDescription("Seç 91").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithContentDescription("Tümünü seç veya bırak").performClick()
        compose.onNodeWithText("seçili", substring = true).assertIsDisplayed()
        capture("bulk.png")
        compose.onNodeWithText("Kaydet").performClick()
        compose.onNodeWithText("Kayıt ·", substring = true).performClick()
        compose.onNodeWithText("91").performClick()
        compose.onNodeWithText("Uyumlu sayı biçimleri", substring = true).assertExists()
        compose.onNodeWithText("Kapat").performClick()
        compose.onNodeWithContentDescription("Tümünü seç veya bırak").performClick()
        compose.onNodeWithText("Kaldır").performClick()
        compose.onNodeWithText("Kayıt · 0").assertExists()
    }
}
