<div align="center">

<h1>CBoard</h1>
<p><strong>ColorOS Keyboard · Offline-First Android Input Method</strong></p>
<p>A refined Android keyboard blending ColorOS 17 Luminous Glass surfaces, clean iOS-inspired key geometry, and Gboard-grade typing productivity — with zero internet permission.</p>

<p>
  <a href="https://github.com/thesajidalam/cboard/actions/workflows/build-release.yml"><img src="https://github.com/thesajidalam/cboard/actions/workflows/build-release.yml/badge.svg" alt="Build & Release" /></a>
  <a href="https://github.com/thesajidalam/cboard/releases/latest"><img src="https://img.shields.io/github/v/release/thesajidalam/cboard?label=Release&color=6CA8FF" alt="Latest Release" /></a>
  <img src="https://img.shields.io/badge/Android-7.0%2B%20(API%2024--35)-10B981" alt="Android 7.0+" />
  <img src="https://img.shields.io/badge/Internet%20Permission-None-0EA5E9" alt="No Internet Permission" />
  <a href="LICENSE"><img src="https://img.shields.io/badge/License-MIT-8B5CF6" alt="MIT License" /></a>
</p>

<p>
  <a href="https://github.com/thesajidalam/cboard/releases/latest"><strong>Download Latest APK</strong></a> ·
  <a href="CHANGELOG.md">Changelog</a> ·
  <a href="https://t.me/coloroslab">ColorOS Lab</a> ·
  <a href="https://t.me/colorossystemupdates">ColorOS System Updates</a> ·
  <a href="https://t.me/thesajidalam">Contact</a>
</p>

</div>

---

## What's New in v1.1.0

See [CHANGELOG.md](CHANGELOG.md) for full details.
- Complete **Liquid Glass** redesign with custom 24x24dp vector iconography (zero emoji UI placeholders).
- **7 themes** including the live **Custom Theme Studio** (background, key, text, accent, transparency, corner radius, lighting intensity).
- Native 4-tab companion app (**Home**, **Themes**, **Clipboard**, **Settings**) with real system IME status verification and embedded keyboard preview.
- Multi-touch pointer tracking, cached shaders for smooth mid-range performance, landscape & tablet responsive geometry.
- **Quick Snippets**, **Personal Dictionary** editor, **Emoji Favorites & Suggestions**, and persistent **Calculator History**.
- Stability fixes: `directBootAware="false"` crash fix, safe popup lifecycle cleanup, dedicated clipboard edit flow, and batched `InputConnection` edits.

---

## Themes

| Theme | Style |
|---|---|
| **ColorOS 17 Luminous Glass** | Liquid blue-violet glass with specular top rims & ambient refraction |
| **iOS Minimal** | Clean light surfaces and crisp minimal typography |
| **Midnight AMOLED** | True black `#000000` background with balanced dark keycaps |
| **Ocean Glass** | Deep cerulean & cyan translucent surfaces |
| **Frosted Glass** | Neutral slate frosted aesthetic |
| **Minimal Light** | High-contrast daylight clarity |
| **Custom Theme** | Full color, transparency, corner radius & lighting editor |

---

## Core Features

### Typing & Languages
- **Layouts**: QWERTY, AZERTY, QWERTZ, optional number row, Symbols 1/2, Numpad.
- **Controls**: Multi-touch key registration, shift/caps lock, adaptive Enter icons (`Search`, `Send`, `Next`, `Go`, `Done`, `Return`), spacebar cursor trackpad, swipe-left backspace word deletion, long-press accent/symbol popups, glide typing trail.
- **Intelligence (Offline)**: English + Hinglish suggestions, next-word predictions, edit-distance-1 autocorrect, personal dictionary, emoji suggestions, snippet shortcut chips.
- **Comfort**: One-handed mode (left/right/off), adjustable height (`80–130%`), key text scaling (`85–125%`), haptic duration, sound feedback, long-press delay (`220–520ms`).

### Unlimited Clipboard Manager
- Local SQLite storage with no artificial item limit.
- Optional **Android Keystore AES-256-GCM** encryption at rest.
- Pin, edit (dedicated Studio editor), search, copy, delete, and **Recent / Frequent** sorting.
- Configurable automatic retention: **Never auto-delete** or **1–7 days** (pinned items protected by default).
- Manual selective cleanup (`1d–7d`) and confirmed **Clear All**.
- Respects Android password fields and Android 13+ `EXTRA_IS_SENSITIVE` flags.

### Built-in Safe Calculator
- Pure recursive-descent mathematical expression parser (no `eval()` or scripting engine).
- Supports `+`, `-`, `×`, `÷`, `%`, `^`, `√`, `( )`, `π`, `e`, memory (`MC`, `MR`, `M+`).
- Persistent calculation history stored locally.
- Inline live `= result` chip when typing math directly in any app.

### Offline Core vs External Features
- **100% Offline Core**: Typing, themes, suggestions, dictionary, snippets, clipboard, calculator, emoji & kaomoji.
- **External Browser Handoff**: GIF search and Translation intentionally do **not** grant `INTERNET` permission to the keyboard; tapping them clearly offers to open your browser instead.

---

## Privacy & Security

See [SECURITY.md](SECURITY.md).
- No `android.permission.INTERNET`.
- Only `android.permission.VIBRATE` is requested.
- `android:allowBackup="false"` with explicit cloud-backup exclusions.
- No analytics, ads, tracking, or remote clipboard sync.

---

## Build from Source

Requires **JDK 17+** (JDK 21 recommended) and **Android SDK (API 35)**.

```bash
git clone https://github.com/thesajidalam/cboard.git
cd cboard
./gradlew testDebugUnitTest assembleDebug assembleRelease
```

Release process and optional GitHub Actions signing secrets are documented in [RELEASE.md](RELEASE.md).

---

## Developer & Community

- **Designed & Developed by**: Sajid Alam ([@thesajidalam](https://github.com/thesajidalam))
- **GitHub**: [github.com/thesajidalam](https://github.com/thesajidalam)
- **Telegram (Personal)**: [t.me/thesajidalam](https://t.me/thesajidalam)
- **Telegram (ColorOS Lab)**: [t.me/coloroslab](https://t.me/coloroslab)
- **Telegram (ColorOS System Updates)**: [t.me/colorossystemupdates](https://t.me/colorossystemupdates)
- **LinkedIn**: [linkedin.com/in/thesajidalam](https://linkedin.com/in/thesajidalam)

## License

Released under the [MIT License](LICENSE).
