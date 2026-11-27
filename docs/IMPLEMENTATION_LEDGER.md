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
