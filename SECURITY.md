# Security Policy

## Privacy & Security Guarantees

1. **Zero Network Access**: CBoard does not declare `android.permission.INTERNET` in `AndroidManifest.xml`.
2. **No Cloud Backups**: `android:allowBackup="false"` with explicit exclusions in `backup_rules.xml` and `data_extraction_rules.xml`.
3. **Encrypted Clipboard at Rest**: Optional hardware-backed Android Keystore `AES/GCM/NoPadding` (256-bit) encryption.
4. **Sensitive Field Protection**: Clipboard capture and word learning automatically pause inside password, PIN, OTP, and Incognito contexts.
5. **Android 13+ Sensitive Clips**: Entries marked `EXTRA_IS_SENSITIVE` are ignored.
6. **Safe Calculator**: Uses a pure recursive-descent parser with no `eval`, Rhino, WebView, or dynamic code execution.
7. **Clean Release Builds**: R8/ProGuard strips verbose debug logs in release APKs.

## Reporting a Vulnerability

Please reach out directly to **@thesajidalam**:
- GitHub: https://github.com/thesajidalam/cboard/issues
- Telegram: https://t.me/thesajidalam
- Community: https://t.me/coloroslab
