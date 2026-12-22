package app.friz.space.profile

import android.app.Activity
import android.app.admin.DevicePolicyManager
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build
import android.os.Bundle
import android.os.UserManager
import android.widget.Toast
import app.friz.space.R

class c_install_result_activity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val user_manager = getSystemService(UserManager::class.java)
        val policy_manager = getSystemService(DevicePolicyManager::class.java)

        if (user_manager?.isManagedProfile != true || policy_manager?.isProfileOwnerApp(packageName) != true) {
            finish()
            return
        }

        val registry = c_import_registry(this)
        val session_id = intent.getIntExtra("session_id", -1)
        val pending = registry.pending(session_id)

        if (pending == null) {
            finish()
            return
        }

        val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)

        if (status == PackageInstaller.STATUS_PENDING_USER_ACTION) {
            val confirmation = confirmation_intent()

            if (confirmation != null) {
                try {
                    startActivity(confirmation)
                    finish()
                    return
                } catch (exception: RuntimeException) {
                    runCatching { packageManager.packageInstaller.abandonSession(session_id) }
                }
            }

            registry.complete(session_id, false)
            show_result(false, pending.bundled)
            finish()
            return
        }

        val successful = status == PackageInstaller.STATUS_SUCCESS && intent.getStringExtra(PackageInstaller.EXTRA_PACKAGE_NAME) == pending.package_name
        val recorded = if (successful)
            runCatching { registry.complete(session_id, true) }.isSuccess
        else
            false

        if (!recorded)
            registry.complete(session_id, false)

        show_result(recorded, pending.bundled)
        finish()
    }

    @Suppress("DEPRECATION")
    private fun confirmation_intent(): Intent? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU)
            intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)
        else
            intent.getParcelableExtra(Intent.EXTRA_INTENT)

    private fun show_result(successful: Boolean, bundled: Boolean) {
        val message = if (bundled) {
            if (successful) R.string.guardian_install_complete else R.string.guardian_install_error
        } else {
            if (successful) R.string.import_install_complete else R.string.import_install_error
        }

        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    }
}
