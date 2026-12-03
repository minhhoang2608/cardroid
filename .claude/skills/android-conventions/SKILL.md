---
name: android-conventions
description: How the Cardroid Android app is built and organised – plain SDK build without Gradle, Java, minSdk 30 (Android 11+, tested on 16), the app process vs the shell-user reader, DataProvider, hidden APIs by reflection, the car slot on Android Auto's Dashboard display, Vietnamese UI built in code. Load for any change under app/.
---

# Android conventions

## Build

- `bash app/build.sh` builds `cardroid.apk` with the SDK tools directly (aapt2, javac `--release 11`, d8, apksigner). No Gradle, no Kotlin, no AndroidX beyond `annotation`.
- Libraries come from Maven Central (Shizuku) and Google Maven (AndroidX) through `app/libs.sh`, each pinned by version **and SHA-256** (Shizuku API 13.1.5 today). Adding one is an `area:infra` decision with its licence in `app/assets/licenses`.
- Environment: `ANDROID_HOME`, `JAVA_HOME`, `BUILD_DIR`, `LIBS_DIR`, `KEYS`. CI builds with a throwaway debug key. Release signing (`cardroid-release.p12`) is done by a human only; agents never touch keys.
- `minSdkVersion` 30, `targetSdkVersion` 36. Calls newer than Android 11 are guarded with `Build.VERSION.SDK_INT` or made by reflection. Hidden APIs (capture, virtual displays, layers) are called by reflection with one path per Android version; only Android 16 is tested on a real phone, so a missing path must fail safe ("no signal"), never crash.
- Version: `versionCode` / `versionName` in `app/AndroidManifest.xml`; bumped by a human at release time, not in feature PRs.

## Processes

| Process              | Classes                                                                                               |
| -------------------- | ----------------------------------------------------------------------------------------------------- |
| app (`vn.cardroid`)  | activities, `Hub`, `AlertService`, `LiveAlert`, `Board`, `DataProvider`, receivers, `CarEntryService` |
| `:watch`             | `WatchService` (replaces the card with "signal lost" when the app process dies)                       |
| shell user (Shizuku) | `ReaderService`, `Live`, `Screen`, `SlotLayer`, `Reader`                                              |

- The shell side calls `DataProvider` with each reading and gets back what to do. Only the shell user holds `DUMP`, which is how the provider knows the caller is the reader. Do not add other ways in.
- The shell side keeps working when the app process is gone and recovers Vietmap and the backdrop itself. Keep every loop resilient: catch, log, retry later.
- `SlotLayer` puts the picture from `SlotArt` over the weather card of Android Auto's "Dashboard" virtual display. The layer dies with the process, which is the intended cleanup.

## UI

- No XML layouts: screens are built in code with `Ui` (colours, type and rows from the "Màn hình Cardroid" design; Barlow and Be Vietnam Pro in `app/res/font`).
- All text is Vietnamese, exactly as in `docs/plan.md` and `docs/design/`.
- `SlotArt` sizes everything as fractions of the slot height so it fits any car; long words shrink. Colours: limit sign white with red ring, the whole slot red when over the limit, cameras coloured by distance, the blue "AI" mark on AI cameras.
- The dim screen (`BlackActivity`) must keep its exact backdrop colour: the reader uses it to know nothing private is on screen. Everything visible stays below the captured area.
- Debug-only hooks (`MainActivity` `--es do …`, the fake board in `TestActivity`) are ignored by release builds.

## Style

- Java 11 language level everywhere (`--release 11`), compiled with JDK 17. 4-space indent, `final` classes, small static helpers, comments that explain why (a Vietmap or Android Auto quirk), in the style of the file.
- No new permission, exported component or service without the ticket asking for it.
