# Funkstille

Android-App, die im Urlaub dienstliche Anrufe abweist.

- **Sperrliste:** Muster ("enthält", z. B. `8275` oder `0664 8275`) und Kontakte aus dem Telefonbuch
- **Whitelist:** hat Vorrang vor der Sperrliste
- **Protokoll:** Liste der abgewiesenen Anrufe

## APK holen
Nach jedem Push baut GitHub Actions die App. Die fertige `app-debug.apk` liegt unter **Releases → Funkstille (neuester Build)**.
Auf dem Handy herunterladen und installieren (einmalig "Installation aus dieser Quelle" erlauben).

## Erste Schritte
1. App öffnen, **Einrichtung starten**: Telefon-/Kontakte-Berechtigung geben und Funkstille als Anruf-Filter bestätigen.
2. Sperrliste füllen, Schalter an.
