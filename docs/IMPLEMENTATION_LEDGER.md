# Implementation Ledger — v0.1.0

Honest status of every major system. Legend:
**Complete** (works + persisted + error-handled) · **Partial** (works with limits, listed) ·
**Planned** (not in this release) · **Device-verified** only after the owner confirms on the phone.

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
| Journal: entries, kinds, delete, search | Complete | Encryption planned v0.2 (see below) |
| Fitness: exercise library, plans, guided session | Complete | 20 exercises with instructions |
| Camera rep counting | Planned | Phase 5 of roadmap — v0.2 |
| Music: import (SAF), categories, favorites, queue | Complete | Persistable URI permissions |
| Music: background playback + lock-screen controls | Complete | Media3 MediaSessionService |
| Noise mixer (white/pink/brown) | Complete | Generated PCM, static AudioTrack loops |
| Frequencies & binaural | Complete | Honest labeling, no healing claims |
| Search (tasks, journal, tracks) | Complete | Not yet device-verified |
| Analytics (weekly views) | Complete | Not yet device-verified |
| Settings & customization | Complete | Reminders re-arm immediately on change |
| Home-screen widgets | Planned | v0.3 |
| CORE AI (on-device LLM, voice) | Planned | v0.4 — LiteRT-LM/MediaPipe path under evaluation |
| Alarm clock (multi-alarm, challenges, QR) | Planned | v0.2 — reminder engine is the foundation |
| Focus sessions / Pomodoro | Planned | v0.3 |
| Encrypted journal vault + biometric lock | Planned | v0.2 |
| Backup/export | Planned | v0.2 |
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
| Focus: custom-duration timer + honest history | Complete | Finished and partial sessions both recorded |
| Animation: graphicsLayer-backed circle scaling | Complete | Breathing + emergency circles; GPU layer, no per-frame recomposition |
| Breathing: monotonic-clock tick alignment | Complete | elapsedRealtime-anchored; no drift from engine |
| Database migration v1→v2 (no data loss) | Complete | Explicit migration; destructive fallback removed |
| Widgets (Glance) | Planned | v0.3 as scheduled; not started |
| Location-aware features | Planned | v0.3+; nothing implemented, nothing claimed |
| Backup/export UI | Planned | v0.3 |

Not device-verified yet: alarm firing under Doze on the owner's phone,
biometric prompt UX, migration on a real v0.1.0 install.
