# CORE SELF MASTERY

**Build Discipline. Master Yourself.**

A private, local-first personal operating system for Android — built by one owner, for one owner.
Discipline, celibacy, fitness, hydration, nutrition, breathing, meditation, sleep, tasks, journal,
music, soundscapes and progress analytics in one premium, quiet, offline app.

- **Local-first** — the core app is 100% offline; v1.0+ adds OPT-IN online AI, browser, cloud sync and MCP (all default OFF).
- **Low-end friendly** — lazy-loaded screens, event-driven data, zero-CPU looping audio engines.
- **Dark, light and auto themes** with a cool teal-on-obsidian identity (no yellow anywhere).
- **Signed APK releases** straight from GitHub Actions.

## App identity

| | |
|---|---|
| Launcher name | CORE |
| Full name | CORE SELF MASTERY |
| Tagline | Build Discipline. Master Yourself. |
| Accent | Core Teal `#2DD4BF` on Obsidian `#0A0B0E` |
| Audience | Men training discipline, celibacy and self-mastery |

## What's inside (v0.9.1)

- **First run** — a short, skippable setup: the offline promise, your name, your reason, theme and
  a low-end-friendly motion choice. Everything stays editable in Settings.
- **Home** — live clock, current season, a living aurora hero, pulsing streak flame, animated
  **Today at a glance** rings (streak, tasks, water), animated daily-ritual strip, animated water
  wave, 7-day momentum sparkline, your written reason, tasks, and a stoic quote you can hear aloud
  or refresh.
- **Discipline** — five seasons (Foundation → Legend), a personal pledge, animated streak counter,
  season progress ring, 8-week history grid, milestone celebrations, a structured **urge journal**
  (intensity, trigger, time-of-day patterns), a 90-second **urge-surf** timer, and a full
  **Emergency urge-support mode** with non-judgment reset flow, plus a **weekly review ring
  card** for check-ins, urges resisted and milestone progress.
- **Fitness** — 87-exercise library across 16 categories, training-mode rail (gym & strength, yoga,
  stretching, cardio, core, recovery), **animated form demos** inside the library and the active
  session, spoken form cues, guided plans, a set stopwatch, a tap-to-count rep counter, pause,
  rest timers and session history, plus a dedicated **Trainer** screen with a tap-to-count rep
  counter, interval timer and lap stopwatch.
- **Wellness** — 7 breathing techniques with an expanding orb, phase-synced countdown, breath
  sound, haptics and deep voice cues; 7 meditation practices with a soft chime and a **pulsing
  orb with a live progress ring** while a session runs; sleep schedule +
  a wind-down checklist that persists through the day and resets each morning + sleep journal;
  living hydration bottle with bubbles, water sound, direct goal presets from 1.5 L to 4.5 L and
  a 7-day chart; nutrition logger with kcal/protein.
- **Library** — music player (import your own MP3/FLAC/WAV/AAC, categories, favorites, sleep timer,
  lock-screen controls via Media3) with a **live equalizer, seek bar and playback-speed chips**,
  a 3-layer noise mixer (white/pink/brown, generated on-device), and a frequencies/binaural lab
  with honest labeling.
- **Tasks** — priorities, completion history. **Journal** — private, local, searchable, with a
  daily guided prompt and optional 1–5 mood on every entry.
- **Progress** — weekly discipline, hydration, workout, mindfulness, **focus minutes**, task and
  **urge-pattern** analytics with animated bars, sparks and heat strips, plus a plain-language
  **CORE read** of the week that names the next useful lever instead of shaming a missed day.
- **Alarms** — real `setAlarmClock` scheduling, a full-screen immersive wake screen with a live
  clock and time-aware sky, system alarm sound as a fallback when full-screen is blocked,
  math, phrase and **memory-sequence** challenge gates, snooze, emergency stop, a 10-second test
  button and an optional spoken greeting.
- **Quick actions from reminders** — log 250 ml or check in directly from the notification,
  and every reminder tap opens the matching screen instead of Home.
