# Roadmap

Development order follows the original 10-phase master plan. v0.1.0 ships phases 1–4 (condensed)
plus the audio library. Honest statuses live in [IMPLEMENTATION_LEDGER.md](IMPLEMENTATION_LEDGER.md).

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
