package app.friz.space

import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import app.friz.space.ui.frizspace_theme
import app.friz.space.ui.live_scan
import app.friz.space.vm.c_image_store
import app.friz.space.vm.c_virtual_machine
import kotlinx.coroutines.*

class c_machine_activity : ComponentActivity() {
    private val store by lazy { c_image_store(this) }
    private var machine: c_virtual_machine? = null
    private var ready by mutableStateOf(false)
    private var running by mutableStateOf(false)
    private var installing by mutableStateOf(false)
    private var install_progress by mutableIntStateOf(0)
    private var status by mutableStateOf("")
    private var frame by mutableStateOf<Bitmap?>(null)
    private val packages by lazy { app.friz.space.packages.c_guest_package_store(this) }
    private var share_apk by mutableStateOf(false)
    private var scanning by mutableStateOf(false)
    private var confirm by mutableStateOf(false)

    private val picker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null && !installing && !ready)
            install(uri)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ready = store.ready()
        val supported = store.engine.canExecute()
        setContent {
            frizspace_theme {
                val current = frame
                if (running && scanning && current != null) {
                    BackHandler { scanning = false }
                    live_scan(current) { scanning = false }
                    return@frizspace_theme
                }
                BackHandler(enabled = running || installing) { if (running) confirm = true }
                Surface(Modifier.fillMaxSize()) {
                    Column(Modifier.safeDrawingPadding().padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("Sanal Android", style = MaterialTheme.typography.headlineSmall)
                        if (!supported)
                            Text("Bu motor ARM64 cihaz gerektirir. Motor dosyası bulunamadı veya çalıştırılamıyor.")
                        else if (!ready && !installing) {
                            Text("LineageOS 24 · ARM64", style = MaterialTheme.typography.titleMedium)
                            Text("Topluluk imajını tarayıcıdan indir ve ZIP dosyasını açmadan seç. İndirme 1,12 GB. Kurulum için en az 6 GiB boş alan gerekir.")
                            Text("Deneysel sürüm. Sanal sistem çevrimdışı çalışır. Telefonundaki uygulamalar otomatik olarak aktarılmaz.")
                            Button(onClick = {
                                runCatching { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(c_image_store.source))) }
                                    .onFailure { status = "Tarayıcı açılamadı." }
                            }) { Text("İmajı indir") }
                            OutlinedButton(onClick = { picker.launch(arrayOf("*/*")) }) { Text("ZIP dosyasını seç") }
                        }
                        if (installing) {
                            LinearProgressIndicator(progress = { install_progress / 100f }, modifier = Modifier.fillMaxWidth())
                            Text("İmaj doğrulanıyor ve hazırlanıyor · %$install_progress")
                        }
                        if (status.isNotEmpty())
                            Text(status, color = MaterialTheme.colorScheme.primary)
                        if (supported && ready && !running) {
                            Text("İlk açılış birkaç dakika sürebilir. Ekranı açık tut ve uygulamadan ayrılma. Sanal diskler cihazda saklanır.")
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(checked = share_apk, onCheckedChange = { share_apk = it })
                                Text("APK’yı salt okunur USB ile paylaş")
                            }
                            if (share_apk)
                                Text("Tek APK · en fazla 480 MiB. Sanal Android’de Dosyalar → USB → base.apk yolunu aç.")
                            Button(onClick = ::start_machine) { Text("Android’i başlat") }
                        }
                        if (running) {
                            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                                val image = frame
                                if (image == null)
                                    CircularProgressIndicator()
                                else
                                    Image(image.asImageBitmap(), "Sanal ekran", Modifier.aspectRatio(image.width.toFloat() / image.height).pointerInput(image.width, image.height) {
                                        awaitEachGesture {
                                            val first = awaitFirstDown()
                                            var point = first.position
                                            machine?.pointer(point.x / size.width, point.y / size.height, true)
                                            try {
                                                while (true) {
                                                    val change = awaitPointerEvent().changes.firstOrNull { it.id == first.id } ?: break
                                                    point = change.position
                                                    change.consume()
                                                    if (!change.pressed)
                                                        break

                                                    machine?.pointer(point.x / size.width, point.y / size.height, true)
                                                }
                                            } finally {
                                                machine?.pointer(point.x / size.width, point.y / size.height, false)
                                            }
                                        }
                                    })
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Button(onClick = { scanning = true }, enabled = current != null) { Text("FrizGuardian · Alan seç") }
                                OutlinedButton(onClick = { confirm = true }) { Text("Durdur") }
                            }
                        } else if (!installing)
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

    private fun install(uri: Uri) {
        installing = true
        status = ""
        install_progress = 0
        lifecycleScope.launch {
            try {
                withContext(Dispatchers.IO) { store.install(uri) { install_progress = it } }
                ready = store.ready()
                status = "İmaj doğrulandı."
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                status = "Kurulum başarısız. İndirilen ZIP dosyasını ve boş alanı kontrol et."
            } finally {
                installing = false
            }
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

        val session = c_virtual_machine(store, transfer)
        machine = session
        running = true
        status = "Sanal Android başlatılıyor…"
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        lifecycleScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    session.run { image, stage ->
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

    override fun onPause() {
        scanning = false
        super.onPause()
    }

    override fun onDestroy() {
        machine?.stop()
        super.onDestroy()
    }
}
