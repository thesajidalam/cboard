<div align="center">

<h1>CBoard</h1>

<p><strong>ColorOS Keyboard for Android</strong></p>
<p>Fast, clean, privacy-first Android keyboard inspired by ColorOS 17 glass surfaces.<br/>Built-in calculator, unlimited editable clipboard, 7 themes, and zero internet permission.</p>

<br/>

<p>
  <a href="https://github.com/thesajidalam/cboard/releases/latest"><img src="https://img.shields.io/badge/Download-v1.1.0_APK-4F8BFF?style=for-the-badge&logo=android&logoColor=white" alt="Download CBoard v1.1.0" /></a>
  <a href="https://github.com/thesajidalam/cboard/actions/workflows/build-release.yml"><img src="https://img.shields.io/github/actions/workflow/status/thesajidalam/cboard/build-release.yml?branch=main&style=for-the-badge&label=Build" alt="Build Status" /></a>
  <img src="https://img.shields.io/badge/Android-7.0%2B-10B981?style=for-the-badge" alt="Android 7.0+" />
  <img src="https://img.shields.io/badge/Network-Offline_Only-0EA5E9?style=for-the-badge" alt="Offline Only" />
</p>

<p>
  <a href="https://github.com/thesajidalam/cboard/releases">All Releases</a> ·
  <a href="CHANGELOG.md">Changelog</a> ·
  <a href="SECURITY.md">Security</a> ·
  <a href="https://t.me/coloroslab">ColorOS Lab</a> ·
  <a href="https://t.me/colorossystemupdates">System Updates</a> ·
  <a href="https://github.com/thesajidalam">Developer</a>
</p>

</div>

---

## Overview

CBoard started because most keyboards either track your typing or look cluttered. It ships as a lightweight offline APK (~1.8 MB release build) with custom vector icons, multi-layer translucent keycaps, reliable multi-touch typing, and everyday tools built right into the keyboard.

**What changed in v1.1.0:**
- Rebuilt keyboard renderer with layered glass lighting, specular top rims, subtle key bevels, and cached shaders for smoother scrolling and typing on mid-range phones.
- Replaced emoji toolbar buttons with a consistent 24dp vector icon set across the entire app and keyboard.
- Added 7 themes including a live **Custom Theme Studio** (background, key, text, accent, opacity, corner radius, and light intensity).
- Redesigned the companion app into 4 native tabs (**Home**, **Themes**, **Clipboard**, **Settings**) with real Android IME state detection and an embedded keyboard preview.
- Fixed locked-boot crash risk (`directBootAware="false"`), popup leaks across rotation/hide, and IME self-edit focus glitches.
- Added multi-touch pointer handling, Quick Snippets, Personal Dictionary management, Emoji Favorites, word-to-emoji suggestions, and persistent Calculator History.

Full notes live in [CHANGELOG.md](CHANGELOG.md).

---

## Themes

Preview any theme live before applying it, or build your own in the Custom Theme Studio.

| Theme | Look | Accent |
|---|---|---|
| **ColorOS 17 Luminous Glass** | Dark liquid glass with soft blue-violet lighting | `#6CA8FF` / `#A78BFA` |
| **iOS Minimal** | Clean light surfaces with crisp spacing and typography | `#0A84FF` |
| **Midnight AMOLED** | True `#000000` background with low-emission dark keys | `#60A5FA` |
| **Ocean Glass** | Deep cerulean and cyan translucent glass | `#22D3EE` |
| **Frosted Glass** | Soft neutral slate with subtle sheen | `#CBD5E1` |
| **Minimal Light** | High-contrast white and grey for bright daylight | `#2563EB` |
| **Custom Theme** | Pick your own colors, transparency, radius, and glow | Custom |

---

## Key Features

<table>
<tr>
<td width="50%" valign="top">

### Typing & Layout
- QWERTY, AZERTY, and QWERTZ layouts
- Optional dedicated number row and Symbols 1/2 + Numpad
- True multi-touch key handling for fast two-thumb typing
- Spacebar cursor trackpad and swipe-left word delete
- Long-press accents, symbols, and adjustable hold delay
- Glide typing trail and adaptive Enter action icons
- One-handed mode (left / right / off), landscape & tablet scaling
- Offline English + Hinglish suggestions, next-word predictions, autocorrect, and personal dictionary

