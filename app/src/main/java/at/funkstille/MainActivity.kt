package at.funkstille

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.app.role.RoleManager
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.provider.ContactsContract
import android.text.InputType
import android.util.TypedValue
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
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

    // ---------- Design-Bausteine ----------

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    private fun col(id: Int) = getColor(id)

    private fun shape(color: Int, radiusDp: Int): GradientDrawable =
        GradientDrawable().apply {
            setColor(color)
            cornerRadius = dp(radiusDp).toFloat()
        }

    private fun params(top: Int = 0, bottom: Int = 0, w: Int = ViewGroup.LayoutParams.MATCH_PARENT) =
        LinearLayout.LayoutParams(w, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            setMargins(0, dp(top), 0, dp(bottom))
        }

    private fun text(
        s: String,
        size: Float = 15f,
        color: Int = col(R.color.text),
        bold: Boolean = false
    ): TextView = TextView(this).apply {
        this.text = s
        setTextSize(TypedValue.COMPLEX_UNIT_SP, size)
        setTextColor(color)
        if (bold) setTypeface(null, Typeface.BOLD)
    }

    private fun muted(s: String, size: Float = 13f) = text(s, size, col(R.color.text_muted))

    private fun card(bg: Int = col(R.color.surface)): LinearLayout =
        LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = shape(bg, 20)
            setPadding(dp(18), dp(16), dp(18), dp(16))
            layoutParams = params(bottom = 12)
        }

    private fun cardTitle(s: String) = text(s, 17f, bold = true).apply { setPadding(0, 0, 0, dp(4)) }

    private fun button(label: String, primary: Boolean = false, onClick: () -> Unit): Button =
        Button(this).apply {
            text = label
            isAllCaps = false
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            stateListAnimator = null
            minHeight = 0
            minimumHeight = 0
            setPadding(dp(16), dp(10), dp(16), dp(10))
            if (primary) {
                background = shape(col(R.color.accent), 22)
                setTextColor(col(R.color.on_accent))
            } else {
                background = shape(col(R.color.surface_variant), 22)
                setTextColor(col(R.color.text))
            }
            setOnClickListener { onClick() }
        }

    private fun buttonRow(vararg buttons: Button): LinearLayout =
        LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = params(top = 10)
            buttons.forEachIndexed { i, b ->
                addView(b, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                    if (i > 0) leftMargin = dp(8)
                })
            }
        }

    /** Umschalter mit zwei oder mehr Optionen. */
    private fun segmented(options: List<String>, selected: Int, onSelect: (Int) -> Unit): LinearLayout =
        LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            background = shape(col(R.color.surface_variant), 22)
            setPadding(dp(4), dp(4), dp(4), dp(4))
            layoutParams = params(top = 8)
            options.forEachIndexed { i, o ->
                val on = i == selected
                addView(TextView(context).apply {
                    text = o
                    gravity = Gravity.CENTER
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
                    setTypeface(null, if (on) Typeface.BOLD else Typeface.NORMAL)
                    setTextColor(col(if (on) R.color.on_accent else R.color.text))
                    if (on) background = shape(col(R.color.accent), 18)
                    setPadding(dp(8), dp(10), dp(8), dp(10))
                    setOnClickListener { onSelect(i) }
                }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            }
        }

    private fun chip(title: String, subtitle: String?, onRemove: () -> Unit): LinearLayout =
        LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = shape(col(R.color.surface_variant), 14)
            setPadding(dp(14), dp(10), dp(6), dp(10))
            layoutParams = params(top = 6)
            val box = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
            box.addView(text(title, 15f, bold = true))
            if (subtitle != null) box.addView(muted(subtitle))
            addView(box, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            addView(TextView(context).apply {
                text = "✕"
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
                setTextColor(col(R.color.text_muted))
                gravity = Gravity.CENTER
                setPadding(dp(14), dp(6), dp(14), dp(6))
                setOnClickListener { onRemove() }
            })
        }

    private fun ask(title: String, hint: String, inputType: Int, onOk: (String) -> Unit) {
        val input = EditText(this).apply {
            this.hint = hint
            this.inputType = inputType
            setPadding(dp(24), dp(16), dp(24), dp(16))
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
        if (checkSelfPermission(Manifest.permission.CALL_PHONE) == PackageManager.PERMISSION_GRANTED &&
            forwardTarget().isNotBlank()
        ) {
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

    private fun listCard(title: String, hint: String, key: String): LinearLayout {
        val c = card()
        c.addView(cardTitle(title))
        c.addView(muted(hint))
        val items = store.entries(key)
        if (items.isEmpty()) {
            c.addView(muted("Noch nichts eingetragen.").apply { setPadding(0, dp(10), 0, 0) })
        }
        items.forEachIndexed { idx, e ->
            val remove = {
                items.removeAt(idx)
                store.setEntries(key, items)
                render()
            }
            c.addView(
                if (e.exact) chip(e.label, e.value, remove)
                else chip("Muster: ${e.value}", "enthält diese Ziffern", remove)
            )
        }
        c.addView(buttonRow(
            button("+ Muster") { addPattern(key) },
            button("+ Kontakt") { pickContact(if (key == Store.KEY_BLOCK) reqBlock else reqAllow) }
        ))
        return c
    }

    // ---------- Oberfläche ----------

    private fun render() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(20), dp(16), dp(32))
        }

        // Kopf mit Logo
        val head = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = params(bottom = 16)
        }
        head.addView(ImageView(this).apply {
            setImageResource(R.drawable.ic_logo)
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(0xFF5A78FF.toInt(), 0xFF2E49C9.toInt(), 0xFF16226B.toInt())
            ).apply { cornerRadius = dp(16).toFloat() }
            clipToOutline = true
        }, LinearLayout.LayoutParams(dp(56), dp(56)))
        val titles = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), 0, 0, 0)
        }
        titles.addView(text("Funkstille", 26f, bold = true))
        titles.addView(muted("Dienstliche Anrufe im Urlaub abweisen"))
        head.addView(titles)
        root.addView(head)

        // Einrichtung (nur wenn nötig)
        val ok = setupComplete()
        if (!ok) {
            val c = card(col(R.color.warn_bg))
            c.addView(text("Einrichtung nötig", 17f, col(R.color.warn_text), true))
            c.addView(text(
                "Funkstille braucht die Berechtigungen Telefon und Kontakte und muss als Anruf-Filter bestätigt werden.",
                14f, col(R.color.warn_text)
            ).apply { setPadding(0, dp(4), 0, 0) })
            c.addView(buttonRow(button("Einrichtung starten", true) { setup() }))
            root.addView(c)
        }

        // Hauptschalter
        val on = store.active
        val main = card(col(if (on) R.color.active_bg else R.color.surface))
        val mainRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val mainText = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        mainText.addView(text(if (on) "Funkstille ist AN" else "Funkstille ist AUS", 20f, bold = true))
        mainText.addView(muted(if (on) "Gesperrte Nummern werden abgewiesen." else "Alle Anrufe kommen normal durch."))
        mainRow.addView(mainText, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        val sw = Switch(this).apply {
            isChecked = on
            val states = arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf())
            thumbTintList = ColorStateList(states, intArrayOf(col(R.color.accent), col(R.color.text_muted)))
            trackTintList = ColorStateList(states, intArrayOf(col(R.color.surface_variant), col(R.color.surface_variant)))
        }
        sw.setOnCheckedChangeListener { _, checked -> if (checked) enable() else disable() }
        mainRow.addView(sw)
        main.addView(mainRow)
        root.addView(main)

        // Umleitung
        val fwd = card()
        fwd.addView(cardTitle("Umleitung"))
        fwd.addView(muted("Wohin Anrufer geleitet werden, wenn sie abgewiesen werden."))
        fwd.addView(segmented(listOf("Wunschnummer", "Mailbox"), if (store.forwardMode == "mailbox") 1 else 0) { i ->
            store.forwardMode = if (i == 1) "mailbox" else "number"
            render()
        })
        if (store.forwardMode == "mailbox") {
            fwd.addView(text("Mailbox: " + store.mailboxNumber.ifBlank { "keine Nummer gesetzt" }, 15f).apply {
                setPadding(0, dp(12), 0, 0)
            })
            fwd.addView(buttonRow(button("Mailbox-Nummer eingeben") {
                ask("Mailbox-Nummer", "leer lassen = keine Umleitung", InputType.TYPE_CLASS_PHONE) { v ->
                    store.mailboxNumber = Numbers.international(v)
                    render()
                }
            }))
        } else {
            val shown = if (store.forwardNumber.isBlank()) "noch nicht gewählt"
            else (store.forwardLabel + " " + store.forwardNumber).trim()
            fwd.addView(text("Ziel: $shown", 15f).apply { setPadding(0, dp(12), 0, 0) })
            fwd.addView(buttonRow(
                button("Aus Telefonbuch") { pickContact(reqForward) },
                button("Nummer eingeben") {
                    ask("Wunschnummer", "z. B. 0664 1234567", InputType.TYPE_CLASS_PHONE) { v ->
                        store.forwardNumber = Numbers.international(v)
                        store.forwardLabel = ""
                        if (store.active) sendForwarding()
                        render()
                    }
                }
            ))
        }
        fwd.addView(buttonRow(
            button("Umleitung senden") { sendForwarding() },
            button("Umleitung löschen") { Forwarding.send(this, Forwarding.DEACTIVATE) }
        ))
        root.addView(fwd)

        // Listen
        root.addView(listCard("Sperrliste", "Muster gilt für alle Nummern, die diese Ziffern enthalten (z. B. 8275).", Store.KEY_BLOCK))
        root.addView(listCard("Whitelist", "Diese Nummern werden nie abgewiesen und haben Vorrang vor der Sperrliste.", Store.KEY_ALLOW))

        // Protokoll
        val logCard = card()
        logCard.addView(cardTitle("Protokoll"))
        val log = store.log()
        if (log.isEmpty()) logCard.addView(muted("Noch nichts abgewiesen."))
        val fmt = SimpleDateFormat("dd.MM. HH:mm", Locale.GERMAN)
        for (l in log.take(60)) {
            val who = if (l.name.isBlank()) l.number else "${l.name} (${l.number})"
            logCard.addView(LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = params(top = 6)
                addView(muted(fmt.format(Date(l.time)), 13f).apply { minWidth = dp(84) })
                addView(text(who, 14f))
            })
        }
        if (log.isNotEmpty()) logCard.addView(buttonRow(button("Protokoll leeren") {
            store.clearLog()
            render()
        }))
        root.addView(logCard)

        // Update
        val upd = card()
        upd.addView(cardTitle("App-Update"))
        upd.addView(muted("Installierte Version: Build ${Updater.installedBuild(this)}"))
        upd.addView(buttonRow(button("Nach Update suchen") { Updater.check(this, false) }))
        root.addView(upd)

        setContentView(ScrollView(this).apply {
            setBackgroundColor(col(R.color.bg))
            isVerticalScrollBarEnabled = false
            addView(root)
        })
    }
}
