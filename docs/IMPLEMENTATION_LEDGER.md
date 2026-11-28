# Implementation Ledger — v0.1.0 baseline, updated through v0.8.0

Honest status of every major system. Legend:
**Complete** (works + persisted + error-handled) · **Partial** (works with limits, listed) ·
**Planned** (not in this release) · **Device-verified** only after the owner confirms on the phone.

## v0.8.0 living interface & tracking

| Feature | Status | Notes |
|---|---|---|
| Breathing route opens from Home, Discipline, Search and Wellness | Complete | Bare `breathing` and `breathing?technique=` routes both registered |
| Breathing phase timer + first inhale | Complete | 1-second engine tick drives orb, arc and countdown; Animatable starts at exhale scale |
| Breathing sound | Complete | Local noise synth, louder on inhale/exhale/hold, respects the settings switch |
| Hydration goal picker | Complete | 1.5–4.5 L presets persisted through `SettingsRepository`; bottle and bars follow |
| Hydration animation + sound | Complete | Canvas wave, bubbles and a synthesized water drop |
| Fitness training modes | Complete | Gym & strength, yoga, stretching, cardio, core and recovery rails |
| Animated library demos | Complete | `ExerciseDemo` appears inside the expanded movement and active workout |
| Set stopwatch + rep counter | Complete | Per-set elapsed seconds, tap +/− reps, target progress bar and pause/resume |
| Deep offline voice | Complete | Best local voice is selected; pitch defaults to 0.72 and is owner-adjustable |
| Interface sounds | Complete | `CoreSfx` synthesizes tap, water, success and beep one-shots |
| Discipline urge toolkit | Complete | Breathe, 90-second surf and emergency actions surfaced above the season path |

## v0.7.0 focus & continuity

| Feature | Status | Notes |
|---|---|---|
| Focus timer survives navigation, app death and reboot | Complete | `FocusTimerStore` snapshot + AlarmManager re-arm on boot |
| Focus completion notification when app is killed | Complete | `FocusReceiver` logs once through the shared store; no duplicate rows |
| Focus linked to an open task | Complete | Task id is in the persisted snapshot and survives the background receiver |
| Guided plans open in the workout builder | Complete | Route argument preloads the plan; owner can review before starting |
| Search result navigation | Complete | Tasks, Journal and Music rows open their screens |
| Daily journal prompt + mood | Complete | Deterministic offline rotation; pure prompt helper unit-tested |
| Wind-down checklist persistence | Complete | DataStore date + bit mask; resets each calendar day |
| Weekly focus metrics on Progress | Complete | Real session minutes and block count |

## v0.6.1 polish

| Feature | Status | Notes |
|---|---|---|
| First-run onboarding (offline promise, name, reason, theme, reduce motion) | Complete | Skippable; all values editable in Settings |
| CORE VOICE typed fallback + spoken greeting | Complete | Old replies are not repeated; idle orb/waveform stop |
| Memory-sequence wake-up challenge | Complete | Pure generator unit-tested; 4/5/6 digits by difficulty |
| Weekly CORE read on Progress | Complete | Plain language, no invented trends; pure helper unit-tested |
| Reminder quick actions (log 250 ml, check in) | Complete | Actions cancel the notification and refresh widgets |
| Reminder deep links to the matching screen | Complete | Unique PendingIntent per notification id |
| Chart TalkBack descriptions | Complete | Sparkline, bar chart and heat strip |

## v0.6.0 experience pack

