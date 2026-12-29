<!-- SPDX-License-Identifier: CC-BY-SA-4.0 -->
# Plan: quality packages after 0.15.5

Written on 2026-12-29 from a measured comparison of Plate Quest 0.15.5 (`4293e24`) and Path Quest. For the Claude sessions that
work in this repository. The owner accepts the packages from a separate control session, which measures again with its own tools.

## How to work

- One package per session, in the order of the table. Start with "Work on package Q1 of `docs/plan-quality.md`".
- Read only `CLAUDE.md`, this section, "Decisions" and the section of your package, plus the files it names.
- A package decides everything it needs. If something is wrong or missing, write it under "Report" and ask; do not guess.
- A package that waits for a decision does not start before the owner has filled in the column "Decided".
- Before you change anything, reproduce the finding. If it cannot be reproduced, say so and stop.
- At the end: `tools/build.sh test` green, texts in both languages, `CHANGELOG.md` (Unreleased), `CLAUDE.md` where a rule changed,
  checked on the emulator with a fresh install, an update and an existing install. Then fill in the row of the table and "Report":
  what was run, with numbers, and what was **not** checked. Set the status to `ready`. Only the control session sets `accepted`.
- Do not commit, tag, push or release unless the owner asks. Never overwrite a file in `dist/`.
- `../path-quest` may be read as a model, never changed.

| Package | Content | Model, effort | Waits for | Status |
|---|---|---|---|---|
| Q1 | Moving to a new device, privacy, stored finds | Opus, high | – (D1 decided) | accepted |
| Q2 | First start: the right country | Sonnet, medium | – | accepted |
| Q3 | Understanding more sentences | Opus, high | – (D2 decided) | accepted |
| Q4 | Controls, colours, numbers | Sonnet, medium | – | accepted |
| Q5 | Faster start | Opus, high | – | accepted |
| Q6 | Build script and age of the data | Sonnet, medium | – (D3 decided) | accepted |
| Q7 | Distribution | Opus, xhigh | – (D4 decided: part 1 only) | accepted |

Status: `open`, `in work`, `ready`, `accepted`, `sent back` (then the reason stands under "Report").

## Decisions (owner)

| | Question | Recommendation | Decided |
|---|---|---|---|
| D1 | "Skip" in the introduction leaves the update check on; the second start asks GitHub although nobody saw the choice. What should Skip mean? | Off until it is switched on in the settings. Who goes through the introduction keeps "on by default". | As recommended (2026-12-29) |
| D2 | "Italien" typed or said alone: count the country? | Yes, for countries without regions (IT, NL, BE, ...). A country with regions is only selected. | As recommended (2026-12-29) |
| D3 | Finished APKs belong in `releases/` (committed) by the global rules, here they lie in `dist/` (ignored). | Keep `dist/`: an APK has 18 MB and GitHub's releases hold every version. Write the exception into `CLAUDE.md`. | As recommended (2026-12-29) |
| D4 | Only GitHub, or Google Play too? | GitHub only for now, but register the app with Google (Q7, part 1). | As recommended (2026-12-29): part 1 only; parts 2 and 3 rest |
| D5 | Do the finds move along to a new device? | Yes with Android's direct transfer, no cloud. | Yes (owner, 2026-12-29) |

## Q1: moving to a new device, privacy, stored finds

Read: `app/src/main/res/xml/data_extraction_rules.xml`, `app/lint.xml`, `PlateQuestApplication.kt`, `AtlasStore.kt`, `PlateEntry.kt`,
`AtlasViewModel.kt` (every `store.update`, `exportTo`, `importFrom`, `finishOnboarding`, `init`), `core/AtlasFile.kt`, `core/Json.kt`;
as models in Path Quest `data_extraction_rules.xml`, `BackupPage.kt`, `core/StorageProblem.kt`, `core/Json.kt` (`MAX_DEPTH`).

1. **Moving to a new device** (D5). Today the finds do move with Android's direct transfer, but only by mistake: the rules exclude `root`, which does not
   include the other folders, and the documents say that nothing is copied. Make it intended, and nothing more than needed:
   - `data_extraction_rules.xml`: `cloud-backup` excludes all nine domains (list in Path Quest). `device-transfer` **includes** only `atlas.json`,
     `atlas.backup.json` (domain `file`) and `settings.xml` (domain `sharedpref`). Crash reports stay on the old device.
   - `android:allowBackup="true"`: with `false` the transfer worked on the Android 14 emulator, but Google does not promise it for every device. **In the same change**
     `android:fullBackupContent` for Android 10 and 11, with the same files and `requireFlags="deviceToDeviceTransfer"`. Without it these versions
     would copy everything to the cloud. Read the syntax in Google's page on Auto Backup.
   - Remove the ignored lint issue `DataExtractionRules`; lint passes without it.
   - After the move the settings meet a device without permissions: car voice input, remembered places and "Rank as app icon" must show what really is on.
   - `CLAUDE.md`, `README.md`, `CHANGELOG.md` say it as it is: no cloud; Android's direct transfer takes the finds and settings along; the backup file stays as the
     other way. A tip in the introduction names both.

   Check on an emulator of your own with one stored find. The app must have been started since it was installed or stopped, else `bmgr` answers "not allowed":
   ```
   adb shell bmgr enable true
   adb shell bmgr transport com.android.localtransport/.LocalTransport
   adb shell settings delete secure backup_local_transport_parameters                          # cloud: nothing may go
   adb shell settings put secure backup_local_transport_parameters 'is_device_transfer=true'   # transfer: the three files
   adb logcat -c; adb shell bmgr backupnow io.github.alexschmitz222.platequest                  # once in each mode
   adb logcat -d | grep "file_backup_helper.*Name:"
   adb uninstall io.github.alexschmitz222.platequest; adb install <apk>; adb shell bmgr restore 1 io.github.alexschmitz222.platequest
   ```
   The control session tried these rules on Android 14: cloud nothing, transfer exactly the finds and settings, and the find was there after the restore without
   the introduction. Do the cloud check on Android 10 too (`pq_test29`).
