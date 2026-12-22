package app.friz.guardian

import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.graphics.Rect
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import app.friz.guardian.catalog.application_t
import app.friz.guardian.catalog.c_catalog
import app.friz.guardian.ocr.c_screen_ocr
import app.friz.guardian.ocr.ocr_result_t
import app.friz.guardian.scanner.c_native_scanner
import app.friz.guardian.scanner.value_type
import app.friz.guardian.ui.frizguardian_screen
import app.friz.guardian.ui.frizguardian_theme
import app.friz.guardian.ui.screenshot_screen
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

open class c_main_activity : ComponentActivity() {
    protected open val uses_local_files = false
    protected open fun local_applications(): List<application_t>? = null

    private val catalog by lazy { c_catalog(this) }
    private val screen_ocr = c_screen_ocr()

    private var authorized by mutableStateOf<Boolean?>(null)
    private var applications by mutableStateOf<List<application_t>>(emptyList())
    private var selected by mutableStateOf<application_t?>(null)
    private var snapshot by mutableStateOf<ByteArray?>(null)
    private var matches by mutableStateOf<IntArray?>(null)
    private var value by mutableStateOf("")
    private var selected_type by mutableStateOf(value_type.dword)
    private var message by mutableStateOf<String?>(null)
    private var reading by mutableStateOf(false)

    private var screenshot by mutableStateOf<Bitmap?>(null)
    private var screen_result by mutableStateOf<ocr_result_t?>(null)
    private var screen_message by mutableStateOf<String?>(null)
    private var screen_reading by mutableStateOf(false)

    private var refresh_job: Job? = null
    private var analysis_job: Job? = null
    private var screen_job: Job? = null

