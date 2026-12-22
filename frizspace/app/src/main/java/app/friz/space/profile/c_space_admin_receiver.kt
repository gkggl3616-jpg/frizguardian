package app.friz.space.profile

import android.app.admin.DeviceAdminReceiver
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import app.friz.space.R

class c_space_admin_receiver : DeviceAdminReceiver() {
    override fun onProfileProvisioningComplete(context: Context, intent: Intent) {
        val policy_manager = context.getSystemService(DevicePolicyManager::class.java) ?: return
        if (!policy_manager.isProfileOwnerApp(context.packageName))
            return

        val admin_component = ComponentName(context, c_space_admin_receiver::class.java)
        policy_manager.setProfileName(admin_component, context.getString(R.string.profile_name))
        policy_manager.setProfileEnabled(admin_component)
    }
}
