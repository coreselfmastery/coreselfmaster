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

## What's inside (v0.5.0)

- **Home** — greeting, discipline streak, hydration, tasks, stoic counsel of the day, wind-down plan.
- **Discipline** — daily check-in, streak & best streak, 8-week history grid, milestones (7→365 days),
  urge counter, non-judgment reset flow, and a full **Emergency urge-support mode** (4-7-8 breathing
  animation, grounding steps, emergency journaling, outcome logging).
- **Fitness** — 20-exercise library with real instructions, 6 guided plans, workout builder with
  set-by-set rest timers, session history.
- **Wellness** — 7 breathing techniques with an animated guide, 7 meditation practices with a soft
  chime, sleep schedule + wind-down checklist + sleep journal, animated hydration bottle with
  quick-add and 7-day chart, nutrition logger with kcal/protein.
- **Library** — music player (import your own MP3/FLAC/WAV/AAC, categories, favorites, sleep timer,
  lock-screen controls via Media3), a 3-layer noise mixer (white/pink/brown, generated on-device),
  and a frequencies/binaural lab with honest labeling.
- **Tasks** — priorities, completion history. **Journal** — private, local, searchable, kind.
- **Progress** — weekly discipline, hydration, workout, mindfulness and task analytics.
- **Settings** — theme (auto/dark/light), accent colour, display name, hydration target &
  reminders, bedtime & wake time, wind-down and check-in reminders, reduce-motion switch,
  backup & restore, permission diagnostics.
- **Design system** — one type family, layered obsidian surfaces, gold accent, tokenised motion,
  render-thread press feedback, animated progress rings and bars, and a bottom bar that keeps
  its state. Everything degrades gracefully on a 3 GB phone.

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
