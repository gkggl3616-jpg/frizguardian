package app.friz.space

import android.content.ActivityNotFoundException
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.lifecycleScope
import app.friz.space.profile.application_t
import app.friz.space.profile.c_apk_importer
import app.friz.space.profile.c_workspace_manager
import app.friz.space.profile.workspace_mode
import app.friz.space.profile.workspace_t
import app.friz.space.ui.frizspace_screen
import app.friz.space.ui.frizspace_theme
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class c_main_activity : ComponentActivity() {
    private val workspace_manager by lazy { c_workspace_manager(this) }
    private val apk_importer by lazy { c_apk_importer(this) }

    private var workspace by mutableStateOf(workspace_t())
    private var message by mutableStateOf<String?>(null)
    private var refresh_job: Job? = null

    private val provision_profile = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        refresh_workspace()
    }

    private val select_apk = registerForActivityResult(ActivityResultContracts.OpenDocument()) { package_uri ->
        if (package_uri != null)
            install_apk(package_uri)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        enableEdgeToEdge(SystemBarStyle.dark(android.graphics.Color.TRANSPARENT), SystemBarStyle.dark(android.graphics.Color.TRANSPARENT))
        setContent {
            frizspace_theme {
                frizspace_screen(workspace, message, ::create_profile, ::open_profile, ::import_apk, ::launch_application, ::refresh_workspace) {
                    message = null
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        refresh_workspace()
    }

    private fun refresh_workspace() {
        refresh_job?.cancel()
        refresh_job = lifecycleScope.launch {
            try {
                workspace = withContext(Dispatchers.IO) { workspace_manager.snapshot() }
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: SecurityException) {
                workspace = workspace_t(workspace_mode.unavailable)
                message = getString(R.string.error_refresh)
            }
        }
    }

    private fun create_profile() {
        if (workspace.mode != workspace_mode.setup)
            return

        with_system_activity(R.string.error_provisioning) {
            provision_profile.launch(workspace_manager.provisioning_intent())
        }
    }

    private fun open_profile() {
        with_system_activity(R.string.error_open_profile) {
            if (!workspace_manager.open_workspace())
                message = getString(R.string.error_open_profile)
        }
    }

    private fun import_apk() {
        if (workspace.mode != workspace_mode.managed)
            return

        if (!apk_importer.can_install()) {
            message = getString(R.string.install_permission_required)
            with_system_activity(R.string.error_settings) {
                startActivity(apk_importer.permission_intent())
            }
            return
        }

        with_system_activity(R.string.error_install_apk) {
            select_apk.launch(arrayOf(c_apk_importer.mime_type))
        }
    }

    private fun install_apk(package_uri: Uri) {
        if (package_uri.scheme != "content") {
            message = getString(R.string.error_install_apk)
            return
        }

        with_system_activity(R.string.error_install_apk) {
            startActivity(apk_importer.installation_intent(package_uri))
        }
    }

    private fun launch_application(application: application_t) {
        if (workspace.mode != workspace_mode.managed)
            return

        with_system_activity(R.string.error_launch_application) {
            startActivity(workspace_manager.launch_intent(application))
        }
    }

    private fun with_system_activity(error_message: Int, action: () -> Unit) {
        try {
            action()
        } catch (exception: ActivityNotFoundException) {
            message = getString(error_message)
        } catch (exception: SecurityException) {
            message = getString(error_message)
        } catch (exception: IllegalStateException) {
            message = getString(error_message)
        }
    }
}
