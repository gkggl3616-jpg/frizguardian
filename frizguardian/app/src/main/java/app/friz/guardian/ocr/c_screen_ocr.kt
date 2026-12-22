package app.friz.guardian.ocr

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import kotlin.math.roundToInt

class c_screen_ocr {
    suspend fun read(source: Bitmap, area: Rect): ocr_result_t {
        require(area.left >= 0 && area.top >= 0 && area.right <= source.width && area.bottom <= source.height)
        require(area.width() >= minimum_region && area.height() >= minimum_region)

        val cropped = Bitmap.createBitmap(source, area.left, area.top, area.width(), area.height())
        val enhanced = enhance(cropped, false)
        val inverted = enhance(cropped, true)
        val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        val readings = mutableListOf<String>()

        try {
            for (image in listOf(cropped, enhanced, inverted)) {
                try {
                    readings.add(recognizer.process(InputImage.fromBitmap(image, 0)).await().text)
                } catch (exception: CancellationException) {
                    throw exception
                } catch (exception: Exception) {
                    continue
                }
            }

            check(readings.isNotEmpty())

            return ocr_result_t(
                readings.filter(String::isNotBlank).distinct(),
                c_numeric_text.candidates(readings),
                readings.size
            )
        } finally {
            recognizer.close()
        }
    }

    private fun enhance(source: Bitmap, invert: Boolean): Bitmap {
        val longest = maxOf(source.width, source.height)
        val scale = (target_edge.toFloat() / longest).coerceAtLeast(1f).coerceAtMost(maximum_upscale)

        val width = (source.width * scale).roundToInt()
        val height = (source.height * scale).roundToInt()
        val result = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)

        val saturation = ColorMatrix().apply { setSaturation(0f) }
        val contrast = 1.5f
        val brightness = 128f * (1f - contrast)
        val contrast_matrix = ColorMatrix(floatArrayOf(
            contrast, 0f, 0f, 0f, brightness,
            0f, contrast, 0f, 0f, brightness,
            0f, 0f, contrast, 0f, brightness,
            0f, 0f, 0f, 1f, 0f
        ))

        saturation.postConcat(contrast_matrix)

        if (invert)
            saturation.postConcat(ColorMatrix(floatArrayOf(
                -1f, 0f, 0f, 0f, 255f,
                0f, -1f, 0f, 0f, 255f,
                0f, 0f, -1f, 0f, 255f,
                0f, 0f, 0f, 1f, 0f
            )))

        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            colorFilter = ColorMatrixColorFilter(saturation)
        }

        Canvas(result).drawBitmap(source, null, RectF(0f, 0f, width.toFloat(), height.toFloat()), paint)
        return result
    }

    companion object {
        const val minimum_region = 4
        private const val target_edge = 1200
        private const val maximum_upscale = 3f
    }
}
