package app.friz.space.packages

import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import java.io.File

class c_archive_verifier(private val manager: PackageManager) {
    @Suppress("DEPRECATION")
    fun verify(directory: File): PackageInfo {
        val files = requireNotNull(directory.listFiles())
        require(files.isNotEmpty() && files.all { it.extension == "apk" && it.isFile && it.length() > 0 })
        val archive = files.singleOrNull() ?: directory
        val info = requireNotNull(manager.getPackageArchiveInfo(archive.path, PackageManager.GET_SIGNING_CERTIFICATES))
        require(info.signingInfo?.apkContentsSigners?.isNotEmpty() == true)
        require(info.splitNames.orEmpty().size + 1 == files.size)
        val path = info.applicationInfo?.sourceDir
        val base = files.singleOrNull() ?: files.find { it.path == path }
            ?: files.single { manager.getPackageArchiveInfo(it.path, 0)?.packageName == info.packageName }
        val target = File(directory, "base.apk")
        if (base != target)
            check(!target.exists() && base.renameTo(target))
        return info
    }

    fun same_signers(first: PackageInfo, second: PackageInfo): Boolean {
        val current = first.signingInfo?.apkContentsSigners?.toSet() ?: return false
        val previous = second.signingInfo?.apkContentsSigners?.toSet() ?: return false
        return current.isNotEmpty() && current == previous
    }
}
