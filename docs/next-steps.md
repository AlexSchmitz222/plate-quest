<!-- SPDX-License-Identifier: CC-BY-SA-4.0 -->
# Next steps

State on 2027-01-01: release 0.13.1 is on GitHub (signed, arm64 only), 0.15.0 is on GitHub (with what 0.14.0 brought: spelling, questions about plates, all finds by day, plus crash reports; 0.14.0 was never released there), then 0.15.1 (import files written by hand or by an AI, `docs/import-format.md`), 0.15.2 and 0.15.3 (fixes from code and security reviews), 0.15.4 (what counts as a plate in a sentence, rebuilt: `Sentence`, `Segment`, `SpokenResolver`) 0.15.5 (fixes from its review, tests made from the packs: `PlateDataTest`), 0.15.6 (the quality packages Q1 to Q7, `docs/plan-quality.md`) and 0.16.0 (the Android Auto message by itself, the vehicle drives back to ranks reached earlier). English names of cities (Munich, Cologne, Vienna) are not known to the search. Open: a crash during the introduction on another phone with 0.14.0 could not be reproduced (read it with dist/plate-quest-0.14.0.mapping.txt). Sections 0 to 4 below are older notes; what is done is marked DONE.

## Guide and new settings (2027-01-01, not released yet)

- DONE: "How to use the app" (`HowTo.kt`) and the page "New settings" after an update (`core/Setting`), as the global rules for apps ask.
  Checked on Android 14: fresh install, updates from 0.5.0, 0.9.1 and 0.15.1, existing install, sideways, small phone, tablet size, large text, no animations.
- Not checked: TalkBack by ear (only the texts it gets), the release build (R8), a real phone.

## Android Auto message (0.16.0, 2027-01-01)

