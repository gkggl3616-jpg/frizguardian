package app.friz.space.profile

import android.content.ComponentName

enum class workspace_mode {
    loading,
    setup,
    personal,
    managed,
    unavailable
}

data class application_t(
    val display_name: String,
    val component_name: ComponentName
) {
    val package_name: String
        get() = component_name.packageName
}

data class workspace_t(
    val mode: workspace_mode = workspace_mode.loading,
    val applications: List<application_t> = emptyList(),
    val guardian_installed: Boolean = false,
    val guardian_pending: Boolean = false,
    val guardian_update_available: Boolean = false
)
