package at.funkstille

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.telephony.TelephonyManager
import android.widget.Toast

/** Rufumleitung "bei besetzt" per GSM-Code (gilt bei A1 wie bei den meisten Netzen). */
object Forwarding {

    const val DEACTIVATE = "##67#"

    fun activateCode(target: String) = "**67*" + Numbers.international(target) + "#"

    fun send(activity: Activity, code: String) {
        if (activity.checkSelfPermission(Manifest.permission.CALL_PHONE) != PackageManager.PERMISSION_GRANTED) {
            Toast.makeText(activity, "Telefon-Berechtigung fehlt", Toast.LENGTH_LONG).show()
            return
        }
        try {
            val tm = activity.getSystemService(TelephonyManager::class.java)
            tm.sendUssdRequest(code, object : TelephonyManager.UssdResponseCallback() {
                override fun onReceiveUssdResponse(telephonyManager: TelephonyManager, request: String, response: CharSequence) {
                    AlertDialog.Builder(activity)
                        .setTitle("Antwort des Netzes")
                        .setMessage(response.toString())
                        .setPositiveButton("OK", null)
                        .show()
                }

                override fun onReceiveUssdResponseFailed(telephonyManager: TelephonyManager, request: String, failureCode: Int) {
                    dial(activity, code)
                }
            }, Handler(Looper.getMainLooper()))
        } catch (e: Exception) {
            dial(activity, code)
        }
    }

    /** Ausweichweg: wie manuelles Eintippen in der Telefon-App. Das Netz zeigt dann sein Ergebnis an. */
    private fun dial(activity: Activity, code: String) {
        try {
            activity.startActivity(Intent(Intent.ACTION_CALL, Uri.parse("tel:" + Uri.encode(code))))
        } catch (e: Exception) {
            Toast.makeText(activity, "Bitte Code manuell wählen: $code", Toast.LENGTH_LONG).show()
        }
    }
}