2. **Map log.** Path Quest found that MapLibre writes the place of every tile it cannot load into the system log. Set
   `MapLogging.logger = null` in `PlateQuestApplication.onCreate`, right after `CrashLog.install`.
3. **Full storage crashes the app.** Measured: with no space left, entering a find ends in "Plate Quest keeps stopping"
   (`IOException: write failed: ENOSPC` out of `AtlasStore.update`). No caller catches it.
   - One place in `AtlasViewModel` runs every change of the finds, catches `IOException`, notes it with `CrashLog.note` and shows a
     message that says what to do ("Not saved: the storage is full"). The shown finds stay as they are stored; no confetti, no
     sticker, no "found" card.
   - `PlateEntry` gets a result of its own for it; the car and the assistant answer that nothing was saved.
   - `AtlasFile.load` must not end the app either when it cannot write the repaired file or cannot read right now.
   - Tests in `AtlasFileTest`: a folder that cannot be written; the old file is still whole afterwards.
   - Check: fill the emulator with `adb shell fallocate -l <free KB>k /sdcard/fill` (`df -k /data` says how much is free; repeat with
     less until nothing is free; never use `dd` without `count`, it does not end). `uiautomator` cannot write then: use screenshots.
     Enter a find, edit a note, delete a find, each time restart the app. Delete the file afterwards.
4. **Export and import.** Both run on the main thread. Move them to `Dispatchers.IO`, with the buttons locked meanwhile. Export: report
   success only after everything is written, synced and closed; delete a file that was begun and failed (see `BackupPage.kt`). Import:
   refuse more than 20 MB with a message of its own; limit the depth in `Json.kt` to 100 with a test (100,000 brackets end in a
   `StackOverflowError` now, which `runCatching` happens to catch).
5. **Skip and the update check** (D1). If the choice was never shown, `finishOnboarding` stores the check as off. An explicit choice and
   existing installs keep what they have. Correct the sentences in `README.md` and `CLAUDE.md`.

Accepted when: the direct transfer brings finds and settings to a new device and nothing else, the cloud gets nothing on Android 10 and 14; no crash with full storage and the old finds are all there; a fresh
install with "Skip" sends nothing on the second start.

## Q2: first start, the right country

Read: `core/Country.kt` (`startCountry`), `CountryPackTest.kt` (from line 130), `AtlasViewModel.kt` (`selectedCode`), `Onboarding.kt` (step
with the home country), `CaptureScreen.kt`.

Measured with a fresh install in German and "Skip": the app opens with **Belgium**, the first name in the alphabet. Belgium has no
regions, so there is not even a field to type a code. In English it is Austria.

1. `startCountry` takes a list of hints: home country, then the regions of the device's languages (`Resources.getSystem()`, all of them,
   in order), then the country with the most regular regions. The alphabet only decides between equals. An extra is never taken, a
   country that is switched off neither. The rule "never use the system locale" in `CLAUDE.md` is about shown texts and stays.
2. The step "Your home country" puts the hinted country first in its row. It is not chosen by itself: the home country also decides
   what counts as abroad.
3. The capture page always has the field. For a selected country without regions "Mark as seen" stands under it.
4. Tests: de-DE, de-AT, de without a region, en-US, fr-CH, home country switched off, all countries but one switched off.

Accepted when: fresh install and "Skip" lead to Germany (de-DE and en-US) and Austria (de-AT), and the first find needs three taps and the code.

## Q3: understanding more sentences

Read: `CLAUDE.md` (all points on sentences, spelling and countries), `core/PlateParser.kt`, `Sentence.kt`, `Segment.kt`, `SpokenResolver.kt`,
`SpokenInput.kt`, `OrdinaryWords.kt`, `SentenceTest.kt`, `SpellingTest.kt`, `PlateDataTest.kt`, `ShippedReading.kt`.

The control session keeps 145 sentences with a plate and 40 everyday sentences that this repository has never seen. 0.15.5, Germany selected:
**78 stored rightly, 17 offered, 42 not found, 8 stored wrongly; everyday sentences 0 wrong.** The examples below name the kinds
of mistakes, not the whole list. Find a rule for each kind; do not add single sentences as special cases.

1. **Wrong finds first** (a wrong find is worse than none):
   - A plate spelled without a gap: "Martha Anton Berta 123", "mike alpha bravo 123" and "MAB123" are stored as MAB, "Siegfried Anton
     Berta 12" as SAB. `MAB 123` alone is no German plate, `M AB 123` is. Where only one way of cutting gives a whole plate, take that one;
     where several do, ask.
2. **Country names alone** (D2): "Italien", "Belgien", "Niederlande" and "Netherlands" are stored as German diplomatic codes (0-65, 0-21, 0-97).
   Diplomats only when the text says so ("Diplomat Italien", "0-65").
