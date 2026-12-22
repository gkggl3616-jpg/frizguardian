package app.friz.space.profile

import android.app.Activity
import android.app.admin.DevicePolicyManager
import android.content.Intent
import android.os.Bundle

class c_provisioning_mode_activity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val supported_modes = intent.getIntegerArrayListExtra(DevicePolicyManager.EXTRA_PROVISIONING_ALLOWED_PROVISIONING_MODES).orEmpty()
        val managed_profile = DevicePolicyManager.PROVISIONING_MODE_MANAGED_PROFILE

        if (managed_profile !in supported_modes) {
            setResult(RESULT_CANCELED)
            finish()
            return
        }

        val result = Intent().putExtra(DevicePolicyManager.EXTRA_PROVISIONING_MODE, managed_profile)
        setResult(RESULT_OK, result)
        finish()
    }
}
