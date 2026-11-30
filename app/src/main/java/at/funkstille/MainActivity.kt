package at.funkstille

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.app.role.RoleManager
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Typeface
import android.os.Bundle
import android.provider.ContactsContract
import android.text.InputType
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : Activity() {

    private lateinit var store: Store

    private val reqBlock = 1
    private val reqAllow = 2
    private val reqForward = 3
    private val reqPerm = 7
    private val reqRole = 42

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        store = Store(this)
        render()
        if (savedInstanceState == null) Updater.check(this, true)
    }

    override fun onResume() {
        super.onResume()
        render()
    }

    // ---------- Hilfsfunktionen für die Oberfläche ----------

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun label(text: String, size: Float = 15f, bold: Boolean = false): TextView =
        TextView(this).apply {
            this.text = text
            textSize = size
            if (bold) setTypeface(null, Typeface.BOLD)
            setPadding(0, dp(4), 0, dp(4))
        }

    private fun header(text: String): TextView =
        label(text, 18f, true).apply { setPadding(0, dp(20), 0, dp(4)) }

    private fun button(text: String, onClick: () -> Unit): Button =
        Button(this).apply {
            this.text = text
            isAllCaps = false
            setOnClickListener { onClick() }
        }

    private fun ask(title: String, hint: String, inputType: Int, onOk: (String) -> Unit) {
        val input = EditText(this).apply {
            this.hint = hint
            this.inputType = inputType
        }
        AlertDialog.Builder(this)
            .setTitle(title)
            .setView(input)
            .setPositiveButton("OK") { _, _ -> onOk(input.text.toString().trim()) }
            .setNegativeButton("Abbrechen", null)
            .show()
    }

    // ---------- Einrichtung ----------

    private fun hasPermissions() =
        checkSelfPermission(Manifest.permission.CALL_PHONE) == PackageManager.PERMISSION_GRANTED &&
            checkSelfPermission(Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED

    private fun hasRole(): Boolean {
        val rm = getSystemService(RoleManager::class.java)
        return rm.isRoleAvailable(RoleManager.ROLE_CALL_SCREENING) && rm.isRoleHeld(RoleManager.ROLE_CALL_SCREENING)
    }

    private fun setupComplete() = hasPermissions() && hasRole()

    private fun setup() {
        val need = listOf(Manifest.permission.CALL_PHONE, Manifest.permission.READ_CONTACTS)
            .filter { checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED }
        if (need.isNotEmpty()) {
            requestPermissions(need.toTypedArray(), reqPerm)
            return
        }
        requestRole()
    }

    private fun requestRole() {
        val rm = getSystemService(RoleManager::class.java)
        if (rm.isRoleAvailable(RoleManager.ROLE_CALL_SCREENING) && !rm.isRoleHeld(RoleManager.ROLE_CALL_SCREENING)) {
            startActivityForResult(rm.createRequestRoleIntent(RoleManager.ROLE_CALL_SCREENING), reqRole)
        } else {
            render()
        }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == reqPerm && hasPermissions()) requestRole() else render()
    }

    // ---------- Ein- und Ausschalten ----------

    private fun forwardTarget(): String =
        if (store.forwardMode == "mailbox") store.mailboxNumber else store.forwardNumber

    private fun sendForwarding() {
        val target = forwardTarget()
        if (target.isBlank()) {
            Toast.makeText(this, "Kein Umleitungsziel gewählt – Anrufer hören nur „besetzt“.", Toast.LENGTH_LONG).show()
            return
        }
        Forwarding.send(this, Forwarding.activateCode(target))
    }

    private fun enable() {
        if (!setupComplete()) {
            Toast.makeText(this, "Bitte zuerst die Einrichtung abschließen.", Toast.LENGTH_LONG).show()
            render()
            return
        }
        store.active = true
        sendForwarding()
        render()
    }

    private fun disable() {
        store.active = false
        if (checkSelfPermission(Manifest.permission.CALL_PHONE) == PackageManager.PERMISSION_GRANTED) {
            Forwarding.send(this, Forwarding.DEACTIVATE)
        }
        render()
    }

    // ---------- Listen bearbeiten ----------

    private fun addPattern(key: String) {
        ask("Muster hinzufügen", "z. B. 8275 oder 0664 8275", InputType.TYPE_CLASS_PHONE) { v ->
            if (Numbers.canonical(v).isNotEmpty()) {
                val list = store.entries(key)
                list.add(Entry(v, v, false))
                store.setEntries(key, list)
            }
            render()
        }
    }

    private fun pickContact(req: Int) {
        startActivityForResult(Intent(Intent.ACTION_PICK, ContactsContract.CommonDataKinds.Phone.CONTENT_URI), req)
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == reqRole || requestCode == reqPerm) {
            render()
            return
        }
        val uri = data?.data
        if (resultCode != RESULT_OK || uri == null) return
        var name = ""
        var number = ""
        contentResolver.query(
            uri,
            arrayOf(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME, ContactsContract.CommonDataKinds.Phone.NUMBER),
            null, null, null
        )?.use { c ->
            if (c.moveToFirst()) {
                name = c.getString(0) ?: ""
                number = c.getString(1) ?: ""
            }
        }
        if (Numbers.canonical(number).isEmpty()) return
        when (requestCode) {
            reqBlock -> addExact(Store.KEY_BLOCK, name, number)
            reqAllow -> addExact(Store.KEY_ALLOW, name, number)
            reqForward -> {
                store.forwardNumber = Numbers.international(number)
                store.forwardLabel = name
                if (store.active) sendForwarding()
            }
        }
        render()
    }

    private fun addExact(key: String, name: String, number: String) {
        val list = store.entries(key)
        list.add(Entry(name.ifBlank { number }, number, true))
        store.setEntries(key, list)
    }

    private fun addEntryRows(root: LinearLayout, key: String) {
        val items = store.entries(key)
        if (items.isEmpty()) root.addView(label("– leer –"))
        items.forEachIndexed { idx, e ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }
            val text = TextView(this).apply {
                this.text = if (e.exact) "${e.label}\n${e.value}" else "Muster: ${e.value}"
                textSize = 15f
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }
            row.addView(text)
            row.addView(button("✕") {
                items.removeAt(idx)
                store.setEntries(key, items)
                render()
            })
            root.addView(row)
        }
        val buttons = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        buttons.addView(button("Muster hinzufügen") { addPattern(key) })
        buttons.addView(button("Aus Telefonbuch") {
            pickContact(if (key == Store.KEY_BLOCK) reqBlock else reqAllow)
        })
        root.addView(buttons)
    }

    // ---------- Oberfläche ----------

    private fun render() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(8), dp(16), dp(32))
        }

        // Einrichtung
        val ok = setupComplete()
        root.addView(header("Einrichtung"))
        root.addView(label(if (ok) "✓ Berechtigungen und Anruf-Filter aktiv" else "Noch nicht eingerichtet: Berechtigungen (Telefon, Kontakte) und Anruf-Filter fehlen."))
        if (!ok) root.addView(button("Einrichtung starten") { setup() })

        // Schalter
        root.addView(header("Funkstille"))
        val sw = Switch(this).apply {
            text = "Dienstliche Anrufe abweisen"
            textSize = 16f
            isChecked = store.active
        }
        sw.setOnCheckedChangeListener { _, on -> if (on) enable() else disable() }
        root.addView(sw)

        // Umleitung
        root.addView(header("Umleitung (Anrufer werden weitergeleitet)"))
        val group = RadioGroup(this).apply { orientation = RadioGroup.VERTICAL }
        val rbNumber = RadioButton(this).apply {
            text = "Wunschnummer"
            id = 1001
        }
        val rbMailbox = RadioButton(this).apply {
            text = "Mailbox"
            id = 1002
        }
        group.addView(rbNumber)
        group.addView(rbMailbox)
        group.check(if (store.forwardMode == "mailbox") 1002 else 1001)
        group.setOnCheckedChangeListener { _, id ->
            store.forwardMode = if (id == 1002) "mailbox" else "number"
            render()
        }
        root.addView(group)

        if (store.forwardMode == "mailbox") {
            root.addView(label("Mailbox-Nummer: " + store.mailboxNumber.ifBlank { "nicht gesetzt" }))
            root.addView(button("Mailbox-Nummer eingeben") {
                ask("Mailbox-Nummer", "laut A1-Mobilbox-Einstellungen", InputType.TYPE_CLASS_PHONE) { v ->
                    store.mailboxNumber = Numbers.international(v)
                    render()
                }
            })
        } else {
            val shown = if (store.forwardNumber.isBlank()) "nicht gewählt"
            else (store.forwardLabel.ifBlank { "" } + " " + store.forwardNumber).trim()
            root.addView(label("Ziel: $shown"))
            val b = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            b.addView(button("Aus Telefonbuch") { pickContact(reqForward) })
            b.addView(button("Nummer eingeben") {
                ask("Wunschnummer", "z. B. 0664 1234567", InputType.TYPE_CLASS_PHONE) { v ->
                    store.forwardNumber = Numbers.international(v)
                    store.forwardLabel = ""
                    if (store.active) sendForwarding()
                    render()
                }
            })
            root.addView(b)
        }
        val fb = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        fb.addView(button("Umleitung jetzt senden") { sendForwarding() })
        fb.addView(button("Umleitung entfernen") { Forwarding.send(this, Forwarding.DEACTIVATE) })
        root.addView(fb)

        // Sperrliste
        root.addView(header("Sperrliste"))
        root.addView(label("Muster gilt für alle Nummern, die diese Ziffern enthalten (z. B. 8275).", 13f))
        addEntryRows(root, Store.KEY_BLOCK)

        // Whitelist
        root.addView(header("Whitelist (hat Vorrang)"))
        root.addView(label("Diese Nummern werden nie abgewiesen, auch wenn sie zur Sperrliste passen.", 13f))
        addEntryRows(root, Store.KEY_ALLOW)

        // Protokoll
        root.addView(header("Protokoll"))
        val log = store.log()
        if (log.isEmpty()) root.addView(label("– noch nichts abgewiesen –"))
        val fmt = SimpleDateFormat("dd.MM. HH:mm", Locale.GERMAN)
        for (l in log.take(60)) {
            val who = if (l.name.isBlank()) l.number else "${l.name} (${l.number})"
            root.addView(label("${fmt.format(Date(l.time))}  $who", 14f))
        }
        if (log.isNotEmpty()) root.addView(button("Protokoll leeren") {
            store.clearLog()
            render()
        })

        // Update
        root.addView(header("App-Update"))
        root.addView(label("Installierte Version: Build ${Updater.installedBuild(this)}", 13f))
        root.addView(button("Nach Update suchen") { Updater.check(this, false) })

        setContentView(ScrollView(this).apply { addView(root) })
    }
}