| Feature | Status | Notes |
|---|---|---|
| Immersive alarm screen (live clock, sky, quote, challenge, snooze, emergency, test) | Complete | Not yet device-verified; 10-second test is non-destructive |
| Alarm sound fallback (system alarm → ringtone → notification → generated tone) | Complete | Still fully offline |
| AlarmClockInfo scheduling + full-screen permission diagnostics | Complete | Falls back to exact/windowed alarms |
| Animated fitness form demos + spoken cues | Complete | Canvas only; freezes during rest and Reduce motion |
| CORE AI voice mode (TTS replies, speech input, typed fallback) | Complete | Optional RECORD_AUDIO; no INTERNET |
| Discipline seasons, pledge, urge journal, urge surf, pattern charts | Complete | Room v5 additive migration; unit-tested analytics |
| Animated charts / counters / milestone confetti | Complete | Respect Reduce motion |
| Consistent ScreenHeader + forward/back transitions on every screen | Complete | Not yet device-verified |
| Settings: voice, pledge, morning/evening quotes, alarm permissions | Complete | Backup includes pledge + voice + urge events |

## Core systems

| System | Status | Notes |
|---|---|---|
| Design system (palette, typography, dark/light/auto, accents) | Complete | Not yet device-verified |
| Navigation (5-tab bottom bar + 12 secondary routes) | Complete | Not yet device-verified |
| Home dashboard | Complete | Not yet device-verified |
| Discipline: check-in, streaks, milestones, history grid | Complete | Unit-tested engine |
| Discipline: emergency urge mode | Complete | Not yet device-verified |
| Discipline: reset without shame + journal integration | Complete | Not yet device-verified |
| Reminder engine (water, wind-down, check-in) | Complete | Exact alarms with graceful fallback; unit-tested planner |
| Reboot/update recovery of alarms | Complete | BOOT_COMPLETED + MY_PACKAGE_REPLACED receivers |
| Hydration: tracking, bottle animation, charts, quick add | Complete | Not yet device-verified |
| Nutrition: meal log, kcal/protein sums | Complete | Simple sums, no food database (intentional) |
| Breathing: 7 techniques, animated session, history | Complete | Engine unit-tested |
| Meditation: 7 practices, timer, soft chime | Complete | Chime generated on-device |
| Sleep: schedule display, wind-down checklist, journal | Complete | Does not measure sleep (stated in-app) |
| Tasks: priorities, completion history | Complete | Not yet device-verified |
| Journal: entries, kinds, delete, search | Complete | Encrypted vault, daily prompt and mood in current release |
| Fitness: exercise library, plans, guided session | Complete | 20 exercises with instructions |
| Camera rep counting | Planned | Phase 5 of roadmap — v0.2 |
| Music: import (SAF), categories, favorites, queue | Complete | Persistable URI permissions |
| Music: background playback + lock-screen controls | Complete | Media3 MediaSessionService |
| Noise mixer (white/pink/brown) | Complete | Generated PCM, static AudioTrack loops |
| Frequencies & binaural | Complete | Honest labeling, no healing claims |
| Search (tasks, journal, tracks) | Complete | Results navigate to their screens in v0.7.0 |
| Analytics (weekly views) | Complete | Not yet device-verified |
| Settings & customization | Complete | Reminders re-arm immediately on change |
| Home-screen widgets | Complete | Four Glance widgets; refresh on open/action/boot + low-frequency worker |
| CORE AI (rule-based console + voice) | Complete | On-device LLM remains planned for a later release |
| Alarm clock: multi-alarm, weekday masks, challenges, snooze | Complete | QR wake-up remains planned |
| Focus sessions / Pomodoro | Complete | Alarm-backed completion added in v0.7.0 |
| Encrypted journal vault + biometric lock | Complete | AES-256-GCM at rest; needs device verification |
| Backup/export | Complete | Owner-controlled SAF export/import |
| CI: build + test + lint on every commit | Complete | Runs independent, never cancels |
| CD: signed APK from tag → GitHub Release | Complete | Secrets-based signing |
| Battery/RAM architecture | Complete | See docs/PERFORMANCE.md |

Device verification checklist for the owner (after first install):
1. Alarm/reminder fires while app is closed (needs notification permission + exact alarms allowed).
2. Music keeps playing with screen off and shows lock-screen controls.
3. Reboot the phone — reminders still fire.
4. Dark ↔ light ↔ auto theme switch and accent change apply instantly.

