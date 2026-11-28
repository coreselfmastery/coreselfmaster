# Install, Upgrade & Rollback

## First install (from GitHub Release)

1. On your computer (or directly on the phone), open the repository → **Releases**.
2. Pick the latest release, e.g. `v0.1.0`.
3. Download `app-release.apk` (and optionally `app-release.apk.sha256`).
4. Optional — verify integrity on a computer:
   ```bash
   sha256sum -c app-release.apk.sha256
   ```
5. Transfer the APK to the phone (USB, or open github.com in the phone browser and download there).
6. On the phone, tap the APK. Android will ask to allow installs from that source — allow it.
7. Install. Open **CORE**.

Requirements: Android 8.0 (API 26) or newer.

## After first launch (recommended)

- Allow **notifications** (needed for reminders).
- In system settings → Apps → CORE → Alarms & reminders → **Allow exact alarms**
  (reminders still work without it, just with a few minutes of drift).
- Set your name, theme and accent in Settings.
- Enable the reminders you want (hydration, wind-down, check-in).

## Upgrade to a newer release

1. Download the new APK from Releases.
2. Install it over the existing app (same signature = in-place upgrade, data kept).
3. Open the app — your data stays.

## Rollback

1. Uninstall the current version (this deletes local data — export/journal will come in v0.2).
2. Install the older APK you want.

Data is always local; no account is needed for anything.

## Signing

Release builds are signed with the owner's keystore stored as GitHub Actions secrets
(`CORE_KEYSTORE_B64`, `CORE_KEYSTORE_PASSWORD`, `CORE_KEY_ALIAS`, `CORE_KEY_PASSWORD`).
If the secrets are absent, CI falls back to a debug-signed APK (installable, but upgrading
later to a release-signed build requires one uninstall — expect that only before first setup).
