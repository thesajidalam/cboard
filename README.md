<div align="center">

<h1>CBoard</h1>
<p><strong>ColorOS 17 Themed Offline Android Keyboard</strong></p>
<p>Fast, clean, privacy-first keyboard with a built-in safe calculator, unlimited editable clipboard with 1-7 day selective cleanup, and automatic APK releases on every commit.</p>

<p>
  <a href="https://github.com/thesajidalam/cboard/actions/workflows/build-release.yml"><img src="https://github.com/thesajidalam/cboard/actions/workflows/build-release.yml/badge.svg" alt="Build & Release" /></a>
  <a href="https://github.com/thesajidalam/cboard/releases/latest"><img src="https://img.shields.io/github/v/release/thesajidalam/cboard?label=Release&color=10D98D" alt="Latest Release" /></a>
  <img src="https://img.shields.io/badge/Android-7.0%2B%20(API%2024--35)-38BDF8" alt="Android 7.0+" />
  <img src="https://img.shields.io/badge/Internet%20Permission-None-2DD4BF" alt="No Internet Permission" />
  <a href="LICENSE"><img src="https://img.shields.io/badge/License-MIT-0EA5E9" alt="MIT License" /></a>
</p>

<p>
  <a href="https://github.com/thesajidalam/cboard/releases/latest"><strong>Download Latest APK</strong></a> ·
  <a href="https://t.me/coloroslab">ColorOS Lab</a> ·
  <a href="https://t.me/colorossystemupdates">ColorOS System Updates</a> ·
  <a href="https://t.me/thesajidalam">Contact Developer</a>
</p>

</div>

---

## Features

### ColorOS 17 Luminous Glass UI
Five built-in themes switchable straight from the keyboard toolbar or Settings:

| Theme | Style | Accent |
|---|---|---|
| **Luminous Obsidian** | Dark frosted glass (default) | Electric Aqua `#38BDF8` |
| **Aqua Pearl** | Light frosted glass | Sky Azure `#0284C7` |
| **Emerald Frost** | Deep jade glass | Radiant Emerald `#10D98D` |
| **Sunset Titanium** | Warm graphite glass | Coral Amber `#FB923C` |
| **OLED Pure Carbon** | True black battery saver | Iris Blue `#60A5FA` |

Frosted gradient keycaps, top-edge glass highlights, gradient action key, key preview popups, subtle number hints, key border toggle, and adjustable height (`80%` to `130%`).

### Unlimited Clipboard Manager
- **No artificial item limit**: backed by an indexed local SQLite database.
- **Edit in place**: fix typos or tweak snippets directly inside the keyboard drawer or full-screen Clipboard Studio.
- **Pin and search**: keep important text pinned at the top and search instantly.
- **Clear old stuff only (1-7 days)**: pick `1d`, `2d`, `3d`, `4d`, `5d`, `6d`, or `7d`, preview the exact count to remove, and clear only unpinned older entries.
- **Optional auto-clean**: off by default so history stays unlimited until you turn it on.
- **AES-256-GCM encryption at rest**: optional hardware-backed Android Keystore encryption.

### Built-in Safe Calculator
- Pure recursive-descent parser with no `eval()` or scripting engine.
- Supports `+`, `-`, `×`, `÷`, `%` (including `200+10%` and `15% of 400`), `^`, `√`, `( )`, `π`, `e`, and memory (`MC`, `MR`, `M+`).
- **Inline suggestion chip**: type math directly in any chat or note (e.g. `250*18`) and tap the `= 4500` chip to replace it.
- Insert just the result, insert the full expression, or copy it to clipboard.

### Everyday Typing
- **Layouts**: QWERTY, AZERTY, QWERTZ, optional dedicated number row, Symbols 1/2, and Numpad.
- **Gestures**: spacebar cursor trackpad, swipe-left backspace word deletion, glide typing trail, and long-press accent/symbol popups.
- **Smart strip**: offline English and Hinglish suggestions, next-word prediction, autocorrect, and quick paste chip after copying.
- **Utilities**: inline Emoji & Kaomoji picker with recent history, Text Edit Pad (D-pad arrows, Select, Copy/Cut/Paste/Select All, Home/End), one-handed mode (left/right/full), Incognito mode, auto-caps, double-space period, haptics, sound toggle, and voice IME handoff.

---

## Privacy & Security

Read [SECURITY.md](SECURITY.md) for full details.

- **Zero network access**: `AndroidManifest.xml` does **not** request `android.permission.INTERNET`.
- **No cloud backup**: `android:allowBackup="false"` with explicit exclusions in `backup_rules.xml` and `data_extraction_rules.xml`.
- **Password & OTP protection**: clipboard capture and dictionary learning pause automatically in password fields and Incognito mode.
- **Android 13+ sensitive clips**: respects `EXTRA_IS_SENSITIVE`.
- **Small release footprint**: R8 shrinks code and strips debug logs in release builds (~1.8 MB APK).

---

## Download & Auto-Release

Every commit pushed to `main` automatically runs unit tests, compiles both APKs, verifies checksums, and publishes an updated release to [Releases (Latest)](https://github.com/thesajidalam/cboard/releases/latest):

- `CBoard-release.apk` (recommended, R8 optimized)
- `CBoard-debug.apk` (for debugging/testing)
- `SHA256SUMS.txt` (SHA-256 verification hashes)

Pushing a version tag (e.g. `git tag v1.0.0 && git push origin v1.0.0`) also creates a permanent versioned release with release notes.

### Quick Install
1. Download `CBoard-release.apk` from [Latest Releases](https://github.com/thesajidalam/cboard/releases/latest).
2. Install the APK on your Android 7.0+ device.
3. Open **CBoard**, tap **Enable CBoard**, then **Select CBoard**.
4. Test right inside the built-in sandbox on the home screen.

---

## Build from Source

Requires **JDK 17+** (JDK 21 recommended) and **Android SDK (API 35)**.

```bash
git clone https://github.com/thesajidalam/cboard.git
cd cboard

# Run unit tests
./gradlew testDebugUnitTest

# Build Debug & Release APKs
./gradlew assembleDebug assembleRelease
```

Optional signing secrets for GitHub Actions (Settings -> Secrets and variables -> Actions):
- `KEYSTORE_BASE64` (base64-encoded `.jks` keystore)
- `KEYSTORE_PASSWORD`
- `KEY_ALIAS`
- `KEY_PASSWORD`

If not set, CI safely builds using the standard debug signing configuration so every commit still produces an installable APK.

---

## Community & Developer

Connect, report bugs, request features, and follow updates:

- **Developer**: Mohammad Sajid Alam ([@thesajidalam](https://github.com/thesajidalam))
- **GitHub**: [github.com/thesajidalam](https://github.com/thesajidalam)
- **Telegram (Personal)**: [t.me/thesajidalam](https://t.me/thesajidalam)
- **Telegram (ColorOS Lab)**: [t.me/coloroslab](https://t.me/coloroslab)
- **Telegram (ColorOS System Updates)**: [t.me/colorossystemupdates](https://t.me/colorossystemupdates)
- **LinkedIn**: [linkedin.com/in/thesajidalam](https://linkedin.com/in/thesajidalam)

---

## License

MIT License © 2026 [Mohammad Sajid Alam (@thesajidalam)](LICENSE).
