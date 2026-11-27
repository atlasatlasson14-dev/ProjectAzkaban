# Project Azkaban — Quest Android Client

This is a native Kotlin/Jetpack Compose Android project intended for Meta Quest 3 / 3S (Android-based Quest OS).

## Important status

This repository is a **native client foundation**, not a finished production service. The UI, first-launch terms acceptance, navigation, catalogue presentation, mod request screen, and document picker are implemented. The catalogue/download pipeline, secure administrator authentication/upload, and AI/game-specific mod generation require the backend contract below. Do not advertise those unfinished integrations as working features.

## Build

Open this folder in Android Studio (or import it into a compatible Gradle environment), install Android SDK 35 and JDK 17, then build:

```bash
./gradlew assembleDebug
```

Install the resulting APK on a Quest for compatibility testing. Quest OS may require enabling installation from unknown sources for the app that launches the package installer.

## APK installation design

The production implementation should download APKs into app-private storage, expose them through AndroidX `FileProvider`, and launch Android's package installer with `ACTION_VIEW`, MIME type `application/vnd.android.package-archive`, and temporary read permission. The app must first check `PackageManager.canRequestPackageInstalls()` and, if needed, direct the user to `Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES`. Android/Quest OS controls the final confirmation and installation. Never attempt silent installation.

## Backend needed

Configure a real HTTPS API and authentication before release. Suggested endpoints:

- `GET /v1/catalog` — list admin-published APKs and metadata.
- `GET /v1/catalog/{id}/download` — authenticated or public download stream.
- `POST /v1/admin/apks` — authenticated multipart APK upload.
- `DELETE /v1/admin/apks/{id}` — authenticated removal.
- `POST /v1/mods/generate` — AI mod request; returns a generated artifact only for supported, authorized local game adapters.
- `GET /v1/mods` — list approved mod packages.

Admin credentials and AI provider keys must live on the server, never in the APK. Validate APK MIME type, size, hash, malware scan status, and uploaded file metadata server-side. Use HTTPS.

## AI mod limitations

There is no universal safe way to modify arbitrary games. Each supported title needs a documented adapter and compatible mod format. Only support authorized local/offline changes; do not bypass anti-cheat, tamper with protected online services, or redistribute game assets without permission.

## Terms and privacy

The first-launch terms are a starter notice, not legal advice. Before a public release, add a privacy policy, data-retention details, moderation/contact process, and jurisdiction-appropriate legal review. A disclaimer cannot eliminate legal responsibility for the operator.

## Quest notes

Quest supports Android apps, but not every Android app works correctly in VR. Test controller navigation, focus, package installer handoff, file access, display scaling, and suspend/resume on the actual Quest 3/3S.