</td>
<td width="50%" valign="top">

### Productivity Tools
- **Unlimited Clipboard** stored locally in SQLite with no item cap
- Pin, edit in Clipboard Studio, search, copy, and sort by Recent or Frequent
- Retention options: **Never auto-delete** or **1 to 7 days** (pinned items stay protected by default)
- Manual cleanup by day window (`1d-7d`) and confirmed Clear All
- **Built-in Safe Calculator** using a recursive-descent parser (no `eval()`), memory (`MC/MR/M+`), percentages, powers, roots, and saved history
- Inline `= result` chip when typing math in any text field
- Quick Snippets with shortcut expansion, Date/Time insert, Text Edit Pad, Emoji & Kaomoji browser with favorites

</td>
</tr>
</table>

---

## Privacy & Permissions

CBoard keeps everything on your device.

| Area | Status |
|---|---|
| `INTERNET` permission | **Not requested** |
| Permissions used | `VIBRATE` only (for optional haptics) |
| Cloud backups | **Disabled** (`allowBackup="false"`) |
| Clipboard encryption | Optional Android Keystore **AES-256-GCM** |
| Password / OTP / Incognito | Capture and word learning pause automatically |
| Android 13+ sensitive clips | `EXTRA_IS_SENSITIVE` entries are ignored |
| Analytics & ads | **None** |

> **Note on GIF & Translation:** Because the core APK has no `INTERNET` permission, tapping GIF or Translate in the toolbar honestly opens an offline notice and lets you launch them in your browser only if you choose.

More details in [SECURITY.md](SECURITY.md).

---

## Install

1. Grab `CBoard-release.apk` from [Releases](https://github.com/thesajidalam/cboard/releases).
2. Install it on Android 7.0 or newer (API 24-35).
3. Open **CBoard**, tap **Enable CBoard in Settings**, then **Select CBoard as Default**.
4. Test typing, themes, clipboard, and inline math (`250*18`) right inside the Home screen.

Optional: verify download integrity against `SHA256SUMS.txt` attached to every release.

---

## Build Locally

Requirements: **JDK 17+** (JDK 21 recommended) and **Android SDK (API 35)**.

```bash
git clone https://github.com/thesajidalam/cboard.git
cd cboard

# Run unit tests and lint
./gradlew testDebugUnitTest lintVitalRelease

# Build Debug & Release APKs
./gradlew assembleDebug assembleRelease
```

APKs are generated under `app/build/outputs/apk/{debug,release}/`.  
See [RELEASE.md](RELEASE.md) for the GitHub Actions auto-release setup and optional signing secrets.

---

## Links & Community

Built and maintained by **Sajid Alam** (`@thesajidalam`).

<p>
  <a href="https://github.com/thesajidalam"><img src="https://img.shields.io/badge/GitHub-thesajidalam-181717?style=flat-square&logo=github" alt="GitHub" /></a>
  <a href="https://t.me/thesajidalam"><img src="https://img.shields.io/badge/Telegram-@thesajidalam-26A5E4?style=flat-square&logo=telegram&logoColor=white" alt="Telegram Personal" /></a>
  <a href="https://t.me/coloroslab"><img src="https://img.shields.io/badge/Channel-@coloroslab-26A5E4?style=flat-square&logo=telegram&logoColor=white" alt="ColorOS Lab" /></a>
  <a href="https://t.me/colorossystemupdates"><img src="https://img.shields.io/badge/Channel-@colorossystemupdates-26A5E4?style=flat-square&logo=telegram&logoColor=white" alt="ColorOS System Updates" /></a>
  <a href="https://linkedin.com/in/thesajidalam"><img src="https://img.shields.io/badge/LinkedIn-Sajid_Alam-0A66C2?style=flat-square&logo=linkedin" alt="LinkedIn" /></a>
</p>

## License

MIT License © 2026 [Sajid Alam](LICENSE).
