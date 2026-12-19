# Feature plan

Plan for this independent fork. Status as of version 1.3.0 (2026-12-19). Paths are relative to
`app/src/main/java/com/fishbowl/app/`.

The base is `main`: the upstream 1.4.10-beta.2 code, with the companion services removed, our
stability fixes, a Compose interface and video chip transcoding. We do not follow the upstream
rewrite. Single fixes can still be copied from it later, since both are GPL v3.

## Built since this plan was written

These were not in the steps below. They are in 1.2.0 unless noted (the Vitals cards are new in 1.3.0): Jellyfin only, with the companion
services removed; target API 35 and Android 10 as the minimum; the Jetpack Compose interface with
Material 3 Expressive; the "Use phone's video chip" switch with chip decoding and encoding, and one
FFmpeg 8.1.3 with MediaCodec; subtitle fonts for burn-in; the memory profile; the bulk movie
importer; the Live Update notification (Android 16, limited on Samsung); the web theme, also sent to
other Jellyfin apps through the server's Custom CSS; the Vitals cards on Home (battery, temperature, CPU, memory, storage, network, transcodes, video chip); the in-app Jellyfin reset; the folder helper in
Jellyfin's web view; the TMDB address fix; and a runtime that is pinned by checksum and downloaded at
build time instead of living in git.

## Order

| Step | Feature | Size | Status |
|---|---|---|---|
| 0 | Make the app ours | small | Done, except moving data from Fishbowl |
| 1 | Stay alive: start on boot, restart after a kill | medium | Not built |
| 2 | Battery optimisation prompt | small | Not built |
| 3 | Charging and heat rules | medium | Not built |
| 4 | USB and SD drives: add and rescan | large | Not built |
| 5 | Remote access: Tailscale switch | small to medium | Card built (address, open or install Tailscale); the connect switch is not |
| Held | NPU subtitles | large | On hold |

Steps 1 and 2 can ship together.

## 0. Make the app ours

**Done:** the app is called Pocketfin (`dev.waadarsh.pocketfin`), the updater and bug reports point at
this fork, release builds are signed with a private key kept outside git, and releases are published
(1.3.0 is the latest). Java class names and the
backup format keep their old names. The media folder is `PocketfinMedia`.

**Left:**
- Move data from Fishbowl with its backup and restore. Saved paths contain the old package ID, so
  check libraries and settings after restoring.
- Only one of the two servers can use port 8096 at a time.
- `assets/fpcalc` is gone with Lidarr, so there is nothing to rebuild.
- Releases are built and signed on the maintainer's PC and uploaded by hand. The "Release Bot"
  workflow is switched off on purpose, so the key is not stored on GitHub.

## 1. Stay alive

**Status:** not built. There is still no boot receiver.

**Now:** `JellyfinServerService.java` returns `START_STICKY` and restarts the server after Android
kills it. It holds a wake lock for 24 hours at a time. `RECEIVE_BOOT_COMPLETED` is declared, but
there is no boot receiver. "Start on App Launch" works only when the app is opened.

**Approach:** add a boot receiver that starts the service when a new "Start on boot" switch is on and
the server was running before. Renew the wake lock while the server runs. Add a periodic check
(`JobScheduler`) that restarts a server that should be running.

**Files:** new `BootReceiver.java`, `AndroidManifest.xml`, `JellyfinServerService.java`,
`FishbowlActivity.java` (switch), tests.

**Risks:** app data is locked until the first unlock after a reboot, so the server cannot start
before that. Samsung can still put the app to sleep. The app now targets API 35, so check the
background-start and foreground-service rules of Android 14 and newer.

## 2. Battery optimisation prompt

**Status:** not built. The prompt is still shown only during setup.

**Now:** `FishbowlActivity.requestIgnoreBatteryOptimizationsIfNeeded()` asks during setup, and there
are shortcuts to maker-specific settings screens. Nothing shows later whether it is still granted.

**Approach:** a status row on the home screen when the exemption is missing, with a button that asks
again. Ask when the user turns on "Start on boot". Never nag on every launch.

**Files:** `FishbowlActivity.java`.

**Risks:** Samsung's sleeping-app lists are separate and can only be explained, not read.

## 3. Charging and heat rules

**Status:** not built.

**Now:** `diagnostics/ResourceMonitor.kt` can read the thermal status, but nothing calls it. There is
no charging logic. (Read from "wait on it" as possibly meaning heat; to be confirmed.)

**Approach:** two settings, both off by default: run only while charging, and stop new video
transcodes when the phone is hot. Direct play keeps working. The FFmpeg launcher
(`assets/videochip/ffmpeg-launcher.sh`) can check a flag file that the app writes, as it does for the
video chip switch.

**Files:** new `PowerRules.java`, `JellyfinServerService.java`, `diagnostics/ResourceMonitor.kt`,
`VideoChip.java`, the launcher script, `FishbowlActivity.java`, tests.

**Risks:** a refused transcode looks like a playback error in Jellyfin. Android limits how full the
battery charges only through its own setting, which the app cannot change.

## 4. USB and SD drives

**Status:** not built. Library folders can be chosen on internal or external drives, but nothing
reacts when a drive is plugged in or removed.

**Now:** `StorageDriveHelper.java` lists volumes and `MediaStorageManager.java` checks them.
`FishbowlActivity.java` refreshes the screen on plug and unplug, only while it is open.

**Approach:** listen from the service. When a known drive appears, add its media folders to Jellyfin
through the local API and start a scan. When it goes, pause the scan and keep the library entries.
Ask once for each new drive.

**Files:** new `DriveWatcher.java`, `StorageDriveHelper.java`, `MediaStorageManager.java`,
`JellyfinServerService.java`, `FishbowlActivity.java`, tests.

**Risks:** Jellyfin runs as a plain process and may not read a drive the app can see. Test this first
on the real drive. Removing a drive during a scan must not delete library data. The app needs a
Jellyfin login or API key to add folders.

## 5. Remote access

**Status:** partly built (1.1.0). Settings has a Remote access card that shows whether the Tailscale
app is installed, opens it or sends you to the store, and shows the server's Tailscale address
(`NetworkUtils.java`). The switch below is not built.

**Approach:** a switch that asks the official Tailscale app to connect or disconnect, with a link to
install it. Check that the installed Tailscale version accepts this request before building.
Building Tailscale into Pocketfin is a much larger job and is not planned.

**Files:** new `TailscaleControl.java`, `AndroidManifest.xml` (package query), `FishbowlActivity.java`,
tests.

**Risks:** the user still signs in inside Tailscale. Only one VPN can run on Android at a time.

## Held: NPU subtitles

**Now:** on hold, nothing in the app. Separate tests on the S23 show an app can use the NPU for a language
model, but speech recognition has not been tested.

**Approach when resumed:** first measure a Whisper-type model on the NPU, then write an `.srt` file
next to the video while the phone is idle and charging.

**Files:** to be decided after the test.

**Risks:** large model download, heat, accuracy in languages other than English, and a much bigger
app if the runtime is bundled.
