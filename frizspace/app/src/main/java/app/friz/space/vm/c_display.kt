package app.friz.space.vm

import android.graphics.Bitmap
import android.graphics.Color
import java.io.ByteArrayOutputStream
import java.io.EOFException
import java.io.File
import java.io.InputStream

internal fun InputStream.record(limit: Int = 65536): String {
    val line = ByteArrayOutputStream()
    while (line.size() <= limit) {
        val next = read()
        if (next < 0)
            throw EOFException("Motor bağlantısı kesildi.")
        if (next == 10)
            return line.toString("UTF-8").trimEnd('\r')
        line.write(next)
    }
    error("Motor yanıtı çok uzun.")
}

class c_frame_reader {
    private var rgb = ByteArray(0)
    private var previous = ByteArray(0)
    private var colors = IntArray(0)
    private var last: Bitmap? = null
    var blank = false
        private set

    fun read(file: File): Bitmap = file.inputStream().buffered().use { stream ->
        require(stream.record(16) == "P6")
        decode(stream)
    }

    fun decode(stream: InputStream): Bitmap {
        val dimensions = stream.record(32).split(' ')
        require(dimensions.size == 2)
        val width = dimensions[0].toInt()
        val height = dimensions[1].toInt()
        require(width in 1..2048 && height in 1..2048 && stream.record(8) == "255")
        val size = width * height
        if (colors.size != size) {
            rgb = ByteArray(size * 3)
            previous = ByteArray(rgb.size)
            colors = IntArray(size)
            last = null
        }

        var position = 0
        while (position < rgb.size) {
            val count = stream.read(rgb, position, rgb.size - position)
            if (count <= 0)
                throw EOFException("Kare eksik.")
            position += count
        }

        val cached = last
        if (cached != null && cached.width == width && rgb.contentEquals(previous))
            return cached

        var channel = 0
        var brightness = 0
        for (index in colors.indices) {
            val red = rgb[channel++].toInt() and 255
            val green = rgb[channel++].toInt() and 255
            val blue = rgb[channel++].toInt() and 255
            brightness = brightness or red or green or blue
            colors[index] = Color.rgb(red, green, blue)
        }

        blank = brightness == 0
        val recycled = previous
        previous = rgb
        rgb = recycled
        return Bitmap.createBitmap(colors, width, height, Bitmap.Config.ARGB_8888).also { last = it }
    }
}