3. **Names of places as people write them:** "Rostock" does not offer HRO ("Hansestadt Rostock"), "Frankfurt am Main" finds nothing
   ("Frankfurt/Main, Stadt"), "Sankt Wendel" neither ("St. Wendel"). Fold in one place: "Sankt" and "St.", additions such as "Stadt",
   "Hansestadt", "Landeshauptstadt", "Universitätsstadt", "am Main" and "/Main". Check every place of all packs for new collisions with a test.
4. **Place and rest of the plate:** "München AB 123", "Rosenheim A 12", "Hamburg XY 12" mean M AB 123, RO A 12, HH XY 12.
5. **Codes with ae, oe, ue** ("toel ab 12" is TÖL) and **number words** ("M A B eins zwei drei").
6. **Everyday ways to say it:** "aus" with a place ("Da ist einer aus Hamburg", "Vor uns fährt ein Auto aus Stuttgart", "I just saw a plate from
   Berlin"), words that ask for an entry ("Schreib ... auf", "Trag ... ein", "Speichere", "Füge ... hinzu", "Neuer Fund", "Add", "Save", "I
   spotted"), adjectives of places ("Dresdner", "Münchner") and countries in the same forms ("Ein Auto aus Norwegen", "Schweizer Kennzeichen aus Bern").
   A place alone with "aus" may also be about people ("Tante Erna kommt aus Hamburg"): without a word for a vehicle, a plate or an entry it is offered at most.
7. **Not part of this package:** English names of German cities (Munich, Cologne). They need a source and go into the texts, not the parser.

Every kind gets its form in `SentenceTest`; every new filler word is checked against all codes and places; `EVERYDAY` gets at least 20 new
sentences about people, dates, roads and prices **before** anything is changed.

Accepted when, on the control session's list: 0 stored wrongly, at most 20 not found, everyday sentences still 0 wrong.

## Q4: controls, colours, numbers

Read: `Components.kt` (`FilledRow` and its 11 uses), `Controls.kt` (`ToolButton`), `Theme.kt`, `App.kt`, `ProgressPages.kt`, `ProgressScreen` and the ring;
as models in Path Quest `Components.kt` (`FilledRow`), `Controls.kt` (`ToolButton`), `Theme.kt`.

1. **`FilledRow`** puts the tap on a box around the content: Path Quest heard TalkBack read a nameless button and next to it the text.
   Take over its form: `FilledRow(action) { ListItem(modifier = it) }`, `clickable` with `Role.Button`.
2. **`ToolButton(active)`** only changes its colour. Take over the shape and `toggleableState` for buttons that switch something on and off.
3. **Colours missing in the scheme:** `inverseSurface`, `inverseOnSurface`, `inversePrimary`, `error`, `onError`, `errorContainer`,
   `onErrorContainer`, light and dark. The snackbar is purple without them. Contrast at least 4.5 : 1, checked by a small test or a table in the report.
4. **Numbers from 1,000** are written without grouping ("1175", "6897"). Use the app language's grouping everywhere, also in the
   widget, the shared picture and the car.
5. **The ring at 200 % font size:** "79.0%" runs over the ring. Give the text a size that does not scale (rule in `CLAUDE.md`).
6. **Back** on the tabs Collection and Progress leaves the app. It leads to Capture first, with the same predictive animation.
7. **TalkBack**, never tried so far: `pq_test37` has it. Go through the three tabs, a detail, settings, the introduction and the sticker dialog;
   note what is read wrongly and fix it.

Accepted when: at 100 % and 200 % nothing overlaps, no control without a name, TalkBack reads each row as one button, `check_ui.py` not above 110.

## Q5: faster start

Read: `AtlasViewModel.kt` (properties up to `selected`, `init`), `AtlasStore.kt`, `PlateWidget.kt`, `Achievements.stats`.

Measured on Android 14 (x86_64, release build, 6 to 8 cold starts with `am start -W`): **about 405 ms without finds, about 600 ms with 1,530
finds.** Path Quest needs about 235 ms with and without data. All packs, texts and finds are read on the main thread, and with every
start the statistics, the widget and `backfillReached` run.

1. Measure first where the time goes (`Trace.beginSection`, Perfetto or simple times in the debug build) and write the table into the report.
2. Change only what the table shows as large. Likely: read packs side by side on `Dispatchers.Default`, statistics, widget and backfill after
   the first frame and off the main thread. No new dependency, no cache of the packs on the storage.
3. Mind the rule about the `init` block at the end of the class. A find from the car during the start must not get lost.

Accepted when: at most 450 ms with 1,530 finds and at most 350 ms without, measured by the control session on its emulator, and not one frame with an empty
collection that then fills. If that cannot be reached with small changes, stop and report the table.

## Q6: build script and age of the data

1. `tools/build.sh release` stops if `dist/plate-quest-<version>.apk` exists or `CHANGELOG.md` has no section for the version (as in Path Quest). New mode
   `lint`; `release` runs it.
2. Place of finished APKs (D3).
3. **How old is the data?** 25 of 25 packs have at least one source without `version`; in DE these are `bkg`, `wikidata`, `fzv`, `plate-types`, `plate-formats`. Add the
   date or revision where the scripts or the git history prove it; where nothing proves it, write "not recorded". Never invent a date.
4. New section "Refreshing the data" in `docs/data-format.md`: a table of source, status, how often it changes, where to look, script; and the order of steps
   twice a year. The KBA leaflet has the status 2026-04-16, the list of diplomats 2012, the BMVI leaflet 2017. In March 2026 the Bundesrat asked for more
   freedom with district codes; new German codes may follow.
5. A test fails if a pack's source has neither `version` nor the note.

Accepted when: a second `release` run with the same version stops without touching the file, and every source has a status.

## Q7: distribution (after D4)

State of the rules on 2026-12-29; read them again before you start.

1. **Also useful without Google Play:** from January 2027 Google rolls out developer verification worldwide, first in seven app stores, over several
   months for all sources (certified devices from Android 8; no date for Germany found). Installing an APK from GitHub stays possible: users of
   an unregistered app switch it on once in the developer options (restart, one day of waiting, then for 7 days or for good); `adb` stays free. While that is off,
   updates of an unregistered app fail too. Registered apps need none of this.
   The owner registers at the Android Developer Console (full account: $25 once, probably with an ID check; the free account reaches 50
   chosen devices only). The session prepares a page with the values and steps, reads there how the ownership of package name and release key is proven, and
   never enters anything itself. **Before that** the application ID must be final.
   Until then the README explains the installation in two sentences, once the rule applies in Germany.
2. **Only for Google Play:** `hosts_allowlist_sample` in the car service replaced by the real hosts; privacy policy as a page of the repository; answers for the data
   safety form as a table with the line of code that proves each one; a build as app bundle. A personal account created after November 2023
   needs a closed test with 12 people over 14 days.
3. **Risk to clear first:** the car part uses a messaging notification for voice input. Google checks car apps by categories, and a collecting game is not
   a messenger. Read the car app quality rules and say in one paragraph whether the Play version should ship without the car part.

## Not planned

- **A module shared with Path Quest.** About 890 lines are the same, six files completely. Two apps with separate repositories would need a third one with releases of its own.
  When one of these files is fixed, name it in the report, so that the other app can take it over: `CelebrationSound`, `LauncherIcon`, `AppLanguages`,
  `Changelog`, `Dates`, `Versions`, `Confetti`, `Controls`, `CrashLog`, `Motion`, `CrashReport`, `Json`.
- **Rebuilding for its own sake.** `AtlasViewModel.kt` has 945 lines, 365 places use full package names. Tidy only what a package touches anyway.
- **Ranks.** The top rank needs 1,000 finds, Germany has 716 regular codes: it can only be reached with other countries. Keep it.

## Report

Newest first: package, date, version, what was run with numbers, what was not checked, open questions.

### Control session, 2026-12-29: Q3 and Q6 accepted

Checked at `ca120c6` in a copy: 349 tests, 0 failed; lint 0 errors; `check_ui.py` 109.

- **Q3:** every German code of letters in six forms with 11 countries selected: 3,602 stored as Finland before, 0 now. The control session's own list is unchanged (106 right, 0 wrong,
  everyday 0 stored). Release build, Android 14, fresh install, Netherlands selected: "SAB 12" asks Germany or Finland, "MB 12" offers Germany first, "XQX 12" is Finland; no crash.