- DONE: the message comes by itself without the car app (Bluetooth connection or Android Auto's broadcast, then `CarWatchJob`), the app names
  what holds it back (`CarObstacle`), and the voice log records every step. Cause: in a real car the car app of a sideloaded APK is never
  opened, and everything hung on it. Checked: with the DHU on Android 14 (running app, silent channel, "Do Not Disturb"), and with a
  stand-in for Android Auto's connection provider and the app killed on Android 10 and 17.
- Not checked: a real car; a real Bluetooth device class; reading aloud and the spoken reply (the head unit does not read aloud without a Google
  account). After the next drive, read "Last heard": no line "car connected" means the Bluetooth way failed, a line "does not pop up" or "held
  back" names the setting, and "message shown" without "read aloud" points to Android Auto's own settings.
- Idea: an internal test track on Google Play would make the car screens work in the real car.

## 0.14.0 work (2026-12-26)

- DONE: spelling with first names and spelling variants, spelling after a keyword, "Land", questions about plates, clear button, five recent finds, "All finds by day".
- Not shipped: import of a "Kennzeichensammler" backup (`KX1` + SQLite, zlib). Its numbers can only be translated with a table taken from that app; do not add one without the developer's (TornadoRedApps) permission.
- Not checked: real speech recognition (the emulator has none; the sentences were typed and are covered by `SpellingTest`), the spoken reply in the car.

## 0.12.0 and 0.13.0 work (released 2026-12-17 and 2026-12-25)

- DONE: countries can be switched off (Settings, Collecting, "Countries to collect"; `AtlasStore.disabledCountries`, `enabled()` in `core`). Finds of a switched-off country stay stored; import keeps all packs. Checked on the emulator (update path, existing install): switch off DE and FI, start country falls back, progress shows 2 of 18. Not checked: a fresh install with the new intro line only through "repeat introduction"; the car screens and the widget with a country off (code path is the same `loadPacks()`).
- DONE: Norway and Slovakia as whole countries with their plate kinds (Wikipedia, CC BY-SA).
- DONE (2026-12-25): Poland (`build_pl.py`) and Slovenia (`build_si.py`) with regions and maps; targetSdk 37 and resource shrinking (lint `OldTargetApi` / `NotShrinkingResources` no longer ignored). Single-sourced data to remember: 23 Polish codes (AE CW ED EL FZ GS GSP JR MO PKO RP SB SD SG SH SI SJ STY SW SY WO WV YZ) are in the Wikipedia table but not in Wikidata P395; Warsaw's districts are not in the PRG, so their codes share the city's shape; Polish plate kinds taken from the article and its pictures only.
- Still open (Croatia): town codes (~30) are groups of towns; no boundary source with a clear licence (DGU open data: "Otvorena dozvola" for some layers, reuse rule unclear for derived data; GISCO LAU has a non-commercial clause). Do not ship Croatia as a whole country (stored finds would not migrate). Older note: Poland (powiat codes, ~380), Croatia (town codes, ~30), Slovenia (11 area codes) have regional plates, so they need a region list and shapes; shipping them as whole countries would break the stored finds later. Shapes: Natural Earth only has voivodeships / counties / 193 municipalities, which do not match the plate areas; Eurostat GISCO LAU municipalities would allow grouping by name or TERYT, but the "specific download provisions" of GISCO could not be read (JS page), so the licence is unverified. National sources (GUGiK PRG, DGU, GURS) were not reached. Next step: read the GISCO provisions or the national licence pages; then build with a script like `build_geo.py`. Greece, Serbia, Latvia, UK stay open as in `europe-roadmap.md`.
- Norway: the letter series are handed out by registration area (Statens vegvesen lists them per area); if regions are wanted later, finds stored as "one find" stay valid country finds, but would need a migration rule.

## Open after 0.10.0 (2026-12-17)

- DONE (0.10.1): the share picture uses the translated outline attribution (`country.outline`).
- Not checked yet (the emulator budget ran out): TalkBack itself; system settings "Bold text", "High contrast text" and "Remove animations"; the car screens in the DHU after `androidx.car.app` 1.8.0 and the `CarScreens.kt` changes; `FindRow` stacking in the light theme and other fonts; the release APK on a real arm64 device (the emulator runs the debug build only).
- Lint: `app/lint.xml` documents the remaining ignored items on purpose; targetSdk is 37 and resource shrinking is on since 2026-12-25.
- Back up `~/.android/platequest-release.jks`.

## 0. Findings from trying the 0.3.1 APK on the phone (do these first, they are small)

- DONE: Collection map: at higher zoom levels the found (active) districts cannot be tapped (tap hit-testing in
  `ZoomableMap` / `MapCanvas` does not follow the zoom and pan; check the transform used for taps).
- DONE: The picture from "Share" always says "Plate Quest" (`ShareImage.kt`): use the app name of the chosen language.
- DONE: The home country chip should always be the first one (left) in the country row.
- DONE: Slim down the first-start screen (fewer words, fewer rows; maybe country first, switches behind "More").
- PARTLY DONE: More animation and polish: confetti for milestones is in; small transitions and general attention to detail are still open.
- DONE: Collection list: the state groups can be folded away (a search shows everything). Further categories are still open.
- DONE: Break the country codes down further, e.g. NRW 5 vs NRW 8 (state body plates NRW 1 to 8 and the other states are in the DE pack).
- DONE: Logo: remove the centre circle of the left circle on the plate.

## 0b. Research notes (2026-12-14)

State body plates ("NRW 5" Innenministerium, "NRW 8" Katastrophenschutz; the user wants this level, also for the other states):
- Official source found: Runderlass NRW "Zuteilung von amtlichen Kennzeichen fuer Behoerdenfahrzeuge" (MBl. NRW. 1998 S. 1362,
  https://recht.nrw.de/mblnrw/1998-s1362-1). It only gives number ranges (8000 to 8999 disaster control, 300 to 399 and
  3000 to 3999 police, 100 to 199 upper and middle state authorities, 200 to 299 lower authorities); it does not
  name "NRW 5". A newer version may exist on recht.nrw.de (MBl. NRW. 2025 file "zuteilung-von-amtlichen-kennzeichen-fuer-behoerden").
- The assignment "4, 5, 6 Innenministerium (Polizei), 7, 8 Innenministerium (Katastrophenschutz)" was only seen on a
  commercial insurance site (verivox.de): not usable as a source for the packs. Find the official list per state
  (state ministry decrees) or the German Wikipedia article on authority plates (CC BY-SA), then add the series as
  bonus entries with a source, the way the BD plates are (`bd_wikipedia.py`).

Gemini / assistant (see section 1), what the search showed:
- Official: Android docs list built-in intents and "custom action" intents for navigation apps (Android Auto
  too) and App Actions for Cars through `shortcuts.xml` capabilities; nothing official was found for a free
  "enter plate X" command from a third-party collection app.
- Reported only by blogs / a beta: AppFunctions as the successor path for Gemini agents, Android 17 custom
  capability schemas, Android Auto 18.2 beta flags for AppFunctions. Verify in Google's current docs before building.
- Sources: https://developer.android.com/develop/devices/assistant/cars,
  https://developer.android.com/develop/devices/assistant/intents-assistant-nav-app,
  https://www.androidsage.com/2026/11/13/android-auto-18-2/

## 1. Gemini / Google Assistant on the phone

DONE (0254634 and after): the shortcut `say_plate` (res/xml/shortcuts.xml, action `...action.SAY_PLATE`) and the SEND text/plain filter. Checked on the emulator: shared text fills the field; the shortcut intent reaches the capture page, but the emulator has no speech recogniser, so the spoken part still needs a real phone. Whether Gemini opens the shortcut by name (“open Say a plate in Plate Quest”) also needs a phone. The messaging-target idea and AppFunctions stay unverified/open.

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

Research result 2026-12-14 (official pages, read on that day):
- App Actions (https://developer.android.com/develop/devices/assistant/overview): not marked deprecated, but
  custom intents (https://developer.android.com/develop/devices/assistant/custom-intents) support only the
  en-US locale (device and Assistant language must match), at most two text parameters, exact query patterns,
  Android phones only, the app must be published on Google Play and approved by Google. "Gemini" is named
  only on the cars page (and there only two built-in intents: parking, charging). No German voice command.
- AppFunctions (https://developer.android.com/ai/appfunctions): Android 16+, "experimental preview",
  library `androidx.appfunctions:appfunctions:1.0.0-rc01`, compileSdk 37+, AGP 9.1+. Functions behave "like
  on-device MCP servers"; only authorised system assistants hold `EXECUTE_APP_FUNCTIONS`. Gemini reaches them only
  through the Connected Apps Platform developer preview (apply at https://connected.google.com/console/help/?apply):
  needs a Play app in the same developer account, a Play production release, a console entry (icon, 3
  capabilities, 3 example prompts, privacy policy, terms); testers must use @gmail.com accounts; users call the
  app by typing `@Name` in Gemini. The pages mention no voice input and no sideloaded apps. Local testing without
  Gemini works with `adb shell cmd app_function` (https://developer.android.com/ai/appfunctions/add-appfunctions).
- App Actions in detail (reference pages read 2026-12-14): the built-in intents that take free text are
  `CREATE_MESSAGE` (`message.text`), `CREATE_ITEM_LIST` / `UPDATE_ITEM_LIST` ("add an item to an existing list",
  `itemList.itemListElement.name`), `GET_THING` (in-app search, `thing.name`); `OPEN_APP_FEATURE` takes only
  inline inventory. `CREATE_THING` was deprecated on 2024-02-26 together with about 50 other BIIs, web inventory
  and foreground App Actions (https://developer.android.com/develop/devices/assistant/release-notes, no entry
  since). Example queries exist only for en-US (GET_THING also pt-BR); `OPEN_APP_FEATURE` lists no locale at all
  for user invocation. No page mentions Gemini except the cars page. Static shortcuts are taken in by the
  Assistant only from a Play Console upload; voice-opening a plain launcher shortcut is not documented.
  Gemini sends messages only through Messages, WhatsApp and Phone (https://support.google.com/gemini/answer/13695044);
  sharing shortcuts / Direct Share are a share sheet feature, not used by Gemini.
  The only fitting idea is `UPDATE_ITEM_LIST` ("Hey Google, add M B to my plate list in Plate Quest"): English
  only, needs a Play upload (internal testing is enough for the test tool) and is not documented for Gemini.
- DONE: AppFunction `collectPlate(plate, country?)` (`PlateAppFunctions.kt`), checked on the `pq_test37`
  emulator (Android 17) with `adb shell cmd app_function execute-app-function`: M AB 123, Martha Berta,
  NRW 5-1234, W 12345 (AT), an unknown code and an unknown country give the right answers, the finds appear in
  the app. Android 16 (`pq_test36`) has the service but no shell command; Android 14 starts normally.
  Open: Gemini access (Connected Apps preview, needs a Play release); without a country the start country is
  used, there is no search across countries.
- Consequence: an assistant voice command for this app needs a Play release first. Until then the shortcut,
  the share target and the car reply notification are what works.

## 2. Checks that need a real device

- TalkBack walk-through (order and announcements); the emulator has no TalkBack. The checks so far
  are in the 0.2.1 changelog: names and sizes of controls, 200 % font, contrast of the map shapes.
- The arm64-only release APK was never started (the emulator is x86_64). If it fails, take
  `ndk { abiFilters }` out of `app/build.gradle.kts`.
- The voice reply in the car (the screens were checked with the DHU).

## 3. Plan items still open

- Part B: data survey per country in `docs/europe-roadmap.md`, then 5 to 10 countries; the
  delivery question (built in or downloaded) comes after.
- DONE (the goals use the same translated state names as the list): Part C: `COLLECTION` goals use the pack's state names. Bigger goals for 25 and 50 countries once more countries exist.
- DONE: Find suggestions: the "contains" rank also matches inside words ("Altmarkkreis" for "kre"); decide
  whether to drop it.
- `hosts_allowlist_sample` before a Play Store release. (README screenshots retaken on 2026-12-14.)

## 4. Housekeeping

- DONE (2026-12-17): why the voice message never came in the car. Android Auto sends
  `CAR_CONNECTION_UPDATED` as an implicit broadcast, and Android skips the manifest receiver ("skipped by policy:
  Background execution not allowed", `dumpsys activity broadcasts`), so the app never learned of the connection and
  a message posted before the drive is not offered ("Keine neuen Nachrichten während dieser Fahrt"). The receiver is
  gone; the message is posted when the car app session starts and by "Kennzeichen sagen" in the car's action strip,
  and removed when the session ends. Checked with the DHU (Android Auto 18.3): opening the app shows the message
  with Reply, the action shows it again, disconnecting removes it; the reply path was checked in the phone's
  notification shade ("Freising" collected). Still open: a real car with the sideloaded APK, and the reply spoken
  in the car.

- Back up `~/.android/platequest-release.jks`.

## 0. Findings from trying the 0.3.1 APK on the phone (do these first, they are small)

- DONE: Collection map: at higher zoom levels the found (active) districts cannot be tapped (tap hit-testing in
  `ZoomableMap` / `MapCanvas` does not follow the zoom and pan; check the transform used for taps).
- DONE: The picture from "Share" always says "Plate Quest" (`ShareImage.kt`): use the app name of the chosen language.
- DONE: The home country chip should always be the first one (left) in the country row.
- DONE: Slim down the first-start screen (fewer words, fewer rows; maybe country first, switches behind "More").
- PARTLY DONE: More animation and polish: confetti for milestones is in; small transitions and general attention to detail are still open.
- DONE: Collection list: the state groups can be folded away (a search shows everything). Further categories are still open.
- DONE: Break the country codes down further, e.g. NRW 5 vs NRW 8 (state body plates NRW 1 to 8 and the other states are in the DE pack).
- DONE: Logo: remove the centre circle of the left circle on the plate.

## 0b. Research notes (2026-12-14)

State body plates ("NRW 5" Innenministerium, "NRW 8" Katastrophenschutz; the user wants this level, also for the other states):
- Official source found: Runderlass NRW "Zuteilung von amtlichen Kennzeichen fuer Behoerdenfahrzeuge" (MBl. NRW. 1998 S. 1362,
  https://recht.nrw.de/mblnrw/1998-s1362-1). It only gives number ranges (8000 to 8999 disaster control, 300 to 399 and
  3000 to 3999 police, 100 to 199 upper and middle state authorities, 200 to 299 lower authorities); it does not
  name "NRW 5". A newer version may exist on recht.nrw.de (MBl. NRW. 2025 file "zuteilung-von-amtlichen-kennzeichen-fuer-behoerden").
- The assignment "4, 5, 6 Innenministerium (Polizei), 7, 8 Innenministerium (Katastrophenschutz)" was only seen on a
  commercial insurance site (verivox.de): not usable as a source for the packs. Find the official list per state
  (state ministry decrees) or the German Wikipedia article on authority plates (CC BY-SA), then add the series as
  bonus entries with a source, the way the BD plates are (`bd_wikipedia.py`).

Gemini / assistant (see section 1), what the search showed:
- Official: Android docs list built-in intents and "custom action" intents for navigation apps (Android Auto
  too) and App Actions for Cars through `shortcuts.xml` capabilities; nothing official was found for a free
  "enter plate X" command from a third-party collection app.
- Reported only by blogs / a beta: AppFunctions as the successor path for Gemini agents, Android 17 custom
  capability schemas, Android Auto 18.2 beta flags for AppFunctions. Verify in Google's current docs before building.
- Sources: https://developer.android.com/develop/devices/assistant/cars,
  https://developer.android.com/develop/devices/assistant/intents-assistant-nav-app,
  https://www.androidsage.com/2026/11/13/android-auto-18-2/

## 1. Gemini / Google Assistant on the phone

DONE (0254634 and after): the shortcut `say_plate` (res/xml/shortcuts.xml, action `...action.SAY_PLATE`) and the SEND text/plain filter. Checked on the emulator: shared text fills the field; the shortcut intent reaches the capture page, but the emulator has no speech recogniser, so the spoken part still needs a real phone. Whether Gemini opens the shortcut by name (“open Say a plate in Plate Quest”) also needs a phone. The messaging-target idea and AppFunctions stay unverified/open.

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

Research result 2026-12-14 (official pages, read on that day):
- App Actions (https://developer.android.com/develop/devices/assistant/overview): not marked deprecated, but
  custom intents (https://developer.android.com/develop/devices/assistant/custom-intents) support only the
  en-US locale (device and Assistant language must match), at most two text parameters, exact query patterns,
  Android phones only, the app must be published on Google Play and approved by Google. "Gemini" is named
  only on the cars page (and there only two built-in intents: parking, charging). No German voice command.
- AppFunctions (https://developer.android.com/ai/appfunctions): Android 16+, "experimental preview",
  library `androidx.appfunctions:appfunctions:1.0.0-rc01`, compileSdk 37+, AGP 9.1+. Functions behave "like
  on-device MCP servers"; only authorised system assistants hold `EXECUTE_APP_FUNCTIONS`. Gemini reaches them only
  through the Connected Apps Platform developer preview (apply at https://connected.google.com/console/help/?apply):
  needs a Play app in the same developer account, a Play production release, a console entry (icon, 3
  capabilities, 3 example prompts, privacy policy, terms); testers must use @gmail.com accounts; users call the
  app by typing `@Name` in Gemini. The pages mention no voice input and no sideloaded apps. Local testing without
  Gemini works with `adb shell cmd app_function` (https://developer.android.com/ai/appfunctions/add-appfunctions).
- App Actions in detail (reference pages read 2026-12-14): the built-in intents that take free text are
  `CREATE_MESSAGE` (`message.text`), `CREATE_ITEM_LIST` / `UPDATE_ITEM_LIST` ("add an item to an existing list",
  `itemList.itemListElement.name`), `GET_THING` (in-app search, `thing.name`); `OPEN_APP_FEATURE` takes only
  inline inventory. `CREATE_THING` was deprecated on 2024-02-26 together with about 50 other BIIs, web inventory
  and foreground App Actions (https://developer.android.com/develop/devices/assistant/release-notes, no entry
  since). Example queries exist only for en-US (GET_THING also pt-BR); `OPEN_APP_FEATURE` lists no locale at all
  for user invocation. No page mentions Gemini except the cars page. Static shortcuts are taken in by the
  Assistant only from a Play Console upload; voice-opening a plain launcher shortcut is not documented.
  Gemini sends messages only through Messages, WhatsApp and Phone (https://support.google.com/gemini/answer/13695044);
  sharing shortcuts / Direct Share are a share sheet feature, not used by Gemini.
  The only fitting idea is `UPDATE_ITEM_LIST` ("Hey Google, add M B to my plate list in Plate Quest"): English
  only, needs a Play upload (internal testing is enough for the test tool) and is not documented for Gemini.
- DONE: AppFunction `collectPlate(plate, country?)` (`PlateAppFunctions.kt`), checked on the `pq_test37`
  emulator (Android 17) with `adb shell cmd app_function execute-app-function`: M AB 123, Martha Berta,
  NRW 5-1234, W 12345 (AT), an unknown code and an unknown country give the right answers, the finds appear in
  the app. Android 16 (`pq_test36`) has the service but no shell command; Android 14 starts normally.
  Open: Gemini access (Connected Apps preview, needs a Play release); without a country the start country is
  used, there is no search across countries.
- Consequence: an assistant voice command for this app needs a Play release first. Until then the shortcut,
  the share target and the car reply notification are what works.

## 2. Checks that need a real device

- TalkBack walk-through (order and announcements); the emulator has no TalkBack. The checks so far
  are in the 0.2.1 changelog: names and sizes of controls, 200 % font, contrast of the map shapes.
- The arm64-only release APK was never started (the emulator is x86_64). If it fails, take
  `ndk { abiFilters }` out of `app/build.gradle.kts`.
- The voice reply in the car (the screens were checked with the DHU).

## 3. Plan items still open

- Part B: data survey per country in `docs/europe-roadmap.md`, then 5 to 10 countries; the
  delivery question (built in or downloaded) comes after.
- DONE (the goals use the same translated state names as the list): Part C: `COLLECTION` goals use the pack's state names. Bigger goals for 25 and 50 countries once more countries exist.
- DONE: Find suggestions: the "contains" rank also matches inside words ("Altmarkkreis" for "kre"); decide
  whether to drop it.
- `hosts_allowlist_sample` before a Play Store release. (README screenshots retaken on 2026-12-14.)

## 4. Housekeeping

- Check in a real car (or with a working head unit session) that the Android Auto voice message appears on
  connecting and goes away on leaving (`CarConnectionReceiver`, 0.5.0). The emulator's head unit connected over
  adb but Android Auto never started a session, so `CarConnectionState` stayed 0 and the broadcast never came.
  The quick settings tile and the button in the settings are the manual routes meanwhile.
- First real car test (2026-12-14, 0.5.2, sideloaded APK): Android Auto lists "Kennzeichenatlas" and offers
  "verfügbar, Zum Öffnen tippen" in the notification centre; opening the app shows the messaging screen with
  "Keine neuen Nachrichten während dieser Fahrt" and nothing to tap, so no voice message arrived. The car app
  screens did not work either. Open questions: (1) does "Show the message now" pressed while connected post a
  message with a reply button (then only the automatic route is broken; the docs say Android Auto only shows
  messages received during the session, so a delayed post after connecting may be needed), (2) is the car app
  refused because the APK is not from Play (community reports say "Unknown sources" does not cover Car App
  Library apps). If (1) fails, take a logcat from the phone while connected.

- Back up `~/.android/platequest-release.jks` and `keystore.properties` (password manager attachment or
  an encrypted archive on a second medium). Without the key the installed app cannot be updated.
