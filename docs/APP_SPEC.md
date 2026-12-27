# CadenceCue (`cadence-cue`) — Bespoke Commercial Google Play Specification

- **Global Portfolio Number:** App #48 of 150 (Wave 2 · Position #18/30)
- **Package ID:** `com.northfield.cadencecue`
- **Google Play Title (`<= 30` chars):** `CadenceCue: Speech Pace Coach`
- **Cluster & Pillar:** `B4` — Audio DSP, Acoustic Physics, Timegrapher, Bioacoustics & Signal Labs (Pillar B — Multimodal AI Scanner, Vision, Audio & Document Studios)
- **Research Rubric Score:** **92/100**
- **Firebase Blaze Project:** `fleet-03-maani`
- **Identity Platform Auth Tenant ID (`FIREBASE_TENANT_ID`):** `cadence-cue-s8hr2`
- **Named Cloud Firestore Database ID (`FIRESTORE_DATABASE_ID`):** `cadence-cue`
- **Privacy Policy URL:** `https://maansinghsidhu.github.io/northfield-software-ltd/privacy-policy.html#cadence-cue`

---

## 1. Market Research & Competitor Gap Evidence
- **Value Proposition:** Offline public-speaking WPM cadence, pause-ratio & filler rehearsal coach
- **Competitor Gap Verified:** Orai, Speeko, Yoodli, and Speak Coach face persistent Play Store complaints for forcing credit-card trials, gating core WPM and pause analytics behind $8-$15+/month paywalls, and requiring cloud upload latency for basic rehearsal checks.
- **Primary ASO Keyword:** `speech pace coach`
- **Secondary ASO Keywords:** `filler word counter`, `wpm speaking tracker`, `interview rehearsal timer`

## 2. Strictly Bespoke UX & Visual Identity (ZERO Starter Templates Allowed)
- **UX Navigation Paradigm (Build Ground-Up):** **Live Teleprompter Overlay + Post-Take Timeline Scrubber**
- **Design Archetype:** Broadcast Studio Slate & Amber Cue Card
- **Verified Light/Dark Brand Palette (`>= 4.5:1` WCAG Contrast):**
  - Light Surface: `#F8F9FA` · Dark Surface: `#0F1218`
  - Primary Accent: `#E07A22` · Secondary Accent: `#2A7B88`
- **Typography Pairing:** DM Sans + Space Mono (use `fontFeatureSettings = "tnum"` on all numeric metrics/calculators).
- **Signature Custom Compose `Canvas` / Interactive Control:** Live WPM arc gauge synced to a word-cadence & rhetorical-pause waveform timeline with tap-to-jump filler markers
- **Native Android Superpower:** Quick Settings Instant Rehearsal Tile, On-Device SpeechRecognizer + Acoustic VAD Fusion, and Upcoming-Talk Countdown Glance Widget
- **Permissions Policy:** `android.permission.RECORD_AUDIO`

## 3. Core Pure-Kotlin Domain Engine
Dual-stage offline delivery engine combining Mermelstein syllable-nucleus energy-envelope VAD (live syllables/sec, WPM, micro-pause vs. rhetorical-pause ratio, pitch monotony variance) with on-device Android SpeechRecognizer hesitation/filler ('um', 'uh', 'like') timestamping.

## 4. Two-Tier Commercial Value & Monetization (Google Play Billing Library v8)

### Generous Free Tier (100% Offline-Capable, Zero Forced Login, Zero Ads)
- 100% offline live WPM cadence meter, pause-ratio tracker, and local filler-word counter with zero account wall or ads
- Adjustable auto-scrolling teleprompter script view with customizable target WPM zone (e.g. 120-155 WPM)
- Post-take interactive timeline scrubber marking rushed bursts, long silences, and detected filler timestamps
- Basic plain-text transcript with WPM/pause statistics export via Android Share sheet

### High-Converting Paid Pro Tier (`com.android.billingclient:billing-ktx:8.0.0`)
- **Play Billing Product IDs & Pricing:**
  - Monthly Subscription (`cadencecue_pro_monthly`): `$4.99/mo`
  - Annual Subscription (`cadencecue_pro_yearly`): `$27.99/yr` *(highlighted best-value plan)*
  - Lifetime One-Time Unlock (`cadencecue_pro_lifetime`): `$49.99`
- **Pro Features:**
- Firebase AI Logic (gemini-2.5-flash) pacing-burst critique, breath-cue placement, and STAR answer conciseness rewrite
- Cross-device script and rehearsal history sync via Firebase Auth (Google Sign-In) and Named Cloud Firestore DB
- Branded PDF speech rehearsal scorecard and annotated teleprompter script export
- Multi-take delivery progression charts, custom filler-phrase watchlists, and keynote/interview time-budget presets
- **Firebase AI Logic (`com.google.firebase:firebase-ai` -> `gemini-2.5-flash`):**
  Structured delivery & script refinement via Firebase AI Logic (gemini-2.5-flash): combines local rehearsal transcript with WPM/pause-burst JSON to flag rushed sections, insert exact breath-pause cues, and tighten STAR interview answers.
  *(Must support deterministic offline/CI preview fallback when `google-services.json` is absent in untrusted PR CI or device is offline, and live `Firebase.ai.generativeModel("gemini-2.5-flash")` when `google-services.json` is present!)*
- **Multi-Device Cloud Sync (Identity Platform Tenant + Named Firestore DB):**
  - Tenant-scoped `FirebaseAuth`: `FirebaseAuth.getInstance().apply { tenantId = BuildConfig.FIREBASE_TENANT_ID }` + Google Credential Manager sign-in (strictly optional in Settings/Sync — never block cold start!).
  - Named `FirebaseFirestore`: `FirebaseFirestore.getInstance(FirebaseApp.getInstance(), BuildConfig.FIRESTORE_DATABASE_ID)` syncing owner-scoped collections (`speeches`, `rehearsal_takes`, `filler_benchmarks`) under `/users/{uid}/records/<collection>/items/{docId}`, `/users/{uid}/backups/{docId}`, `/users/{uid}/preferences/{docId}`, and `/users/{uid}/ai_history/{docId}`.

## 5. Required Skills for This App's Dedicated Builder Chat
- `android-design-craft`
- `ui-ux-craft`
- `firebase-ai-logic-basics`
- `firebase-auth-basics`
- `firestore-rules-author`
- `backend-resilience`
- `android-qa-testing`
- `android-release-aso`

## 6. Mandatory Maestro KVM E2E Flows
- `.maestro/01-live-rehearsal-wpm-hud.yaml`
- `.maestro/02-teleprompter-pause-scrub.yaml`
- `.maestro/03-filler-tag-review-export.yaml`
