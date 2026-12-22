package app.friz.loader

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build
import android.os.Bundle

class c_result_activity : Activity() {
    @Suppress("DEPRECATION")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)
        if (status == PackageInstaller.STATUS_PENDING_USER_ACTION) {
            val confirmation = intent.getParcelableExtra<Intent>(Intent.EXTRA_INTENT)
            if (confirmation != null && runCatching { startActivity(confirmation) }.isSuccess) {
                finish()
                return
            }
        }

        val message = when (status) {
            PackageInstaller.STATUS_SUCCESS -> "Uygulama yüklendi."
            PackageInstaller.STATUS_FAILURE_ABORTED -> "Kurulum iptal edildi."
            PackageInstaller.STATUS_FAILURE_INVALID -> "Parçalar eksik, bozuk veya farklı uygulamalara ait."
            PackageInstaller.STATUS_FAILURE_INCOMPATIBLE -> "Paket bu Android sürümü veya işlemciyle uyumlu değil."
            PackageInstaller.STATUS_FAILURE_CONFLICT -> "Kurulu sürümle imza veya paket çakışması var."
            PackageInstaller.STATUS_FAILURE_STORAGE -> "Sanal diskte yeterli boş alan yok."
            else -> "Android kurulumu tamamlayamadı."
        }
        val dialog = AlertDialog.Builder(this).setTitle("FrizLoader").setMessage(message)
            .setNegativeButton("Kapat") { _, _ -> finish() }.setOnCancelListener { finish() }
        val installed = intent.getStringExtra(PackageInstaller.EXTRA_PACKAGE_NAME)
        if (status == PackageInstaller.STATUS_SUCCESS && installed != null)
            dialog.setPositiveButton("Uygulamayı aç") { _, _ ->
                runCatching {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU)
                        packageManager.getLaunchIntentSenderForPackage(installed).sendIntent(this, 0, null, null, null)
                    else
                        startActivity(requireNotNull(packageManager.getLaunchIntentForPackage(installed)))
                }
                    .onFailure { android.widget.Toast.makeText(this, "Uygulamayı ana ekrandan açmayı dene.", android.widget.Toast.LENGTH_LONG).show() }
                finish()
            }
        dialog.show()
    }
}
