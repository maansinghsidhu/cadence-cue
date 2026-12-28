# Traduction en Français (fr-FR) — CadenceCue

**CadenceCue** (`com.northfield.cadencecue`) est un studio de répétition vocale hors ligne sur Android développé en Kotlin et Jetpack Compose. Il associe un **moteur VAD acoustique à noyau syllabique de Mermelstein** à double étape et un horodatage des hésitations sur l'appareil via **SpeechRecognizer**, le tout dans une interface de **Studio de Diffusion et de Cartes Ambrées**.

## Fonctionnalités Principales (Gratuit et 100% Hors Ligne, Zéro Compte Obligatoire, Zéro Publicité)
- **Jauge d'Arc WPM en Direct + Superposition de Prompteur** : Suivez les mots par minute en temps réel, les syllabes/sec, les micro-pauses par rapport aux pauses rhétoriques et la variance de cadence directement au-dessus de votre carte de prompteur réglable.
- **Chronologie Interactive Post-Prise** : Faites glisser ou touchez la forme d'onde synchronisée pour inspecter les accélérations, les pauses prolongées et les **marqueurs de tics cliquables** (« euh », « genre »).
- **Répétition Guidée et Exports Locaux** : Répétez n'importe où au rythme du script, puis partagez des résumés en texte brut, des rapports CSV ou des sauvegardes JSON.
- **Superpouvoirs Natifs Android** : Tuile de Paramètres Rapides pour Répétition Instantanée, Widget Glance de compte à rebours et Raccourcis d'application statiques.

## CadenceCue Pro (Google Play Billing v8)
- **Critique de Rythme par IA Firebase (`gemini-2.5-flash`)** : Signale les passages accélérés, insère des repères de respiration `[RESPIRATION]` et peaufine les réponses d'entretiens STAR.
- **Synchronisation Cloud Multiappareil Optionnelle** : Connexion Google isolée par locataire (`cadence-cue-s8hr2`) + Cloud Firestore nommé (`cadence-cue`).
- **Rapports PDF personnalisés, Graphiques de Progression Multi-Prises et Listes de Surveillance de Tics Personnalisées**.

## Compilation et Vérification
```bash
./gradlew spotlessCheck detekt lintDebug testDebugUnitTest --no-daemon
./gradlew assembleRelease --no-daemon
```