- **Focus** — custom block length, progress bar, today's completed blocks, pause/reset, and an
  **AlarmManager-backed finish notification** so the block completes even if the app is killed.
- **CORE AI** — premium voice conversation screen: animated orb, waveform, a spoken greeting,
  on-device TTS replies, on-device-preferred speech input and an inline typed fallback. The orb and
  waveform sleep when idle to save battery. Still rule-based and fully private.
- **Settings** — theme (auto/dark/light), accent colour, display name, personal reason/pledge,
  hydration target & reminders, bedtime & wake time, wind-down/check-in reminders, **deep voice
  depth, voice speed, interface-sound and usage switches**, morning + evening quote reminders,
  full-screen alarm and exact-alarm shortcuts, reduce-motion switch, backup & restore,
  permission diagnostics.
- **Life** — one page for the whole day: animated hydration, breathing minutes, hardware step
  count, meals, body log (weight, sleep, mood), 30-day activity map, 7-day water/breathing/screen-time
  charts, and a weight sparkline. A smart "right now" card on Home changes its advice by time of
  day (morning, afternoon, evening, night).
- **Progress gallery** — local photo journal for morning weight, before/after workout, meals,
  water, skincare, sleep and moments. Camera capture and system-picker import both copy the image
  into app-private storage, so no broad photo-library permission is needed. Filter by category,
  view weight changes and delete cleanly.
- **Japa** — 108-bead counter with a large tap target, mala rings, optional spoken count at every
  27, haptics, session timer and local session history.
- **Routines** — morning skincare, night skincare, shower, grooming and sleep-prep checklists that
  persist per day, feeding the activity map and daily rhythm score.
- **Screen-time insight** — Android Usage Access shows today's and the week's foreground minutes
  plus the top apps. It reads no content and stores only minute totals on the phone.
- **Meal, water, breathing and photo reminders** — scheduled through the existing exact-alarm
  engine, with deduplicated channels and the same local notification audit trail.
- **Permission center** — one screen shows exactly which optional permission is on, why it exists,
  and what the app never does (no internet, no location, no contacts).
- **Design system** — one type family, layered obsidian surfaces, gold accent, tokenised motion,
  render-thread press feedback, animated progress rings, sparks, bars and heat strips, shared
  screen headers, **one app-wide snackbar** for every action, card entrance motion, forward/back
  navigation transitions that return where you came from, milestone confetti, and a bottom bar
  that keeps its state. Every animation respects **Reduce motion**. Everything degrades gracefully
  on a 3 GB phone.

## v0.9.1 — one modern UI everywhere

- Folds the UI overhaul into the Life release: Home and Discipline ring cards, the Fitness
  **Trainer**, the Meditation live ring, and the Music equalizer, seek bar and speed chips.
- Life, Progress gallery and Japa now use the **same app-wide snackbar**, entrance motion and
  shared header/back behaviour as the rest of the app. No screen owns a private snackbar anymore.
- Life gains a **Today at a glance** ring card fed by measured water, step and breathing values,
  matching Home and Discipline instead of showing a different summary style.
- Back arrows now return to the screen you actually came from; Alarms and Reminders gained their
  missing back action.
- Version 0.9.1 (code 11). No new permissions, no network access, no schema change.

## v0.9.0 — the Life release

- Adds the **Life** page: hydration, breath, steps, meals, body metrics, routines, Japa, progress
  photos, screen time and a 30-day consistency map.
- Adds a **local photo gallery** with camera capture, picker import, category filters and weight
  capture, backed by app-private files.
- Adds a **Japa counter**, a **permission center**, time-aware Home guidance and animated weight
  trend.
- Hydration now shows timing and pace (last drink, first drink, average gap, and a nudge after two
  quiet hours).
- Breathing sessions show real elapsed/target time and speak a time cue at every phase and minute.
- All new data uses schema v6 with an additive, non-destructive migration. Daily metrics, Japa and
  routines are included in the owner-controlled JSON backup; photo files remain in app storage.
