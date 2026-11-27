# Implementation Audit — Master Specification vs v0.1.0 Codebase

Date: 2026-11-27 · Auditor: development agent · Baseline audited: commit `2847f36` + fix commit `587afea`

This document maps every section of the Master Development Directive (34 sections) to the
actual v0.1.0 source: what exists, what is missing, which files implement it, and what
v0.2 commits will add. Legend: **DONE** (implemented in v0.1.0), **PARTIAL** (exists with
limits), **MISSING** (not implemented), **PLAN** (v0.2+ target).

| # | Spec requirement | Status in v0.1.0 | Implementing files | v0.2 plan |
|---|---|---|---|---|
| 1 | Integrated OS, systems communicate (workout → reminder → dashboard → playlist) | PARTIAL — features coexist; cross-feature orchestration limited to Home cards and journal links | `HomeScreen.kt`, `CsmNavGraph.kt` | Contextual music in feature screens (§3); alarm/routine integration |
| 2 | GPU: hardware-accelerated animations, 60 FPS target, no overdraw | PARTIAL — Compose animations (animateFloatAsState, infinite transitions); no explicit `graphicsLayer` usage despite PERFORMANCE.md claim | `Components.kt`, `HydrationScreen.kt`, `BreathingScreen.kt`, `EmergencyScreen.kt` | Reconcile docs with code: adopt `graphicsLayer` scale/alpha paths; stop animations when invisible (done via lifecycle-aware ticks) |
| 3 | Music: many-to-many categories/playlists, 18 categories, contextual players | PARTIAL — single `category` string per track; import/favorites/queue work; no playlists, no per-feature selectors | `Entities.kt` (TrackEntity), `TrackDao`, `MusicRepository`, `MusicScreen.kt`, `MusicController.kt`, `PlaybackService.kt` | **v0.2 Phase A**: `AudioTrack`, `MusicCategory`, `TrackCategoryCrossRef`, `Playlist`, `PlaylistTrackCrossRef` entities + non-destructive migration; contextual sections in Meditation/Breathing/Sleep/Fitness; mini-player |
| 4 | Hydration bottle: fill animation, wave, %, quick-add, history, stats | DONE (wave + smooth fill + quick-add + history) — wave is Canvas frame-animated only while visible | `HydrationScreen.kt`, `WaterRepository.kt` | graphicsLayer polish; profile on low-end device |
| 5 | Breathing: circle synced to engine, monotonic clock, rotation/backgrounding survival | PARTIAL — engine is pure/testable; UI ticks with `delay(1000)` wall-clock loop; backgrounding pauses session but does not lose it | `BreathingEngine.kt`, `BreathingScreen.kt`, `BreathingEngineTest.kt` | Derive ticks from `SystemClock.elapsedRealtime()` deltas; survive process death via saved instance state |
| 6 | Navigation: transitions, back stack, themes, reduced motion | DONE (fade transitions, 5-tab + 14 routes, dark/light/auto + accent) — reduced-motion option not present | `CsmNavGraph.kt`, `Destinations.kt`, `Theme.kt` | Add reduced-motion setting gating animation durations |
| 7 | Tasks: recurrence, subtasks, views (Today/Upcoming/Overdue/Completed/All), drag order | PARTIAL — priorities, categories, due dates, completion history; **no recurrence, no subtasks, single active list** | `Entities.kt` (TaskEntity), `TaskDao`, `TasksScreen.kt` | **v0.2 Phase C**: recurrence columns + next-occurrence generation preserving history; subtask table; filter views |
| 8 | Unified reminder engine: 14 categories, templates, snooze, quiet hours, grouping | PARTIAL — exactly 3 reminder types (water/bedtime/check-in), settings-driven, exact alarms, boot recovery, grouping, no snooze/quiet hours | `ReminderPlanner.kt`, `AlarmScheduler.kt`, `AlarmReceiver.kt`, `SettingsRepository.kt` | **v0.2 Phase B**: custom reminder entities (category, days, snooze); templates; quiet hours |
| 9 | Alarm clock: multiple alarms, 15-min ring, challenges, snooze, emergency stop, recovery | MISSING — only informational reminders exist | `AlarmScheduler.kt` (foundation) | **v0.2 Phase B**: `alarms` table, per-alarm scheduling, full-screen `AlarmActivity` (math/phrase challenge, emergency stop always available), bounded 15-min ring with auto-terminate, boot/time/timezone recovery |
| 10 | Time: java.time, timezone/DST/clock-change handling, epoch storage | PARTIAL — java.time in planner; boot + package-replaced recovery; no TIME_SET/TIMEZONE_CHANGED receivers | `ReminderPlanner.kt`, `BootReceiver` | Add TIME_CHANGED + TIMEZONE_CHANGED to recovery receiver; alarms recalc after clock changes |
| 11 | Location-aware intelligence (sunrise/sunset, geofence) — optional, privacy-first | MISSING (intentionally deferred) | — | v0.3+; permission-primed, coarse-only, no history |
| 12 | Home-screen widgets (Glance): clock/next alarm, tasks, hydration, streak | MISSING | — | **v0.2 Phase F** (time permitting): hydration + discipline streak + next alarm widgets backed by real persisted data |
| 13 | Home dashboard as command center, re-orderable cards | PARTIAL — rich dashboard with quick actions and stoic lesson; cards are fixed-order | `HomeScreen.kt`, `HomeViewModel.kt` | Show next alarm (Phase B); card reorder later |
| 14 | Fitness: library, plans, workout session, rest timer, history, PRs | PARTIAL — 20-exercise library, plans, guided session with rest timer, history; no PR tracking, camera rep counting not implemented (not claimed) | `FitnessScreen.kt`, `WorkoutScreen.kt` | PR tracking v0.3; camera counting v0.3 (never claimed working before tested) |
| 15 | Wellness/sleep integration: routines chaining wind-down → breathing → sleep music → timer | PARTIAL — sleep screen has wind-down checklist + journal; music integration is generic | `SleepScreen.kt`, `WellnessScreen.kt` | Phase A wires sleep-music selector + sleep timer directly into the routine |
| 16 | Analytics: weekly/monthly trends, honest stats, per-category opt-out | PARTIAL — weekly views of discipline/water/workouts/practice/tasks; no monthly view; no opt-out toggles | `AnalyticsScreen.kt` | Monthly view + focus/alarm stats in v0.2 |
| 17 | Journal privacy: encryption, biometric lock, auto-lock, export, secure backup | PARTIAL — local Room storage only, excluded from logs; **no encryption, no biometric** | `JournalScreen.kt`, `JournalRepository.kt` | **v0.2 Phase D**: Android Keystore AES-GCM field encryption, androidx.biometric app lock with timeout |
| 18 | Focus: Pomodoro, custom durations, task-linked sessions, focus music | MISSING | — | **v0.2 Phase E**: focus screen + `focus_sessions` table + optional focus music via shared player |
| 19 | Search across tasks/journal/music/etc. | PARTIAL — tasks, journal, tracks | `SearchScreen.kt` | Extend to alarms/reminders/playlists/exercises |
| 20 | Settings: theme, accent, notifications, sound, privacy, backup, storage | PARTIAL — theme/accent/reminders/music prefs; no backup/export UI | `SettingsScreen.kt` | Backup/export v0.3 |
| 21 | Data architecture: FKs, indexes, migrations, transactions, no string-concatenated structures | PARTIAL — Room with 8 entities; `fallbackToDestructiveMigration()` (acceptable only because v0.1.0 never shipped); track `category` violates no-concat rule (single string) | `CoreDatabase.kt`, `Entities.kt` | **v0.2**: schema v2 with FKs + indexes + explicit `MIGRATION_1_2` (no data loss), schema export enabled |
| 22 | Separate engines: reminders / alarms / session timers / playback | PARTIAL — reminders and playback separate; alarms missing; session timers are per-screen coroutines (correct) | `core/alarm/`, `core/audio/` | Phase B completes the separation |
| 23 | Testing: unit/db/ui/lifecycle tests for every feature | PARTIAL — unit tests: DisciplineStats, ReminderPlanner, BreathingEngine (3 suites); no DB/instrumentation tests | `app/src/test/` | Add AlarmPlanner + recurrence + migration tests in v0.2; instrumented tests need a device |
| 24 | CI/CD: independent runs, no cancel-in-progress, lint, signed release, never debug-signed release | DONE — CI + release workflows, no concurrency groups, release falls back to debug **only** with an explicit warning (documented; secrets now set, so tags sign for release) | `.github/workflows/ci.yml`, `release.yml` | Keep |
| 25 | Implementation order, no careless rewrite | FOLLOWED — v0.2 changes are additive; nothing working is removed | — | Keep |
| 26 | Mistakes to never make (no placeholders, no fake data, no auto-play, no data loss...) | FOLLOWED — audited; no placeholder buttons found; music never auto-plays; alarms not over-claimed | — | Enforced in review of every phase |
| 27 | Definition of done | PARTIAL — see docs/IMPLEMENTATION_LEDGER.md for the honest per-system status | — | v0.2 closes: music, alarm, recurrence, encryption, focus; device verification still owner's step |

