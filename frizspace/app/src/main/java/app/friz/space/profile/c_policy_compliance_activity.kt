package app.friz.space.profile

import android.app.Activity
import android.app.admin.DevicePolicyManager
import android.os.Bundle

class c_policy_compliance_activity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val policy_manager = getSystemService(DevicePolicyManager::class.java)
        val result = if (policy_manager?.isProfileOwnerApp(packageName) == true) RESULT_OK else RESULT_CANCELED

        setResult(result)
        finish()
    }
}
