package app.friz.guardian

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.lifecycleScope
import app.friz.guardian.catalog.application_t
import app.friz.guardian.catalog.c_catalog
import app.friz.guardian.scanner.c_native_scanner
import app.friz.guardian.ui.frizguardian_screen
import app.friz.guardian.ui.frizguardian_theme
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class c_main_activity : ComponentActivity() {
    private val catalog by lazy { c_catalog(this) }

    private var authorized by mutableStateOf<Boolean?>(null)
    private var applications by mutableStateOf<List<application_t>>(emptyList())
    private var selected by mutableStateOf<application_t?>(null)
    private var snapshot by mutableStateOf<ByteArray?>(null)
    private var matches by mutableStateOf<IntArray?>(null)
    private var value by mutableStateOf("")
    private var message by mutableStateOf<String?>(null)
    private var reading by mutableStateOf(false)
    private var refresh_job: Job? = null
    private var analysis_job: Job? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        enableEdgeToEdge(SystemBarStyle.dark(android.graphics.Color.TRANSPARENT), SystemBarStyle.dark(android.graphics.Color.TRANSPARENT))
        setContent {
            frizguardian_theme {
                frizguardian_screen(authorized, applications, selected, snapshot?.size, matches, value, message, reading,
                    ::refresh, ::select_application, ::clear_selection, ::read_snapshot, ::scan) {
                    value = it
                    matches = null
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
                    val permitted = catalog.authorized()
                    permitted to if (permitted) catalog.applications() else emptyList()
                }

                authorized = result.first
                applications = result.second

                if (selected?.package_name !in applications.map { it.package_name })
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
    }

    private fun read_snapshot() {
        val application = selected ?: return
        if (authorized != true || reading)
            return

        snapshot = null
        matches = null
        message = null
        reading = true

        analysis_job = lifecycleScope.launch {
            try {
                snapshot = withContext(Dispatchers.IO) { catalog.snapshot(application.package_name) }

                if (snapshot == null)
                    message = getString(R.string.snapshot_unavailable)
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: RuntimeException) {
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

        val target = value.trim().toIntOrNull()
        if (target == null) {
            message = getString(R.string.invalid_value)
            return
        }

        message = null
        reading = true

        analysis_job = lifecycleScope.launch {
            try {
                val result = withContext(Dispatchers.Default) { c_native_scanner.scan_int32(data, target) }

                if (value.trim().toIntOrNull() == target)
                    matches = result
            } finally {
                reading = false
            }
        }
    }
}
