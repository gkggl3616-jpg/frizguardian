package app.friz.space.vm

import android.graphics.Bitmap
import java.io.File
import java.io.RandomAccessFile
import java.util.concurrent.ConcurrentLinkedQueue
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import org.json.JSONObject

class c_virtual_machine(private val store: c_image_store, private val transfer: File? = null) {
    private val events = ConcurrentLinkedQueue<String>()
    @Volatile private var process: Process? = null
    @Volatile private var stopping = false
    private val command = listOf(
        store.engine.absolutePath, "-machine", "virt,gic-version=3", "-accel", "tcg,thread=multi", "-cpu", "max",
        "-smp", "4", "-m", "3072", "-nodefaults", "-nic", "none", "-display", "none", "-qmp", "stdio",
        "-serial", "file:serial.log", "-drive", "if=pflash,format=raw,readonly=on,file=firmware.fd",
        "-drive", "if=pflash,format=qcow2,file=efi_vars.fd", "-drive", "if=none,id=os,file=vda.qcow2,format=qcow2",
        "-device", "virtio-blk-pci,drive=os,bootindex=1", "-drive", "if=none,id=data,file=vdb.qcow2,format=qcow2",
        "-device", "virtio-blk-pci,drive=data", "-device", "virtio-gpu-pci,romfile=,xres=540,yres=960",
        "-device", "virtio-rng-pci", "-device", "virtio-keyboard-pci", "-device", "virtio-tablet-pci"
    )

    fun pointer(x: Float, y: Float, down: Boolean) {
        val horizontal = (x.coerceIn(0f, 1f) * 32767).toInt()
        val vertical = (y.coerceIn(0f, 1f) * 32767).toInt()
        val motion = """{"type":"abs","data":{"axis":"x","value":$horizontal}},{"type":"abs","data":{"axis":"y","value":$vertical}}"""
        val button = """{"type":"btn","data":{"button":"left","down":$down}}"""
        events.offer("""{"execute":"input-send-event","arguments":{"events":[$motion,$button]}}""")
    }

    fun stop() {
        stopping = true
        process?.destroy()
    }

    suspend fun run(show: (Bitmap, String, Boolean) -> Unit) {
        check(store.engine.canExecute() && store.ready())
        val directory = store.directory
        val serial = File(directory, "serial.log")
        val frame = File(directory, "frame.ppm")
        val errors = File(directory, "engine.log")
        serial.delete()
        val arguments = if (transfer == null) command else command + listOf(
            "-drive", "if=none,id=transfer,format=raw,readonly=on,file=fat:${transfer.absolutePath}",
            "-device", "qemu-xhci,id=usb", "-device", "usb-storage,bus=usb.0,drive=transfer,removable=on"
        )
        val child = ProcessBuilder(arguments).directory(directory).redirectError(errors).start()
        process = child
        try {
            if (stopping)
                return

            val reader = child.inputStream.bufferedReader()
            val writer = child.outputStream.bufferedWriter()

            fun response(): JSONObject {
                while (true) {
                    val line = reader.readLine() ?: error("QEMU kapandı")
                    val data = JSONObject(line)
                    if (!data.has("event"))
                        return data
                }
            }

            fun request(json: String): JSONObject {
                writer.write(json)
                writer.newLine()
                writer.flush()
                return response()
            }

            check(response().has("QMP"))
            check(request("""{"execute":"qmp_capabilities"}""").has("return"))
            var booted = false
            var stage = "Sanal donanım başlatılıyor…"
            var position = 0L
            val pixels = c_frame_reader()
            while (!stopping && currentCoroutineContext().isActive && child.isAlive) {
                while (true)
                    request(events.poll() ?: break)

                if (!booted && serial.length() > position) {
                    RandomAccessFile(serial, "r").use { log ->
                        log.seek(position)
                        val end = log.length()
                        while (log.filePointer < end) {
                            val line = log.readLine() ?: break
                            when {
                                "processing action (sys.boot_completed=1)" in line -> {
                                    booted = true
                                    stage = "Android açılışı tamamlandı."
                                }
                                "init first stage started" in line -> stage = "Android başlatılıyor…"
                                "init second stage started" in line -> stage = "Sistem servisleri başlatılıyor…"
                                "Decompressing/system/apex" in line -> stage = "Sistem paketleri açılıyor…"
                                "started service 'bootanim'" in line -> stage = "Android arayüzü yükleniyor…"
                                "Service 'zygote'" in line && "SIGKILL" in line -> stage = "Android yeniden başlatılıyor…"
                            }
                        }
                        position = (end - 128).coerceAtLeast(0)
                    }
                }

                val result = request("""{"execute":"screendump","arguments":{"filename":"frame.ppm"}}""")
                if (result.has("return"))
                    show(pixels.read(frame), stage, booted)

                delay(if (booted) 200L else 850L)
            }
            check(stopping || !currentCoroutineContext().isActive || child.exitValue() == 0)
        } finally {
            child.destroy()
            if (!child.waitFor(3, java.util.concurrent.TimeUnit.SECONDS))
                child.destroyForcibly()
            process = null
            frame.delete()
        }
    }
}

class c_frame_reader {
    private var rgb = ByteArray(0)
    private var colors = IntArray(0)

    fun read(frame: File): Bitmap = RandomAccessFile(frame, "r").use { input ->
        require(input.readLine() == "P6")
        val (width, height) = input.readLine().split(" ").map(String::toInt)
        require(width in 1..2048 && height in 1..2048 && input.readLine() == "255")
        val size = width * height
        if (colors.size != size) {
            rgb = ByteArray(size * 3)
            colors = IntArray(size)
        }
        input.readFully(rgb)
        var channel = 0
        for (index in colors.indices) {
            val red = rgb[channel++].toInt() and 255
            val green = rgb[channel++].toInt() and 255
            val blue = rgb[channel++].toInt() and 255
            colors[index] = android.graphics.Color.rgb(red, green, blue)
        }
        Bitmap.createBitmap(colors, width, height, Bitmap.Config.ARGB_8888)
    }
}
