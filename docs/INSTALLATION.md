# Installation

## Release pair

A working public release consists of two APKs signed with the same project certificate plus a checksum file:

- `PixelAmbientMusic-1.3.5-paired.apk`
- `AmbientMusicMod-OneUI.apk`
- `SHA256SUMS.txt`

Package IDs:

```text
PAM: com.kieronquinn.app.pixelambientmusic
AMM: com.kieronquinn.app.ambientmusicmod
```

The first public derivative release is `v0.1.0 Experimental` with AMM `versionCode 241`.

## Before migrating

If Ambient Music Mod is already installed, create an application backup before uninstalling anything. A signing-certificate change prevents Android from accepting an in-place update from an upstream-signed installation to this derivative pair.

If the previous AMM/PAM installation uses a different signer, both packages may need to be uninstalled before the derivative pair can be installed.

If you already installed one of the pre-release paired derivative builds from this project, `v0.1.0` uses the same stable project signer and a higher AMM versionCode, so the AMM APK is intended to update that derivative in place.

## Verify downloads

Keep the three release files in one directory and run:

```bash
sha256sum -c SHA256SUMS.txt
```

Both APK entries should report `OK` before installation.

## Install order

1. Install `PixelAmbientMusic-1.3.5-paired.apk`.
2. Install `AmbientMusicMod-OneUI.apk`.
3. Launch Ambient Music for One UI.
4. Complete the same Shizuku and recognition setup required by upstream Ambient Music Mod.
5. Grant notification permission when Android requests it.

The order matters because Ambient Music Mod expects the Pixel Ambient Music service to be available during setup.

## Why the pair must match

Ambient Music Mod and Pixel Ambient Music use signature-protected communication. Android only grants those signature-level permissions when both packages are signed with the same certificate.

For official project releases, the release workflow verifies the certificate digest on both APKs before the pair is published.

## Shizuku

This derivative does not remove upstream Ambient Music Mod requirements. Where upstream Ambient Music Mod requires Shizuku, this derivative requires it as well.

No root access is required for the One UI Live Update integration itself.

## Notification requirements

The Now Bar path depends on Android notification capabilities. Keep app notifications enabled and allow notification permission on Android versions that request it.

The app always requests promoted ongoing behavior when a notification can be posted. Android's `NotificationManagerService` makes the final promotion decision (per-app promotion preference, notification characteristics and channel importance), and Samsung SystemUI then decides whether the Live Update is displayed in Now Bar.

## Troubleshooting the Now Bar

If recognition succeeds but the song never appears in the Now Bar, work through this list. Major One UI updates frequently reset these settings.

1. **Per-app promotion preference (Android 16+).** The app posts a one-time "Now Bar is turned off for this app" notification when Android reports promotion is disabled. Tap it, or open Android Settings → Apps → Ambient Music for One UI → Notifications, and enable promoted notifications for the app.
2. **One UI per-app Now Bar toggle.** Open Settings → Lock screen and AOD → Now bar and make sure Ambient Music for One UI is enabled in the app list.
3. **Lock screen notifications.** Settings → Notifications → Lock screen notifications must be on with content visible.
4. **Battery restrictions.** Remove the app from Samsung's deep sleeping apps (Settings → Device care → Battery → Background usage limits) so recognitions can be published while the screen is off.
5. **Good Lock.** LockStar layouts can hide the Now Bar; test with LockStar disabled.

The in-app debug build additionally ships a Live Update probe (`Now Playing surface probe`) that reports every platform gate, including whether Android assigned `FLAG_PROMOTED_ONGOING` to the posted notification.

## On Demand recognition on Samsung

On firmware that does not point `config_defaultMusicRecognitionService` at the Google App (for example Samsung One UI), On Demand previously required root. The Shizuku shell holds `MANAGE_MUSIC_RECOGNITION` and `CAPTURE_AUDIO_HOTWORD` on Android 12+, so the app can now connect to the Google App's recognition service directly, without root and without the upstream Magisk overlay module.

Requirements stay the same as upstream: Android 12+, ARMv8, Shizuku running, and a Google Search App build containing the `sound_search_fingerprinter_split` dynamic feature.

## Clean migration with ADB

Advanced users may verify package state with:

```bash
adb shell pm path com.kieronquinn.app.pixelambientmusic
adb shell pm path com.kieronquinn.app.ambientmusicmod
```

Install PAM first and AMM second:

```bash
adb install PixelAmbientMusic-1.3.5-paired.apk
adb install AmbientMusicMod-OneUI.apk
```

For an existing installation already signed with this derivative's stable signer, use normal package replacement for a newer versionCode:

```bash
adb install -r AmbientMusicMod-OneUI.apk
```

Do not use `-r` to force a signature-incompatible update. If Android reports a signing conflict, back up application data, uninstall the conflicting pair, then perform a clean install.

## Restoring an Ambient Music Mod backup

Use Ambient Music Mod's built-in Backup & Restore flow after the derivative installation is complete. A restore can recover only the data actually present in the backup file.

## Updating later releases

`v0.1.0` is the bootstrap release for this repository's self-update path. Builds created before `v0.1.0` still use the upstream Ambient Music Mod update endpoint, so install `v0.1.0` manually once from this repository.

From `v0.1.0` onward, **Check for updates** uses `Jorgeprdz/AmbientMusic-OneUI-LiveNotifications` for AMM updates while PAM continues to use `KieronQuinn/NowPlaying`.

The AMM updater selects `AmbientMusicMod-OneUI.apk` explicitly from paired releases. Future project releases signed with the same certificate and a higher versionCode can update in place, subject to normal Android package rules.