## v0.1.0 findings that triggered fixes before this audit was published

1. `media3-session` was missing from dependencies (build failure) — fixed in `587afea`.
2. `media3 1.5.1` moved `ControllerInfo` into `MediaSession` — fixed in `587afea`.
3. `AudioTrack.volume` Kotlin synthetic property does not exist — explicit `setVolume()` calls.
4. `ReminderPlanner` degenerate water window could schedule an alarm **in the past** (fires
   immediately) — fixed with `nextDailyOccurrence` semantics + regression test.
5. Maven Central rate limiting (HTTP 429) broke CI dependency resolution — committed
   Gradle retry-with-backoff settings.

## v0.2 implementation phases (order, each a separate commit)

- **Phase A — Contextual music**: schema v2 many-to-many + migration, playlist management,
  per-feature music selectors (meditation, breathing, sleep, fitness), mini-player, crossfades.
- **Phase B — Alarm clock + reminders**: `alarms` + `reminders` tables, AlarmActivity with
  challenges/snooze/emergency-stop, 15-minute bounded ringing, custom reminder categories,
  TIME_SET/TIMEZONE_CHANGED recovery.
- **Phase C — Tasks**: recurrence (daily/weekdays/weekly/monthly), subtasks, Today/Upcoming/
  Overdue/Completed views, history-preserving next-occurrence generation.
- **Phase D — Journal privacy**: Keystore AES-GCM encryption of entry text, biometric lock.
- **Phase E — Focus**: Pomodoro + custom durations, focus sessions persisted, task links.
- **Phase F — Widgets** (stretch): hydration, streak, next-alarm Glance widgets.
- **Phase G — Animation reconciliation**: graphicsLayer adoption, monotonic breathing ticks,
  honest PERFORMANCE.md.
