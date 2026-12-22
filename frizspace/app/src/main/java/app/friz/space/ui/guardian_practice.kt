package app.friz.space.ui

import android.graphics.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember

private object c_practice_board {
    val area = Rect(154, 148, 604, 566)
    private val lines = listOf("Coins 91", "XP 1240", "HP 75", "Level 12")
    private val colors = intArrayOf(0xffffc568.toInt(), 0xff77c2ff.toInt(), 0xffff8795.toInt(), 0xff8ee4c9.toInt())

    fun render(): Bitmap {
        val bitmap = Bitmap.createBitmap(720, 1480, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.shader = LinearGradient(0f, 0f, 510f, 1240f, intArrayOf(0xff0a1421.toInt(), 0xff172c40.toInt(), 0xff060e18.toInt()), null, Shader.TileMode.CLAMP)
        canvas.drawPaint(paint)
        paint.shader = null
        paint.color = 0xff6aecd3.toInt()
        paint.typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        paint.textSize = 23f
        paint.letterSpacing = 0.12f
        canvas.drawText("FRIZGUARDIAN", 45f, 86f, paint)
        paint.color = 0xffc3d3e9.toInt()
        paint.textAlign = Paint.Align.RIGHT
        canvas.drawText("ALIŞTIRMA", 674f, 86f, paint)
        paint.textAlign = Paint.Align.LEFT
        paint.letterSpacing = 0f
        paint.color = 0xff0c1724.toInt()
        canvas.drawRoundRect(40f, 124f, 680f, 590f, 28f, 28f, paint)
        for ((index, line) in lines.withIndex()) {
            val y = 199f + 105f * index
            paint.color = colors[index]
            paint.alpha = 38
            canvas.drawCircle(104f, y, 31f, paint)
            paint.color = colors[index]
            paint.strokeWidth = 5f
            paint.style = Paint.Style.STROKE
            canvas.drawCircle(104f, y, 15f, paint)
            paint.style = Paint.Style.FILL
            canvas.drawCircle(104f, y, 5f, paint)
            paint.color = Color.WHITE
            paint.textSize = 52f
            canvas.drawText(line, 194f, y + 17f, paint)
        }
        paint.color = 0xffadc3da.toInt()
        paint.textSize = 24f
        paint.textAlign = Paint.Align.CENTER
        canvas.drawText("Büyütece dokun ve 91 ara", 360f, 650f, paint)
        return bitmap
    }
}

@Composable
fun guardian_practice(files: () -> Unit, close: () -> Unit) {
    val image = remember { c_practice_board.render() }
    val session = remember { c_scan_session().apply { region = Rect(c_practice_board.area) } }
    live_scan(image, session, files, close)
}
