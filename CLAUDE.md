# Plate Quest – notes for Claude Code

Android app (Kotlin, Jetpack Compose) for collecting licence-plate origins, with Android Auto
voice input. English name Plate Quest, German name Kennzeichenatlas (the launcher label is
translated on purpose, unlike the extensions). Application ID
`io.github.alexschmitz222.platequest`; may be changed until the first Play Store release.

## Decisions

- Licence: code under PolyForm Noncommercial 1.0.0 (`LICENSE`, SPDX `PolyForm-Noncommercial-1.0.0`),
  data, texts (`strings.xml`) and logo under CC BY-NC 4.0 (`LICENSE-DATA`, SPDX `CC-BY-NC-4.0`).
  Chosen for attribution plus non-commercial use; deliberately deviates from the GPL-2.0-or-later
  rule in the global instructions. Files derived from Pictogrammers icons keep `Apache-2.0`.
  Country packs state their sources; only sources that allow redistribution under CC BY-NC
  (public domain, CC0, CC BY, Etalab) may be used.

- Fully offline, no INTERNET permission, no analytics, no cloud backup (JSON export only).
- minSdk 29 (Android 10). Languages: system default, German, English (in-app switch).
- Country packs as JSON assets: DE, AT, CH, FR regional; NL and BE only as a country
  collection (their plates carry no region). Sources and licences are stated in each pack.
- Android Auto: voice reply through a messaging-style notification; read-only car screens
  on top. For own use via Android Auto developer settings.
- In-app icons come from Material Design Icons (Pictogrammers); the plate icon is drawn in
  that style.
- `core/` is pure Kotlin/JVM without Android imports; Android code goes in `app/`.

## Environment

JDK 21 in `~/.local/share/jdk`, Android SDK in `~/Android/Sdk`. Set `JAVA_HOME` before
`./gradlew`; `tools/build.sh` does that. The shared extension tooling (`check_conventions.py`,
the extension `build.sh`) does not apply here.

## Build notes

- AGP 9.5.3, Kotlin 2.5.0 (plugin versions are declared in the root `build.gradle.kts`),
  Compose BOM 2026.12.00. The current AndroidX libraries need `compileSdk` 37.2 (platform
  installed via `sdkmanager "platforms;android-37.2"`); `targetSdk` stays 36.
- Country packs go to `app/src/main/assets/packs/*.json` (format: `CountryPack`). None are
  shipped yet; the real code lists need a source with a suitable licence first.

