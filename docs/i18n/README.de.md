# Deutsche Übersetzung (de-DE) — CadenceCue

**CadenceCue** (`com.northfield.cadencecue`) ist ein Offline-Sprachproben-Studio für Android in Kotlin und Jetpack Compose. Es verbindet eine zweistufige **Mermelstein Silbenkern-Akustik-VAD-Engine** mit On-Device-Hesitations-Timestamping via **SpeechRecognizer** in einer **Studio-Bühne & Bernsteinfarbene Stichpunktkarten**-Oberfläche.

## Kernfunktionen (Kostenlos & 100% Offline, Kein Anmeldezwang, Keine Werbung)
- **Live-WPM-Bogen + Teleprompter-Overlay**: Verfolgen Sie Wörter pro Minute in Echtzeit, Silben/Sek., Mikro- vs. rhetorische Pausen und Kadenztoleranz direkt über Ihrer einstellbaren Stichpunktkarte.
- **Interaktiver Wellenform-Zeitleisten-Scrubber**: Ziehen oder tippen Sie über die synchronisierte Wellenform, um schnelle Phasen, Pausen und **Füllwort-Sprungmarken zum Antippen** (`ähm`, `quasi`) zu prüfen.
- **Geführter Durchlauf & Lokale Exporte**: Proben Sie an jedem Ort und teilen Sie reine Textzusammenfassungen, CSV-Berichte oder JSON-Backups.
- **Android-Superkräfte**: Schnelleinstellungs-Kachel für Sofortproben, Countdown-Glance-Widget für anstehende Vorträge und statische App-Verknüpfungen.

## CadenceCue Pro (Google Play Billing v8)
- **Firebase AI Logic (`gemini-2.5-flash`) Tempokritik**: Erkennt eilige Passagen, fügt `[ATMUNG]`-Atemhinweise ein und strafft STAR-Interviewantworten.
- **Optionaler Multi-Device-Cloud-Sync**: Mandantenisoliertes Google Sign-In (`cadence-cue-s8hr2`) + benanntes Cloud Firestore (`cadence-cue`).
- **Gedruckte PDF-Berichte, Multi-Take-Verlaufsdiagramme & Benutzerdefinierte Füllwort-Watchlists**.

## Build & Verifizierung
```bash
./gradlew spotlessCheck detekt lintDebug testDebugUnitTest --no-daemon
./gradlew assembleRelease --no-daemon
```
