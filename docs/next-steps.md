<!-- SPDX-License-Identifier: CC-BY-SA-4.0 -->
# Next steps

State at the end of the session of 2026-12-14: release 0.3.1 is on GitHub (signed, arm64 only).

## 1. Gemini / Google Assistant on the phone

Goal: say a plate to the assistant on the phone and have it collected without opening the app (in the
car this works through the voice reply notification, see `CarVoice.kt`).

- Research first which route works reliably with Gemini on Android 10 to 16: App Actions
  (`shortcuts.xml` with a built-in intent or a custom action), a deep link into a headless entry
  point, or an assistant shortcut that starts a thin activity.
- The entry point should reuse `AtlasViewModel.enter` / `PlateParser` (core, pure Kotlin) and answer
  by voice or notification, like the car reply does.
- Decide where the switch lives (settings and the first-start screen, off by default like the car voice).

Order of preference: (1) a custom voice command "Hey Google, enter plate X Y" through App Actions, if the
assistant/Gemini still allows it for third-party apps, on the phone and in Android Auto; (2) the messaging
target below as the fallback; (3) the reply notification that exists today.

Messaging idea (also for Android Auto): offer the app as a messaging target, so that "Hey Google, send
a message to Kennzeichenatlas: MB AB" (the way "send a WhatsApp to Y" works) hands the text to the app
directly. The app is already a messaging style app in the car. Needs a sharing shortcut / conversation
contact and a handler for the send-message intent; verify that the assistant (and Gemini) offers it on the
phone and in Android Auto. Spotify-style "play X" works because media apps are a supported category; plate
collecting is not one, so there is no ready-made voice command for it.

## 2. Checks that need a real device

- TalkBack walk-through (order and announcements); the emulator has no TalkBack. The checks so far
  are in the 0.2.1 changelog: names and sizes of controls, 200 % font, contrast of the map shapes.
- The arm64-only release APK was never started (the emulator is x86_64). If it fails, take
  `ndk { abiFilters }` out of `app/build.gradle.kts`.
- The voice reply in the car (the screens were checked with the DHU).

## 3. Plan items still open

- Part B: data survey per country in `docs/europe-roadmap.md`, then 5 to 10 countries; the
  delivery question (built in or downloaded) comes after.
- Part C: `COLLECTION` goals use the pack's state names; use the translated names from
  `assets/i18n` for them. Bigger goals for 25 and 50 countries once more countries exist.
- Find suggestions: the "contains" rank also matches inside words ("Altmarkkreis" for "kre"); decide
  whether to drop it.
- `hosts_allowlist_sample` before a Play Store release; README screenshots are outdated.

## 4. Housekeeping

- Back up `~/.android/platequest-release.jks` and `keystore.properties` (password manager attachment or
  an encrypted archive on a second medium). Without the key the installed app cannot be updated.