- Optional permissions only: camera, activity recognition (step counter) and usage access. The APK
  still has **no INTERNET permission** and removes the network-state permission that Media3
  declares for streaming.

## v0.8.0 — living interface, real workout tracking, fixed breathing

- Home now opens with a moving aurora hero, pulsing streak flame, animated daily-ritual cards and
  a water wave in the hydration card.
- Breathing now opens from every entry point. The first inhale animates correctly, the phase
  countdown advances every second, phase sounds are louder, and the session survives pause/resume.
- Hydration has a visible goal picker (1.5–4.5 L), animated bottle waves and bubbles, plus a water
  drop sound on every log.
- Fitness adds a training-mode rail (gym, yoga, stretching, cardio, core, recovery), animated form
  demos in the library, a **set stopwatch**, a **tap-to-count rep counter**, pause/resume and
  completion sounds.
- Voice guidance now selects the best installed offline voice and defaults to a deep 0.72 pitch.
  Interface sounds are local synthesized one-shots; there is still no network permission.
- Discipline adds an urge-control toolkit: guided breathing, 90-second surf and emergency support.

## v0.7.0 — focus that survives, plans that start, a journal that asks

- focus blocks now persist across app death and reboot, post a completion notification, and can be linked to one of your open tasks;
- guided workout plans are tappable and load their movements into the builder;
- search results open their real screens instead of doing nothing;
- journal offers a deterministic daily prompt and optional mood tracking;
- the wind-down checklist persists per day instead of resetting on every app launch;
- Progress now includes weekly focus minutes and block count, with the same honest data rules.

## v0.6.1 — first-run and everyday polish

- a skippable first-run setup that teaches the offline promise and captures name, reason, theme
  and motion comfort;
- inline typed input in CORE VOICE, a spoken greeting, and no repeated old replies;
- a memory-sequence wake-up challenge alongside math and phrase;
- a plain-language weekly read on Progress;
- log-water and check-in actions directly on reminder notifications, with matching deep links;
- idle orb/waveform animations now actually stop, and charts expose TalkBack descriptions.

## v0.6.0 — experience pack

This release is about feel, not new cloud dependencies:

- one consistent header and motion language on every screen;
- real chart primitives (`Sparkline`, `AnimatedBarChart`, `HeatStrip`, `AnimatedCounter`);
- animated fitness demonstrations drawn on `Canvas` (no GIFs, no assets, no network);
- a reliable, immersive alarm path with sound fallback and a test action;
- offline voice for quotes, alarms, breathing, form cues and CORE AI conversation.

No new permissions were added except the **optional** `RECORD_AUDIO` for speech input. The app
still does **not** request `INTERNET`.

## Tech stack

Kotlin · Jetpack Compose · Material 3 · Room · DataStore · AlarmManager · WorkManager-ready ·
Media3/ExoPlayer · MVVM + repository pattern · GitHub Actions CI/CD

## Building

```bash
git clone https://github.com/coreselfmastery/coreselfmaster.git
cd coreselfmaster
./gradlew assembleDebug
```

Requires JDK 17. Android SDK 35 (auto-installed by Gradle/AGP on demand).

## Releases

Tagged builds produce a **signed release APK** published to [Releases](../../releases):

```bash
git tag v0.1.0 && git push origin v0.1.0
```

Signing uses GitHub Actions secrets (`CORE_KEYSTORE_B64`, `CORE_KEYSTORE_PASSWORD`,
`CORE_KEY_ALIAS`, `CORE_KEY_PASSWORD`). See [docs/INSTALL.md](docs/INSTALL.md).

## CI policy

Every commit runs an independent CI build — **no run is ever cancelled by a newer push**
(no `cancel-in-progress` anywhere). See [docs/PERFORMANCE.md](docs/PERFORMANCE.md) for the
power-architecture notes that guide every feature.

## Documentation

