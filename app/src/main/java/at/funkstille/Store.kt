package at.funkstille

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class LogItem(val time: Long, val number: String, val name: String)

class Store(context: Context) {
    private val sp = context.applicationContext.getSharedPreferences("funkstille", Context.MODE_PRIVATE)

    var active: Boolean
        get() = sp.getBoolean("active", false)
        set(v) = sp.edit().putBoolean("active", v).apply()

    /** "number" = Wunschnummer, "mailbox" = Mailbox-Nummer */
    var forwardMode: String
        get() = sp.getString("forwardMode", "number") ?: "number"
        set(v) = sp.edit().putString("forwardMode", v).apply()

    var forwardNumber: String
        get() = sp.getString("forwardNumber", "") ?: ""
        set(v) = sp.edit().putString("forwardNumber", v).apply()

    var forwardLabel: String
        get() = sp.getString("forwardLabel", "") ?: ""
        set(v) = sp.edit().putString("forwardLabel", v).apply()

    var mailboxNumber: String
        get() = sp.getString("mailboxNumber", "") ?: ""
        set(v) = sp.edit().putString("mailboxNumber", v).apply()

    fun entries(key: String): MutableList<Entry> {
        val out = mutableListOf<Entry>()
        val arr = try {
            JSONArray(sp.getString(key, "[]"))
        } catch (e: Exception) {
            JSONArray()
        }
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val value = o.optString("value")
            if (value.isNotEmpty()) out.add(Entry(o.optString("label"), value, o.optBoolean("exact")))
        }
        return out
    }

    fun setEntries(key: String, list: List<Entry>) {
        val arr = JSONArray()
        for (e in list) {
            arr.put(JSONObject().put("label", e.label).put("value", e.value).put("exact", e.exact))
        }
        sp.edit().putString(key, arr.toString()).apply()
    }

    fun log(): List<LogItem> {
        val out = mutableListOf<LogItem>()
        val arr = try {
            JSONArray(sp.getString("log", "[]"))
        } catch (e: Exception) {
            JSONArray()
        }
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            out.add(LogItem(o.optLong("time"), o.optString("number"), o.optString("name")))
        }
        return out
    }

    @Synchronized
    fun addLog(item: LogItem) {
        val list = log().toMutableList()
        list.add(0, item)
        val arr = JSONArray()
        for (l in list.take(300)) {
            arr.put(JSONObject().put("time", l.time).put("number", l.number).put("name", l.name))
        }
        sp.edit().putString("log", arr.toString()).apply()
    }

    fun clearLog() {
        sp.edit().putString("log", "[]").apply()
    }

    companion object {
        const val KEY_BLOCK = "block"
        const val KEY_ALLOW = "allow"
    }
}
