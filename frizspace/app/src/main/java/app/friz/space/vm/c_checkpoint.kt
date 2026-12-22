package app.friz.space.vm

import android.os.Build
import android.util.AtomicFile
import java.io.File
import org.json.JSONObject

class c_checkpoint(private val directory: File, private val runtime: String) {
    private val marker = AtomicFile(File(directory, "resume.json"))
    val available get() = marker.baseFile.isFile

    fun remember(profile: machine_profile_t, media: String) {
        val state = JSONObject()
            .put("runtime", runtime).put("system", Build.FINGERPRINT).put("media", media)
            .put("name", profile.name).put("cores", profile.cores).put("memory", profile.memory)
            .put("width", profile.width).put("height", profile.height).put("cache", profile.cache)
        val stream = marker.startWrite()
        try {
            stream.write(state.toString().toByteArray())
            marker.finishWrite(stream)
        } catch (exception: Exception) {
            marker.failWrite(stream)
            throw exception
        }
        check(available)
    }

    fun read(): saved_machine_t? {
        if (!available)
            return null
        return runCatching {
            val state = JSONObject(String(marker.readFully(), Charsets.UTF_8))
            require(state.getString("runtime") == runtime && state.getString("system") == Build.FINGERPRINT)
            val profile = machine_profile_t(
                state.getString("name"), state.getInt("memory"), state.getInt("cores"),
                state.getInt("width"), state.getInt("height"), state.getInt("cache"), false
            )
            require(profile.memory in 2048..3584 && profile.cores in 1..4)
            require(profile.width in 432..540 && profile.height in 768..960 && profile.cache in 128..256)
            saved_machine_t(profile, state.getString("media"))
        }.getOrNull()
    }

    fun discard() {
        marker.delete()
        check(!available)
    }

    fun save(monitor: c_monitor, profile: machine_profile_t, media: String) {
        check(!profile.hardware && directory.usableSpace > (profile.memory + 512L) * 1024 * 1024)
        monitor.command("savevm friz_resume")
        check("friz_resume" in monitor.command("info snapshots"))
        remember(profile, media)
    }

    fun restore(monitor: c_monitor) {
        check(available && "friz_resume" in monitor.command("info snapshots"))
        monitor.command("loadvm friz_resume")
        discard()
        monitor.command("delvm friz_resume")
        check(monitor.request("cont").has("return"))
    }

    private fun c_monitor.command(value: String): String {
        val reply = request("human-monitor-command", JSONObject().put("command-line", value).toString()).getString("return")
        check(value == "info snapshots" || reply.isBlank())
        return reply
    }
}

data class saved_machine_t(val profile: machine_profile_t, val media: String)
