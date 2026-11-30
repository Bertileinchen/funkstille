package at.funkstille

import android.app.Activity
import android.app.AlertDialog
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.widget.Toast
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/** Sucht auf GitHub (Releases) nach einer neueren Version, lädt sie und startet die Installation. */
object Updater {
    private const val API = "https://api.github.com/repos/Bertileinchen/funkstille/releases/latest"
    const val ACTION = "at.funkstille.INSTALL_RESULT"

    private class Info(val build: Int, val url: String)

    fun installedBuild(ctx: Context): Long =
        ctx.packageManager.getPackageInfo(ctx.packageName, 0).longVersionCode

    fun check(activity: Activity, silent: Boolean) {
        Thread {
            var info: Info? = null
            var error: String? = null
            try {
                val c = URL(API).openConnection() as HttpURLConnection
                c.setRequestProperty("Accept", "application/vnd.github+json")
                c.connectTimeout = 10000
                c.readTimeout = 10000
                if (c.responseCode != 200) {
                    error = "GitHub antwortet mit ${c.responseCode} (Repo öffentlich?)"
                } else {
                    val j = JSONObject(c.inputStream.bufferedReader().readText())
                    val n = j.optString("tag_name").removePrefix("build-").toIntOrNull()
                    val assets = j.optJSONArray("assets") ?: JSONArray()
                    var url = ""
                    for (i in 0 until assets.length()) {
                        val a = assets.getJSONObject(i)
                        if (a.optString("name").endsWith(".apk")) url = a.optString("browser_download_url")
                    }
                    if (n != null && url.isNotEmpty()) info = Info(n, url)
                }
            } catch (e: Exception) {
                error = e.message ?: "Keine Verbindung"
            }
            activity.runOnUiThread { handle(activity, silent, info, error) }
        }.start()
    }

    private fun handle(activity: Activity, silent: Boolean, info: Info?, error: String?) {
        if (activity.isFinishing) return
        val have = installedBuild(activity)
        if (info != null && info.build > have) {
            AlertDialog.Builder(activity)
                .setTitle("Update verfügbar")
                .setMessage("Neue Version (Build ${info.build}) ist da. Installiert ist Build $have.")
                .setPositiveButton("Herunterladen und installieren") { _, _ -> install(activity, info.url) }
                .setNegativeButton("Später", null)
                .show()
        } else if (!silent) {
            val msg = error ?: "Du hast die neueste Version (Build $have)."
            Toast.makeText(activity, msg, Toast.LENGTH_LONG).show()
        }
    }

    private fun install(activity: Activity, url: String) {
        Toast.makeText(activity, "Lade herunter …", Toast.LENGTH_SHORT).show()
        Thread {
            try {
                val installer = activity.packageManager.packageInstaller
                val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL)
                val id = installer.createSession(params)
                val session = installer.openSession(id)
                val c = URL(url).openConnection() as HttpURLConnection
                c.connectTimeout = 15000
                c.readTimeout = 30000
                c.inputStream.use { input ->
                    session.openWrite("funkstille.apk", 0, -1).use { out ->
                        input.copyTo(out)
                        session.fsync(out)
                    }
                }
                val intent = Intent(activity, InstallReceiver::class.java).setAction(ACTION)
                val pending = PendingIntent.getBroadcast(
                    activity, id, intent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
                )
                session.commit(pending.intentSender)
                session.close()
            } catch (e: Exception) {
                activity.runOnUiThread {
                    Toast.makeText(activity, "Update fehlgeschlagen: ${e.message}", Toast.LENGTH_LONG).show()
                }
            }
        }.start()
    }
}

/** Nimmt das Ergebnis der Installation entgegen und öffnet die Android-Bestätigung. */
class InstallReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, -1)
        when (status) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                @Suppress("DEPRECATION")
                val confirm = intent.getParcelableExtra<Intent>(Intent.EXTRA_INTENT)
                if (confirm != null) {
                    confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    context.startActivity(confirm)
                }
            }
            PackageInstaller.STATUS_SUCCESS -> {}
            else -> {
                val msg = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE) ?: "Fehler $status"
                Toast.makeText(context, "Installation: $msg", Toast.LENGTH_LONG).show()
            }
        }
    }
}
