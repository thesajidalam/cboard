# Release Process

## Automated GitHub Actions Pipeline
Workflow: `.github/workflows/build-release.yml`

1. **On every push to `main`/`master` and pull request**:
   - Sets up JDK 21 and Gradle.
   - Runs `./gradlew testDebugUnitTest`.
   - Builds `app-debug.apk` and R8-optimized `app-release.apk`.
   - Generates `SHA256SUMS.txt`.
   - Uploads APKs and logs as workflow artifacts (`retention-days: 30`).
2. **On version tags (`v*`) and published GitHub Releases**:
   - Runs tests, builds signed (when secrets exist) or debug-signed release APK, and attaches `CBoard-release.apk`, `CBoard-debug.apk`, and `SHA256SUMS.txt` directly to the release.
3. **On push to `main`/`master`**:
   - Updates the rolling `latest` pre-release/release after tests and builds pass.

## Creating a Versioned Release (Example: v1.1.0)
1. Confirm `versionCode` and `versionName` in `app/build.gradle.kts` match the tag.
2. Update `CHANGELOG.md`.
3. Commit and push to `main` after verifying tests and APK installation.
4. Tag and push:
   ```bash
   git tag -a v1.1.0 -m "CBoard v1.1.0"
   git push origin v1.1.0
   ```

## Optional Signing Secrets
Configure these under **GitHub Repository Settings → Secrets and variables → Actions**:
- `KEYSTORE_BASE64`
- `KEYSTORE_PASSWORD`
- `KEY_ALIAS`
- `KEY_PASSWORD`

Never commit keystores, passwords, or personal access tokens into the repository.
