# Changelog

All notable changes to **CBoard** are documented in this file.

## [1.1.0] - 2026-12-22

### Complete Redesign & Liquid Glass UI
- Re-engineered the entire keyboard and companion app with a cohesive **ColorOS 17 Luminous Glass** design language.
- Replaced all emoji toolbar placeholders with a custom 24x24dp vector icon set (`ic_*.xml`) across the keyboard toolbar, modifier keys, action keys, clipboard controls, bottom navigation, and settings screens.
- Refined adaptive launcher icon with minimalist frosted-glass geometry.
- Upgraded `ColorOsKeyboardView` with multi-layer liquid-glass rendering: ambient top/bottom light lenses, specular top-edge rims, subtle 3D bottom bevels, soft depth shadows, and animated press/release transitions.
- Rebuilt `MainActivity` into a native 4-tab application (**Home**, **Themes**, **Clipboard**, **Settings**) with live Android `InputMethodManager` / `Settings.Secure` status detection and an embedded real `ColorOsKeyboardView` preview.

### 7 Themes & Custom Theme Studio
- Added 7 complete themes with live thumbnails:
  - **ColorOS 17 Luminous Glass** (signature blue-violet liquid glass)
  - **iOS Minimal**
  - **Midnight AMOLED**
  - **Ocean Glass**
  - **Frosted Glass**
  - **Minimal Light**
  - **Custom Theme**
- Added dedicated `ThemeEditorActivity` with live keyboard preview and controls for background color, key surface color, text color, accent color, transparency (`35–100%`), corner radius (`3–14dp`), and lighting intensity (`0–100%`).

### Keyboard & Productivity Improvements
- Added true multi-touch pointer tracking (`ACTION_POINTER_DOWN` / `ACTION_POINTER_UP`) to eliminate dropped keystrokes during rapid two-thumb typing.
- Cached backdrop and ambient shaders to remove per-frame `LinearGradient` allocations and reduce GC churn on mid-range devices.
- Added responsive landscape and tablet keycap geometry (max width centering on wide screens).
- Added floating vector toolbar with overflow **Tools** menu (One-Handed mode, Text Edit Pad, Snippets, Incognito, Language switcher, Date & Time).
- Added offline emoji keyword search & word-to-emoji suggestion chips, plus long-press Emoji Favorites.
- Added **Quick Snippets & Custom Shortcuts** (SQLite-backed) with inline suggestion expansion.
- Added **Personal Dictionary** management screen synced live with `WordEngine`, plus edit-distance-1 autocorrect on space.
- Added honest offline-first notices and optional external browser handoff for GIF search and Translation (zero `INTERNET` permission added).

### Clipboard & Calculator Enhancements
- Upgraded SQLite schema to **v2** adding clip usage frequency tracking (`Recent` / `Frequent` sort), `snippets`, `calc_history`, and `user_dictionary` tables.
- Added **Never auto-delete** option alongside `1d–7d` automatic retention.
- Added confirmed **Clear All** action and local storage size readout in Clipboard Studio.
- Added persistent **Calculator History** drawer inside the keyboard calculator and Settings.

### Stability & Bug Fixes
- **Fixed locked-boot crash risk**: changed `CBoardService` from `android:directBootAware="true"` to `false` so credential-encrypted preferences/SQLite are never accessed before unlock.
- **Fixed IME self-edit focus bug**: editing a clipboard item from the keyboard drawer now launches `ClipboardActivity` with `EXTRA_EDIT_CLIP_ID` instead of embedding an `EditText` inside the IME window.
- **Fixed popup leaks on rotation/hide**: dismissed key preview and long-press popups cleanly in `onWindowHidden`, `onFinishInputView`, `onConfigurationChanged`, and `onDetachedFromWindow`.
- Wrapped multi-step `InputConnection` edits in `beginBatchEdit()` / `endBatchEdit()`.
- Replaced deprecated `scaledDensity` and handled API 35 system bar appearance cleanly via `WindowInsetsControllerCompat`.

## [1.0.0] - 2026-12-22
- Initial release of CBoard with offline QWERTY/AZERTY/QWERTZ keyboard, built-in safe calculator, unlimited encrypted clipboard with edit and `1–7` day selective cleanup, and automated GitHub Releases workflow.
