# Funkstille

Android-App, die im Urlaub dienstliche Anrufe abweist und die Anrufer umleitet.

- **Sperrliste:** Muster ("enthält", z. B. `8275` oder `0664 8275`) und Kontakte aus dem Telefonbuch
- **Whitelist:** hat Vorrang vor der Sperrliste
- **Umleitung:** Wunschnummer (aus dem Telefonbuch) oder Mailbox, per GSM-Code `**67*Nummer#` ("bei besetzt"); entfernt mit `##67#`
- **Protokoll:** Liste der abgewiesenen Anrufe

## APK holen
Nach jedem Push baut GitHub Actions die App. Die fertige `app-debug.apk` liegt unter **Releases → Funkstille (neuester Build)**.
Auf dem Handy herunterladen und installieren (einmalig "Installation aus dieser Quelle" erlauben).

## Erste Schritte
1. App öffnen, **Einrichtung starten**: Telefon-/Kontakte-Berechtigung geben und Funkstille als Anruf-Filter bestätigen.
2. Umleitungsziel wählen, Sperrliste füllen, Schalter an.
