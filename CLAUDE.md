# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

LahLah Passport Photo (Android) makes passport photos on the device: capture or pick a photo, check it against official rules, crop it to a country's size at 300 DPI, and lay it out on a 4x6 inch print sheet. Kotlin 2.0, Jetpack Compose, Material 3, CameraX and Google ML Kit (selfie segmentation and face detection, models bundled). No backend and no INTERNET permission. Its iOS twin is `../../iOS/lahlahpassportphotoapp`. The app was Tertiary Passport Photo until 1.2.0.

## Identity (never change)

- applicationId `com.tertiaryinfotech.passportphotoapp`. Keeping it lets installed copies update in place.
- namespace and Kotlin package `com.tertiaryinfotech.passportphoto` (differs from the applicationId). `rootProject.name` is `PassportPhoto`.
- Published on the corporate Google Play account only.
- Always write "LahLah Passport Photo" (two capital Ls).

## Commands

```bash
export JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home"
export ANDROID_HOME="$HOME/Library/Android/sdk"
./gradlew :app:assembleDebug
./gradlew :app:testDebugUnitTest
./gradlew :app:testDebugUnitTest --tests "com.tertiaryinfotech.passportphoto.PhotoEditsTest.zoomAndMove"
./gradlew :app:connectedDebugAndroidTest      # needs an emulator or device
./gradlew :app:connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=com.tertiaryinfotech.passportphoto.WalkthroughTest
./gradlew :app:lintDebug
./gradlew :app:bundleRelease                  # needs keystore.properties
python3 scripts/play_release.py --track production --dry-run   # then without --dry-run
python3 scripts/play_release.py --status
```

- `app/src/test` has one JVM test class, `PhotoEditsTest` (crop maths, filters, library). `app/src/androidTest` has `WalkthroughTest` (every tab) and `StoreScreenshots` (store captures).
- `play_release.py` flags: `--track`, `--aab`, `--dry-run`, `--status`, `--skip-listing`, `--skip-bundle`, `--release-status` (`draft` for a never-published app). It uses `~/.config/tertiary/play-publisher.json` (override with `SUPPLY_JSON_KEY`) and uploads `store/listing.json` plus `store/assets/` (`icon-512.png`, `feature-1024x500.png`, `screenshots/`). It stops if an image folder is empty, because uploading nothing would strip the live listing.

## Architecture

All logic sits flat in the root package; `ui/` holds only Compose screens.

- `MainActivity` is the single activity. It owns `AppModel` (an `AndroidViewModel` in `PhotoSession.kt`), which holds `AppSettings` (SharedPreferences: theme, default country, keep photos), the `PhotoLibrary` and the current `PhotoSession` (one photo being made or edited). `ui/RootScreen` is a bottom bar with Create, Photo, Feedback and Settings.
- Pipeline in `PassportPhotoProcessor`: ML Kit selfie segmentation, composite over white, then a face-aware crop (head size and eye line from face landmarks) to the `PhotoSpec` for the chosen country. For countries that reject edited photos, and whenever background replacement is off, segmentation and compositing are skipped and the photo is only cropped and resized.
- `PhotoSpec.kt` is the per-country table: size, edit policy and background rule. Singapore is the default.
- `PhotoEdits` (crop, straighten, filter values) is applied without changing the original, so edits can be changed or undone. Filters change the person only, so a replaced background stays white.
- `PhotoCheck` builds the result checklist; `LiveFaceCoach` runs fast-mode face detection on CameraX preview frames; `PrintSheet` renders the 4x6 sheet; `ImageIO` decodes, saves at 300 DPI (stamped in EXIF) and shares through the FileProvider.
- Config: no BuildConfig fields beyond the version and nothing read from `local.properties`. Release signing reads the gitignored `keystore.properties` at the repo root (keys `RELEASE_STORE_FILE`, `RELEASE_STORE_PASSWORD`, `RELEASE_KEY_ALIAS`, `RELEASE_KEY_PASSWORD`).

## Gotchas

- `PhotoLibrary` lives under `noBackupFilesDir/photos` on purpose: the app promises photos never leave the device, so its root must stay a folder Android does not back up.
- The release build is not minified (`isMinifyEnabled = false`).
- Tests and store screenshots use `drawnPortrait()` (`androidTest/DrawnPortrait.kt`), never a real person's photo.
- Store screenshots: run `StoreScreenshots` on a 1080x2400 emulator. It writes `store-*.png` to the app's external files dir; pull them, then `python3 store/assets/_gen/render_screenshots.py <folder>` frames them into `store/assets/screenshots/` (needs Pillow and Playwright with Chromium).
- The emulator camera is simulated. Use "Choose from Library" there.
- `androidTest` pins `espresso-core` 3.7.0 because the Espresso that Compose brings crashes on Android 16.
- Launcher and Play icons are drawn by `scripts/icon/make_icon.swift` in the iOS repo. Edit that script, not the PNGs.
- Release notes are the bullets of the top `CHANGELOG.md` entry up to any `### Play submission` heading, cut at 495 characters.
- `store-assets/` is the older listing material (1.0 era). The release script reads `store/`, not `store-assets/`.
- `.claude/skills/` in this repo is tracked in git (project copies of the Android release and design skills).
