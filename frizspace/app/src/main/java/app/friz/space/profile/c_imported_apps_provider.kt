package app.friz.space.profile

import android.app.admin.DevicePolicyManager
import android.content.ContentProvider
import android.content.ContentValues
import android.content.pm.PackageManager
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.Binder
import android.os.UserManager

class c_imported_apps_provider : ContentProvider() {
    override fun onCreate(): Boolean = true

    @Suppress("DEPRECATION")
    override fun query(uri: Uri, projection: Array<out String>?, selection: String?, selectionArgs: Array<out String>?, sortOrder: String?): Cursor {
        val owner = requireNotNull(context)
        val policy_manager = owner.getSystemService(DevicePolicyManager::class.java)
        val user_manager = owner.getSystemService(UserManager::class.java)
        val package_manager = owner.packageManager
        val guardian_package = c_import_registry.guardian_package

        if (user_manager?.isManagedProfile != true || policy_manager?.isProfileOwnerApp(owner.packageName) != true)
            throw SecurityException("FrizSpace profile required")

        if (guardian_package !in package_manager.getPackagesForUid(Binder.getCallingUid()).orEmpty() ||
            package_manager.checkSignatures(owner.packageName, guardian_package) != PackageManager.SIGNATURE_MATCH)
            throw SecurityException("FrizGuardian signature required")

        require(uri.authority == "app.friz.space.imported" && uri.pathSegments == listOf("packages"))

        val registry = c_import_registry(owner)
        val cursor = MatrixCursor(arrayOf("package_name"))

        for (package_name in registry.packages()) {
            try {
                package_manager.getPackageInfo(package_name, 0)
                cursor.addRow(arrayOf(package_name))
            } catch (exception: PackageManager.NameNotFoundException) {
                registry.remove(package_name)
            }
        }

        return cursor
    }

    override fun getType(uri: Uri): String = "vnd.android.cursor.dir/vnd.friz.imported-package"

    override fun insert(uri: Uri, values: ContentValues?): Uri? = throw UnsupportedOperationException()
    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?): Int = throw UnsupportedOperationException()
    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = throw UnsupportedOperationException()
}