- [docs/IMPLEMENTATION_LEDGER.md](docs/IMPLEMENTATION_LEDGER.md) — honest status of every feature.
- [docs/INSTALL.md](docs/INSTALL.md) — install, upgrade and rollback.
- [docs/PERFORMANCE.md](docs/PERFORMANCE.md) — RAM, CPU, battery and GPU architecture.
- [docs/ROADMAP.md](docs/ROADMAP.md) — what comes next.

## License

All rights reserved by the owner. Personal use only.

## What's new (v1.1.0 — the "nothing missing" wave)

- **In-app camera** — progress photos are captured entirely inside the app (CameraX). This fixes
  the crash when tapping "take photo" on low-RAM phones (the old flow handed off to the external
  camera app and lost its file). Permission denial is a calm screen with a direct Settings link.
- **Vision rep counter** — point the phone at yourself; on-device pose detection (ML Kit) counts
  push-ups, squats, sit-ups, jumping jacks, pull-ups and bridges, and the deep CORE voice calls
  every rep. No frame is ever saved or uploaded. Skeleton "coach window" shows live joints.
- **Voice 3.0** — continuous conversation with real **barge-in** (interrupt CORE mid-sentence),
  the **"stop"** command (silences the voice, keeps listening), the **voiceprint lock**
  (enroll once; out of 100 people, only the owner's pitch moves CORE), workout-music ducking
  while listening (AEC-safe), configurable listening language, and voice presets/languages with
  a live demo.
- **Tiny on-device model** — open conversation works OFFLINE with a compact data-aware
  conversational engine (honest about being tiny). Online providers (Gemini / Grok / Z.ai /
  custom OpenAI-compatible) remain opt-in, and every ACTION still executes on-device, verified.
- **Voice song requests** — "play <song>" searches your imported library and starts playback,
  from chat or the voice assistant, mid-workout.
- **Goals & targets with the MAKE-UP DAY rule** — miss a day of a 3+ day chain and the next day
  is a mandatory DOUBLE-target day: complete it and the chain survives, miss it and the streak
  resets. Built-in immunity goals (garlic / ginger / cloves) are seeded automatically. Nightly
  goals-check notification speaks the list.
- **Map & world** — open-source map (osmdroid), place log, home anchor with live distance,
  world-clock strip for time-aware answers. GPS is read only while the screen is open.
- **CORE Shield (built-in VPN ad-block)** — a real Android VPN that routes only DNS: known
  ad/tracker hosts answer 0.0.0.0 on-device in EVERY app; everything else resolves via
  Quad9/Cloudflare. No proxy, no logging.
- **App limits (social-media control)** — set per-app daily minute budgets; a crossed limit gets
  one firm spoken nudge per app per day.
- **Time-aware automation** — chrono nudges every 3 hours (built from your real numbers), battery
  charging/full announcements, nightly goals check. All switches in Settings → CORE systems.
- **Pattern learner** — the app now learns your daily patterns (best training window, morning
  vs late drinker, check-in rhythm, night-working) and shows them in Analytics AND feeds them to
  the AI system prompt.
- **CORE systems screen (Settings)** — every switch that was previously buried with no UI:
  voice presets/languages, voiceprint enrollment, AI provider keys, app lock, browser privacy,
  cloud sync (WebDAV/Gist), MCP server, automation. The Vault, Browser and Toolbox screens are
  now actually REACHABLE (they were dead code before — Life → Toolkit).
- **Stable release signing** — every release is now signed with the app's own committed key
  (v1+v2+v3), so sideload updates install cleanly with no signature-conflict warning.
  Play Protect may still scan-unknown-app warnings for sideloaded APKs — that is Android itself;
  tap "Install anyway".
- **DB v8** (additive migration): goals, goal logs, place visits, app limits.

## Install note for the owner

When sideloading the APK, Android may show Play Protect's "unknown app" scan warning — that is
standard for every self-distributed APK and cannot be removed by any app. The APK itself is
stable-signed, so future updates install right over the old one. If a previous version was
installed, uninstall it ONCE first (it had a different debug signature), then install this and
all future versions will update in place.