- **Q6:** in a copy `release` stops before Gradle with one `dp` too many and with a contrast of 1.83 : 1, both times without `dist/`.

**Not checked:** the car and the assistant on a device, real voice input, a complete `release` run.

**Known limit, no fault of this package:** a German code that is a canton too ("TG 12", Torgau or Thurgau) is stored as the Swiss one where a third country is selected, because it is a whole
plate only there. 0.15.5 does the same.

### Q3 and Q6 again, 2026-12-29, on top of Q7 (no version number yet)

**Q3, reproduced:** every code of letters of every pack, with every country selected: "SAB 12" as Finland for 441 German codes (BG and CZ 440, PL 427, AT 88), and also 316 Polish and one
French code. The same fault with Luxembourg, not named in the reason: "B 1234" for 21 German and 13 Austrian codes, and more.

**Done:** `FormatSearch.elsewhere` adds the countries that have the code in front of a mere number (`PlateParser.isCodeWithNumber`), ahead of those that only write alike, because the car
names four at most. "SAB 12" with NL: Germany, Finland; "MB 12": Germany, Slovenia, Finland, Switzerland; "WUE 12" counts as WÜ. The live search lists the code as well.
With Finland selected "SAB 12" stays Finland, with Luxembourg "B 1234" stays Luxembourg; "XQX 12" is Finland at once.

- Test: every letter code of the packs with a two-digit and a four-digit number, the regular German ones also with three digits and in a sentence, with every country selected
  (over 100,000 cases, 11 s). `SentenceTest`: "MB 12" with France selected now expects the longer choice; nothing else in the tables changed.

**Q6, done:** `release` runs `check_ui.py` after the checks of `dist/` and the changelog, before Gradle. In a copy (0.99.0, throwaway key): one `dp` too many stops it, a contrast of
1.64 : 1 stops it, no `dist/` either time; clean, it writes APK and mapping; the next run stops and leaves both unchanged.

**Q7:** the line about the key file is gone from the page and from the commit, which is `898cae3` now (was `8b9c0fd`, never pushed). The file has mode 600.

**Run:** 349 tests, 0 failed; lint 0 errors, 5 warnings; `check_ui.py` 109 of 109. Emulator `pq_test` (Android 14, debug build): update over 0.15.1, finds file unchanged; Belgium
selected: "SAB 12", "MB 12", "B 1234" ask and store nothing, "XQX 12" is Finland, "1-ABC-123" Belgium; Finland selected: "SAB 12" is Finland. Fresh install: introduction skipped, the first
page opens. No crash.