    private val select_snapshot = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null && authorized == true && selected != null)
            load_snapshot(uri)
    }

    private val select_image = registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null && authorized == true && selected != null)
            load_image(uri)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        enableEdgeToEdge(SystemBarStyle.dark(android.graphics.Color.TRANSPARENT), SystemBarStyle.dark(android.graphics.Color.TRANSPARENT))
        setContent {
            frizguardian_theme {
                val image = screenshot
                BackHandler(enabled = selected != null) {
                    if (image != null)
                        clear_image()
                    else
                        clear_selection()
                }


                if (authorized == true && selected != null && image != null) {
                    Scaffold(containerColor = MaterialTheme.colorScheme.background) { padding ->
                        Column(Modifier.fillMaxSize().padding(padding).padding(horizontal = 20.dp)) {
                            Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(stringResource(R.string.screen_reader), modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
                                TextButton(onClick = ::clear_image) { Text(stringResource(R.string.back)) }
                            }

                            screenshot_screen(image, screen_result, screen_reading, screen_message, ::pick_image, ::read_region, ::clear_screen_result, ::use_screen_value)
                        }
                    }
                } else {
                    frizguardian_screen(authorized, applications, selected, snapshot?.size, matches, value, selected_type, message,
                        reading || screen_reading, ::refresh, ::select_application, ::clear_selection, ::read_snapshot, ::scan, ::pick_image, ::set_type) {
                        value = it
                        matches = null
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    private fun refresh() {
        refresh_job?.cancel()
        refresh_job = lifecycleScope.launch {
            try {
                val result = withContext(Dispatchers.IO) {
                    val local = local_applications()
                    if (local != null)
                        return@withContext true to local

                    val permitted = catalog.authorized()
                    permitted to if (permitted) catalog.applications() else emptyList()
                }

                authorized = result.first
                applications = result.second

                if (selected != null && applications.none { it == selected })
                    clear_selection()
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: RuntimeException) {
                authorized = false
                applications = emptyList()
                clear_selection()
                message = getString(R.string.catalog_error)
            }
        }
    }

    private fun select_application(application: application_t) {
        if (authorized != true || application !in applications)
            return

        clear_selection()
        selected = application
    }

    private fun clear_selection() {
        analysis_job?.cancel()
        selected = null
        snapshot = null
        matches = null
        value = ""
        message = null
        reading = false
        clear_image()
    }

    private fun set_type(type: value_type) {
        selected_type = type
        matches = null
        message = null
    }

    private fun read_snapshot() {
        if (selected == null || authorized != true || reading)
            return

        if (uses_local_files) {
            select_snapshot.launch(arrayOf("*/*"))
            return
        }

        load_snapshot(null)
    }

    private fun load_snapshot(uri: Uri?) {
        val application = selected ?: return
        if (authorized != true || reading)
            return

        snapshot = null
        matches = null
        message = null
        reading = true

        analysis_job = lifecycleScope.launch {
            try {
                snapshot = withContext(Dispatchers.IO) {
                    if (uri == null)
                        return@withContext catalog.snapshot(application.package_name)

                    if (uri.scheme != "content" || local_applications()?.contains(application) != true)
                        return@withContext null

                    contentResolver.openInputStream(uri)?.use { stream ->
                        val limit = app.friz.guardian.sdk.diagnostics_t.max_snapshot_bytes
                        val buffer = ByteArray(limit + 1)
                        var count = 0

                        while (count < buffer.size) {
                            val size = stream.read(buffer, count, buffer.size - count)
                            if (size <= 0)
                                break

                            count += size
                        }

                        if (count in 1..limit) buffer.copyOf(count) else null
                    }
                }

                if (snapshot == null)
                    message = getString(R.string.snapshot_unavailable)
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                message = getString(R.string.snapshot_unavailable)
            } finally {
                reading = false
            }
        }
    }

    private fun scan() {
        val data = snapshot ?: return
        if (authorized != true || reading)
            return

        val type = selected_type
        val target = type.encode(value)
        if (target == null) {
            message = getString(R.string.invalid_value)
            return
        }

        message = null
        reading = true

        analysis_job = lifecycleScope.launch {
            try {
                val result = withContext(Dispatchers.Default) { c_native_scanner.scan(data, target) }

                if (selected_type == type && type.encode(value)?.contentEquals(target) == true)
                    matches = result
            } finally {
                reading = false
            }
        }
    }

    private fun pick_image() {
        if (authorized != true || selected == null || screen_reading)
            return

        select_image.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    }

    private fun load_image(uri: Uri) {
        screen_job?.cancel()
        screen_reading = true
        clear_screen_result()

        screen_job = lifecycleScope.launch {
            try {
                val decoded = withContext(Dispatchers.IO) {
                    val source = ImageDecoder.createSource(contentResolver, uri)

                    ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                        decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                        val image_size = info.size
                        val longest = maxOf(image_size.width, image_size.height)

                        if (longest > maximum_image_edge) {
                            val scale = maximum_image_edge.toFloat() / longest
                            decoder.setTargetSize((image_size.width * scale).roundToInt().coerceAtLeast(1), (image_size.height * scale).roundToInt().coerceAtLeast(1))
                        }
                    }
                }

                screenshot = decoded
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                if (screenshot == null)
                    message = getString(R.string.error_image)
                else
                    screen_message = getString(R.string.error_image)
            } finally {
                screen_reading = false
            }
        }
    }

    private fun read_region(area: Rect) {
        val image = screenshot ?: return
        if (authorized != true || selected == null || screen_reading)
            return

        clear_screen_result()
        screen_reading = true

        screen_job = lifecycleScope.launch {
            try {
                screen_result = withContext(Dispatchers.Default) { screen_ocr.read(image, area) }
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                screen_message = getString(R.string.error_ocr)
            } finally {
                screen_reading = false
            }
        }
    }

    private fun clear_screen_result() {
        screen_result = null
        screen_message = null
    }

    private fun clear_image() {
        screen_job?.cancel()
        screenshot = null
        screen_reading = false
        clear_screen_result()
    }

    private fun use_screen_value(candidate: String) {
        if (authorized != true || selected == null || screen_result?.candidates?.none { it.value == candidate } != false)
            return

        if (selected_type.encode(candidate) == null)
            selected_type = value_type.double

        value = candidate
        matches = null
        message = null
        clear_image()
    }

    companion object {
        private const val maximum_image_edge = 2560
    }
}