---

# Implementation Ledger — v0.2.0 (Master Specification wave 1)

Status of the systems added on top of v0.1.0 per the Master Development
Directive. Same honesty rules: **Device-verified** only after the owner
confirms on a real phone.

## v0.6.0 experience pack

| Feature | Status | Notes |
|---|---|---|
| Immersive alarm screen (live clock, sky, quote, challenge, snooze, emergency, test) | Complete | Not yet device-verified; 10-second test is non-destructive |
| Alarm sound fallback (system alarm → ringtone → notification → generated tone) | Complete | Still fully offline |
| AlarmClockInfo scheduling + full-screen permission diagnostics | Complete | Falls back to exact/windowed alarms |
| Animated fitness form demos + spoken cues | Complete | Canvas only; freezes during rest and Reduce motion |
| CORE AI voice mode (TTS replies, speech input, typed fallback) | Complete | Optional RECORD_AUDIO; no INTERNET |
| Discipline seasons, pledge, urge journal, urge surf, pattern charts | Complete | Room v5 additive migration; unit-tested analytics |
| Animated charts / counters / milestone confetti | Complete | Respect Reduce motion |
| Consistent ScreenHeader + forward/back transitions on every screen | Complete | Not yet device-verified |
| Settings: voice, pledge, morning/evening quotes, alarm permissions | Complete | Backup includes pledge + voice + urge events |

## Core systems

| System | Status | Notes |
|---|---|---|
| Music: many-to-many categories (AudioTrack/MusicCategory/TrackCategory) | Complete | One file reusable across all categories; v1 categories migrated with data intact |
| Music: playlists with ordered tracks | Complete | Create/rename/delete/play; add/remove tracks |
| Contextual music (Meditation, Breathing, Sleep, Workout, Focus) | Complete | Shared Media3 player, never auto-plays |
| Music: crossfades between tracks | Planned | Media3 has no built-in crossfade; not faked |
| Alarm clock: multiple alarms, weekday masks, one-time alarms | Complete | Per-alarm PendingIntent identity; unit-tested scheduling math |
| Alarm clock: 15-min bounded ringing, gradual volume, vibration | Complete | Auto-silence safety; bounded wake lock always released |
| Alarm clock: wake-up challenges (math 3 levels, phrase) + emergency stop | Complete | Emergency stop never requires the challenge |
| Alarm clock: snooze | Complete | Configurable per alarm + notification action |
| Alarm recovery: boot, app update, clock change, timezone change | Complete | TIME_CHANGED + TIMEZONE_CHANGED receivers added |
| Unified reminder engine: custom reminders (14 categories, days, snooze) | Complete | Separate from alarms; notification snooze actions |
| Tasks: recurrence (daily/weekdays/weekly/monthly) | Complete | Completion keeps history and spawns next occurrence in one transaction |
| Tasks: subtasks | Complete | Add/toggle/delete, cascade with parent |
| Tasks: views (Today/Upcoming/Overdue/All/Completed) | Complete | Quick due chips (today/tomorrow/next week); full calendar picker planned |
| Journal: AES-256-GCM encryption at rest (Android Keystore) | Complete | Legacy plaintext entries stay readable; backup disabled for privacy |
| Journal: biometric/credential lock | Complete | Opt-in from journal header; needs device verification |
| Focus: custom-duration timer + honest history | Complete | Finished/partial sessions recorded; background completion in v0.7.0 |
| Animation: graphicsLayer-backed circle scaling | Complete | Breathing + emergency circles; GPU layer, no per-frame recomposition |
| Breathing: monotonic-clock tick alignment | Complete | elapsedRealtime-anchored; no drift from engine |
| Database migration v1→v2 (no data loss) | Complete | Explicit migration; destructive fallback removed |
| Widgets (Glance) | Complete | Next alarm, tasks, hydration, streak; action callbacks write Room |
| Location-aware features | Planned | v0.3+; nothing implemented, nothing claimed |
| Backup/export UI | Complete | Full JSON backup of DB + settings through the system file picker |

