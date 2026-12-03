# HI-FI

Android music player (development version). Kotlin, Jetpack Compose, AndroidX Media3.
Local audio via MediaStore; playback is owned by a MediaSessionService, not a screen.
Minimum Android 8 (API 26). First version focuses on local playback, not bit-perfect output.

Build: JDK 17, Android SDK 35, Gradle 8.9. Run gradle :app:assembleDebug :app:lintDebug :app:testDebugUnitTest.
GitHub Actions publishes the first successful build of each version to Releases. Increase versionName and versionCode in gradle.properties for the next release.

The root debug.keystore is intentionally PUBLIC and for development only. Anyone can sign a matching APK; do not treat it as a production signing key or install APKs from untrusted sources. Moving to a private release key will require reinstalling or a separately planned migration.

App checks GitHub Releases manually from Settings; installation is user-initiated in the browser. No automatic APK installation.
