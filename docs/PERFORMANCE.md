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

## v0.7.0 — cost notes
- A focus block schedules **one** alarm and writes one tiny SharedPreferences record. When it ends,
  the ticker stops and the alarm is cancelled; nothing polls.
- The focus store is read synchronously only at screen open, start, pause and completion.
- Journal prompts are a static local list; no network, no generated content.
- Loading a guided plan only copies an ID list. The existing workout ticker is unchanged.
- Search result navigation adds no query work; the same in-memory result list is reused.
- The wind-down checklist is one integer bit mask in DataStore, not a row per checkbox.

## v0.6.1 — cost notes
- `PulseOrb` and the voice waveform no longer start an infinite transition while idle; they consume
  frames only while listening or thinking.
- Chart semantics are computed once per composition and add no draw work.
- Onboarding is a single screen with no background services.
- Notification quick actions run in a `goAsync()` receiver and finish immediately; no service is kept.

## v0.6.0 experience pack — cost notes

- **Fitness demos** are `Canvas` line drawings. They animate only in the active
  workout screen and freeze to a static pose during rest or when Reduce motion is on.
  No GIF/WebP assets, no decoders, no extra APK weight.
- **Charts** (`Sparkline`, `AnimatedBarChart`, `HeatStrip`, `AnimatedCounter`) draw once
  per animation frame during a short reveal, then stay still. They hold no coroutines.
- **Voice** uses the shared platform TTS engine created lazily at most once per process.
  Speech is short and interruptible. If no engine exists the call is skipped; nothing blocks.
- **Speech input** is opt-in (`RECORD_AUDIO`) and uses the phone's speech service with
  `EXTRA_PREFER_OFFLINE`. The app still has no `INTERNET` permission.
- **Home** now combines two extra flows (recent discipline entries + urge journal) through
  a nested `combine`, so the typed 5-arity limit is respected and no polling is added.
- **Alarm** uses `setAlarmClock` when exact alarms are allowed, which is the least costly
  and most reliable path through Doze. The generated two-tone fallback loops in `AudioTrack`
  MODE_STATIC, so it costs ~0 CPU after start.
- **Urge journal** is a small additive Room table (`urge_events`), indexed by its ordered
  query; it does not touch the daily discipline rows.

## Startup

- Cold start touches only: Application → lazy container (no work) → theme → Home.
  First frame does not wait for the database.

## CI note (owner requirement)

Workflows contain **no concurrency group and no `cancel-in-progress`**:
a new push never cancels an in-flight run; every commit is validated independently.
