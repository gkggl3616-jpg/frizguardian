package app.friz.space.vm

import android.graphics.Bitmap
import android.os.SystemClock
import java.io.File
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withTimeoutOrNull

class c_virtual_machine(private val store: c_image_store, profile: machine_profile_t, transfer: File? = null) {
    private val config = c_machine_config(store, profile, transfer)
    private val events = c_pointer_queue()
    private val wake = Channel<Unit>(Channel.CONFLATED)
    private val waking = AtomicBoolean()
    private val restarting = AtomicBoolean()
    @Volatile private var process: Process? = null
    @Volatile private var stopping = false
    @Volatile private var background = false
    @Volatile private var suspended = false
    @Volatile var display_boot = false
    @Volatile var hot = false

    fun pointer(x: Float, y: Float, down: Boolean) {
        if (background || suspended || stopping)
            return
        events.submit(x, y, down)
        wake.trySend(Unit)
    }

    fun suspend_guest(value: Boolean) {
        suspended = value
        wake.trySend(Unit)
    }

    fun background(value: Boolean) {
        background = value
        wake.trySend(Unit)
    }

    fun power_key() {
        waking.set(true)
        wake.trySend(Unit)
    }

    fun restart() {
        restarting.set(true)
        suspended = false
        wake.trySend(Unit)
    }

    fun stop() {
        stopping = true
        wake.trySend(Unit)
    }

    fun terminate() {
        stop()
        process?.destroy()
    }

    suspend fun run(show: (Bitmap?, String, Boolean, Boolean, metrics_t) -> Unit) {
        check(store.engine.canExecute() && store.ready())
        val directory = store.directory
        val serial = File(directory, "serial.log")
        val errors = File(directory, "engine.log")
        serial.delete()
        val child = ProcessBuilder(config.command).directory(directory).redirectError(errors).start()
        process = child
        try {
            val monitor = c_monitor(child.inputStream, child.outputStream, directory)
            monitor.connect()
            val meter = c_engine_metrics(monitor)
            var metrics = metrics_t()
            var progress = c_boot_progress()
            var paused = false
            var pressed = false
            var blank_since = 0L
            var frame: Bitmap? = null
            var next_frame = 0L
            var warning = ""
            while (currentCoroutineContext().isActive && child.isAlive && !stopping) {
                val hold = suspended || background
                if (hold != paused) {
                    if (hold) {
                        events.clear()
                        if (pressed)
                            monitor.request("input-send-event", """{"events":[{"type":"btn","data":{"button":"left","down":false}}]}""")
                        pressed = false
                    }
                    check(monitor.request(if (hold) "stop" else "cont").has("return"))
                    paused = hold
                    show(frame, progress.description(), progress.completed, paused, metrics.copy(frames = 0))
                }
                if (paused) {
                    withTimeoutOrNull(1000) { wake.receive() }
                    continue
                }

                if (waking.getAndSet(false))
                    monitor.request("send-key", """{"keys":[{"type":"qcode","data":"power"}]}""")

                if (restarting.getAndSet(false)) {
                    events.clear()
                    pressed = false
                    check(monitor.request("system_reset").has("return"))
                    progress = c_boot_progress(serial.length())
                    frame = null
                    blank_since = 0
                    warning = ""
                    show(null, progress.description(), false, false, metrics)
                }

                while (true) {
                    val point = events.take() ?: break
                    if (monitor.request("input-send-event", point.arguments()).has("error"))
                        warning = "Sanal giriş aygıtı yanıt vermedi."
                    pressed = point.down
                }

                val now = SystemClock.elapsedRealtime()
                if (now < next_frame) {
                    withTimeoutOrNull(next_frame - now) { wake.receive() }
                    continue
                }

                progress.update(serial)
                val visible = progress.completed || display_boot
                val previous = frame
                frame = if (visible) monitor.capture() else null
                if (progress.completed && (frame == null || monitor.blank)) {
                    if (blank_since == 0L)
                        blank_since = now
                    if (now - blank_since >= 8000)
                        warning = "Android çalışıyor, görüntü alınamadı. Ekranı uyandırmayı dene."
                } else {
                    blank_since = 0
                    if (warning.startsWith("Android"))
                        warning = ""
                }

                val updated = meter.sample(frame != null && frame !== previous, monitor.streaming, progress.restarts, warning)
                if (updated != null)
                    metrics = updated
                show(frame, progress.description(), progress.completed, false, metrics)
                val interval = when {
                    !progress.completed -> 750L
                    hot || !monitor.streaming -> 250L
                    frame === previous -> 125L
                    else -> 65L
                }
                next_frame = now + interval
                withTimeoutOrNull((next_frame - SystemClock.elapsedRealtime()).coerceAtLeast(1L)) { wake.receive() }
            }
            if (stopping && child.isAlive)
                monitor.request("quit")
            else if (!child.isAlive)
                check(child.exitValue() == 0)
        } finally {
            if (child.isAlive && !child.waitFor(2, TimeUnit.SECONDS))
                child.destroy()
            if (!child.waitFor(3, TimeUnit.SECONDS))
                child.destroyForcibly()
            process = null
            File(directory, "frame.ppm").delete()
        }
    }
}
