package app.friz.guardian.sdk

import android.app.admin.DevicePolicyManager
import android.content.ContentProvider
import android.content.ContentValues
import android.content.pm.PackageManager
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.Binder
import android.os.UserManager

abstract class c_diagnostics_provider : ContentProvider() {
    protected abstract fun capture_snapshot(): ByteArray?

    override fun onCreate(): Boolean = true

    override fun query(uri: Uri, projection: Array<out String>?, selection: String?, selectionArgs: Array<out String>?, sortOrder: String?): Cursor {
        verify_caller()

        val owner = requireNotNull(context)
        require(uri.authority == owner.packageName + diagnostics_t.authority_suffix && uri.pathSegments == listOf(diagnostics_t.snapshot_path))

        val snapshot = capture_snapshot()
        val cursor = MatrixCursor(arrayOf(diagnostics_t.snapshot_column))

        if (snapshot != null && snapshot.size <= diagnostics_t.max_snapshot_bytes)
            cursor.addRow(arrayOf(snapshot))

        return cursor
    }

    override fun getType(uri: Uri): String = "vnd.android.cursor.item/vnd.friz.snapshot"

    override fun insert(uri: Uri, values: ContentValues?): Uri? = throw UnsupportedOperationException()
    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?): Int = throw UnsupportedOperationException()
    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = throw UnsupportedOperationException()

    private fun verify_caller() {
        val owner = requireNotNull(context)
        val user_manager = owner.getSystemService(UserManager::class.java)
        val policy_manager = owner.getSystemService(DevicePolicyManager::class.java)
        val package_manager = owner.packageManager
        val calling_packages = package_manager.getPackagesForUid(Binder.getCallingUid()).orEmpty()

        if (user_manager?.isManagedProfile != true || policy_manager?.isProfileOwnerApp(diagnostics_t.space_package) != true)
            throw SecurityException("FrizSpace profile required")

        if (diagnostics_t.guardian_package !in calling_packages)
            throw SecurityException("FrizGuardian required")

        if (owner.checkCallingPermission(diagnostics_t.permission) != PackageManager.PERMISSION_GRANTED)
            throw SecurityException("Diagnostics permission required")

        if (package_manager.checkSignatures(diagnostics_t.guardian_package, diagnostics_t.space_package) != PackageManager.SIGNATURE_MATCH)
            throw SecurityException("Friz signature required")
    }
}
