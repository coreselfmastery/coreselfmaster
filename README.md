# CORE SELF MASTERY

**Build Discipline. Master Yourself.**

A private, local-first personal operating system for Android — built by one owner, for one owner.
Discipline, celibacy, fitness, hydration, nutrition, breathing, meditation, sleep, tasks, journal,
music, soundscapes and progress analytics in one premium, quiet, offline app.

- **100% offline** — no accounts, no ads, no tracking, no network permission even requested.
- **Low-end friendly** — lazy-loaded screens, event-driven data, zero-CPU looping audio engines.
- **Dark, light and auto themes** with a gold-on-black stoic identity.
- **Signed APK releases** straight from GitHub Actions.

## App identity

| | |
|---|---|
| Launcher name | CORE |
| Full name | CORE SELF MASTERY |
| Tagline | Build Discipline. Master Yourself. |
| Accent | Core Gold `#F5C542` on Obsidian `#0A0B0E` |
| Audience | Men training discipline, celibacy and self-mastery |

## What's inside (v0.8.0)

- **First run** — a short, skippable setup: the offline promise, your name, your reason, theme and
  a low-end-friendly motion choice. Everything stays editable in Settings.
- **Home** — live clock, current season, a living aurora hero, pulsing streak flame, animated
  daily-ritual strip, animated water wave, 7-day momentum sparkline, your written reason, tasks,
  and a stoic quote you can hear aloud or refresh.
- **Discipline** — five seasons (Foundation → Legend), a personal pledge, animated streak counter,
  season progress ring, 8-week history grid, milestone celebrations, a structured **urge journal**
  (intensity, trigger, time-of-day patterns), a 90-second **urge-surf** timer, and a full
  **Emergency urge-support mode** with non-judgment reset flow.
- **Fitness** — 87-exercise library across 16 categories, training-mode rail (gym & strength, yoga,
  stretching, cardio, core, recovery), **animated form demos** inside the library and the active
  session, spoken form cues, guided plans, a set stopwatch, a tap-to-count rep counter, pause,
  rest timers and session history.
- **Wellness** — 7 breathing techniques with an expanding orb, phase-synced countdown, breath
  sound, haptics and deep voice cues; 7 meditation practices with a soft chime; sleep schedule +
  a wind-down checklist that persists through the day and resets each morning + sleep journal;
  living hydration bottle with bubbles, water sound, direct goal presets from 1.5 L to 4.5 L and
  a 7-day chart; nutrition logger with kcal/protein.
- **Library** — music player (import your own MP3/FLAC/WAV/AAC, categories, favorites, sleep timer,
  lock-screen controls via Media3), a 3-layer noise mixer (white/pink/brown, generated on-device),
  and a frequencies/binaural lab with honest labeling.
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
- **Design system** — one type family, layered obsidian surfaces, gold accent, tokenised motion,
  render-thread press feedback, animated progress rings, sparks, bars and heat strips, shared
  screen headers, forward/back navigation transitions, milestone confetti, and a bottom bar that
  keeps its state. Every animation respects **Reduce motion**. Everything degrades gracefully on a
  3 GB phone.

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
