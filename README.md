# Swim Timer (Kotlin / Jetpack Compose)

Native Android app. Source: `app/src/main/java/com/junilu/swimtimer/`.

## Build the APK
**Android Studio:** File > Open this folder, wait for Gradle sync, then Build > Build APK(s).
Output: `app/build/outputs/apk/debug/app-debug.apk`

**GitHub Actions:** push to a repo on `main`, run "Build APK" in the Actions tab,
download the `swim-timer-apk` artifact.

## Install
Copy the APK to your phone, open it, and allow installs from unknown sources.

## Toolchain
- Android Gradle Plugin 9.5.3 (needs Gradle 9.6.0+, JDK 17+, SDK Build Tools 36.0.0)
- Kotlin is built into AGP 9, so there is no `kotlin-android` plugin. Compose uses
  the `org.jetbrains.kotlin.plugin.compose` plugin, kept at 2.2.10 to match AGP's bundled Kotlin.
- Android Studio: use a version that supports AGP 9.5 (see the AGP release notes).
- Command line: run `gradle wrapper --gradle-version 9.6.0` once, then `./gradlew assembleDebug`.