**Not checked:** the car and the assistant on a device (they use the same `Resolution.elsewhere`, covered by the tests), "SAB 12" on the fresh install, TalkBack, Android 10 and 17.

**Left over:** "L 12345" is Luxembourg by its country letter, also where another country is selected (Linz and Leipzig are L too). After "Which country?" the code has to be typed again
in the chosen country, as before; the live search saves that.

### Control session, 2026-12-29: Q3 and Q6 sent back

Decided by the owner: both points have to be fixed before the next release. Everything else in Q3 and Q6 passed (next entry) and stays as it is.

**Q3: a German code with a number is stored as Finland.** Older than Q3 (0.15.5 does the same), but it breaks the rule that what is unclear is never stored.

- Reproduce: select the Netherlands, type "SAB 12": "Finland found". The same with CH, FR, BE, IT, HU and SE for 441 German codes of three letters with two digits, with PL for 427,
  with AT for some ("CAS 12"). "MB 12" does ask there, but offers only Finland and Switzerland, not Germany.
- Cause: `FormatSearch.mayRead` leaves Germany out because "SAB 12" is no whole German plate but is written like a Finnish one. So Finland is the only country in
  `Elsewhere.Written`, has no regions and is counted at once.
- Accepted when:
  1. With any country but Finland selected, no code of another country with a number behind it is stored as a country whose format alone fits. The app asks, and the
     country that knows the code is among the choices. That holds typed and spoken, and for the car and the assistant too (`Resolution.elsewhere`).
  2. "MB 12" with the Netherlands selected offers Germany as well.
  3. With Finland selected "SAB 12" stays Finland, and letters that are no code anywhere still count as Finland at once.
  4. A test goes through every regular German code with every country selected, made from the packs. `EVERYDAY` and the sentence tables stay green.

**Q6: `release` does not run `check_ui.py`.** Accepted when `tools/build.sh release` runs it before Gradle and stops with nothing written to `dist/` if it reports more hits than the
baseline or a contrast fault. Show the stop once in a copy.

### Control session, 2026-12-29: Q3 to Q7 checked, Q4, Q5 and Q7 accepted

Checked at `8b9c0fd` in a copy, on a release build (R8, x86_64) on an emulator with Android 14. The diffs of Q3 to Q6 were read in the main code, not line by line everywhere.
Tests: 347, 0 failed; lint 0 errors; `check_ui.py` 109.

- **Q3:** the control session's own list (145 sentences with a plate): 106 right, 22 offered, 17 not found, 0 wrong (0.15.5: 78 / 17 / 42 / 8; limit 0 wrong, 20 not found).
  40 everyday sentences store nothing. None of the list's sentences came into the repository with these packages.
- **Q4:** three tabs, all countries, sticker book, ranks, a state, settings, "Licences" and the introduction in German at 200 %, the tabs at 100 % too: nothing overlaps,
  no control without a name (only elements cut at the screen edge). Back leads to Capture, then out. With a storage that is really full "HB" stays in the field.
- **Q5:** `am start -W`, 8 cold starts each, median: 1,530 finds 495 to 272 ms (limit 450), no finds 427 to 254 ms (limit 350). Other work ran on the machine. In a film of the start
  the finds are there from the first visible frame. Update from 0.15.5 with 1,530 finds: the export before and after is byte for byte the same.
- **Q6:** `release` stops with the APK or the mapping of the version in `dist/` (file unchanged) and without a changelog section. 77 of 77 sources have a `version`.
- **Q7:** the package name and fingerprint on the page are those of all 31 APKs in `dist/`.

**Not checked:** TalkBack (only the names of the controls), a real phone, Android 10 and 17, voice input, car, widget, the build scripts of the packs, a complete `release` run,
Google's rules on the page of Q7 (not read again).

### Q7, 2026-12-29, on top of Q6 (part 1 only, no version number)

**Done:** `docs/developer-console.md`: values, account, registration with proof of the key, the README text for later. Parts 2 and 3 rest (D4). No app code changed,
so there is no changelog entry. `CLAUDE.md`: the application ID is final (owner, 2026-12-29).

**Read again at Google:** the state of the rules above still holds. New: the app has been distributed, so it needs the proof, an APK signed with the release key that
holds a text from Google. Below 50 known installs any key can be registered, first come, first served.

**Run:** package name and certificate of all 31 APKs in `dist/`: one name, one fingerprint, the one on the page. The 0.15.5 APK on GitHub equals the one in `dist/`.
Proof build in a clone of `56a30f1` with a throwaway key and a sample text: the text is in the minified APK. `check_ui.py` 109 of 109; `gradlew test` 347 tests,
0 failed (up to date, nothing had changed since Q6).

**Not checked:** everything behind Google's sign-in; the proof build with the real key; the emulator (no app change).

**Open:** Google contradicts itself on changing the plan later, and does not say how long the check takes
or what a registration becomes with a later Play release.

### Q6, 2026-12-29, on top of Q5 (no version number yet)

**Reproduced:** 25 of 25 packs with a source without `version`; `release` did not look at the changelog and had no lint; no `lint` mode. Refusing to overwrite a
file in `dist/` and copying `mapping.prt` were already in the working tree of `tools/build.sh`; both were kept.