Not device-verified yet: alarm firing under Doze on the owner's phone,
biometric prompt UX, migration on a real v0.1.0 install.

---

# Implementation Ledger — v0.3.0 (CORE AI wave)

Same honesty rules: **Device-verified** only after the owner confirms on a
real phone. "Complete" = implemented, compiled, unit-tested where pure logic.

## v0.6.0 experience pack

| Feature | Status | Notes |
|---|---|---|
| Immersive alarm screen (live clock, sky, quote, challenge, snooze, emergency, test) | Complete | Not yet device-verified; 10-second test is non-destructive |
| Alarm sound fallback (system alarm → ringtone → notification → generated tone) | Complete | Still fully offline |
| AlarmClockInfo scheduling + full-screen permission diagnostics | Complete | Falls back to exact/windowed alarms |
| Animated fitness form demos + spoken cues | Complete | Canvas only; freezes during rest and Reduce motion |
| CORE AI voice mode (TTS replies, speech input, typed fallback) | Complete | Optional RECORD_AUDIO; no INTERNET |
| Discipline seasons, pledge, urge journal, urge surf, pattern charts | Complete | Room v5 additive migration; unit-tested analytics |
| Animated charts / counters / milestone confetti | Complete | Respect Reduce motion |
| Consistent ScreenHeader + forward/back transitions on every screen | Complete | Not yet device-verified |
| Settings: voice, pledge, morning/evening quotes, alarm permissions | Complete | Backup includes pledge + voice + urge events |

## Core systems

| System | Status | Notes |
|---|---|---|
| CORE AI console (one assistant, specialist roles) | Complete | One chat surface; agents are roles, not separate bots. Rule-based, fully on-device |
| CORE AI: intent parser (water/meal/task/reminder/focus/journal/check-in/navigation/briefing/what-now/water-status/progress/workout/counsel) | Complete | 18 unit tests pass; pure function, no Android deps |
| CORE AI: time-aware WhatNow + WaterStatus | Complete | Reads clock + real DB state; recommends ONE action |
| CORE AI: verified actions (add task, arm reminder, log water/meal, journal, check-in) | Complete | Execute → verify → log path; failures reported honestly |
| CORE AI: action history (ai_actions table) | Complete | Every action stored with success flag; visible in console |
| CORE AI: honest capability statements (Finance/Map/Document/Security/Research/Learning) | Complete | Agents state limits instead of pretending |
| CORE AI: LLM / voice / wake-word / cloud providers | Planned | Deliberately not faked; rule-based engine is the foundation |
| DB migration v2→v3 (ai_actions) | Complete | Non-destructive; no existing data touched |
| Fitness: exercise library 20 → 87 movements, 16 categories | Complete | All instructions hand-written; IDs verified by script |
| Fitness: search + category/difficulty filters + expandable details | Complete | Replaces flat list |
| Fitness: plans 6 → 12 (incl. combat, mobility, recovery) | Complete | All plan IDs resolve to real exercises |
| Design: Core Lime accent option, editorial letter-spacing | Complete | User-selectable; existing accents unchanged |
| Design: CoreCard vertical stacking fix (was Box overlap) | Complete | Root layout bug fixed app-wide |
| Components: AnimatedProgressCard (spring) | Complete | Reusable; must be fed real progress |
| Emergency breathing circle: first-inhale animation + pause sync | Complete | Single Animatable driven by the timer loop |
| Music controller: pending command queue + reconnect + error surface | Complete | Early taps no longer lost before Media3 connects |
| Home dashboard: dark momentum hero + CORE AI entry + real stats | Complete | All numbers from DB: streak, tasks, water % |
| Alarm system, notification engine, widgets, backup | Unchanged | See v0.2.0 ledger |

