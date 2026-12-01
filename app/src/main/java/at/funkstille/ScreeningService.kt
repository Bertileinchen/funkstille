package at.funkstille

import android.net.Uri
import android.provider.ContactsContract
import android.telecom.Call
import android.telecom.CallScreeningService

class ScreeningService : CallScreeningService() {

    override fun onScreenCall(details: Call.Details) {
        var response = CallResponse.Builder().build()
        try {
            val store = Store(this)
            if (store.active && details.callDirection == Call.Details.DIRECTION_INCOMING) {
                val number = details.handle?.schemeSpecificPart ?: ""
                if (number.isNotEmpty() && Filter.shouldBlock(store, number)) {
                    // Abweisen wie "Ablehnen": der Anrufer hört das Besetztzeichen bzw. landet auf der Mailbox
                    response = CallResponse.Builder()
                        .setDisallowCall(true)
                        .setRejectCall(true)
                        .setSkipNotification(true)
                        .build()
                    store.addLog(LogItem(System.currentTimeMillis(), number, lookupName(number)))
                }
            }
        } catch (e: Exception) {
            // im Zweifel Anruf durchlassen
        }
        respondToCall(details, response)
    }

    private fun lookupName(number: String): String {
        try {
            val uri = Uri.withAppendedPath(ContactsContract.PhoneLookup.CONTENT_FILTER_URI, Uri.encode(number))
            contentResolver.query(uri, arrayOf(ContactsContract.PhoneLookup.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) return c.getString(0) ?: ""
            }
        } catch (e: Exception) {
            // keine Berechtigung oder kein Treffer
        }
        return ""
    }
}
