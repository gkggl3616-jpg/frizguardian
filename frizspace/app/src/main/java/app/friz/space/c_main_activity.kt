package app.friz.space

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.lifecycle.lifecycleScope
import app.friz.space.packages.c_guest_package_store
import app.friz.space.packages.guest_package_t
import app.friz.space.packages.installed_package_t
import app.friz.space.ui.frizspace_theme
import app.friz.space.ui.guardian_practice
import app.friz.space.ui.intro_screen
import app.friz.space.ui.workspace_screen
import app.friz.space.vm.c_vm_probe
import app.friz.space.vm.c_image_store
import app.friz.space.vm.vm_probe_t
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class c_main_activity : ComponentActivity() {
    private val store by lazy { c_guest_package_store(this) }
    private var packages by mutableStateOf<List<guest_package_t>>(emptyList())
    private var installed by mutableStateOf<List<installed_package_t>?>(null)
    private var guardian_bundled by mutableStateOf(false)
    private var probe by mutableStateOf<vm_probe_t?>(null)
    private var busy by mutableStateOf(false)
    private var message by mutableStateOf<String?>(null)

    private val select_apk = registerForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty())
            import_apk(uris)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        enableEdgeToEdge(SystemBarStyle.dark(android.graphics.Color.TRANSPARENT), SystemBarStyle.dark(android.graphics.Color.TRANSPARENT))

        val startup = getSharedPreferences("launch", MODE_PRIVATE)
        val first = !startup.getBoolean("introduced", false)
        if (first)
            startup.edit().putBoolean("introduced", true).apply()

        setContent {
            frizspace_theme {
                var intro by rememberSaveable { mutableStateOf(first) }
                var guardian by rememberSaveable { mutableStateOf(false) }

                BackHandler(enabled = intro) { intro = false }

                if (intro) {
                    intro_screen { intro = false }
                } else if (guardian) {
                    guardian_practice(::open_guardian_files) { guardian = false }
                } else {
                    workspace_screen(packages, guardian_bundled, probe, installed, busy, message, ::choose_apk, ::load_installed,
                        ::import_installed, ::remove_package, ::inspect_device, { if (!busy) guardian = true }) {
                        message = null
                    }
                }
            }
        }

        refresh()
        if (!first && savedInstanceState == null && c_image_store(this).checkpoint.available)
            startActivity(Intent(this, c_machine_activity::class.java))
    }

    private fun refresh() {
        lifecycleScope.launch {
            try {
                val result = withContext(Dispatchers.IO) { store.packages() to store.guardian_bundled() }
                packages = result.first
                guardian_bundled = result.second
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                message = getString(R.string.refresh_error)
            }
        }
    }

    private fun choose_apk() {
        if (!busy)
            select_apk.launch(arrayOf("application/vnd.android.package-archive", "application/octet-stream"))
    }

    private fun load_installed() {
        installed = null

        lifecycleScope.launch {
            try {
                installed = withContext(Dispatchers.IO) { store.installed_packages() }
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                installed = emptyList()
                message = getString(R.string.refresh_error)
            }
        }
    }

    private fun import_apk(uris: List<Uri>) {
        import_package { store.import_files(uris) }
    }

    private fun import_installed(package_name: String) {
        import_package { store.import_installed(package_name) }
    }

    private fun import_package(prepare: () -> guest_package_t) {
        if (busy)
            return

        busy = true

        lifecycleScope.launch {
            try {
                val application = withContext(Dispatchers.IO) { prepare() }
                packages = withContext(Dispatchers.IO) { store.packages() }
                message = getString(R.string.import_success, application.display_name)
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                message = getString(R.string.import_error)
            } finally {
                busy = false
            }
        }
    }

    private fun remove_package(package_name: String) {
        if (busy)
            return

        busy = true

        lifecycleScope.launch {
            try {
                packages = withContext(Dispatchers.IO) {
                    store.remove(package_name)
                    store.packages()
                }
                message = getString(R.string.remove_success)
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                message = getString(R.string.refresh_error)
            } finally {
                busy = false
            }
        }
    }

    private fun open_guardian_files() {
        if (!busy)
            startActivity(Intent(this, c_guardian_activity::class.java))
    }

    private fun inspect_device() {
        probe = null

        lifecycleScope.launch {
            probe = withContext(Dispatchers.IO) { c_vm_probe.inspect(this@c_main_activity) }
        }
    }
}
