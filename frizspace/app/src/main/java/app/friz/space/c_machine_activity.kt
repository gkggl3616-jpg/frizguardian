package app.friz.space

import android.content.ComponentName
import android.content.Intent
import android.content.ServiceConnection
import android.os.Bundle
import android.os.IBinder
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import app.friz.space.ui.frizspace_theme
import app.friz.space.ui.live_scan
import app.friz.space.ui.c_scan_session
import app.friz.space.ui.machine_progress
import app.friz.space.ui.machine_screen
import app.friz.space.vm.c_machine_service

class c_machine_activity : ComponentActivity() {
    private var session by mutableStateOf<c_machine_service?>(null)
    private var share_apk by mutableStateOf(false)
    private var scanning by mutableStateOf(false)
    private var started = false
    private var bound = false
    private val connection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName, binder: IBinder) {
            val service = (binder as c_machine_service.c_connection).service
            session = service
            service.background(!started)
            if (started && service.supported && (!service.ready || service.resumable) && service.status.isEmpty())
                service.start(share_apk, service.resumable)
        }

        override fun onServiceDisconnected(name: ComponentName) {
            session = null
            scanning = false
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        share_apk = intent.getBooleanExtra("share_package", false)
        window.attributes = window.attributes.apply {
            layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
        }
        window.setDecorFitsSystemWindows(false)
        window.decorView.post { enter_fullscreen() }
        bound = bindService(Intent(this, c_machine_service::class.java), connection, BIND_AUTO_CREATE)
        setContent {
            frizspace_theme {
                val service = session
                if (service == null) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        if (bound) CircularProgressIndicator() else Text("Oturum açılamadı.")
                    }
                } else {
                    session_screen(service)
                }
            }
        }
    }

    @Composable
    private fun session_screen(service: c_machine_service) {
        val machine = service.machine
        val image = service.frame
        val scan_session = remember(machine) { c_scan_session() }
        var confirmation by remember(machine, service.installing) { mutableStateOf<String?>(null) }
        val keep_awake = service.preparing || service.installing || machine != null && !service.paused
        DisposableEffect(keep_awake) {
            if (keep_awake)
                window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            onDispose { window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
        }

        if (machine != null && service.booted && scanning && image != null) {
            live_scan(image, scan_session) { scanning = false }
            return
        }

        LaunchedEffect(service.booted) {
            if (!service.booted)
                scanning = false
        }

        BackHandler(enabled = machine != null || service.installing) {
            confirmation = if (service.installing) "Kurulumu iptal et" else "Durdur"
        }
        when {
            service.installing -> machine_progress("Sistem imajı hazırlanıyor", service.progress)
            service.preparing -> machine_progress(service.status.ifEmpty { "Sanal Android hazırlanıyor…" })
            machine != null -> machine_screen(
                image, service.status, service.booted, machine::pointer, { scanning = true }, { confirmation = "Durdur" },
                { machine.display_boot = it }, service.paused, machine::suspend_guest, { confirmation = "Yeniden başlat" },
                machine::power_key, service.metrics, service.thermal,
                if (machine.supports_save) machine::save_and_close else null
            )
            else -> setup_screen(service) { confirmation = "Normal başlat" }
        }
        val action = confirmation ?: return
        AlertDialog(
            onDismissRequest = { confirmation = null },
            title = { Text(action) },
            text = {
                val message = when {
                    service.installing -> "Hazırlanan geçici dosyalar silinecek."
                    action == "Normal başlat" -> "Hızlı dönüş kaydı bırakılacak. Sanal diskteki dosyaların korunur."
                    else -> "Kaydedilmemiş değişiklikler kaybolabilir. Mümkünse Android içinden kapat."
                }
                Text(message)
            },
            confirmButton = {
                TextButton(onClick = {
                    when (action) {
                        "Yeniden başlat" -> machine?.restart()
                        "Normal başlat" -> service.start(share_apk)
                        else -> service.close()
                    }
                    confirmation = null
                }) { Text(action) }
            },
            dismissButton = { TextButton(onClick = { confirmation = null }) { Text("Vazgeç") } }
        )
    }

    @Composable
    private fun setup_screen(service: c_machine_service, normal_boot: () -> Unit) {
        Surface(Modifier.fillMaxSize()) {
            Column(Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically)) {
                Image(painterResource(R.drawable.ic_frizspace), null, Modifier.size(78.dp))
                Text("FRIZSPACE   /   MOBILE", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge)
                Text("Sanal Android", style = MaterialTheme.typography.headlineSmall)
                if (service.status.isNotEmpty())
                    Text(service.status, color = MaterialTheme.colorScheme.primary)
                if (!service.supported)
                    Text("ARM64 sanallaştırma motoru bu cihazda kullanılamıyor.")
                else if (!service.ready)
                    Button(onClick = { service.start(share_apk) }) { Text("Yeniden dene") }
                else {
                    service.profile?.let { profile ->
                        Text("${profile.name} · ${profile.cores} çekirdek · ${profile.memory} MiB · ${profile.width}×${profile.height}", color = MaterialTheme.colorScheme.primary)
                        Text(if (profile.hardware) "Önce KVM, gerekirse yazılımsal emülasyon." else "Yazılımsal emülasyon · Açılış uzun sürebilir.")
                    }
                    Text("Uygulamadan ayrıldığında oturum duraklatılır. Android bellek ihtiyacı olursa işlemi kapatabilir.")
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = share_apk, onCheckedChange = { share_apk = it })
                        Text("Seçili paketi salt okunur USB ile paylaş")
                    }
                    if (share_apk)
                        Text("Android içinde Dosyalar → USB’yi aç. Tek APK için base.apk dosyasına dokun. Parçalı paket için FrizLoader.apk’yı yükleyip parçaları seç.")
                    if (service.resumable) {
                        Button(onClick = { service.start(false, true) }, modifier = Modifier.fillMaxWidth()) { Text("Kaldığım yerden devam et") }
                        TextButton(onClick = normal_boot) { Text("Normal başlat") }
                    } else {
                        Button(onClick = { service.start(share_apk) }, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) { Text("Android’i başlat") }
                    }
                }
                TextButton(onClick = { finish() }) { Text("Geri") }
            }
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus)
            enter_fullscreen()
    }

    private fun enter_fullscreen() {
        val controller = window.insetsController ?: return
        controller.systemBarsBehavior = WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsets.Type.systemBars())
    }

    override fun onStart() {
        super.onStart()
        started = true
        session?.background(false)
    }

    override fun onPause() {
        scanning = false
        super.onPause()
    }

    override fun onStop() {
        started = false
        session?.background(true)
        super.onStop()
    }

    override fun onDestroy() {
        if (bound)
            unbindService(connection)
        super.onDestroy()
    }
}
