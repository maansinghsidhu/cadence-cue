# CadenceCue: Speech Pace Coach

**CadenceCue** (`com.northfield.cadencecue`) is an offline-first Android public-speaking WPM cadence, pause-ratio, and filler-word rehearsal studio built for keynote speakers, founders, and job interviewees.

## Key Capabilities
- **Dual-Stage Acoustic & Transcript Engine:** Combines a pure-Kotlin Mermelstein syllable-nucleus VAD (live syllables/sec, WPM, micro-pause vs. rhetorical-pause ratio, pitch variance) with on-device `SpeechRecognizer` hesitation/filler (`um`, `uh`, `like`) timestamping.
- **Broadcast Studio Slate & Amber Cue Card UI:** Full-bleed auto-scrolling teleprompter overlay with collapsible Live WPM Arc tachometer and Post-Take Timeline Scrubber with tap-to-jump filler pins.
- **Native Android Superpowers:** Quick Settings Instant Rehearsal Tile, Upcoming-Talk Countdown Jetpack Glance Widget, and App Shortcuts.
- **Commercial Pro Upgrades (Google Play Billing v8):** Optional Gemini AI pacing critique & STAR rewrite, branded PDF rehearsal scorecard export, and optional multi-device Firebase Auth + Cloud Firestore sync.

## Privacy & Offline Guarantee
All live audio DSP, syllable counting, teleprompter scrolling, and filler-word detection run 100% locally on your device with zero forced sign-in and zero ads.
