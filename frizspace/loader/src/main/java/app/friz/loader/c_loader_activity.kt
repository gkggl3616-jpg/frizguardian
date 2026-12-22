package app.friz.loader

import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class c_loader_activity : ComponentActivity() {
    private val status by lazy { TextView(this) }
    private val select by lazy { Button(this) }
    private val picker = registerForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { files ->
        if (files.isNotEmpty())
            install(files)
    }
    private val permission = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (packageManager.canRequestPackageInstalls())
            choose()
        else
            status.text = "Kurulum izni verilmedi. Hiçbir paket yüklenmedi."
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val spacing = (resources.displayMetrics.density * 24).toInt()
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(spacing, spacing, spacing, spacing)
            addView(TextView(context).apply {
                text = "FrizLoader"
                textSize = 32f
                setTextColor(Color.parseColor("#6DE5D5"))
            })
            addView(status.apply {
                text = "USB’den base.apk ve ona ait tüm APK parçalarını birlikte seç. FrizLoader.apk’yı seçime katma. Android imzaları denetleyip kurulum onayı isteyecek."
                setPadding(0, spacing, 0, spacing)
                textSize = 17f
                setTextColor(Color.WHITE)
            })
            addView(select.apply {
                text = "APK parçalarını seç"
                isAllCaps = false
                setOnClickListener { request_install() }
            }, ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }
        setContentView(ScrollView(this).apply {
            fitsSystemWindows = true
            isFillViewport = true
            setBackgroundColor(Color.parseColor("#101925"))
            addView(panel)
        })
    }

    private fun request_install() {
        if (packageManager.canRequestPackageInstalls()) {
            choose()
            return
        }

        val settings = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:$packageName"))
        runCatching { permission.launch(settings) }.onFailure { status.text = "Bu Android sürümünde yükleme izni açılamadı." }
    }

    private fun choose() {
        picker.launch(arrayOf("application/vnd.android.package-archive", "application/octet-stream"))
    }

    private fun install(files: List<Uri>) {
        select.isEnabled = false
        status.text = "Seçilen dosyalar Android’e aktarılıyor…"
        lifecycleScope.launch {
            try {
                val session = c_install_session(applicationContext)
                withContext(Dispatchers.IO) { session.install(files) }
                status.text = "Paket Android’e aktarıldı. Kurulum ekranındaki sonucu kontrol et."
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                status.text = "Dosyalar aktarılamadı. Parçaları ve boş alanı kontrol et."
            } finally {
                select.isEnabled = true
            }
        }
    }
}
