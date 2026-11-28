# Performance & Power Architecture

The owner's phone is low-end. The rule: **more features must never mean more drain.**

## RAM

- Every screen's ViewModel is created lazily on visit and dropped on leave.
  Nothing is initialized at app start except the theme.
- All Room queries flow through `SharingStarted.WhileSubscribed(5s)`: the moment a
  screen is invisible, database observation **stops**. No background flow churn.
- Long lists (journal, tasks, music, exercises) are virtualized `LazyColumn`s with stable keys.
- Zero bitmaps — the entire UI is vector icons + Compose drawing.
- One ExoPlayer instance for the whole app, living inside `PlaybackService` — never per-screen.
- AppContainer constructs every dependency lazily; the database isn't even opened
  until the first screen that needs it.

## CPU

- No polling loops anywhere. Music UI state arrives via `Player.Listener` events.
  Breathing/meditation timers tick only while a session is active (one coroutine, 1 Hz).
- Sound engines (noise, tones) pre-generate 6–8 s of PCM once, then loop it through
  `AudioTrack` in MODE_STATIC — after start, CPU cost is ~0 (the HAL loops the buffer;
  there is no decode thread and no per-buffer callback).
- All statistics (streaks, milestones, reminder times) are pure Kotlin objects,
  unit-tested without Android.

## Battery

- The app holds **no network permission** — nothing can phone home.
- Zero periodic background work (no WorkManager heartbeats, no sync adapters).
  Everything background is alarm-driven, and only for reminders the owner enabled;
  disabling a reminder cancels its alarm immediately.
- Self-healing alarm re-arm happens once per app open / boot / settings change — idempotent.
- Audio focus is respected; playback pauses on becoming noisy or losing focus.

## GPU / smoothness

- Compose renders through the hardware pipeline (RenderThread/Skia GPU).
- All animations are `graphicsLayer`-backed (`scale`, alpha, animated floats) — the
  breathing circle, bottle fill and progress rings animate on the render thread
  without recomposing layouts per frame.
- Press feedback is a `graphicsLayer` scale only; it never triggers relayout.
- Motion durations and easings live in `core/design/theme/Motion.kt`. Screens do not
  hardcode animation timings.
- Screen transitions are short fades with a tiny horizontal offset. Turning on
  Settings → Reduce motion collapses screen and component transitions to instant cuts.

## Startup

- Cold start touches only: Application → lazy container (no work) → theme → Home.
  First frame does not wait for the database.

## CI note (owner requirement)

Workflows contain **no concurrency group and no `cancel-in-progress`**:
a new push never cancels an in-flight run; every commit is validated independently.
