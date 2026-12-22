package app.friz.space.vm

import android.os.SystemClock
import java.io.File
import java.io.RandomAccessFile

class c_boot_progress {
    private val packages = mutableSetOf<String>()
    private var position = 0L
    private var stage = "Sanal donanım başlatılıyor…"
    private var changed_at = SystemClock.elapsedRealtime()
    private var launches = 0
    var completed = false
        private set

    fun update(serial: File) {
        if (completed || serial.length() <= position)
            return

        RandomAccessFile(serial, "r").use { input ->
            input.seek(position)
            val end = input.length()
            while (input.filePointer < end && !completed) {
                val line = input.readLine() ?: break
                if (input.filePointer >= end) {
                    input.seek(input.filePointer - 1)
                    if (input.read() != '\n'.code)
                        break
                }
                position = input.filePointer
                accept(line)
            }
        }
    }

    private fun accept(line: String) {
        val next = when {
            "processing action (sys.boot_completed=1)" in line -> {
                completed = true
                "Android hazır"
            }
            "init first stage started" in line -> "Android başlatılıyor…"
            "init second stage started" in line -> "Sistem servisleri başlatılıyor…"
            "Decompressing/system/apex/" in line -> {
                val name = line.substringAfter("Decompressing/system/apex/").substringBefore(".capex")
                packages.add(name)
                "Sistem paketleri açılıyor · ${packages.size}\n${name.removePrefix("com.android.")}"
            }
            "Marking APEXd as activated" in line -> "Sistem paketleri etkinleştirildi"
            "started service 'zygote'" in line -> {
                launches++
                if (launches > 1) "Android yeniden başlatılıyor · $launches" else "Uygulama servisleri başlatılıyor…"
            }
            "started service 'surfaceflinger'" in line -> "Görüntü sistemi hazırlanıyor…"
            "started service 'bootanim'" in line -> "Android arayüzü yükleniyor…"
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