**Done:** points 1 to 5. Every `version` is one of five English phrases (`core/SourceVersion.kt`), which the app says in its language; the twelve German
repetitions in `texts/de.json` are gone, so a refreshed pack needs no translation.

| `version` | sources | proven by |
|---|---|---|
| `retrieved 2026-12-14` / `2026-12-25` | 9 / 2 | the script fetches the source; the note on the run of 2026-12-14, the commit of Poland |
| `checked 2026-12-17` | 23 (plate formats) | the comment in `common.py` of that release |
| `status ...`, `revision ...` | the source's own edition or revision | `Stand ...` and `2017` rewritten in that form, FR from the title of its list |
| `date not recorded` | 27: all 24 plate kinds, formats of PL and SI, Åland | nothing |

**Run:** `tools/build.sh test`: 347 tests, 0 failed (344 before); `lint` 0 errors, 5 warnings; `check_ui.py` 109 of 109. `dump_pack` over all 25 packs changes nothing.

- `release` in the repository (0.15.5 in `dist/`): stops, `dist/` unchanged.
- In a copy with version 0.99.0: stops without a changelog section; with it, APK and `mapping.prt` are written; the second run stops, both files unchanged.

**Emulator** `pq_test` (Android 14, read-only, debug build): update over 0.15.1, finds file byte for byte the same; "Licences" in German (all sources) and the sources of one
find; fresh install in English, "Licences". No crash.

**Not checked:** the build scripts were not run against their sources (only read by Python); the release build on a device; 200 % font size; TalkBack; Android 10.

**Open:** `release` does not run `check_ui.py` (only `test` does) and does not look for a section in `CHANGELOG.de.md`. The evidence for `retrieved` is the
history, not a date the scripts stored back then; from now on they write it themselves.

### Q5, 2026-12-29, on top of Q4 (no version number yet)

**Reproduced and measured** in copies outside the repository: release build (R8, x86_64), `pq_test` (Android 14, read-only, `-gpu host`), quiet machine, 8 cold starts with `am start -W` each, median in ms:

| | Before (`1304720`) | Now |
|---|---|---|
| 1,530 finds | 416 (397 to 460) | 286 (268 to 317) |
| No finds | 302 (275 to 452) | 264 (246 to 278) |

This emulator is faster than the one of the control session (405 and 600 ms), so its limits cannot be read off here. By the ratio it would be about 400 ms with finds (limit 450) and about 354 ms without (limit 350):
**the second one is close and may be missed.**

**Where the time went** (time marks, main thread, 1,530 finds, on a busier machine): packs 80 ms; the finds read three times (constructor, `revision`, `onResume`) 35 ms; map data of three countries for the
latest finds 53 ms; all finds sorted by day only to count today's 25 ms; widget and statistics twice 23 ms; `backfillReached` 10 ms; parsers, aliases, state names 12 ms; texts 7 ms. After that the first
frame: the small maps need shaders of their own (with software rendering about 400 ms). What is left without finds is mostly Android's own start, the first composition and drawing, plus some 25 ms for the German pack.

**Done:**

- Packs, texts and finds are read side by side. The finds are read again only if something was stored since (`readRevision`).
- The small maps of `RecentFindRow` follow after the row, in the room kept for them. `FindDays.seenOn` counts today's finds.
- Widget, statistics, the first part of the backfill, parsers, aliases and state names are made off the main thread or when first needed.
- Assets are read in one go (many small reads fought over a lock that the texts of the screen need too). `Json` has fast paths for whole numbers and for strings without escapes.
- Tried and taken out again: beginning to read before the view model exists (266 instead of 259 ms).

**Run:** `tools/build.sh test`: 344 tests, 0 failed (341 before); `lintDebug` 0 errors, 5 warnings; `check_ui.py` 109 of 109.

**Emulator** `pq_test` (Android 14, read-only), debug build unless noted:

- Film of a cold start with 1,530 finds (release build): the finds are in the first visible frame, the small maps too while the start screen still fades.
- Update over `1304720` with 1,530 finds, and an older version seen last: finds file byte for byte the same, the page about the new version comes. Fresh install: "Skip" leads to Germany, first find MB, sticker and widget numbers right.
- "All finds by day" while scrolling fast, 200 % text, typing right after the start, turning while typing, "Rank as app icon" (changes when the app is left).
- A find stored while the app starts, with a test hook in a copy: at 13 moments from 0 to 600 ms, before, during and after the reading: 13 of 13 on the screen and in the file.

**Not checked:** a real phone; Android 10 and 17; the car's voice reply and the assistant themselves (only their way of storing); the widget on a home screen (only its stored lines); TalkBack; German texts on the screen.

**Shared with Path Quest:** `Json` changed.

### Q4, 2026-12-29, on top of Q3 (no version number yet)

**Reproduced** on the unchanged build with 1,410 finds: ungrouped numbers; the ring at 200 %; a purple action in the snackbar; Back on Progress leaving the app; TalkBack reading the
country chips twice, rows without "button", numbers apart from their labels, flags and progress bars as stops of their own. The note of the control session (typed code gone after "Not saved") was
reproduced after the fix, with the old build.

**Done:** points 1 to 7. Beyond them, found at 200 %: clipped digits and plate letters in the plate guide, broken dates in the sticker book, country names split in "All countries",
sticker symbols overlapping.

