package app.friz.space.profile

import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.CrossProfileApps
import android.content.pm.PackageManager
import android.os.Build
import android.os.UserManager
import app.friz.space.c_main_activity
import java.util.Locale

class c_workspace_manager(private val context: Context) {
    private val policy_manager = context.getSystemService(DevicePolicyManager::class.java)
    private val user_manager = context.getSystemService(UserManager::class.java)
    private val cross_profile_apps = context.getSystemService(CrossProfileApps::class.java)
    private val package_manager = context.packageManager
    private val registry = c_import_registry(context)
    private val apk_importer = c_apk_importer(context)

    fun snapshot(): workspace_t {
        if (user_manager?.isManagedProfile == true) {
            val owned = policy_manager?.isProfileOwnerApp(context.packageName) == true

            if (!owned)
                return workspace_t(workspace_mode.unavailable)

            val guardian_version = apk_importer.guardian_version()
            val update_available = guardian_version != null && guardian_version < apk_importer.bundle_version()

            return workspace_t(workspace_mode.managed, applications(), guardian_version != null, apk_importer.guardian_pending(), update_available)
        }

        if (!cross_profile_apps?.targetUserProfiles.isNullOrEmpty())
            return workspace_t(workspace_mode.personal)

        val supports_profiles = package_manager.hasSystemFeature(PackageManager.FEATURE_MANAGED_USERS)
        val can_provision = supports_profiles && policy_manager?.isProvisioningAllowed(DevicePolicyManager.ACTION_PROVISION_MANAGED_PROFILE) == true

        return workspace_t(if (can_provision) workspace_mode.setup else workspace_mode.unavailable)
    }

    fun provisioning_intent(): Intent {
        val admin_component = ComponentName(context, c_space_admin_receiver::class.java)

        return Intent(DevicePolicyManager.ACTION_PROVISION_MANAGED_PROFILE)
            .putExtra(DevicePolicyManager.EXTRA_PROVISIONING_DEVICE_ADMIN_COMPONENT_NAME, admin_component)
    }

    fun open_workspace(): Boolean {
        val profile_apps = cross_profile_apps ?: return false
        val target_profile = profile_apps.targetUserProfiles.firstOrNull() ?: return false
        val component_name = ComponentName(context, c_main_activity::class.java)

        profile_apps.startMainActivity(component_name, target_profile)
        return true
    }

    fun launch_intent(application: application_t): Intent =
        Intent(Intent.ACTION_MAIN)
            .addCategory(Intent.CATEGORY_LAUNCHER)
            .setComponent(application.component_name)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)

    @Suppress("DEPRECATION")
    private fun applications(): List<application_t> {
        val launcher_intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val resolve_results = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU)
            package_manager.queryIntentActivities(launcher_intent, PackageManager.ResolveInfoFlags.of(0L))
        else
            package_manager.queryIntentActivities(launcher_intent, 0)

        val imported = registry.packages()

        return resolve_results.asSequence()
            .filter { it.activityInfo.packageName in imported }
            .filter { it.activityInfo.enabled && it.activityInfo.applicationInfo.enabled && it.activityInfo.packageName != context.packageName }
            .map {
                val component_name = ComponentName(it.activityInfo.packageName, it.activityInfo.name)
                application_t(it.loadLabel(package_manager).toString(), component_name)
            }
            .distinctBy { it.component_name }
            .sortedWith(compareBy({ it.display_name.lowercase(Locale.getDefault()) }, { it.package_name }))
            .toList()
    }
}
