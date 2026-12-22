package app.friz.space.profile

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings

class c_apk_importer(private val context: Context) {
    fun can_install(): Boolean =
        context.packageManager.canRequestPackageInstalls()

    fun permission_intent(): Intent =
        Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.fromParts("package", context.packageName, null))

    fun installation_intent(package_uri: Uri): Intent {
        require(package_uri.scheme == "content")

        return Intent(Intent.ACTION_VIEW)
            .setDataAndType(package_uri, mime_type)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }

    companion object {
        const val mime_type = "application/vnd.android.package-archive"
    }
}
