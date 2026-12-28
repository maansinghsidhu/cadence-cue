# Privacy Policy — CadenceCue

**Effective Date:** December 27, 2026  
**Developer:** Northfield Software LTD (Maani Singh)  
**Address:** 89 Queens Head Road, Birmingham, United Kingdom  
**Support Email:** maanindersinghsidhu@gmail.com  
**Web Anchor:** https://maansinghsidhu.github.io/northfield-software-ltd/privacy-policy.html#cadence-cue

## 1. Offline-First Architecture & Zero Forced Accounts
CadenceCue runs its live WPM cadence meter, syllable-nucleus acoustic voice activity detector, pause-ratio calculator, and on-device filler detection **100% locally on your device**. You are never required to create an account, sign in, or upload microphone audio to use core rehearsal features.

## 2. Microphone Audio (`RECORD_AUDIO`)
Microphone audio captured during Live Mic Rehearsal is processed in real-time memory buffers on-device to compute acoustic energy envelopes, syllable nuclei, and cadence variance. Raw audio recordings are **not** uploaded to Northfield Software LTD servers. When on-device speech recognition is active, transcription is handled by the device's Android `SpeechRecognizer` service.

## 3. Optional Pro Features (AI Critique & Cloud Sync)
- **Firebase AI Logic (`gemini-2.5-flash`)**: Only when you explicitly tap **Analyze Delivery with AI** in CadenceCue Pro are your rehearsal transcript and anonymized cadence telemetry (WPM, pause counts, timestamps) sent to Firebase AI Logic to generate pacing feedback.
- **Optional Google Sign-In & Cloud Sync**: Only if you choose to sign in with Google in Studio Settings are your cue-card scripts, rehearsal summaries, and custom filler watchlists synced to your private user path inside the tenant-isolated `cadence-cue` Cloud Firestore database.

## 4. Google Play Billing
Subscriptions and lifetime unlocks are processed securely by Google Play Billing. Northfield Software LTD does not collect or store payment card details.

## 5. Data Deletion & Contact
You may delete local cue cards and rehearsal takes directly inside the app, or request full cloud account data deletion at any time by emailing `maanindersinghsidhu@gmail.com`.