**Run:** `tools/build.sh test`: 341 tests, 0 failed (339 before); `lintDebug` 0 errors, 5 warnings; `check_ui.py` 109 (baseline lowered from 110). It now also checks the contrast of 12 pairs
in both schemes, lowest 6.16 : 1 (light) and 5.00 : 1 (dark).

**Emulator** (debug build, read-only):

- `pq_test` (Android 14): update over the Q3 build with 1,410 finds, the finds file byte for byte the same, no crash; Back by key and by gesture from both tabs: Capture, then launcher; snackbar light
  and dark; active search button; "Not saved" forced by a read-only `files` folder, "HH" stays (the old build empties the field); grouping in German and English, also in the shared picture.
- `pq_test` at 200 %: all pages, the sticker dialog and all 11 introduction steps. Controls without a name: none at 100 % and 200 % (reports only for elements cut at the screen edge).
- `pq_test37` (Android 17) with TalkBack: the three tabs, a detail, settings and its pages, list, map, state page, all countries, ranks, sticker book and its dialog, plate guide, the introduction
  on a fresh install.

**Shared with Path Quest:** `Controls` (`ToolButton`) and `Motion` (`ProgressBar` is silent) changed.

**Not checked:** the widget and the car on a device (their numbers come from `strings.xml`); the release build; a real phone; Android 10; 100 % pages were not all looked at one by one, only
crawled; a full storage does not make the write fail on this emulator, hence the read-only folder.

**Known:** "Komplett: Belgien" repeats the country's name in the row of "All countries"; on the ranks page at 200 % the road line has small gaps between rows (as before).

### Q3, 2026-12-29, on top of Q1 and Q2 (no version number yet)

**Reproduced:** every kind of the package, with 8 wrong finds (MAB123, two spelled plates stored as MAB, one as SAB, and four country names stored as diplomats).
The new everyday sentences were added first; the unchanged code passed with them.

**Run:** `tools/build.sh debug` and `lintDebug`: 339 tests, 0 failed (324 before); lint 0 errors, 5 warnings; `check_ui.py` 110 of 110. Sentences of my own, Germany selected
(rightly / offered / not found / wrongly):

| List | 0.15.5 | Now |
|---|---|---|
| a, partly used while building | 4 / 6 / 27 / 4 | 35 / 4 / 2 / 0 |
| b, partly used while building | 20 / 21 / 63 / 6 | 96 / 14 / 0 / 0 |
| d, partly used while building | 6 / 5 / 25 / 1 | 34 / 3 / 0 / 0 |
| 54 sentences written without looking at the rules | not run | 43 / 7 / 4 / 0, then 47 / 6 / 1 / 0 with three more verb forms |

39 more everyday sentences, written the same way: nothing stored (DE, AT, FR selected). `EVERYDAY` has 585 sentences and stores nothing for any country.
The control session's own list was not available here.

**Emulator** `pq_test` (Android 14, read-only, debug build):

- Existing install (0.15.1, 29 finds): all finds kept; Italien, Österreich (selected only), München AB 123, Sankt Wendel, toel ab 12, Ein Auto aus Norwegen, Schreib Miesbach auf, Dresdner Kennzeichen,
  Siegfried Anton Berta 12 as expected; "Tante Erna kommt aus Hamburg" stores nothing; "Martha Anton Berta 123" asks M or MA.
- Update from 0.15.5: the finds file is byte for byte the same; Italy and Sankt Wendel counted, Austria stores nothing.
- Fresh install in English: Rosenheim A 12, Save Miesbach, Netherlands counted; MAB123 asks. No crash of the app.

**Decided on the way:**

- The owner (2026-12-29): a diplomatic plate always needs a word for diplomats or its code; the country alone does not even offer it ("Angola", "China", "USA": nothing found). The live search still
  lists them to tap. Checked on the existing install only, not again with a fresh install and an update.
- Five sentences left `EVERYDAY`, because point 6 wants them understood: "Ein Auto aus Holland", "Das Auto aus Holland da vorne", "Das Kennzeichen ist aus Holland", "Kennzeichen aus
  Luxemburg", "A car from Belgium". They count the country now. "Das ist ein SLK 200" is offered (SLK, S, SL).
- "WOB 12" and "SAB 12" with a gap ask now, because three letters and a number alone are no whole plate.
- "Wismar" is HWI and "Greifswald" HGW: the town itself before the town another code comes from.

**Known limits:** a town with several codes (Rostock, Leipzig, Kassel) is a choice. "Ein norwegisches Auto" stores nothing (it may be the make). "München A 8" is read as a plate, as "Rosenheim A 12" demands.
Unchanged: a brand with digits written like a plate of another selected country is stored ("MAN 18", "DHL 5", "RTL 2", "ARD 1", "PIN 1234").

**Not checked:** real voice input; the answer of the car and the assistant to a country alone (`OnlyCountry`) on a device; the release build; 200 % font size; TalkBack; Android 10.

**Not from this package:** `tools/build.sh` has changes in the working tree that look like Q6; left as they are. For Q5: the name tables of a pack are now built when they are first needed.

### Control session, 2026-12-29: Q1 and Q2 accepted

Read the whole diff and measured in a copy of the uncommitted state, release build (R8, x86_64), emulators of its own:

- 324 tests, 0 failed; lint 0 errors; `check_ui.py` 110.
- Android 14: cloud takes nothing, the direct transfer only `atlas.json` and `settings.xml`; after uninstall, install and restore the find is there, without the
  introduction. Android 10: cloud takes nothing.
