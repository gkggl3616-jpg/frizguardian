package app.friz.space.vm

import android.graphics.Bitmap
import org.json.JSONObject
import java.io.File
import java.io.InputStream
import java.io.OutputStream

class c_monitor(input: InputStream, output: OutputStream, directory: File) {
    private val reader = input.buffered(64 * 1024)
    private val writer = output.bufferedWriter()
    private val pixels = c_frame_reader()
    private val temporary = File(directory, "frame.ppm")
    private var current: Bitmap? = null
    var streaming = true
        private set
    val blank get() = pixels.blank

    fun connect() {
        check(response().has("QMP"))
        check(request("qmp_capabilities").has("return"))
    }

    private fun response(): JSONObject {
        while (true) {
            val line = reader.record()
            if (line == "P6") {
                current = pixels.decode(reader)
                continue
            }
            val packet = JSONObject(line)
            if (!packet.has("event"))
                return packet
        }
    }

    fun request(name: String, arguments: String = "{}"): JSONObject {
        writer.write("""{"execute":"$name","arguments":$arguments}""")
        writer.newLine()
        writer.flush()
        return response()
    }

    fun capture(): Bitmap? {
        if (streaming) {
            current = null
            val reply = request("screendump", """{"filename":"/proc/self/fd/1"}""")
            if (reply.has("return") && current != null)
                return current
            if (reply.optJSONObject("error")?.optString("desc")?.contains("no surface") == true)
                return null
            streaming = false
        }

        if (!request("screendump", """{"filename":"frame.ppm"}""").has("return"))
            return null

        try {
            return pixels.read(temporary)
        } finally {
            temporary.delete()
        }
    }
}
