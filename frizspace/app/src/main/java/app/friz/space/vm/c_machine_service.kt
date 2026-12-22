package app.friz.space.vm

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.graphics.Bitmap
import android.os.Binder
import android.os.PowerManager
import androidx.compose.runtime.*
import app.friz.space.R
import app.friz.space.c_machine_activity
import app.friz.space.packages.c_guest_package_store
import kotlinx.coroutines.*
import java.io.File

class c_machine_service : Service() {
    inner class c_connection : Binder() {
        val service get() = this@c_machine_service
    }

    private val connection = c_connection()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val images by lazy { c_image_store(this) }
    private val packages by lazy { c_guest_package_store(this) }
    private val power by lazy { getSystemService(PowerManager::class.java) }
    private var active: Job? = null
    private var hidden = false
    private val thermal_change = PowerManager.OnThermalStatusChangedListener { level ->
        thermal = level
        machine?.hot = level >= PowerManager.THERMAL_STATUS_MODERATE
    }

    val supported by lazy { images.engine.canExecute() }
    var profile by mutableStateOf<machine_profile_t?>(null)
        private set
    var machine by mutableStateOf<c_virtual_machine?>(null)
        private set
    var resumable by mutableStateOf(false)
        private set
    var preparing by mutableStateOf(false)
        private set
    var ready by mutableStateOf(false)
        private set
    var installing by mutableStateOf(false)
        private set
    var progress by mutableIntStateOf(0)
        private set
    var status by mutableStateOf("")
        private set
    var frame by mutableStateOf<Bitmap?>(null)
        private set
    var booted by mutableStateOf(false)
        private set
    var paused by mutableStateOf(false)
        private set
    var metrics by mutableStateOf(metrics_t())
        private set
    var thermal by mutableIntStateOf(PowerManager.THERMAL_STATUS_NONE)
        private set

    override fun onCreate() {
        super.onCreate()
        ready = images.ready()
        resumable = ready && images.checkpoint.available
        profile = machine_profile_t.select(c_vm_probe.inspect(this, false))
        thermal = power?.currentThermalStatus ?: PowerManager.THERMAL_STATUS_NONE
        power?.addThermalStatusListener(thermal_change)
    }

    override fun onBind(intent: Intent) = connection

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int) = START_NOT_STICKY

    private fun announce() {
        val notifications = getSystemService(NotificationManager::class.java) ?: error("Bildirim servisi yok.")
        notifications.createNotificationChannel(NotificationChannel(channel, "Sanal Android", NotificationManager.IMPORTANCE_LOW))
        val open = Intent(this, c_machine_activity::class.java).addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT)
        val resume = PendingIntent.getActivity(this, 0, open, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val notification = Notification.Builder(this, channel)
            .setSmallIcon(R.drawable.ic_frizspace)
            .setContentTitle("FrizSpace · Sanal Android")
            .setContentText("Oturuma dönmek için dokun. Arka planda işlemci duraklatılır.")
            .setContentIntent(resume)
            .setOngoing(true)
            .build()
        startService(Intent(this, c_machine_service::class.java))
        startForeground(notification_id, notification)
    }

    fun start(share: Boolean, resume: Boolean = false) {
        if (active?.isActive == true || !supported)
            return

        active = scope.launch {
            var transfer: File? = null
            var attaching = false
            var restoring = resume
            try {
                announce()
                preparing = true
                val saved = if (resume) withContext(Dispatchers.IO) { images.checkpoint.read() } else null
                if (resume && saved == null) {
                    status = "Bu kayıt mevcut sürümle uyumlu değil. Normal açılışta sanal diskin korunur."
                    return@launch
                }
                val media = saved?.media ?: if (share) requireNotNull(packages.selected_media()) else ""
                if (media.isNotEmpty()) {
                    attaching = true
                    status = "Paket imzası doğrulanıyor…"
                    withContext(Dispatchers.IO) { transfer = packages.prepare_transfer(media) }
                    attaching = false
                }
                if (!ready) {
                    installing = true
                    progress = 0
                    withContext(Dispatchers.IO) { images.install { progress = it } }
                    ready = images.ready()
                    installing = false
                }

                val device = c_vm_probe.inspect(this@c_machine_service, false)
                val selected = saved?.profile ?: machine_profile_t.select(device)
                if (saved != null && device.memory_available < (selected.memory + 512L) * 1024 * 1024) {
                    status = "Kayıtlı oturum için RAM yetersiz. Diğer uygulamaları kapatıp yeniden dene."
                    return@launch
                }
                if (saved == null && resumable)
                    images.checkpoint.discard()
                profile = selected
                val session = c_virtual_machine(images, selected, transfer, media, resume)
                resumable = false
                preparing = false
                machine = session
                session.background(hidden)
                session.hot = thermal >= PowerManager.THERMAL_STATUS_MODERATE
                status = if (resume) "Oturum geri yükleniyor…" else "Sanal Android başlatılıyor…"
                metrics = metrics_t()
                withContext(Dispatchers.IO) {
                    session.run { image, stage, completed, hold, values ->
                        restoring = false
                        androidx.compose.runtime.snapshots.Snapshot.withMutableSnapshot {
                            frame = image
                            status = stage
                            booted = completed
                            paused = hold
                            metrics = values
                        }
                    }
                }
                status = if (session.saved) "Oturum kaydedildi. Bir sonraki açılışta kaldığın yerden devam edebilirsin." else "Sanal makine kapandı."
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                status = when {
                    restoring && attaching -> "Kayıtlı USB paketi değişti. Sanal diski normal olarak açabilirsin."
                    restoring -> "Kayıt açılamadı. Normal açılışla sanal diskten devam edebilirsin."
                    attaching || share && transfer == null -> "Paket doğrulanamadı. Tüm APK parçalarını aynı sürümden seç. Üst sınır 480 MiB."
                    installing && images.directory.parentFile?.usableSpace?.let { it < 5L * 1024 * 1024 * 1024 } == true -> "Kurulum için en az 5 GiB boş alan gerekiyor."
                    installing -> "İmaj hazırlanamadı. Paket bütünlüğünü ve boş alanı denetle."
                    else -> "Motor durdu · ${exception.javaClass.simpleName}. Sanal disk korundu."
                }
            } finally {
                withContext(NonCancellable + Dispatchers.IO) { transfer?.let(packages::release_transfer) }
                resumable = ready && images.checkpoint.available
                preparing = false
                machine = null
                installing = false
                frame = null
                paused = false
                booted = false
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
        }
    }

    fun background(value: Boolean) {
        hidden = value
        machine?.background(value)
    }

    fun close() {
        val session = machine
        if (session == null) {
            active?.cancel()
            return
        }
        session.stop()
        scope.launch {
            delay(4000)
            if (session === machine)
                session.terminate()
        }
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        close()
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        power?.removeThermalStatusListener(thermal_change)
        machine?.terminate()
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val channel = "virtual_android"
        private const val notification_id = 20
    }
}