Not device-verified yet: AI console on the phone, reminder arming via AI on a
real device, migration v2→v3 on a real v0.2.0 install, new dashboard layout on
the Galaxy A20 screen.

## What v0.3.0 does NOT claim

- No LLM integration yet (local or cloud) — the harness is rule-based.
- No voice input/output yet — text console only.
- No continuous background listening, location features, or phone/SMS
  intelligence; all remain planned and permission-gated by design.
- The 87-exercise library is instructional text, not video demonstrations.

---

# Implementation Ledger — v0.4.0 (Widgets & command-center wave)

Same honesty rules: **Device-verified** only after the owner confirms on a
real phone. "Complete" = implemented, compiled, unit-tested where pure logic.

## v0.6.0 experience pack

| Feature | Status | Notes |
|---|---|---|
| Immersive alarm screen (live clock, sky, quote, challenge, snooze, emergency, test) | Complete | Not yet device-verified; 10-second test is non-destructive |
| Alarm sound fallback (system alarm → ringtone → notification → generated tone) | Complete | Still fully offline |
| AlarmClockInfo scheduling + full-screen permission diagnostics | Complete | Falls back to exact/windowed alarms |
| Animated fitness form demos + spoken cues | Complete | Canvas only; freezes during rest and Reduce motion |
| CORE AI voice mode (TTS replies, speech input, typed fallback) | Complete | Optional RECORD_AUDIO; no INTERNET |
| Discipline seasons, pledge, urge journal, urge surf, pattern charts | Complete | Room v5 additive migration; unit-tested analytics |
| Animated charts / counters / milestone confetti | Complete | Respect Reduce motion |
| Consistent ScreenHeader + forward/back transitions on every screen | Complete | Not yet device-verified |
| Settings: voice, pledge, morning/evening quotes, alarm permissions | Complete | Backup includes pledge + voice + urge events |

## Core systems

| System | Status | Notes |
|---|---|---|
| Widgets: Next alarm (Glance) | Complete | Real earliest-enabled-alarm math; no ticking clock (Glance has no TextClock — honest choice documented) |
| Widgets: Today's tasks (Glance) | Complete | Top 3 open tasks from DB; tap a row completes it for real; deep link to Tasks |
| Widgets: Hydration + quick add (Glance) | Complete | Real daily total + progress; +250 ml writes to DB and refreshes |
| Widgets: Discipline streak (Glance) | Complete | Real streak; tap checks in for the day |
| Widget refresh strategy | Complete | On app open, after each widget action, after boot, 6-hour safety worker; updatePeriodMillis=0 — no system polling |
| Widget navigation | Complete | actionStartActivity with route extra; MainActivity singleTop + onNewIntent; route validated against knownRoutes |
| Home command center: "Up next" card (§13) | Complete | Next alarm AND next reminder (custom + enabled built-ins via ReminderPlanner), real times |
| Reminders management screen (§8 gap) | Complete | Custom reminders previously creatable only via CORE AI; now full create/edit/toggle/delete UI |
| Backup: JSON export via SAF (§20) | Complete | All tables + settings; journal exported encrypted as stored; audio files not copied (documented) |
| Backup: additive restore (§20) | Complete | ID-preserving inserts with IGNORE conflicts; reschedules alarms/reminders; refreshes widgets; never overwrites |
| Notification history (§8 audit trail) | Complete | notification_log table; every posted notification logged; Settings viewer + clear; auto-pruned after 30 days |
| DB migration v3→v4 (notification_log) | Complete | Non-destructive; no existing data touched |
| Version 0.4.0 (versionCode 4) | Complete | — |

Not device-verified yet: widget rendering and quick-add on the Galaxy A20,
backup round-trip on a real device, reminder toggling re-arming correctly
outside of AI-created flows.

## What v0.4.0 does NOT claim

- No ticking clock widget (Glance limitation, stated above).
- Backup does not copy audio files and cannot decrypt journal entries on a
  different device (Keystore keys are device-bound) — both stated in the UI.
