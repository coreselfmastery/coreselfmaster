# Roadmap

Development order follows the original 10-phase master plan. v0.1.0 ships phases 1–4 (condensed)
plus the audio library. Honest statuses live in [IMPLEMENTATION_LEDGER.md](IMPLEMENTATION_LEDGER.md).

## Delivered — v0.8.0 living interface & tracking
- Home aurora hero, pulsing flame, daily-ritual cards and animated water wave.
- Breathing navigation fixed for every entry point; timer, first inhale, sound and pause/resume corrected.
- Hydration goal presets, animated bottle and water sound.
- Fitness training-mode categories, library demos, set stopwatch, rep counter and pause/resume.
- Deep offline voice selection, voice-depth control and local interface sounds.
- Discipline urge-control toolkit.

## Delivered — v0.7.0 focus & continuity
- Focus blocks persist in a small store, re-arm after reboot, and finish via an exact-alarm
  notification even when the app process is gone. Blocks can be linked to an open task.
- Guided fitness plans now load directly into the workout builder.
- Search results navigate to Tasks, Journal or Music instead of being dead rows.
- Daily journal prompt + optional mood; wind-down checklist persists per day.
- Progress adds weekly focus minutes and block count.

## Delivered — v0.6.1 polish
- Skippable first-run setup with offline promise, name, reason, theme and motion choice.
- CORE VOICE typed fallback, spoken greeting and no duplicate old replies.
- Memory-sequence wake-up challenge; notification quick actions for water and check-in.
- Plain-language weekly read on Progress; TalkBack descriptions on charts.
- Idle orb/waveform animations stop when not active.

## Delivered — v0.6.0 experience pack
- Consistent header/motion language across every screen, including back transitions.
- Animated fitness form demos (Canvas) and spoken form cues.
- Immersive full-screen alarm: live clock, time-aware sky, sound fallback, challenge gates,
  snooze, emergency stop, 10-second test, optional spoken greeting.
- CORE AI voice conversation screen: animated orb, waveform, on-device TTS, offline-preferred
  speech input, typed fallback.
- Discipline seasons (Foundation → Legend), personal pledge, structured urge journal,
  urge-pattern charts and a 90-second urge-surf timer.
- Animated charts and milestone celebrations on Home, Discipline and Progress.
- Voice, quote-reminder, full-screen-alarm and pledge settings.

## v0.2 — Alarm clock & security
- Full multi-alarm engine (profiles, labels, snooze, gradual volume, vibration patterns,
  wake-up challenges: math, phrase typing, sequence).
- QR wake-up challenge (owner prints a QR and places it away from the bed).
- Journal encryption (Keystore-backed key, SQLCipher or field-level encryption) + biometric lock.
- Local backup/export (encrypted zip of the Room DB + settings).

## v0.3 — Focus & widgets
- Pomodoro / custom focus sessions with distraction tracking.
- Glance home-screen widgets: clock + next reminder, hydration ring, discipline streak, quick add.
- Dashboard widget reordering.

## v0.4 — CORE AI (on-device)
- On-device LLM via LiteRT-LM or MediaPipe LLM Inference API — model download UI,
  profiles (small/balanced), memory controls, controlled Kotlin action layer
  (intent → validate → confirm → execute → verify). Never a direct bridge from model to device APIs.
- Speech-to-text input + TextToSpeech responses.

## v0.5 — Camera coach
- CameraX + on-device pose estimation for rep counting (push-ups, squats, lunges,
  curls, shoulder presses, jumping jacks), confidence indicators, manual correction,
  100% on-device processing.

## v0.6 — Polish & performance
- R8/Resource shrinking enabled after full QA pass.
- Baseline Profile for instant cold start.
- Calendar month view, recurring events.

## Standing rules
- No feature ships as a placeholder.
- No claim of device-verification without the owner's confirmation.
- Battery/RAM budget re-checked with every feature (see PERFORMANCE.md).
