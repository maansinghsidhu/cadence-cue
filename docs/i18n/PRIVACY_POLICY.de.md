# Datenschutzerklärung — CadenceCue

**Gültigkeitsdatum:** 27. Dezember 2026  
**Entwickler:** Northfield Software LTD (Maani Singh)  
**Anschrift:** 89 Queens Head Road, Birmingham, Vereinigtes Königreich  
**Support-E-Mail:** maanindersinghsidhu@gmail.com  
**Web-Link:** https://maansinghsidhu.github.io/northfield-software-ltd/privacy-policy.html#cadence-cue

## 1. Offline-First-Architektur & Keine Kontopflicht
CadenceCue führt den Live-WPM-Kadenzmesser, den akustischen Silbenkern-VAD, die Pausenverhältnis-Berechnung und die Füllwort-Erkennung **100 % lokal auf Ihrem Gerät** aus. Sie sind niemals verpflichtet, ein Konto zu erstellen, sich anzumelden oder Mikrofon-Audio hochzuladen, um die Kernprobenfunktionen zu nutzen.

## 2. Mikrofon-Audio (`RECORD_AUDIO`)
Während der Live-Mikrofon-Probe erfasstes Mikrofon-Audio wird in Echtzeit-Speicherpuffern auf dem Gerät verarbeitet, um akustische Energiehüllkurven, Silbenkerne und Kadenzvarianz zu berechnen. Roh-Audioaufnahmen werden **nicht** auf Server von Northfield Software LTD hochgeladen. Wenn die On-Device-Spracherkennung aktiv ist, wird die Transkription vom Android-Dienst `SpeechRecognizer` verwaltet.

## 3. Optionale Pro-Funktionen (KI-Kritik & Cloud-Sync)
- **Firebase AI Logic (`gemini-2.5-flash`)**: Nur wenn Sie in CadenceCue Pro explizit auf **Vortrag mit KI analysieren** tippen, werden Ihre Proben-Transkription und anonymisierte Kadenz-Telemetrie (WPM, Pausenzahlen, Zeitstempel) an Firebase AI Logic gesendet, um Tempogefühl-Feedback zu generieren.
- **Optionales Google Sign-In & Cloud-Sync**: Nur wenn Sie sich in den Studioeinstellungen für die Anmeldung mit Google entscheiden, werden Ihre Stichpunktkarten, Probenzusammenfassungen und benutzerdefinierten Füllwort-Watchlists in Ihrem privaten Benutzerpfad innerhalb der benannten Cloud Firestore-Datenbank `cadence-cue` synchronisiert.

## 4. Google Play Billing
Abonnements und lebenslange Freischaltungen werden sicher über Google Play Billing abgewickelt. Northfield Software LTD sammelt oder speichert keine Zahlungskartendaten.

## 5. Datenlöschung & Kontakt
Sie können lokale Stichpunktkarten und Proben-Takes direkt in der App löschen oder jederzeit die vollständige Löschung der Cloud-Kontodaten per E-Mail an `maanindersinghsidhu@gmail.com` anfordern.
