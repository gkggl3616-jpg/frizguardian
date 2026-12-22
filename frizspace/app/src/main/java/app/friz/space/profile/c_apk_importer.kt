package app.friz.space.profile

import android.app.PendingIntent
import android.app.admin.DevicePolicyManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import android.net.Uri
import android.os.UserManager
import android.provider.Settings
import java.io.File
import java.io.InputStream

class c_apk_importer(private val context: Context) {
    private val registry = c_import_registry(context)
    private val package_manager = context.packageManager
    private val package_installer = package_manager.packageInstaller

    fun can_install(): Boolean =
        package_manager.canRequestPackageInstalls()

    fun permission_intent(): Intent =
        Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.fromParts("package", context.packageName, null))

    @Suppress("DEPRECATION")
    fun guardian_version(): Long? {
        val guardian_package = c_import_registry.guardian_package

        return try {
            val guardian_info = package_manager.getPackageInfo(guardian_package, 0)

            if (package_manager.checkSignatures(context.packageName, guardian_package) == PackageManager.SIGNATURE_MATCH)
                guardian_info.longVersionCode
            else
                null
        } catch (exception: PackageManager.NameNotFoundException) {
            null
        }
    }

    @Suppress("DEPRECATION")
    fun bundle_version(): Long =
        package_manager.getPackageInfo(context.packageName, 0).longVersionCode

    fun guardian_pending(): Boolean =
        package_installer.mySessions.any { it.appPackageName == c_import_registry.guardian_package }

    fun guardian_launch_intent(): Intent? =
        if (guardian_version() != null) package_manager.getLaunchIntentForPackage(c_import_registry.guardian_package) else null

    fun install_guardian() {
        check(owned_profile())
        val version = bundle_version()
        val installed_version = guardian_version()

        if (installed_version != null && installed_version >= version)
            return

        registry.mark_guardian_attempt(version)
        context.assets.open("frizguardian.apk").use { install(it, bundled = true) }
    }

    fun import_apk(package_uri: Uri) {
        check(owned_profile() && can_install())
        require(package_uri.scheme == "content")

        val stream = context.contentResolver.openInputStream(package_uri) ?: throw IllegalArgumentException("APK unavailable")
        stream.use { install(it, bundled = false) }
    }

    @Suppress("DEPRECATION")
    private fun install(stream: InputStream, bundled: Boolean) {
        val archive = File.createTempFile("import_", ".apk", context.cacheDir)

        try {
            archive.outputStream().use { output -> stream.copyTo(output) }

            val package_info = package_manager.getPackageArchiveInfo(archive.path, PackageManager.GET_SIGNING_CERTIFICATES)
                ?: throw IllegalArgumentException("Invalid APK")
            val imported_package = package_info.packageName

            if (bundled) {
                require(imported_package == c_import_registry.guardian_package && package_info.longVersionCode == bundle_version())

                val owner_signatures = package_manager.getPackageInfo(context.packageName, PackageManager.GET_SIGNING_CERTIFICATES)
                    .signingInfo?.apkContentsSigners?.toSet()
                val archive_signatures = package_info.signingInfo?.apkContentsSigners?.toSet()

                require(!owner_signatures.isNullOrEmpty() && owner_signatures == archive_signatures)
            } else {
                require(imported_package != context.packageName && imported_package != c_import_registry.guardian_package)
            }

            val parameters = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
                setAppPackageName(imported_package)
                setSize(archive.length())
                setRequireUserAction(if (bundled) PackageInstaller.SessionParams.USER_ACTION_UNSPECIFIED else PackageInstaller.SessionParams.USER_ACTION_REQUIRED)
            }

            val session_id = package_installer.createSession(parameters)

            try {
                package_installer.openSession(session_id).use { session ->
                    archive.inputStream().use { input ->
                        session.openWrite("base.apk", 0L, archive.length()).use { output ->
                            input.copyTo(output)
                            session.fsync(output)
                        }
                    }

                    registry.record_pending(session_id, imported_package, bundled)

                    val callback = Intent(context, c_install_result_activity::class.java).putExtra("session_id", session_id)
                    val pending_intent = PendingIntent.getActivity(context, session_id, callback, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE)

                    session.commit(pending_intent.intentSender)
                }
            } catch (exception: Exception) {
                runCatching { package_installer.abandonSession(session_id) }
                registry.complete(session_id, false)
                throw exception
            }
        } finally {
            archive.delete()
        }
    }

    private fun owned_profile(): Boolean {
        val user_manager = context.getSystemService(UserManager::class.java)
        val policy_manager = context.getSystemService(DevicePolicyManager::class.java)

        return user_manager?.isManagedProfile == true && policy_manager?.isProfileOwnerApp(context.packageName) == true
    }

    companion object {
        const val mime_type = "application/vnd.android.package-archive"
    }
}
