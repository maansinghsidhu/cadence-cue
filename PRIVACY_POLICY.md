# Privacy Policy — CadenceCue

**Effective Date:** December 27, 2026  
**Developer:** Northfield Software LTD (`maanindersinghsidhu@gmail.com`)

## 1. On-Device Audio & Rehearsal Data
CadenceCue processes microphone audio (`RECORD_AUDIO`) strictly in-memory on your device to compute words per minute (WPM), pause ratios, pitch variance, and filler-word timestamps. Raw microphone audio is never uploaded to external servers.

## 2. Local Storage
Your scripts, rehearsal summaries, custom filler watchlists, and preferences are stored locally in an app-private Room database and DataStore preferences on your device.

## 3. Optional Cloud Sync & AI Critique
- **Google Sign-In & Cloud Firestore Sync (Optional):** Only activated if you explicitly sign in inside Studio Settings. When enabled, your scripts, take summaries, and preferences sync to your private tenant-isolated account (`/users/{uid}/...`).
- **AI Pacing Critique (Optional Pro Feature):** Only invoked when you tap **AI Critique** on a completed take. Only the take text transcript and numeric pacing metrics are sent to Firebase AI Logic (`gemini-2.5-flash`).

## 4. Payments
Pro subscriptions and lifetime unlocks are processed securely through Google Play Billing. Northfield Software LTD never receives or stores your payment card details.

## 5. Contact & Deletion Requests
To request deletion of optional cloud-synced records or ask privacy questions, email `maanindersinghsidhu@gmail.com`.
