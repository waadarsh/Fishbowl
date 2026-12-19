# Contributing to Pocketfin

Thank you for your interest in contributing to Pocketfin. We welcome contributions from developers, testers, designers, and documentation contributors.

---

## Community & Upstream Notice

- **Unofficial Community Project:** Pocketfin is an independent, unofficial community project and is not affiliated with, maintained by, or endorsed by the official Jellyfin project or its core developers.
- **Do Not Contact Upstream Jellyfin:** Please do not submit bug reports, support tickets, or inquiries regarding Pocketfin to official Jellyfin forums, issue trackers, or Discord servers. Direct all contributions, questions, and issues exclusively to this repository.
- **Tone & Code Hygiene:** This project enforces a strict zero-emoji policy across all code, commit messages, documentation, UI strings, and issue templates.

---

## Ways to Contribute

### Report Bugs
Found a bug or runtime exception? Please open an issue on GitHub with:
- Clear description of the unexpected behavior
- Exact device model, Android OS version, and chipset architecture (ARM64)
- Step-by-step reproduction instructions
- Relevant log output (use the on-disk Serilog log viewer or adb logcat)
- Screenshots or screen recordings for UI defects

### Suggest Enhancements
Have an architectural idea or UI refinement? Open an issue detailing:
- Clear explanation of the proposed feature
- Motivation and practical utility for Android self-hosted streaming
- Proposed implementation approach or API constraints (e.g. Android SELinux, Bionic compatibility)

### Improve Documentation
Contributions to project documentation, technical guides, and code comments are welcome:
- Fix factual inaccuracies, outdated instructions, or typos
- Improve setup guides for specific Android OEMs (Xiaomi, Vivo, Samsung, etc.)
- Expand hardware transcoding and network architecture documentation

### Submit Code Changes
To contribute code to Pocketfin:

1. **Fork the Repository:** Create your own fork on GitHub.
2. **Branch from main:** `git checkout -b feature/your-feature-name main`
3. **Make Surgical Edits:** Keep changes targeted and modular. Avoid unnecessary formatting churn.
4. **Adhere to Code Style:**
   - Screens are Jetpack Compose with Material 3 Expressive; use the theme colours and `Dimens`.
   - Zero emojis in code, strings, log messages, and documentation.
   - Keep Android 7.0 (API 24) and newer working.
5. **Verify on Physical Hardware:**
   - Build and test on a physical ARM64 Android device.
   - Confirm `./gradlew assembleDebug` and `./gradlew assembleRelease -PvalidateReleaseCompilation=true` pass with zero errors.
6. **Submit a Pull Request:** Open a PR against `main` with a clear explanation of changes, test evidence, and related issue numbers.

---

## Development Environment Setup

### Prerequisites
- Windows 10/11, macOS, or Linux
- OpenJDK 17 or newer
- Android SDK platform 37.1 and platform tools
- Android NDK 29.0.14206865
- Physical ARM64 Android device with USB debugging enabled (recommended)

### Build and Verification Commands
```bash
# Clone the repository
git clone https://github.com/waadarsh/Pocketfin.git
cd Pocketfin

# The runtime (Jellyfin, .NET, FFmpeg) is not in git: every build downloads it from the release named in
# runtime/runtime.lock and checks each piece's SHA-256. To use pieces you made yourself with
# tools/pack-bootstrap.py, point the build at their folder:
#   ./gradlew assembleRelease -PruntimeSource=/path/to/pieces/
./gradlew fetchRuntime

# Compile Java and native C/C++ components
./gradlew :app:compileDebugJavaWithJavac

# Run unit tests
./gradlew testDebugUnitTest

# Run Android Lint analysis
./gradlew :app:lintDebug

# Compile debug APK
./gradlew assembleDebug

# Install directly to connected device
adb install -r -d app/build/outputs/apk/debug/Pocketfin-*-debug-*.apk

# Check that release code compiles (signed with the public testkey, do not publish)
./gradlew assembleRelease -PvalidateReleaseCompilation=true

# Compile production release universal APK (needs FISHBOWL_RELEASE_KEYSTORE_PATH)
./gradlew assembleRelease
```

---

## Pull Request Checklist

Before submitting your pull request, verify:
- [ ] Code builds cleanly with `./gradlew assembleDebug` and `./gradlew assembleRelease -PvalidateReleaseCompilation=true`.
- [ ] No emojis in code, commits, comments, or documentation.
- [ ] UI changes adhere to the Pure Dark Mode palette (`#121316`, `#1E2025`, `#272930`, `#00A4DC`).
- [ ] Storage paths respect Android SELinux constraints (test external drive handling if applicable).
- [ ] Commit message is descriptive, concise, and follows conventional commit formatting.
