package app.friz.space.vm

import android.os.SystemClock
import java.io.File
import java.io.RandomAccessFile

class c_boot_progress(private var position: Long = 0L, restored: Boolean = false) {
    private val packages = mutableSetOf<String>()
    private val buffer = ByteArray(64 * 1024)
    private val partial = StringBuilder()
    private var stage = if (restored) "Kayıtlı Android oturumu" else "Sanal donanım başlatılıyor…"
    private var changed_at = SystemClock.elapsedRealtime()
    private var launches = if (restored) 1 else 0
    val restarts get() = (launches - 1).coerceAtLeast(0)
    private var animating = false
    val display_ready get() = completed && !animating
    var completed = restored
        private set

    fun update(serial: File) {
        if (serial.length() <= position)
            return

        RandomAccessFile(serial, "r").use { input ->
            input.seek(position)
            while (true) {
                val count = input.read(buffer)
                if (count <= 0)
                    break

                position += count
                val chunk = String(buffer, 0, count, Charsets.ISO_8859_1)
                var start = 0
                while (start < count) {
                    val end = chunk.indexOf('\n', start)
                    if (end == -1) {
                        if (partial.length > buffer.size)
                            partial.clear()
                        partial.append(chunk, start, count)
                        break
                    }
                    partial.append(chunk, start, end)
                    accept(partial.toString())
                    partial.clear()
                    start = end + 1
                }
            }
        }
    }

    private fun accept(line: String) {
        val next = when {
            "Service 'bootanim' (pid" in line && ("exited" in line || "received SIG" in line) -> {
                animating = false
                if (completed) "Görüntü bekleniyor…" else "Android hazırlanıyor…"
            }
            "processing action (sys.boot_completed=1)" in line -> {
                completed = true
                if (animating) "Açılış animasyonu tamamlanıyor…" else "Görüntü bekleniyor…"
            }
            "init first stage started" in line -> {
                completed = false
                animating = false
                launches = 0
                packages.clear()
                "Android başlatılıyor…"
            }
            "Service 'zygote' (pid" in line && ("received SIGKILL" in line || "exited with status" in line) -> {
                completed = false
                "Android uygulama servisi durdu."
            }
            "started service 'zygote'" in line -> {
                completed = false
                launches++
                if (launches > 1) "Android yeniden başlatılıyor · $launches" else "Uygulama servisleri başlatılıyor…"
            }
            completed -> return
            "init second stage started" in line -> "Sistem servisleri başlatılıyor…"
            "Decompressing/system/apex/" in line -> {
                val name = line.substringAfter("Decompressing/system/apex/").substringBefore(".capex")
                packages.add(name)
                "Sistem paketleri açılıyor · ${packages.size}\n${name.removePrefix("com.android.")}"
            }
            "Marking APEXd as activated" in line -> "Sistem paketleri etkinleştirildi"
            "started service 'surfaceflinger'" in line -> "Görüntü sistemi hazırlanıyor…"
            "started service 'bootanim'" in line -> {
                animating = true
                "Android arayüzü yükleniyor…"
            }
            else -> return
        }
        if (stage != next) {
            stage = next
            changed_at = SystemClock.elapsedRealtime()
        }
    }

    fun description(): String {
        if (completed)
            return stage

        val elapsed = (SystemClock.elapsedRealtime() - changed_at) / 1000
        val duration = "%02d:%02d".format(elapsed / 60, elapsed % 60)
        val warning = when {
            launches >= 3 -> "Tekrarlanan başlangıç algılandı."
            elapsed >= 180 -> "Yeni aşama görülmedi. F menüsünden ayrıntıları aç."
            else -> "Bu aşamada"
        }
        return "$stage\n$warning · $duration"
    }
}