- "Skip", second start: no traffic; with the switch on there is (counter-check).
- Full storage: the message instead of the crash, no crash after a restart, the old find is there.
- Import: 23 MB refused with its message, 1,530 finds imported. Cold start with them 570 ms on average (0.15.5: 600 ms).
- Fresh install and "Skip" in en-US and de-DE: Germany with the input field; the step "Your home country" lists it first.
- The control session's sentences read as in 0.15.5.

Not measured again: de-AT and fr-CH (tests and the reports), notes, Undo, sharing and the car with a full storage, "Rank as app icon" after a move.

One small thing for Q4, no reason to send anything back: after "Not saved" the typed code is gone from the capture field, while a note stays.

### Q2, 2026-12-29, on top of Q1 (not committed, no version number yet)

**Reproduced:** 0.15.5, Android 10, device German, fresh install, "Skip": Belgien, no input field.

**Run:** `tools/build.sh debug`: 324 tests, 0 failed; `check_ui.py` 110 of 110. Emulators `pq_test29` (Android 10) and `pq_test` (Android 14),
both read-only, debug build.

| Fresh install and "Skip", device language | Starts on |
|---|---|
| de-DE, `de` without a region, de-DE with en-US second, en-US | Germany |
| de-AT | Austria |
| fr-CH | Switzerland |

- Germany, first find: "Skip", field, code, confirm (three taps and the code).
- Step "Your home country" (de-DE): Germany first, not chosen.
- Belgium selected: field and "Mark as seen"; "1-ABC-123" counts Belgium; "qqqq" finds nothing; "RO AB 12" shows the German and Austrian
  Rosenheim/Rohrbach to tap, and "Done" asks "Which country?" (as before for a plate the selected country does not know).
- Finland (home): field, "Mark as seen" and the Åland button.
- Update from 0.15.5 without a home country: Belgium before, Germany now. With Finland as home: stays. The existing 0.15.1 install on
  `pq_test`: finds and Germany stay.

**Not checked:** the voice button with a country without regions selected; a switched-off home
country on a device (tests only); 200 % font size; dark theme on the Belgium page; TalkBack; the release build.

**Added after the owner's "yes" (2026-12-29):** the car, the assistant, the "Say a plate" shortcut and shared text choose like the start
(`startCountryHere`); before, they took Austria without a home country. Android 17 (`pq_test37`, read-only, en-US):

| "W AB 12" through the assistant function | Counted as |
|---|---|
| Without the change, no home country | Vienna (AT) |
| Update over it, and a fresh install, no home country | Wuppertal (DE) |
| Home country Austria | Vienna (AT) |

Shared text and the shortcut with Belgium selected switch to Germany. The car's voice reply itself was not tried (it shares `PlateEntry`);
the voice input was opened, nothing was spoken.

### Q1, 2026-12-29, on top of 0.15.5 (not committed, no version number yet)

**Run:** `tools/build.sh test`: 321 tests, 0 failed; `check_ui.py` 110 of 110. `lintDebug` passes without the `DataExtractionRules` exception
(5 warnings, none about the backup rules). R8 runs through. Emulators: Android 14 (own, temporary) and `pq_test29` (Android 10, read-only), debug build,
English. Fresh install, update from 0.15.5 and existing install.

| | Before (0.15.5) | After |
|---|---|---|
| Direct transfer, Android 14 | `atlas.json`, `atlas.backup.json`, `settings.xml`, `crashlog.xml`, `profileInstalled` | the first three only; find and settings there after uninstall, install, restore; no introduction |
| Cloud, Android 14 and 10 | not measured | rejected, no file |
| Full storage: enter a find | crash (`ENOSPC`) | message, old finds complete after a restart |
| Full storage: note, delete, Undo, share, car answer | not measured | message each time, no crash; note text stays in the field, Undo is offered again |
| Second start after "Skip" | connection to GitHub | none; also none for "Skip" in the tour after an update from 0.9.1 |
| Second start after the whole introduction, and after an update from 0.15.5 | connection | connection (unchanged) |
| MapLibre lines in the log, tile server not reachable | 160 | 0 |

- Android 10, counter-check: with the same file without `requireFlags` the finds and settings did go to the cloud transport; so the condition is what keeps them out.
- Import: 23 MB refused with its own message, 100,000 brackets "not a known backup", 700 finds imported. Export byte for byte equal to the stored file. On a full (virtual)
  SD card only `fsync` reported the fault: "could not be saved", and the begun file was gone.

**Found on the way and fixed:** with "Rank as app icon" on, the app closed itself at the first start after a move, because Android ends an activity whose alias is switched
off. The icon now changes when the app is left. Two more crashes with a full storage: leaving the crash report, sharing a picture (the first one not tried on a device).

**Not checked:** the direct transfer on Android 10 and 11 (the test transport there has no such mode) and between two real devices; the real car and the assistant with a full
storage (only the answer in the notification); finds that cannot be read (tests only); the new texts in German and at 200 % font size on a screen; the release build on a device;
TalkBack. The tile places in the log could not be reproduced as such, only other MapLibre lines. With 0 bytes free Android's own file dialog returns
nothing and may leave an empty file; the app is not asked then.

**D5** was confirmed by the owner in this session too; `CLAUDE.md` says it now. No open questions.

**Shared with Path Quest:** `LauncherIcon` changed; `Json` took over `MAX_DEPTH` from there.
