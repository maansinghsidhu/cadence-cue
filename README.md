# CadenceCue — Broadcast Speech Pace & Pause Coach

**CadenceCue** (`com.northfield.cadencecue`) is an offline-first Android speech rehearsal studio built in Kotlin and Jetpack Compose. It pairs a dual-stage **Mermelstein syllable-nucleus acoustic VAD engine** with on-device **SpeechRecognizer** hesitation timestamping inside a **Broadcast Studio Slate & Amber Cue Card** interface.

## Core Capabilities (Free & 100% Offline, Zero Forced Sign-In, Zero Ads)
- **Live WPM Arc Gauge + Teleprompter Overlay**: Track live words-per-minute, syllables/sec, micro-pauses vs. rhetorical pauses, and cadence variance directly above your adjustable cue card.
- **Post-Take Waveform Timeline Scrubber**: Drag or tap across the synced cadence waveform to inspect rushed bursts, extended stalls, and **tap-to-jump filler markers** (`um`, `uh`, `like`).
- **Guided Pace Run & Local Exports**: Run script-paced rehearsals anywhere, then share plain-text summaries, CSV reports, or JSON cue-card backups.
- **Android Native Superpowers**: Quick Settings Instant Rehearsal Tile, Upcoming-Talk Countdown Jetpack Glance Widget, and Static App Shortcuts.

## CadenceCue Pro (Google Play Billing v8)
- **Firebase AI Logic (`gemini-2.5-flash`) Pacing Critique**: Flags rushed windows, inserts `[BREATH]` cues, and tightens STAR interview answers.
- **Optional Multi-Device Cloud Sync**: Tenant-isolated Google Sign-In (`cadence-cue-s8hr2`) + Named Cloud Firestore (`cadence-cue`).
- **Branded PDF Scorecards, Multi-Take Progression Charts & Custom Filler Watchlists**.

## Build & Verify
```bash
./gradlew spotlessCheck detekt lintDebug testDebugUnitTest --no-daemon
./gradlew assembleRelease --no-daemon
```
