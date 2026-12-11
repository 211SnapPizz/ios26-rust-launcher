# Prism Launcher

Prism Launcher is an Android home-screen launcher with an iOS-inspired Liquid Glass interface. The Android UI is built with Kotlin and Jetpack Compose; Rust handles app sorting, home-screen page layout, and App Library categorization.

## Current MVP

- Android home-screen role (`HOME` intent filter)
- Installed-app discovery and app launching
- Four-app dock and 4-column home-screen pages
- Rust-powered app sorting and App Library categories
- Lightweight icon cache (96 px source bitmaps)
- Three visual theme modes and a lightweight glass treatment
- Search overlay and Control Center prototype

## Build

The Rust JNI library must be built for Android before Gradle packages the app. The included GitHub Actions workflow builds an ARM64 debug APK and uploads it as the `prism-launcher-debug-arm64` workflow artifact.

To build locally, install JDK 17, Android SDK/NDK, Rust, and `cargo-ndk`, then run:

```bash
cargo ndk -t arm64-v8a -o app/src/main/jniLibs build --release \
  --manifest-path app/src/main/rust_core/Cargo.toml
gradle assembleDebug
```

The APK is generated at `app/build/outputs/apk/debug/app-debug.apk`.

## Notes

- Minimum Android version: Android 8.0 (API 26).
- The first build targets ARM64 (`arm64-v8a`) to keep the initial APK focused on modern 64-bit Android devices.
- Weather is currently a visual placeholder; it does not claim to display live weather.
- Some Control Center controls open Android settings or are UI prototypes. They do not replace privileged system controls.
- `QUERY_ALL_PACKAGES` is required for the launcher's core feature of showing installed apps. Distribution through Google Play is subject to its package-visibility policy.