- Location-aware features, LLM/voice/cloud providers, crossfades: still
  planned, still not faked (see v0.2.0/v0.3.0 ledgers).

---

# Implementation Ledger — v0.5.0 (interface & motion wave)

Same honesty rules: **Device-verified** only after the owner confirms on a real
phone. "Complete" = implemented, compiled, unit-tested where pure logic.

## v0.6.0 experience pack

| Feature | Status | Notes |
|---|---|---|
| Immersive alarm screen (live clock, sky, quote, challenge, snooze, emergency, test) | Complete | Not yet device-verified; 10-second test is non-destructive |
| Alarm sound fallback (system alarm → ringtone → notification → generated tone) | Complete | Still fully offline |
| AlarmClockInfo scheduling + full-screen permission diagnostics | Complete | Falls back to exact/windowed alarms |
| Animated fitness form demos + spoken cues | Complete | Canvas only; freezes during rest and Reduce motion |
| CORE AI voice mode (TTS replies, speech input, typed fallback) | Complete | Optional RECORD_AUDIO; no INTERNET |
| Discipline seasons, pledge, urge journal, urge surf, pattern charts | Complete | Room v5 additive migration; unit-tested analytics |
| Animated charts / counters / milestone confetti | Complete | Respect Reduce motion |
| Consistent ScreenHeader + forward/back transitions on every screen | Complete | Not yet device-verified |
| Settings: voice, pledge, morning/evening quotes, alarm permissions | Complete | Backup includes pledge + voice + urge events |

## Core systems

| System | Status | Notes |
|---|---|---|
| Design tokens | Complete | `Color.kt` layered obsidian palette (gold identity kept); `Theme.kt` auto/dark/light + runtime accent; `Type.kt` single-family scale; new `Motion.kt` tokens and reduce-motion policy |
| Component library | Complete | `CoreCard`, `CoreClickableCard`, `CoreHero`, `IconBadge`, `ProgressRing`, `AnimatedProgressCard`, `ScreenHeader(onBack/eyebrow)`, `SectionHeader(action)`, `StatusDot`, `CoreDivider`; existing call sites kept compatible |
| Bottom navigation | Complete | Tonal bar with hairline, persistent tab state (`saveState`/`restoreState`), render-thread icon scale, haptic tick, motion-aware fade + tiny slide |
| Home command center | Complete | Real-data hero (streak + milestone ring + tasks/water/days-to-go), CORE AI entry, up-next alarms/reminders, hydration, quick actions, tasks preview, stoic counsel, wind-down |
| Discipline | Complete | Hero with milestone ring, milestone carousel, 8-week history grid, emergency card, shame-free reset flow |
| Wellness / Library | Complete | Two-column wellness tiles and full-width sound cards; every tile is a real navigation target |
| Fitness / Analytics / Settings / AI console | Complete | Leading back navigation standardised, accent-aware charts, horizontally scrollable accent swatches, reduce-motion switch, animated typing dots |
| Accessibility | Complete | Reduce-motion setting (Settings → Appearance), leading back arrows, haptic tap/confirm feedback, larger touch targets |
| Bug fixes | Complete | Zero-size `Spacer(Modifier.padding(...))` on eight screens; nested-scroll fix in Alarms and Reminders; stray Fitness back arrow and oversized button; accent-swatch row overflow |
| Version 0.5.0 (versionCode 5) | Complete | — |

Not device-verified yet: visual QA on the owner's Samsung A23, light-mode
contrast in direct sunlight, and whether every custom accent colour stays
legible on all surfaces.

## What v0.5.0 does NOT claim

- No new data features. This wave is presentation and navigation only.
- Still 100% offline: no network permission, no cloud AI, no LLM.
- No emulator run or screenshots. Verification was a real Gradle build
  (`assembleDebug`), unit tests and Android lint.
