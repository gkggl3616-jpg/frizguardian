package app.friz.space.profile

import android.content.Context
import android.content.pm.PackageManager

data class pending_install_t(val package_name: String, val bundled: Boolean)

class c_import_registry(private val context: Context) {
    private val preferences = context.getSharedPreferences("frizspace_imports", Context.MODE_PRIVATE)

    @Suppress("DEPRECATION")
    fun packages(): Set<String> {
        synchronized(registry_lock) {
            val stored = preferences.getStringSet("imported_packages", emptySet()).orEmpty().toSet()
            val current = stored.filterTo(mutableSetOf()) { package_name ->
                try {
                    val package_info = context.packageManager.getPackageInfo(package_name, 0)
                    package_info.firstInstallTime == preferences.getLong("installed_at_$package_name", -1L)
                } catch (exception: PackageManager.NameNotFoundException) {
                    false
                }
            }

            if (current != stored) {
                val editor = preferences.edit().putStringSet("imported_packages", current)

                for (package_name in stored - current)
                    editor.remove("installed_at_$package_name")

                editor.commit()
            }

            return current
        }
    }

    fun record_pending(session_id: Int, package_name: String, bundled: Boolean) {
        synchronized(registry_lock) {
            check(preferences.edit()
                .putString("session_package_$session_id", package_name)
                .putBoolean("session_bundled_$session_id", bundled)
                .commit())
        }
    }

    fun pending(session_id: Int): pending_install_t? {
        synchronized(registry_lock) {
            val package_name = preferences.getString("session_package_$session_id", null) ?: return null
            return pending_install_t(package_name, preferences.getBoolean("session_bundled_$session_id", false))
        }
    }

    @Suppress("DEPRECATION")
    fun complete(session_id: Int, successful: Boolean) {
        synchronized(registry_lock) {
            val install = pending(session_id) ?: return
            val editor = preferences.edit()
                .remove("session_package_$session_id")
                .remove("session_bundled_$session_id")

            if (successful && !install.bundled) {
                val package_info = context.packageManager.getPackageInfo(install.package_name, 0)
                val imported = packages() + install.package_name

                editor.putStringSet("imported_packages", imported)
                    .putLong("installed_at_${install.package_name}", package_info.firstInstallTime)
            }

            check(editor.commit())
        }
    }

    fun remove(package_name: String) {
        synchronized(registry_lock) {
            val visible_packages = packages()

            if (package_name in visible_packages)
                preferences.edit().putStringSet("imported_packages", visible_packages - package_name).remove("installed_at_$package_name").commit()
        }
    }

    fun guardian_attempted(version: Long): Boolean =
        preferences.getLong("guardian_attempted_version", -1L) == version

    fun mark_guardian_attempt(version: Long) {
        preferences.edit().putLong("guardian_attempted_version", version).apply()
    }

    companion object {
        const val guardian_package = "app.friz.guardian"
        private val registry_lock = Any()
    }
}
