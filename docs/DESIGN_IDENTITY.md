# CadenceCue — Design Identity Specification (`docs/DESIGN_IDENTITY.md`)

## 1. Brand & Archetype
- **App Name:** CadenceCue (`com.northfield.cadencecue`)
- **Design Archetype:** **Broadcast Studio Slate & Amber Cue Card** — modeled after broadcast control-room teleprompters and analog-precision VU / cadence meters. High legibility under studio lighting or dark stage rooms, zero decorative clutter, zero generic purple Material templates.
- **Navigation Paradigm:** **Live Teleprompter Overlay + Post-Take Timeline Scrubber** (bespoke 2-stage flow, zero generic 5-tab bottom bar).
  - **Studio Stage:** Full-bleed cue-card teleprompter with collapsible Live WPM Arc HUD overlay, active word tracking, breath-cue badges, and tactile transport dock.
  - **Post-Take Scrubber Deck:** Interactive synced cadence waveform timeline with tap-to-jump filler pins, transcript highlight synchronization, AI pacing critique, and multi-take progression charts.

## 2. Verified Light & Dark Color System (`>= 4.5:1` WCAG AA)
Material You dynamic color is available as an **optional toggle in Settings** (`useDynamicColor`, defaulting to `false` so the Broadcast Studio Slate & Amber Cue Card brand identity is immediately unmistakable).

### Dark Studio Palette (Primary Stage Experience)
| Token | Hex | Role | Contrast vs Background |
|---|---|---|---|
| `surface` / `background` | `#0F1218` | Studio deep slate stage | — |
| `surfaceContainer` | `#161B24` | Cue card & HUD panel | — |
| `surfaceVariant` | `#1E2532` | Timeline track & chip base | — |
| `onSurface` | `#F0F3F8` | Primary teleprompter ink | `16.86:1` on `#0F1218` |
| `onSurfaceVariant` | `#B8C0CC` | Secondary telemetry labels | `9.12:1` on `#181E28` |
| `primary` | `#F08C36` | Amber cue card & active WPM highlight | `7.60:1` on `#0F1218` |
| `onPrimary` | `#1A0D00` | Ink on primary amber CTA | `7.73:1` on `#F08C36` |
| `secondary` | `#4DB3C4` | Studio teal sweet-spot cadence band | `7.64:1` on `#0F1218` |
| `onSecondary` | `#041C20` | Ink on secondary teal | `7.18:1` on `#4DB3C4` |
| `tertiary` (`CueAccent`) | `#E07A22` | Signature Canvas needle & peak cue | `6.23:1` on `#0F1218` |
| `error` | `#F26D65` | Rushed burst / extended stall alert | `6.32:1` on `#0F1218` |

### Light Cue Card Palette
| Token | Hex | Role | Contrast vs Background |
|---|---|---|---|
| `surface` / `background` | `#F8F9FA` | Crisp studio paper card | — |
| `surfaceContainer` | `#FFFFFF` | Elevated teleprompter & timeline card | — |
| `surfaceVariant` | `#ECEFF3` | Recessed track & chip surface | — |
| `onSurface` | `#12161F` | High-contrast ink | `17.17:1` on `#F8F9FA` |
| `onSurfaceVariant` | `#424A57` | Secondary telemetry labels | `7.75:1` on `#ECEFF3` |
| `primary` | `#A84E06` | Accessible burnt-amber interactive CTA | `5.30:1` on `#F8F9FA` |
| `onPrimary` | `#FFFFFF` | Crisp white ink on primary button | `5.59:1` on `#A84E06` |
| `secondary` | `#1D626E` | Deep broadcast teal sweet-spot text/CTA | `6.59:1` on `#F8F9FA` |
| `onSecondary` | `#FFFFFF` | Crisp white ink on secondary button | `6.94:1` on `#1D626E` |
| `tertiary` | `#2A7B88` | Signature studio teal accent | `4.65:1` on `#F8F9FA` |
| `error` | `#B3261E` | Rushed burst / stall warning | `6.54:1` on `#F8F9FA` |

## 3. Typography & Tabular Numerals
- **Display & UI Body:** `DM Sans` (`res/font/dm_sans.ttf`) — geometric clarity on teleprompter cue cards at `1.0x–1.5x` system font scaling.
- **Telemetry & Timers:** `Space Mono` (`res/font/space_mono_regular.ttf`, `res/font/space_mono_bold.ttf`) with `fontFeatureSettings = "tnum"` applied to every WPM readout, syllables/sec counter, countdown timer, pause-ratio percentage, and billing price so live digits never jitter horizontally.

## 4. Signature Compose `Canvas` & Tactile Haptics
- **Live WPM Arc Gauge (`LiveWpmArcCanvas`)**: 240° studio tachometer arc displaying slow zone, target sweet-spot teal arc (`targetMinWpm..targetMaxWpm`), rushed amber-red zone, damped spring needle (`animateFloatAsState`), and pulsing peak cue dot.
- **Synced Cadence & Pause Waveform Timeline (`CadenceWaveformTimelineCanvas`)**: Interactive horizontal timeline plotting per-second vocal energy & WPM cadence bars synced directly to the WPM Arc Gauge above it, with distinct rhetorical-pause bands and **tap-to-jump filler pins** (`um`, `uh`, `like`). Scrubbing or tapping a pin emits `HapticFeedbackType.TextHandleMove` and updates the synced WPM gauge and transcript scroll position.

## 5. Native Android Superpowers
1. **Quick Settings Instant Rehearsal Tile (`QuickRehearsalTileService`)**: One tap from Android Quick Settings launches directly into an armed CadenceCue rehearsal session.
2. **Upcoming-Talk Countdown Glance Widget (`TalkCountdownGlanceWidget`)**: Resizable Jetpack Glance widget showing the next scheduled talk, live countdown, last take average WPM/fillers, and a 1-tap `Rehearse` launch action.
3. **On-Device SpeechRecognizer + Acoustic VAD Fusion**: Dual-stage local audio analysis pairing Mermelstein syllable-nucleus energy-envelope VAD with on-device `SpeechRecognizer` filler timestamping.
4. **Static App Shortcuts (`res/xml/shortcuts.xml`)**: Direct shortcuts for *Instant Rehearsal* and *Review Last Take*.

## 6. Accessibility & Edge-to-Edge Guardrails
- `enableEdgeToEdge()` on `MainActivity` with `statusBarsPadding()` on custom Studio Top Bars and `navigationBarsPadding()` / `imePadding()` on transport docks and modal sheets.
- Minimum `48.dp` touch targets on all transport, scrubber, and chip controls; `150%` `fontScale` tested without clipping or overlapping controls.
- `Modifier.semantics { testTagsAsResourceId = true }` on root Scaffold and explicitly inside every `ModalBottomSheet` and `AlertDialog` window root.
