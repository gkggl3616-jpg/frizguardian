package app.friz.space

import android.graphics.Bitmap
import android.os.Bundle
import android.view.WindowManager
import android.view.WindowInsets
import android.view.WindowInsetsController
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import app.friz.space.ui.frizspace_theme
import app.friz.space.ui.live_scan
import app.friz.space.ui.machine_progress
import app.friz.space.ui.machine_screen
import app.friz.space.vm.c_image_store
import app.friz.space.vm.c_vm_probe
import app.friz.space.vm.machine_profile_t
import app.friz.space.vm.c_virtual_machine
import kotlinx.coroutines.*

class c_machine_activity : ComponentActivity() {
    private val store by lazy { c_image_store(this) }
    private var machine: c_virtual_machine? = null
    private val profile by lazy { machine_profile_t.select(c_vm_probe.inspect(this)) }
    private var ready by mutableStateOf(false)
    private var running by mutableStateOf(false)
    private var installing by mutableStateOf(false)
    private var install_progress by mutableIntStateOf(0)
    private var status by mutableStateOf("")
    private var frame by mutableStateOf<Bitmap?>(null)
    private val packages by lazy { app.friz.space.packages.c_guest_package_store(this) }
    private var share_apk by mutableStateOf(false)
    private var booted by mutableStateOf(false)
    private var scanning by mutableStateOf(false)
    private var confirm by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.attributes = window.attributes.apply {
            layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
        }
        window.setDecorFitsSystemWindows(false)
        window.decorView.post { enter_fullscreen() }
        ready = store.ready()
        val supported = store.engine.canExecute()
        if (supported && !ready)
            install()

        setContent {
            frizspace_theme {
                val current = frame
                if (running && scanning && current != null) {
                    BackHandler { scanning = false }
                    live_scan(current) { scanning = false }
                    return@frizspace_theme
                }
                BackHandler(enabled = running || installing) { if (running) confirm = true }
                if (running)
                    machine_screen(current, status, booted, { x, y, down -> machine?.pointer(x, y, down) }, { scanning = true }, { confirm = true }) { machine?.display_boot = it }
                else if (installing)
                    machine_progress("Sistem imajı hazırlanıyor", install_progress)
                else Surface(Modifier.fillMaxSize()) {
                    Column(Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically)) {
                        Image(painterResource(R.drawable.ic_frizspace), null, Modifier.size(78.dp))
                        Text("FRIZSPACE   /   MOBILE", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge)
                        Text("Sanal Android", style = MaterialTheme.typography.headlineSmall)
                        if (!supported)
                            Text("Bu motor ARM64 cihaz gerektirir. Motor dosyası bulunamadı veya çalıştırılamıyor.")
                        else if (!ready) {
                            Text("LineageOS 24 · APK’ya dahil. En az 5 GiB boş alan gerekir.")
                            Button(modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp), onClick = ::install) { Text("Yeniden dene") }
                        }
                        if (status.isNotEmpty())
                            Text(status, color = MaterialTheme.colorScheme.primary)
                        if (supported && ready) {
                            Text("${profile.name} · ${profile.cores} çekirdek · ${profile.memory} MiB · ${profile.width}×${profile.height}", color = MaterialTheme.colorScheme.primary)
                            Text(if (profile.hardware) "Önce KVM, gerekirse yazılımsal emülasyon." else "Yazılımsal emülasyon · İlk açılış uzun sürebilir.")
                            Text("Sanal diskler cihazda saklanır. Açılış sırasında ekranı açık tut.")
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(checked = share_apk, onCheckedChange = { share_apk = it })
                                Text("APK’yı salt okunur USB ile paylaş")
                            }
                            if (share_apk)
                                Text("Tek APK · en fazla 480 MiB. Sanal Android’de Dosyalar → USB → base.apk yolunu aç.")
                            Button(onClick = ::start_machine, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) { Text("Android’i başlat") }
                        }
                        TextButton(onClick = { finish() }) { Text("Geri") }
                    }
                }
                if (confirm)
                    AlertDialog(onDismissRequest = { confirm = false }, title = { Text("Sanal makine durdurulsun mu?") },
                        text = { Text("Zorla durdurmak kaydedilmemiş verileri kaybettirebilir.") },
                        confirmButton = { TextButton(onClick = { confirm = false; machine?.stop() }) { Text("Durdur") } },
                        dismissButton = { TextButton(onClick = { confirm = false }) { Text("Vazgeç") } })
            }
        }
    }

    private fun install() {
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        installing = true
        status = ""
        install_progress = 0
        lifecycleScope.launch {
            try {
                withContext(Dispatchers.IO) { store.install { install_progress = it } }
                ready = store.ready()
                status = "İmaj doğrulandı."
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                status = "Sistem hazırlanamadı. Boş alanı ve tam sürüm APK’sını kontrol et."
            } finally {
                window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                installing = false
            }
            if (ready && isActive)
                start_machine()
        }
    }

    private fun start_machine() {
        if (running)
            return

        val transfer = if (share_apk) packages.transfer_directory() else null
        if (share_apk && transfer == null) {
            status = "Tek parça, en fazla 480 MiB boyutunda bir APK ekle veya USB paylaşımını kapat."
            return
        }

        val session = c_virtual_machine(store, profile, transfer)
        booted = false
        machine = session
        running = true
        status = "Sanal Android başlatılıyor…"
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        lifecycleScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    session.run { image, stage, completed ->
                        booted = completed
                        frame = image
                        status = stage
                    }
                }
                status = "Sanal makine durdu."
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                status = "Motor durdu veya başlatılamadı."
            } finally {
                scanning = false
                running = false
                confirm = false
                machine = null
                frame = null
                window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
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

    override fun onPause() {
        scanning = false
        super.onPause()
    }

    override fun onDestroy() {
        machine?.stop()
        super.onDestroy()
    }
}
