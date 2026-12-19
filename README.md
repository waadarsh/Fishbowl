<p align="center">
  <img src="art/pocketfin_logo.svg" width="120" height="120" alt="Pocketfin logo" />
</p>

<h1 align="center">Pocketfin</h1>

<p align="center">
  <b>A Jellyfin server that runs on your Android phone.</b><br>
  No root, no container, no computer left switched on.
</p>

<p align="center">
  <a href="https://github.com/waadarsh/Pocketfin/actions/workflows/build.yml"><img src="https://img.shields.io/github/actions/workflow/status/waadarsh/Pocketfin/build.yml?branch=main&style=flat-square&label=build" alt="Build status" /></a>
  <img src="https://img.shields.io/badge/version-1.3.0-00A4DC?style=flat-square" alt="Version 1.3.0" />
  <img src="https://img.shields.io/badge/Android-10%2B%20ARM64-3DDC84?style=flat-square&logo=android&logoColor=white" alt="Android 10 or newer, ARM64" />
  <a href="https://jellyfin.org"><img src="https://img.shields.io/badge/Jellyfin-12.4.0-9B59B6?style=flat-square&logo=jellyfin&logoColor=white" alt="Jellyfin 12.4.0" /></a>
  <a href="LICENSE"><img src="https://img.shields.io/badge/licence-GPL%20v3.0-F1C40F?style=flat-square" alt="GPL v3.0" /></a>
</p>

---

## What it does

Pocketfin runs Jellyfin Server 12.4.0 directly on an ARM64 Android phone, using .NET 10 and FFmpeg 8.1.3.
Other devices on your network connect to it like any Jellyfin server.

It runs Jellyfin only. Unlike the project it started from, it has no Radarr, Sonarr, Lidarr, Prowlarr,
Jackett, Bazarr, Seerr or Transmission.

## Features

- **Jellyfin on the phone:** start, stop and restart the server, and open its web page inside the app.
- **Transcoding:** in software by default, with an optional switch to use the phone's video chip for decoding (H.264, HEVC, VP9, AV1) and encoding (H.264, and HEVC for players that ask for it). Subtitles can be burned in, using the phone's fonts.
- **Memory profile:** limits Jellyfin's memory on phones with less than 4 GB, automatically or by choice.
- **Media storage:** choose library folders on internal or external drives.
- **Movie importer:** sort downloaded films and episodes into Jellyfin's folder layout.
- **Backup and restore:** save settings, accounts and server configuration to one file.
- **Looking after it:** activity log, diagnostics, crash-loop protection and account password reset.
- **Remote access:** shows whether Tailscale is installed, opens it, and shows the server's Tailscale address for watching away from home. Pocketfin does not run a tunnel itself.
- **Pocketfin look:** one switch themes the Jellyfin pages in the app with Material 3 Expressive, and, after a server restart, also themes other Jellyfin apps that use your server (through the server's Custom CSS, your own CSS is kept).
- **Shortcuts:** home screen widget, Quick Settings tile and optional automatic start.
- **Interface:** Jetpack Compose with Material 3 Expressive.

There is no analytics or tracking. The app goes online to check GitHub for updates, and to TMDB if you
add your own API key for the importer. Jellyfin itself fetches posters and details as it normally does.

## Requirements

- A 64-bit ARM phone (`arm64-v8a`)
- Android 10 (API 29) or newer
- Free space for the app and server files (under 1 GB), plus your media

So far it has been tested on a Samsung Galaxy S23.

## Install

Download the latest APK from the [Releases page](https://github.com/waadarsh/Pocketfin/releases/latest)
(`Pocketfin-<version>-release-arm64-v8a.apk`) and install it. Check it against the `.sha256` file next to it.
The app can then look for updates itself, under Settings. To install from a computer instead:

```bash
adb install -r Pocketfin-v1.3.0-release-arm64-v8a.apk
```

You can also build the APK yourself (see below).

Then:

1. Open Pocketfin, allow **all files access**, and set battery use to **Unrestricted** so the server keeps running.
2. Wait for the first-time setup to unpack the server.
3. Tap **Start server**, then **Open Jellyfin**.
4. Finish Jellyfin's setup wizard **straight away**. Until you create the admin account, anyone on your
   network can create it.

From another device, browse to `http://<phone address>:8096`.

Media is kept in `/storage/emulated/0/PocketfinMedia/` unless you choose another folder.

Pocketfin's package ID is `dev.waadarsh.pocketfin`, so it installs next to Fishbowl. Both use port 8096,
so run one server at a time.

## Build from source

You need:

- JDK 17 or newer
- Android SDK platform 37.1
- Android NDK 29.0.14206865

Gradle 9.6.0 comes with the wrapper. The build downloads the server runtime (about 74 MB, checked by
SHA-256 against `runtime/runtime.lock`) the first time, so it needs a network connection. To use
local copies of the pieces instead, pass `-PruntimeSource=<folder or URL ending in />`.

```bash
git clone https://github.com/waadarsh/Pocketfin.git
cd Pocketfin

./gradlew testDebugUnitTest
./gradlew assembleDebug
```

A release build needs your own signing key, given through `FISHBOWL_RELEASE_KEYSTORE_PATH`,
`FISHBOWL_RELEASE_KEY_ALIAS`, `FISHBOWL_RELEASE_STORE_PASSWORD` and `FISHBOWL_RELEASE_KEY_PASSWORD`.
(The names are inherited from Fishbowl.) Keep the key outside git. To only check that release code
compiles:

```bash
./gradlew assembleRelease -PvalidateReleaseCompilation=true
```

## Project status

Stable since 1.0.0 (1.3.0 is the latest release), and a personal project. Expect changes and rough edges. Plans are in
[docs/FEATURE_PLAN.md](docs/FEATURE_PLAN.md). See [CONTRIBUTING.md](CONTRIBUTING.md) to help, and
[SECURITY.md](SECURITY.md) to report a security problem.

## Author and maintainer

**Aadarsh Unni Wilson** ([@waadarsh](https://github.com/waadarsh))

## Credits

Pocketfin started as a fork of [Suz41/Fishbowl](https://github.com/Suz41/Fishbowl) by Sujal Achari and
contributors. The original work remains their copyright. Pocketfin is not an official Fishbowl release,
so please report its problems here, not there.

It is built on [Jellyfin](https://jellyfin.org), [FFmpeg](https://github.com/jellyfin/jellyfin-ffmpeg),
[.NET](https://dotnet.microsoft.com) and [Termux](https://termux.dev).

## Licence

[GNU General Public License v3.0](LICENSE). Bundled components and their licences are listed in
[THIRD_PARTY_LICENSES.md](THIRD_PARTY_LICENSES.md).

Pocketfin is not affiliated with or endorsed by the Jellyfin project, Microsoft, Termux or Google.

## Lawful use

Pocketfin is a media server for media you have the right to keep and play. It does not host, index,
download or distribute any content. You are responsible for following the copyright law where you live.

## AI assistance

Pocketfin is developed with the help of AI tools, as was the Fishbowl code it started from.
Changes are built, tested and tried on a physical phone.
