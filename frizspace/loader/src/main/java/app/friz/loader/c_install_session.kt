package app.friz.loader

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.net.Uri
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

class c_install_session(private val context: Context) {
    private val installer = context.packageManager.packageInstaller

    suspend fun install(files: List<Uri>) {
        require(files.size in 1..128 && files.distinct().size == files.size && files.all { it.scheme == "content" })
        val parameters = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL)
        parameters.setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_REQUIRED)
        val id = installer.createSession(parameters)
        var committed = false
        try {
            installer.openSession(id).use { session ->
                val buffer = ByteArray(64 * 1024)
                var remaining = 480L * 1024 * 1024
                for ((index, uri) in files.withIndex()) {
                    val source = requireNotNull(context.contentResolver.openInputStream(uri))
                    source.use { input ->
                        session.openWrite("part_$index.apk", 0, -1).use { output ->
                            var size = 0L
                            while (true) {
                                currentCoroutineContext().ensureActive()
                                val count = input.read(buffer)
                                if (count < 0)
                                    break
                                require(count > 0 && count <= remaining)
                                output.write(buffer, 0, count)
                                remaining -= count
                                size += count
                            }
                            require(size > 0)
                            session.fsync(output)
                        }
                    }
                }
                val callback = Intent(context, c_result_activity::class.java)
                val result = PendingIntent.getActivity(context, id, callback, PendingIntent.FLAG_MUTABLE or PendingIntent.FLAG_CANCEL_CURRENT)
                session.commit(result.intentSender)
                committed = true
            }
        } finally {
            if (!committed)
                runCatching { installer.abandonSession(id) }
        }
    }
}
