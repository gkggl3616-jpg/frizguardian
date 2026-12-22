package app.friz.guardian.catalog

import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import app.friz.guardian.sdk.diagnostics_t
import java.util.Locale

class c_catalog(private val context: Context) {
    private val package_manager = context.packageManager
    fun authorized(): Boolean {
        val provider = package_manager.resolveContentProvider(diagnostics_t.catalog_authority, 0) ?: return false

        return provider.packageName == diagnostics_t.guest_runtime_package &&
            provider.exported && provider.readPermission == diagnostics_t.catalog_permission &&
            package_manager.checkSignatures(context.packageName, diagnostics_t.guest_runtime_package) == PackageManager.SIGNATURE_MATCH
    }

    @Suppress("DEPRECATION")
    fun applications(): List<application_t> {
        check(authorized())

        val packages = imported_packages()

        return packages.mapNotNull { package_name ->
            try {
                val package_info = package_manager.getPackageInfo(package_name, 0)
                val application_info = package_info.applicationInfo ?: return@mapNotNull null

                application_t(package_name, application_info.loadLabel(package_manager).toString(), package_info.versionName.orEmpty())
            } catch (exception: PackageManager.NameNotFoundException) {
                null
            }
        }.sortedBy { it.display_name.lowercase(Locale.getDefault()) }
    }

    fun snapshot(package_name: String): ByteArray? {
        if (!authorized() || package_name !in imported_packages())
            return null

        val authority = package_name + diagnostics_t.authority_suffix
        val provider = package_manager.resolveContentProvider(authority, 0) ?: return null

        if (provider.packageName != package_name || !provider.exported || provider.readPermission != diagnostics_t.permission)
            return null

        val uri = Uri.Builder().scheme("content").authority(authority).appendPath(diagnostics_t.snapshot_path).build()

        return try {
            context.contentResolver.query(uri, arrayOf(diagnostics_t.snapshot_column), null, null, null)?.use { cursor ->
                if (!cursor.moveToFirst())
                    return@use null

                val data = cursor.getBlob(cursor.getColumnIndexOrThrow(diagnostics_t.snapshot_column))
                data.takeIf { it.size <= diagnostics_t.max_snapshot_bytes }
            }
        } catch (exception: SecurityException) {
            null
        } catch (exception: IllegalArgumentException) {
            null
        }
    }

    private fun imported_packages(): Set<String> {
        val uri = Uri.Builder().scheme("content").authority(diagnostics_t.catalog_authority).appendPath("packages").build()

        return context.contentResolver.query(uri, arrayOf("package_name"), null, null, null)?.use { cursor ->
            buildSet {
                val column = cursor.getColumnIndexOrThrow("package_name")

                while (cursor.moveToNext())
                    add(cursor.getString(column))
            }
        } ?: throw IllegalStateException("FrizSpace catalog unavailable")
    }
}
