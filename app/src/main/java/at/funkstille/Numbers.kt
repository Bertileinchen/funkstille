package at.funkstille

/** Ein Eintrag der Sperrliste oder Whitelist. exact = ganze Nummer (Kontakt), sonst Muster ("enthält"). */
data class Entry(val label: String, val value: String, val exact: Boolean)

object Numbers {
    /**
     * Vereinheitlicht Schreibweisen: "0664 8275", "+43 664 8275" und "0043 664 8275"
     * werden alle zu "436648275". Muster ohne führende 0/+/00 (z. B. "8275") bleiben unverändert.
     */
    fun canonical(raw: String): String {
        val hasPlus = raw.trim().startsWith("+")
        val d = raw.filter { it.isDigit() }
        if (d.isEmpty()) return ""
        if (hasPlus) return d
        if (d.startsWith("00")) return d.substring(2)
        if (d.startsWith("0")) return "43" + d.substring(1)
        return d
    }

    /** Nummer im internationalen Format, z. B. +436648275123 (für Umleitungscodes). */
    fun international(raw: String): String {
        val c = canonical(raw)
        return if (c.isEmpty()) "" else "+$c"
    }

    fun matches(entry: Entry, number: String): Boolean {
        val n = canonical(number)
        val p = canonical(entry.value)
        if (n.isEmpty() || p.isEmpty()) return false
        return if (entry.exact) n == p else n.contains(p)
    }
}

object Filter {
    /** Whitelist hat Vorrang vor der Sperrliste. */
    fun shouldBlock(store: Store, number: String): Boolean {
        if (store.entries(Store.KEY_ALLOW).any { Numbers.matches(it, number) }) return false
        return store.entries(Store.KEY_BLOCK).any { Numbers.matches(it, number) }
    }
}
