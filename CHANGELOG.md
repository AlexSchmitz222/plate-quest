# Changelog

All notable changes to this project are documented in this file.
The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [Unreleased]

## [0.17.0] - 2027-01-02

### Added

- “How to use the app”: a short animated guide with one thing to do on each page: type a plate, collect it with the check mark, say it, look at a find or remove it, choose another country, open the collection. It comes once after the introduction of a new install, can be skipped at any time, and is always there under Settings, Help. It works with a screen reader and stands still when animations are removed.
- After an update the app shows all settings that came since your last version on one page with their real switches, not only as text. This also covers settings from earlier updates that were never shown this way, if you update from an older version.
- The introduction has a page for sounds and effects (confetti, sounds, vibration), and in German one switch more for the feminine forms.

### Changed

- Settings: a section “Help” with the guide and the introduction.
- Introduction: with the phone held sideways “Skip” and the dots stand beside the other buttons, so that more of the page is seen.

## [0.16.0] - 2027-01-01

### Added

- Ranks: tap the circle of a rank you have already reached and the vehicle drives back there. The road opens at that stop, the vehicle turns into the one of every rank on its way, makes the sound of the one it arrives as and comes back by itself after a while.
- Settings, Voice input: “Nothing appears in the car?” lists step by step what Android Auto and the phone need, with a button to Android Auto's settings.
- The app notices what keeps the message from appearing in the car, says so next to the button and opens the right setting: its notification does not pop up on the phone, or “Do Not Disturb” is on (many phones turn it on while driving).

### Changed

- The Android Auto voice message appears by itself shortly after the phone is connected to the car, also while the app is closed, and goes away after the drive. For that the app asks for the permission “Nearby devices” (Android 12 and newer): it learns of the connection to the car over Bluetooth, searches for no devices and remembers none. After the update the introduction shows this step once. Checked with Google's car simulator, not yet in a real car.
- The message shown with the button while the car is connected goes away after the drive too.
- “Last heard” also records when the message was shown with the button or by itself, what held it back, when it was read aloud and when it was removed.

### Fixed

- The Android Auto voice message never appeared by itself in a real car: it waited for the car screen of the app, which Android Auto only opens for apps installed from the Play Store.

## [0.15.6] - 2026-12-29

### Added

- Moving to a new device is now intended and limited: with Android's direct transfer from the old device the finds and settings come along, crash reports do not. Nothing goes to Android's cloud backup.
- A country said or typed alone counts if its plates show no region (“Italy”, “Netherlands”); one with regions (“Austria”) is selected, and the car and the assistant ask for the place. The live search lists the country first.
- The name of a place can stand in front of the rest of a plate: “München AB 123” is M AB 123, “Rosenheim A 12” is RO A 12.
- More everyday ways to say a find: “Schreib Miesbach auf”, “Trag HH ein”, “Add Berlin”, “I just saw a plate from Berlin”, “Dresdner Kennzeichen”, “Ein Auto aus Norwegen”, “Schweizer Kennzeichen aus Bern”.
- Number words count as the number of a plate: “M A B eins zwei drei”.

### Changed

- Letters spelled or written without a gap are cut where they give a whole plate: “Siegfried Anton Berta 12” is S AB 12. If there are several ways (“MAB123”: München or Mannheim), or a gap says otherwise (“SAB 12”), the app asks.
- Without a home country the app starts on the country of your device's language region, else on the one with the most codes, no longer on the first in the alphabet (Belgium in German, Austria in English). The car, the assistant, the “Say a plate” shortcut and shared text choose the same way (without a home country they took Austria).
- The step “Your home country” of the introduction lists that country first; it is still yours to choose.
- The capture page has the input field for every country, also for those without regions; “Mark as seen” stands under it.
- “Skip” in the introduction leaves the check for updates off if its step was not shown yet; it can be switched on in the settings. Who has been through the introduction, or already uses the app, keeps their setting.
- Importing and exporting no longer block the app; the buttons are locked meanwhile. “Backup saved” appears only when the file is really on the storage, and a file that could not be completed is removed.
- An import refuses files of more than 20 MB with a message of its own.
- “Rank as app icon” changes the icon when you leave the app; Android closed the app when it changed while in use.
- “Remember places” shows as off while the permission is missing, for example on a new device.
- Back on the tabs “Collection” and “Progress” leads to “Capture” first; a second Back leaves the app.
- Numbers from 1,000 are grouped as the app language writes them (“1,409”), in the app, the widget, the shared picture and the car.
- A button that switches something on (search, filter, online map) shows it by its shape too, not only by its colour.
- The app starts faster, above all with many finds. The small maps of the latest finds follow a moment after the page.
- Under “Licences” every source says how old its data is (retrieved, checked, the source's own status or a revision), in the app's language; where nothing proves a date, it says so.

### Fixed

- A code with only a number behind it is no longer stored as a country that merely writes its plates like that: with the Netherlands selected “SAB 12” was counted as Finland and “B 1234” as Luxembourg. The app asks now, and Germany is among the choices; the live search lists the code too.
- “Italien”, “Belgien” or “Netherlands” no longer store the German diplomatic plate of that country. A diplomatic plate now always needs a word for it (“Diplomat Italien”, “Diplomat Angola”) or its code (“0-65”).
- Places are found as people write them, also in the search of the collection: “Rostock”, “Frankfurt am Main”, “Sankt Wendel”; and codes with ae, oe, ue: “toel ab 12” is TÖL.
- A full storage no longer crashes the app. It says that nothing was saved, the finds saved so far stay, a note being written stays in its field, and Undo is offered again. The car and the assistant say so too.
- Finds that cannot be read for a moment are no longer at risk of being replaced by an empty collection.
- A deeply nested file no longer overflows the import.
- The online map no longer writes to the system log which parts of the map it could not load.
- TalkBack reads each row as one button with its name, numbers together with what they count, and the state of switches and stickers. Flags, progress bars and drawings are no longer read.
- With large text the number stays inside the progress ring, dates and country names are no longer broken in the sticker book and the list of all countries, and sticker symbols and sample plates keep their size.
- Messages at the bottom of the screen and error colours use the colours of the app (they were purple).
- After “Not saved” the typed plate stays in the capture field.

## [0.15.5] - 2026-12-27

### Changed

- A plate of a country you have not selected is looked up in the car and by the assistant as well, as in the capture field. If several countries write plates like that, the answer names them and asks you to say the country too.
- A plate that several countries write alike is asked for instead of counted for the wrong one: “B 123 ABC” is Bucharest or Bregenz, not Belgium.
- A new French plate (“GS-516-KF”) shows no département. With France selected the app asks, instead of storing a place in another country whose code it looks like. In the car the answer asks for the place or the number at the edge of the plate.
- A road is no plate: “Stau auf der A 8” finds nothing now, instead of asking for Augsburg.
- “Last heard” also shows a plate that was found in another country.

### Fixed

- A code said with its own place is found: “HH Hamburg”, “MB wie Miesbach”, “Paris 75”, “Département 75”.
- A country on the way or near no longer decides whose plate it is: “Kurz vor Belgien M AB 123 gesehen” is München.
- Questions and sentences about a place store nothing: “Welches Kennzeichen hat Miesbach”, “Berlin hat ein neues Kennzeichen”.
- “Das Kennzeichen ist Hamburg” is stored, not only offered.
- A piece of a foreign plate is no longer taken for a plate: “LX-UR-09” is not Uri, “ZH-219-D” is not Zürich.
- “LU AB 1234” is Ludwigshafen and “S ABC 123” is Salzburg, not Luxembourg and Sweden.
- Plates of the selected country in a form the app does not list are found by their code (“CBR 7C” in Poland, “LJ A1-23B” in Slovenia).
- Any word can be the example of a letter: “B wie Bus”, “M as in man”.
- A place of another country comes before one that only sounds like it: “Zürich” said with Germany selected is Zürich, not a choice of Aurich and Norden.

## [0.15.4] - 2026-12-27

### Changed

- In a sentence a code counts only where it can be recognised as a plate: as a whole plate (“M AB 123”), with a number (“MB 12”), spelled, or as all there is besides words like “I saw” or “the plate is”. Everyday words that are codes too (“da”, “in”, “um”, “so”) no longer store a find: “Da vorne steht ein Auto” is not Darmstadt.
- Where it is not clear, the app asks instead of storing: “MB da vorne”, “Stau auf der A 8”, “ein SLK 200”. In the car the answer says how to confirm it (“plate MB”).
- The country a car is in no longer decides whose plate it has: “Das Auto in Österreich hat das Kennzeichen M AB 123” is München.

### Fixed

- A plate named before the word for it is found: “M ist das Kennzeichen in München”, “MB plate on the red car”.
- “Das Kennzeichen da vorne ist M AB 123” and “Um 12 Uhr habe ich das Kennzeichen M AB 123 gesehen” are M, not DA or UM.
- A part of a foreign plate is no longer taken for a German one (“Kennzeichen CJ 12 ABC” is Cluj in Romania, not C).
- “Angola” is the diplomatic code of Angola, not A for “Angela”.
- The town a code comes from is found when typed or spoken, not only in the suggestions (“Kehl”: KEL).
- A start country without regions is no longer counted for any words said in the car, only for a plate, and “Last heard” shows it.
- The link to OpenStreetMap on the map says so when the device has no browser instead of closing the app.
- The English help and introduction name a place the app knows (Hamburg); “Munich” is only known as München.
- The title of a crash report on GitHub is made without the messages of errors, like its text.

## [0.15.3] - 2026-12-26

### Fixed

- A backup always comes back whole: finds with an old date (before 2000) or a very high count were left out when it was imported again. A number that is no date (2025) now costs only the date, not the find.
- A spoken name (“Rosa 1234”) that the selected country does not know is no longer counted for a wrong country.
- In a sentence with two countries the one behind the plate counts (“the car here in Germany has the plate W 1234 from Austria”), and “Zürich is the plate in Switzerland” is Zürich again.
- What leaves the device of a crash report is checked more strictly, so that no part of an error message with several lines gets through.

## [0.15.2] - 2026-12-26

### Changed

- A typed first name that is a plate too (“PAUL 12”: P for Paul, or PA-UL 12) offers both. Spoken, a name still stands for its letter.
- While you type, a first name shows its letter and the places that start with it (“Karl”: Köln, and Karlsruhe).

### Fixed

- “M ZO 123” is München again, not Mainz: the series letters ZO were taken for the name Zoe.
- A country named after the plate counts in longer sentences (“the car over there has the plate W 1234 from Austria”).
- “How does a licence plate work?” opens the plate guide.
- Import files: a code written as a number (75) is read, a number that is no date (2025) and impossible counts are listed as not matched.
- “All finds by day” shows a find without a first date on the day you saw it again, and “Details” in the message works there.
- A crash report leaves out the messages of errors when you report, share or copy it, because they could name a find; on the device you still see them. Crashes from before the update are no longer shown as new, and a report names the version that crashed.
- “Continue to the app” after a crash does not repeat an old action such as the voice input.

## [0.15.1] - 2026-12-26

### Added

- You can write your own import file, or let an AI assistant do it from your list: [the format is described here](docs/import-format.md). Dates may be written like `2025-03-01`, everything but the code may be left out.

### Changed

- Importing a Plate Quest file now lists the entries it cannot match instead of storing unknown codes unseen.

### Fixed

- “Import & export” can be scrolled, so the details of a large import are reachable.

## [0.15.0] - 2026-12-26

### Added

- After a crash the app shows on the next start what happened and offers to report it: as a filled-in GitHub issue, by sharing or by copying. Nothing is sent by itself. All reports are under Settings, “Crash reports”.

### Fixed

- A device without a browser or file picker shows a message instead of crashing on a link or on “Import”.

## [0.14.0] - 2026-12-26

### Added

- “All finds by day” on the capture page: every find of today and of every day before, across all countries. A find you saw again later also stands under the last day you saw it.
- Ask how plates are built: “How do plates work in Austria?”, spoken or typed, opens the guide of that country. In the car and through an assistant the answer is the text about its plates.
- The entry field has a button that empties it.

### Changed

- Spelling understands more: common first names (“Marie Anton” is MA), other spellings (Ulrich and Ullrich, Sophie and Sofie, Viktor and Victor), single letters mixed with words (“M Berta 12”) and “M as in Martha”. When a spoken word is in no alphabet, the codes its first letter would give are offered, never taken.
- Spelling also works after words such as “plate” in the middle of a sentence (“the car over there has the plate Martha Berta 12”), and “country” (“Land” in German) may stand in front of a country’s name.
- “Recently found” lists five finds instead of three.

## [0.13.1] - 2026-12-25

### Fixed

- The Licences page no longer crashes while a country is switched off.
- Codes that are also everyday words (OF, SAW, SEE, WAR, EIN, AN, DE, FOR, IS) were dropped from a typed or spoken plate: “OF AB 123” was stored as AB. They now stay when a plate follows them, also when the country is named (“OF AB 123 aus Deutschland”).
- “Åland 12345” counts for Åland instead of Finland, and a country counted by its name is now announced with Undo.
- Importing finds without a date no longer replaces the real date of a find with 1 January 1970; such a find shows “Date unknown”. More date formats are read (“2025-03-01”, “01.03.2025”, with a time or a time zone). If an earlier import damaged your dates, import an older backup again: the real date wins.
- Finds of a switched-off country no longer count in the statistics, achievements, day streak and trip summary. Åland no longer counts as abroad when Finland is your home country.
- After the introduction the app showed “No country packs installed yet.” when your home country was switched off.
- “Reset settings” takes effect at once, without a restart: switched-off countries are back, the language changes, the last heard sentences are gone, and the update check is on again as by default.
- Sharing the map no longer lists achievements when ranks and stickers are switched off.
- The map shows the whole area again when you choose another state or country, instead of staying zoomed in.
- The “Last heard” list is translated.
- With a system language the app is not translated into (French, for example), country names and dates were in that language while the rest was English, and for some countries the text about their plates was missing. Everything is now in one language: the first of your system languages that the app has, otherwise English.
- Turning the phone no longer loses the search text and filter of the collection, the choice of list or map, and the text typed on the capture page.
- Turning the phone also keeps what is open: the details of a find (as a sheet or next to the list) and the note you are typing, explanations, the choice of a state or code on the map, a sticker, the details of an import, and the result under “Try a sentence”.
- The cursor stands at the end when you open a note, not at the start.
- The clock and the symbols of the status bar are readable when the app is set to dark while the system is light, and the other way round.
- “Autriche” is recognised as Austria, like the other French country names.
- A change of the system language while the app is open also reaches the country names.

### Changed

- The map in the details of a find can be zoomed and moved right there (two fingers or the buttons); the window with the big map is gone.
- The file with your finds is written more safely, and the state before the last change is kept. If the file is ever damaged, the app starts with that state and tells you, instead of not starting at all.
- Passport: codes you have not seen yet are easier to read, and screen readers say whether a code was found.
- A note is saved after a short pause in typing and when it is closed, no longer after every letter.
- The car screens build faster.

## [0.13.0] - 2026-12-25

### Added

- Poland, with a code for every powiat (county) and city with county rights (410 codes; Warsaw has one for most of its districts) and the former code NOG as a bonus, on a map of the 380 powiats. The codes come from the English Wikipedia (CC BY-SA 4.0, checked against Wikidata), the powiat of each code from Wikidata (TERYT codes), the boundaries from the State Register of Borders (GUGiK PRG, free for any use). Plate kinds: electric, classic, temporary and export, testing, dealer, personalised, diplomatic, service and military.
- Slovenia, with its 11 registration areas (LJ, MB, KP …) on a map of the 58 administrative units they are made of (GURS, CC BY 4.0). Plate kinds: export, diplomatic, police.

### Changed

- The app targets Android 17 (API 37) and release builds shrink unused resources.
- Android Auto: the “Last heard” list under “What you can say” now records how far the car connection got (service started, host checked, session requested), to find out why the car app start is not always detected.

## [0.12.0] - 2026-12-17

### Added

- Countries you do not want to collect can be switched off: Settings, Collecting, “Countries to collect”. A country that is off disappears from the country chips, the collection, the progress, the widget and the car; its finds stay saved and are back when you switch it on again. The last country cannot be switched off. The introduction mentions it in one line.
- Norway and Slovakia, each as one find (Slovakia’s plates carry no district since 2023; Norway’s series follow registration areas that are not listed), with their plate kinds (Norway: electric, green, diplomatic, dealer, off-road, competition, military, export and tourist, personalised; Slovakia: electric, diplomatic, dealer, temporary, import, personalised), checked against the English Wikipedia articles (CC BY-SA 4.0).
- The sample plate of Norway shows the blue strip without the circle of stars (`"stars": false`).

## [0.11.1] - 2026-12-17

### Added

- Import from two more apps: “Kennzeichen” (JSON backup or CSV) and “Kennzeichenrallye” (CSV), next to “License Plate Collection”. The file chooser offers CSV files; what the app does not know is listed, not guessed. A country ticked in “Kennzeichen” counts for countries without regions; for Germany and the like the message says that it counts through its codes.

### Fixed

- The goal “Carinthia (AT) completed” read as if it were done while codes were missing: it is now “All codes in Carinthia (AT)”. The introduction headline is no longer hyphenated (“Kennzeichenat-las”).

## [0.11.0] - 2026-12-17

### Added

- Search by format: a whole plate typed in the capture field that fits no code (“1-ABC-123”) offers the countries that write their plates that way, with their flag. A country without regions (Belgium) is counted with one tap (with Undo in the message), or at once with Done when it is the only one; codes of the selected country always come first; a country with regions (France) is chosen, and you type its code next. The formats come from Wikipedia and are listed under Licences.
- A country without regions (Belgium, Luxembourg …) can be removed from the collection again: “Remove from collection” on its card in the collection, with Undo.
- The design gallery can be opened in every build: type “#galerie” or “#gallery” into the capture field. It now also shows the round tool buttons, navigation and switch rows, the state tiles and long names next to a small map.
- The screenshots in the README show the current design (German and English, and the Android Auto screens).

### Fixed

- The progress page: the streak is its own narrow card beside the numbers (countries, seen, this week), so the four no longer squeeze into one row.
- Android Auto voice input: the message never appeared in the car by itself, because Android does not pass Android Auto's connection notice on to an app that is not running. Now it appears when you open Plate Quest in the car, and “Say plate” on its car screen shows it again (Android Auto only offers messages that arrive during the drive). It goes away when Android Auto leaves.
- “Show the message now” asks for the notification permission when Android has taken it away (it did nothing then), and the Android Auto voice input switch shows “off” without it.
- The OpenStreetMap credit under online maps is a filled button like everything else you can tap.
- The message about a new find shows above the keyboard while you type (it was hidden under it).
- Suggestions always show the name in the app language; a search that matched the English name (“Ministry of Finance”) showed that one in German too.
- A sticker that a find reached is no longer kept as reached when the find is removed or undone and the sticker is lost with it: reached again later, it is celebrated again and shows the right date. Undoing the removal puts it back.
- An Austrian plate is no longer split like a German one: “AB-123-CD” is no code “A” (federal bodies), because no Austrian plate has letters, digits and letters after its code.
- A Belgian plate such as “1-ABC-123” is no longer read as a Czech one (Prague, “A”): a Czech plate has one or two letters after its first digit.
- The shared picture shows the outline source in the app language (it was always English).

## [0.10.0] - 2026-12-17

### Added

- The collection header stays the same when you switch between list and map: only the search button slides out; the filter button stays and picks the state on the map (the chip above the map is gone, the shown state stands next to the count), so the map gets more room.
- Voice input is more robust: words around the plate (“Kennzeichen …”, “the plate is …”) are left out, a country named in the sentence (“Luxembourg AB 1234”, “AB 1234 Austria”, “DE M AB 123”) makes the app look in that country, small mishearings of a place name are forgiven, and single letters heard apart before digits (“Z H 123456”) are one code. It applies to the capture field, the microphone, the car reply and assistants.
- A page “What you can say” (Settings, Voice input): what you can say, a field to try a sentence that shows step by step how it is read, and the last sentences that were heard.
- Setting “Gamification” (Settings, Collecting): off leaves the plain collection with the statistics; no ranks, stickers, streaks, confetti, vehicle rides, rank icon or rank in the widget. Finds and stickers stay and come back when it is switched on again.
- Setting “Feminine forms” (German): the ranks as Fahranfängerin, Beifahrerin, Pendlerin, …
- Plate kinds with their own look: the sample plate of a kind can show another text or no EU strip (Bulgarian electric EA, Spanish diplomatic CD, consular CC, international organisations OI and temporary P, Finnish diplomatic, Irish ZV and ZZ, Hungarian diplomatic, Lithuanian electric and historic, Dutch diplomatic, Swedish diplomatic, French temporary WW, Luxembourg historic without the strip). Formats come from the English Wikipedia and were checked against the DGT, Traficom and Revenue pages.

### Changed
- Wording checked in both languages: “code” where the letters are meant, one word each for the areas on the map, “Check for updates”, “seen again” and on/off; the real seal on a German plate is no longer called a sticker; sources, licences and outlines on the licence pages are in German too.
- A long name in a list stays next to the code and the small map as long as it fits there in up to three lines without splitting a word.
- What a data source is used for (Sources and licences) is shown in German too.
- The update check (one question to GitHub's release list at every start, nothing is downloaded) is now on by default; a choice you made yourself stays. After the update a page of the introduction says why and has the switch to turn it off. The app asks the network only once the introduction or that page has been seen.
- With a very large font (200 %) nothing splits words any more: choices of two or three options stand one under the other, switch rows give the title the whole width with (i) and switch below it, the statistics show two numbers per row and the navigation labels stay on one line.
- The import message counts in the right number (“1 find”, not “1 finds”).
- Screen readers announce the welcome page after an update with its version instead of a placeholder.
- Screen readers read the country name on the country chips even when the chip shows only the code.
- Capture: while typing, the page is only the field (back arrow inside) and its suggestions, the bars leave; suggestions and "pick one" are tappable filled rows without a card; the hint is "Code or place".
- Progress bars and rings: the wave stands still.
- Progress: the rank has its own block (title, bar, "N more to reach X"), the streak is a fourth column in the numbers card, "Next goal" replaces "Next stickers" and "Latest stickers", the ring is wavy.
- Settings: theme and language are connected button groups (symbols only at normal font size), "Female forms" sits under the language, repeat introduction/reset/export/import are pills (reset app in the error colour).
- List rows that open something (codes, finds) are filled, rounded surfaces with a gap between them, so they read as buttons.
- Share is the same round button at the top right everywhere (find detail, map, progress card, trip result).
- Map: fills the free height and is always seen complete; zoom and base map are round buttons on the map, share sits in the header row; a chosen state shows only its own districts (outline: none found, hatched: some, filled: all); progress and state filter share one row; the state sheet has filled, tappable rows.
- Map: the state chips are one filter chip with a drop-down that opens a sheet (a row per state with its progress); header icons are round tonal buttons.
- Collection: one tile per state with a wavy progress ring, opening a page with that state's codes; search and filter are icons; list/map is a connected button group; the progress bar is wavy again.

- A find is announced in a snackbar with a “Details” action (“EBE Ebersberg · 5 of 151 in Bavaria”, or “RO Rosenheim found again” for a repeat) instead of a result card under the field; the keyboard stays open for the next code, and Details opens the detail sheet.
- In lists the origin town is plain text; the coloured code letters are only in the detail.
- The detail of a code is calmer: name under the badge, the map without a source line (the map credit sits on the map), the facts as one dense list (state, origin, how often, first and last date, place), the note as one quiet row that opens its field when tapped, full-width buttons (remove in red), and all sources and licences together at the bottom with a link to the licences page.
- Long names are no longer a wall of text: a special plate of one state drops the state in front of its name (“Innenministerium (mit Polizei)” under the state), list rows may use two lines, and the capture result and the detail sheet put the name under the badge with the full width.
- Explanations sit behind an (i) button that opens a sheet; under a setting only one short line remains (settings, map, ranks, passport, introduction, trip). Every button is a pill; two- and three-way choices are connected button groups. Code badges are centred and show a check when found.
- Calmer pages: “How plates are built” is one row on the capture page (the plate is on the guide page), the state headers in the collection are plain rows instead of tinted blocks, the three numbers on the progress page share one card, “Latest stickers” shows two, and hidden parts under the capture field leave no gap.
- Without a home country the app starts on the first country by name (the one the chips list first), not on the first of its internal list.
- Åland is shown with Finland: no chip or country card of its own; Finland's capture card has a button for an Åland plate, its collection shows both, and an Åland find counts as a bonus of Finland (it no longer counts as a country of its own). Earlier Åland finds are kept.
- One date format everywhere (medium, in the app language); the latest finds say “5 minutes ago” or “3 hours ago” only for the first day, then the date.
- Searching for “mue”, “Muenchen” or “koethen” finds München and Köthen, in the capture field and in the collection.
- The group of nationwide codes (“Bundesweit”) shows how many of them were found.
- Texts use one word for rewards: “sticker” (German: “Plakette” instead of a mix with “Sticker”).
- A calmer, more uniform look: one flat card style everywhere, flat progress bars, the same row for a code in the capture list, the collection and the map dialog (code, name in one line, a check where found and missing are mixed, a small map or the flag), and one rule for buttons (filled, tonal, text).
- Sub-pages (settings, voice input, plate guide, all countries, …) have a back arrow with the title on the left and fill the screen; the bars at the top stay in place. Back always returns to the page and settings group you came from.
- In the collection the state chips are only on the map (the list has its state groups); countries without regions have no list/map switch. Empty filters and searches say so instead of showing nothing, and “Nothing found” on the capture page is a card.
- Clearer symbols: own icons for import & export, day streak, resetting, the first-seen date, the car, sounds and vibration; the result card removes a find with a bin instead of an undo arrow; resetting and the introduction are rows in the settings.
- After an update the app opens with a page that welcomes you in the new version and lists what changed, followed by the introduction steps that are new since; this replaces the changelog dialog.
- The introduction has a step “Bring your finds along” (import of a backup) on a first start with an empty collection; it also offers the switch for the playful features.
- “Chill mode” became the switch “Day streak” (on counts the streak, off leaves it out), so the game can stay on without a streak.
- Countries without regions show only their status (seen on …) in the collection; “How plates are built” stays on the capture page.
- In the plate guide the numbers stand under the plate, which keeps its normal shape; each kind has its plate on top and the text below; the German kinds show E, H and the stacked months of a seasonal plate; the European strip has proper stars.
- Data folders renamed: `assets/i18n` is now `assets/texts`, `assets/map` is `assets/basemap`, and the outlines are `shapes.json` with one district per line (was `geo.json`). The format is described in `docs/data-format.md`. No stored data changes.
- The remaining text buttons outside dialogs are pills now (introduction: Skip, Back, Next; import details; “Open release page”; GitHub link; clear the voice log). The “Removed · Undo” message also shows on the state page.
- Dark plates (black, dark blue) get an edge in the theme’s outline colour in dark mode, so they no longer vanish on the page.
- One word per thing: a country without regions “counts as one find” (was “entry”), the statistic is “Seen” (was “Sightings”), the German voice help says “Kürzel” instead of “Code”. The terms are listed in `CLAUDE.md`.
- Plate texts say “vehicle” (Fahrzeug), not “car” (Auto): a plate identifies a vehicle, which need not be a car.
- Predictive back: the back gesture shows the page shrinking and following the finger before it returns (Android 13+ with the gesture preview switched on). Off with “Remove animations”.
- “Feminine forms” (German) now also covers the sticker names “Kennzeichen-Poetin” and “Frühaufsteherin” and the hints that name the first rank.
- One spacing ladder everywhere (4, 8, 16, 24 from `Spacing`): the same margin to the screen edge on every page, the same padding inside cards, the same gaps between blocks, rows and cards. In the map header the state chip and the count wrap onto two lines instead of being cut; the numbered discs of the plate guide are no longer clipped at a large font size.
- Every row that opens a page or switches a setting is a filled, rounded row (Settings and its pages, the links on Progress), so it is recognised as a button. The settings pages have the same side margin and the same gap between rows as the other lists.
- One motion scheme (`Motion.kt`): the top and bottom bars fold away while typing, the switch between list, map and a country fades instead of jumping, and every fade and spring uses the same durations. All of it stays still with “Remove animations”. “More” in the introduction is a chip, and every tappable row in the detail sheet is filled.
- The detail sheet no longer lists sources; one row “Sources and licences” opens a page for that find (data sources with licence and what they cover, the outline, the online map if it is on) with a link to all licences.

### Fixed

- A plate that starts or ends with a country's strip letter (“B AB 1234”, “S AB 123”, “M AB 123 E”) is read as a plate of the selected country first, not as Belgium, Sweden or Spain.
- A place heard slightly wrong is only offered as a choice (“did you mean”) and only for speech; typed text and the live search never guess, and nothing is marked on a guess.
- The live search reads a typed sentence like a spoken one only when it has several words, so typing stays fast.
- Voice input in the car, from assistants and from the app now falls back to the other country that knows the plate, using the sentence without its filler words.
- The voice log keeps the entries of the car, the connection and the app together (one writer) and is read again when the page opens.
- “Feminine forms” follows the language chosen in the app, not the system language.
- Importing a backup inside the introduction no longer ends it.
- After an update from a version that had no introduction (e.g. 0.5.x) the whole introduction is shown once; only what is new in it was shown before, and nothing at all when the version before was not stored.
- Plaques that count as reached but were never logged (finds that came in through an import or a restore) are added to the log and dated by replaying the finds; the ones that stayed undated before are tried again.
- Letters heard as separate words (“M E”) are read as one code (ME, Meißen) instead of the first letter alone.
- The plate guide shows each kind of plate as its text says: Belgian diplomatic plates start with CD, Estonian ones are white on blue, Portuguese ones are red without the EU strip, and the Finnish historic, Italian CD and EE, Luxembourg CD and Romanian CD and temporary plates have their format. The look of the kinds now sits in each country's `pack.json` (`plateKinds`, by stable id) and not in the translations; tests check that text and picture agree.
- State body plates in the lists (NRW 5, BWL 4, ...) show the outline of their state instead of the whole country; nationwide ones (BD, army, diplomats) still show the country.

## [0.9.1] - 2026-12-15

### Changed

- Lint is clean: documented exceptions in `app/lint.xml`, KTX extensions, plurals for counts, `androidx.car.app` 1.8.0.
- “How plates are built” opens a page of its own: the sample plate with numbered parts and one line for each, a small plate in its own colours for every kind of plate, and the description last.
- The rank colours follow the usual rarity order: grey, green, blue, purple, orange, red, gold (before: grey, green, orange, blue, purple, red, gold).

## [0.9.0] - 2026-12-15

### Added

- Plaques remember how they were earned: “Reached with M on 3 Nov 2026” in the sticker dialog and under “Latest”. Plaques from before are worked out again from the finds in the order they were made; hidden stickers show “Date unknown”.
- The live search on the capture page also finds places and codes of other countries (with the flag), and a plate that only another country knows is added there.
- State chips in the collection: the list shows one state, the map fits it and hatches what is still missing; completed states have a check mark.

### Changed

- The country chips are sorted (home country first, then by name or code) and the selected one is scrolled into view.

## [0.8.0] - 2026-12-15

### Added

- Settings: switches for confetti and vibration feedback; a small confetti for every new plate (the big one stays for achievements); “Reset settings” keeps all finds.
- Åland as its own country (plates start with ÅL). The plate info card lists kinds of plates (electric, seasonal, historic, …) for all countries but Åland (from Wikipedia; what the sources disagree on is left out).
- Introduction: the summary rows lead back to their step. Long-press a country chip to see the other spelling (name or code).

### Changed

- The rank page plays a vehicle sound only when a rank is tapped. “Show the message now” appears on the capture page only while a car is connected. “How plates are built” is always folded at first. Hint texts no longer say “Off by default”.
- Region sheet, rank colours, sticker filter and several texts polished; Hanau, Rodgau and Bremerhaven are on the map.

## [0.7.3] - 2026-12-15

### Changed

- Vehicle sounds reworked again.

## [0.7.2] - 2026-12-15

### Changed

- Vehicle sounds reworked.
- The tap on the vehicle on the Ranks page no longer shows a touch ripple.

### Fixed

- In the parade every vehicle makes its sound (before only the first one did). The more vehicles sound at once, the quieter each one gets, so that together they do not clip.

## [0.7.1] - 2026-12-15

### Added

- On the Ranks page the sound of your vehicle plays once when the page opens and again when you tap the vehicle (with the switch “Surprise sounds”).

### Fixed

- The vehicle sounds and the confetti sound follow the media volume of the phone (before they used a stream the volume keys did not control and were far too loud) and are quieter overall.
- Several vehicles can sound at the same time; the sound of a second vehicle was missing before. The sirens glide smoothly now (the ambulance alternates two notes, the police car wails).

## [0.7.0] - 2026-12-14

### Added

- Sticker book: every achievement is now a “sticker” in the style of a car plaque. Milestones (like 100 finds), collections (like “Bavaria complete” or all one-letter codes), a seal for every completed country and hidden stickers live on one page, the sticker book, in four groups. Open stickers are grey and show their progress; earned ones turn to colour. A rank by number of finds (Learner driver to Plate legend) shows on the progress card. Milestones show one to five symbols the higher the level (one centred, two side by side, a triangle, a diamond, a pentagon), state collections show the flag of their country.
- Eleven more touches: gold plaques for the rarest stickers (bonus plates and the highest level of every row); a day streak (🔥, shown on the progress page, with milestones at 3, 7 and 30 days; missing a day only ends the current streak, nothing is taken away); a passport page per country with a stamp for every plate code; every new rank starts its own vehicle, which also drives along the road on the Ranks page; the shared progress picture shows the goals as plaques.
- Trip mode (off by default, Settings, Collecting): a Start/End trip card on the capture page; at the end it sums up “12 new plates, 3 new countries” and shares it as text.
- Chill mode (Settings, Collecting): switches the day streak off (the line and its stickers).
- “Rank as app icon” (Settings, Appearance, off by default): the launcher icon changes its colour with your rank. The icon also has a themed (monochrome) layer for Android 13 and later.
- The introduction has a new step “Your way of playing” (day streak, trip mode, rank icon, widget). After an update the introduction opens once with only the steps that are new since the installed version.
- Home-screen widget with your rank, your number of finds and what is missing for the next rank.
- The sounds have their own settings group “Sounds and effects”, with a separate switch for the surprise sounds.
- A tap on a sticker shows it large with its status. The Ranks page shows dots with only the current vehicle; the road moves under it and starts at the stop before.

### Changed

- The Ranks page is a road from one stop to the next: on foot, by bike, tractor, car, lorry, sports car, and a golden classic car standing on the finish flag at the top rank (no road after it). The road runs in one piece from the previous stop to the next and fades out at both ends.
- The app icon shows “EU” on the plate instead of “MD”.
- Tidier progress page: it shows only the selected country (its card and the stickers closest to done) and the latest stickers; everything else is one tap away: All countries, the sticker book and Ranks (the road from Learner driver to Plate legend with a car on your current stop). The app remembers the order in which stickers were earned.
- The “pit stop” surprise: a vehicle, drawn from above, drives a straight line across the screen in a random direction (every five taps start another one, and several can drive at the same time), leaves two tyre stripes that fade away, and makes its own engine or siren sound (the same switch as the confetti sound; silent when the phone is on silent or vibrate).
- More life, little noise: the three main screens and the settings pages slide a tenth of the width with a fade when you switch; the result card unfolds; the rows of the collection list slide when a group opens; progress bars and the overall ring ease to their value from empty with a soft spring. Bars under way are wavy (Material 3 Expressive): the wave builds up once while the bar fills and then stands still; empty, started and complete bars have the same thickness. Everything that used to pop in or out (live preview, hints, update card, car message button, plate info, map credit, update status) now fades and unfolds, the foldable chevrons turn, and the settings groups slide like the other pages. Nothing moves when the system has animations turned off.
- The top bar leaves with a scroll down and returns with the first scroll up (Material 3 “enter always”).
- Removing a find (from the details or the result card) shows “… removed” with **Undo**, which restores it exactly (count, dates, note and place); the details close so the message is visible.
- Windows 600 dp wide and more (tablets, foldables) get a navigation rail instead of the bottom bar, capture and progress stay in a readable column, and from 840 dp the collection list shows a region's details next to it instead of in a sheet (Material 3 list-detail).
- Screen readers hear that a region in the list is found (before only its colour and a silent tick told); the map attribution link has a 48 dp touch target and a button role; the plate-info card announces fold/unfold.
- In the collection list the country chips, the list/map switch, the search field and the filters scroll away when you scroll down, so the list has more room, and come back at the first scroll up, not only at the top of the list.

## [0.6.1] - 2026-12-14

### Changed

- The settings are a short list of groups (Look and language, Collecting, Location/maps/updates, Android Auto, Data and about); each opens its own page, and Back returns to the list. The introduction and reset buttons stay at the bottom of the list.

### Added

- “Report a problem or suggest something” on the settings start page opens the project's GitHub issue page in the browser, with the app, Android and device version in the text field. The app sends nothing itself; issue templates for bugs, wrong data and ideas are in `.github/ISSUE_TEMPLATE/`.
- On the first start after an update a dialog shows what changed since the version that was running before (“What's new”, with a button to the full list). A fresh install shows nothing; an update from a version without this feature shows the current version's entry.

## [0.6.0] - 2026-12-14

### Added

- The confetti is shot up from three horns at the bottom edge, lasts about five seconds and hides the keyboard so it can be seen, and comes with a short party-horn sound (synthesised in the app; silent when the phone is on silent or vibrate; a switch in the settings turns it off). A dialog opens a moment later and says what the confetti is for (“Visit 10 countries”, “Tyrol (AT) completed”).
- “Show all collection goals” on the progress page lists every goal, finished ones first; before only the started ones were shown.
- Optional update notice (off by default): at every start the app asks GitHub for the newest release and, if it is newer than the installed one, shows a card on the capture page with a link to the release page. Nothing is downloaded or installed (installing needs the user, and the app asks for no install permission). The introduction has a step for it.
- “Check for updates now” in the settings asks GitHub at once, also while the automatic check is off, and says whether there is a newer version. A link to the project on GitHub sits in the settings and in the introduction. This is the second use of the INTERNET permission (besides the online maps); GitHub sees the IP address.
- Small first achievements: “Find 5 origins”, “Spot 5 plates”, and three firsts: a plate from another country than the home country, a find with its place saved, and the same plate seen twice.
- “Reset app” at the end of the settings (with a confirmation): deletes all finds, saved places and settings on the device and starts the introduction again.

### Changed

- The dialog after the confetti is titled “New achievement” (or “New achievements”) and lists what was reached, without an introductory sentence.
- The summary at the end of the introduction says “saved” instead of “remembered” for places (German: „gespeichert“ statt „gemerkt“).

## [0.5.2] - 2026-12-14

### Added

- The “What's new” page has a short German summary per version (`CHANGELOG.de.md`) when the app is in German; other languages show the full English list.

## [0.5.1] - 2026-12-14

### Added

- “What's new” page in the settings shows this changelog (English), taken from `CHANGELOG.md` at build time.
- The country chips show the full names by default; a switch in the settings (and in the introduction's home country step) changes them to the codes (DE, BE, ...).
- The introduction has a page of tips of its own and a last page that tells the settings you chose in plain sentences (language, home country, names or codes, places, online maps, car voice, look).
- The “Show the message now” button is on the capture page too, so it can be reached without the settings. Both buttons are only shown while the Android Auto voice input switch is on.

### Changed

- “Start country” is called “Home country” (“Heimatland”) in the settings, as in the introduction.
- Buttons that looked like plain text are real buttons now: the car message and “Show the introduction again” in the settings, “Show all” on the progress page and “Save place” in the details; the first two are wide with a symbol and at least 56 dp high.
- “Show the introduction again” moved to the end of the settings, under its own “Introduction” heading.

## [0.5.0] - 2026-12-14

### Added

- Android Auto voice message: the app listens for Android Auto connecting and shows the message when it does; when Android Auto leaves, it removes only a message it showed itself (one turned on by hand stays). This could not be tried in the emulator (the head unit does not start a session there), so it is untested in a real car: if it does not appear, use the new button.
- Button “Show the message now” in the settings (next to the Android Auto switch) puts the voice message on screen at once, for example after it was swiped away or the phone restarted.

## [0.4.0] - 2026-12-14

### Added

- Introduction in steps instead of the single first-start screen: welcome (with the language), home country,
  places, online maps, Android Auto voice input, appearance and a page of tips. One decision per page, each
  with what it means (what is stored, which permission is asked for, what the map server sees); swipe or use
  the buttons, “Skip” keeps the defaults. Screen readers hear “Step 3 of 7: Remember places?” on each page.
- Quick settings tile “Car voice input”: shows or hides the Android Auto voice message without opening the app (if the notification permission is missing, the tile opens the app).
- Partly collected districts are hatched on the collection map (and in the shared progress picture): a district with several plate codes (Sofia: C, CA, CB; in Germany and Austria old and new codes of the same area) is only filled once all its regular codes are found. Tapping such a district asks which code to open. Special and retired codes never count.
- The result card after a new find shows how far its state or country is (“26 of 151 in Bavaria”, a bar,
  “Bavaria complete!” for the last one).
- Four countries with regions and maps: Czechia (the region letter is the second character, “1A2 3456”), Romania (county codes), Bulgaria (province codes; the Cyrillic letters are typed as their Latin look-alikes) and Ireland (county letters after the year, “241-D-12345”; LK, TN, TS and WD from before 2014 as a bonus). Codes from the English Wikipedia (checked against Wikidata), names from Wikidata, maps from Natural Earth.
- Ten countries collected as a whole, as their plates show no region: Italy, Spain, Portugal, Hungary, Denmark, Sweden, Finland, Luxembourg, Lithuania, Estonia.
- A country without states shows its list directly, without a group to unfold.
- Confetti when a new achievement or collection goal is reached (skipped when animations are off).
- The state groups in the collection list start folded; only one is open at a time.
- AppFunction `collectPlate` (Android 16 and later): an assistant such as Gemini can hand the app a plate (“M AB 123”, “Martha Berta”, a place name) with an optional country; the find is stored and the answer says what was collected. Only system assistants may call it. Gemini itself lists only apps in Google's Connected Apps programme (Play release required), so for now it is ready but not reachable from Gemini.
- Assistant entry points: an app shortcut “Say a plate” (long-press the icon; it opens the speech recogniser at once, and an assistant can open it by name) and text shared to the app lands in the capture field (nothing is added without a tap). There is no official voice command for a free “enter plate X” in a third-party collection app, so this is the closest reliable route.
- State body plates: the digit after a state code is its own bonus entry (NRW 5 and NRW 6 interior ministry with police, NRW 8 interior ministry with civil protection, NRW 3 state chancellery, BWL 4, BYL 7, ...), 79 in all for the 13 states with their own code. Typing “NRW 5-1234” finds the entry. Source: German Wikipedia (CC BY-SA); NRW has a rule of its own, the other states only a recommended assignment, which the source entry says.

### Changed

- Live search: places that merely contain the text inside a word ("Altmarkkreis" for "kre") only appear when nothing starts with it.
- Small touches: the info card on the capture page lines up with the other cards and folds smoothly, progress bars glide to their value, a short vibration confirms a new find.
- Finds from the last minute say “just now”; a single sighting says “Seen once”.
- The sample plates of Czechia and Ireland are drawn as one piece (“1A2 3456”, “241-D-12345”) instead of
  with gaps around the code.
- The online maps text in the settings says where the map appears (beneath the regions and at saved places).
- "How plates are built" moved from the collection to the capture page, which leaves room for the list;
  the home country is always the first chip; the logo's left circle has no centre.
- README screenshots retaken (English and German).

### Fixed

- Finds stored while the app is open (the car's voice reply, an assistant) are no longer overwritten by the app's next save: all writes go through one locked read-change-write step, and the open app reloads when another writer stored something.
- The “Say a plate” shortcut and shared text no longer fire again after a rotation or a language change, and also work when a country without regions is selected (the home country, else the first country with regions, is selected first).
- The confetti no longer replays for an old achievement when the screen is rebuilt.
- Switzerland's cantons are listed directly instead of behind a folded “Other” header; a country collected as a whole shows its plate description in the collection tab instead of an empty list.
- Czech and Irish plates can be typed run together (“1A23456”, “241D12345”) or as speech splits them (“1 A 2 3456”).
- The progress line in the result card finds the right state when the plate was matched through a name in another language.
- A zoomed collection map can be moved up and down with a finger again.
- Back on the first page of the introduction (shown again from the settings) returns to the app, and the home country chosen in the introduction is selected afterwards.
- `add_specials.py --offline` no longer rewrites the German pack without its online-only special plates; `build_ne.py` keeps a hand-edited sample plate.
- Districts on the collection map can be tapped at every zoom level (a tap is no longer taken for a drag).
- The shared pictures show the app's name in the chosen language (Kennzeichenatlas in German).

## [0.3.1] - 2026-12-14

### Added

- Tapping the map in the details opens a large map with zoom buttons (and the base map when online maps are on).

## [0.3.0] - 2026-12-14

### Added

- First-start screen: choose the home country and the optional features (dynamic colours, places, online maps,
  Android Auto voice input). Installations that already have finds skip it. A button in the settings shows it again.

### Fixed

- The big result card after adding a plate disappears after a few seconds (or when typing again) instead of staying.

## [0.2.1] - 2026-12-14

### Fixed

- Settings switches are one toggle per row with the row's name, so a screen reader announces "Online maps, switch, off"
  instead of an unnamed switch; the whole row can be tapped.

## [0.2.0] - 2026-12-14

### Added

- Collection goals on the progress page: every state ("Vorarlberg (AT) completed") and the one-letter codes of a
  country, shown as the unfinished goals that are closest to done. Bonus codes never count.
- Bigger achievement goals (1000 origins and sightings, 10 countries, 2 and 5 completed countries, 25 states, 50 bonus codes).
- Signed release APK through `tools/build.sh release` (key in a local `keystore.properties`, not in git); arm64 only, about 17 MB.
- Live search on the capture screen: while typing, the origin that would be added is shown with its district
  map (tap to add it); the latest finds also show their district map with the country's flag in the corner.
- Special plate series for Switzerland (military, diplomatic, consular, administrative, garage) and France
  (garage, provisional, diplomatic, consular), from Wikipedia (CC BY-SA 4.0).
- The numbered BD plates of the federal bodies (BD 1 to BD 26) from the German Wikipedia (CC BY-SA 4.0); the
  same article confirms 0-1 to 0-4, which no longer rely on the maintainer's word.
- 58 more origin towns for German codes from the German Wikipedia (CC BY-SA 4.0), only where the
  capital letters of the article match the code.
- 62 more German diplomatic codes (Kosovo, Montenegro, newer states, international organisations 170 to
  199 and 300 and up) from the German Wikipedia (CC BY-SA 4.0, revision recorded as the source).
- Every country pack lists its sources (name, licence, what was taken, version, link) and every
  entry says which of them it comes from. The licence page shows the list per country and the
  detail sheet of a code shows its sources.

### Changed

- Data, texts and logo are now licensed under CC BY-SA 4.0 instead of CC BY-NC 4.0, so that
  sources under CC BY-SA (such as Wikipedia) and CC0 can be used. The code stays under
  PolyForm Noncommercial 1.0.0. Releases up to 0.1.0 keep the licence they were published under.

## [0.1.0] - 2026-12-13

### Changed

- Redesign in Material 3: three tabs (Capture, Collection, Progress), rounded shapes, icon
  buttons, less text. Themes System/Light/Dark and optional dynamic colours. Dedicated pages for
  settings, import/export and licences.

### Added

- The collection list shows the district shape of every plate code next to its row (countries with maps).
- Optional online maps (off by default), now with VersaTiles through MapLibre: the district shape of a plate code sits on a base map in the detail sheet (one map, light and dark style, German or English labels). A find's saved place is drawn only after tapping its coordinates; a separate button opens it in a map app.
- The "Karte" tab can show the same base map under the districts (own chip, only while online maps are on); roads are drawn faint. The district thumbnails in the list show a hint of the neighbouring districts.
- The large map in the "Karte" tab can be zoomed (two fingers, or the plus and minus buttons, which also work without gestures) and moved; the district outlines follow the map that is really drawn. The licences page names the map tiles, style, fonts and renderer.
  This adds the INTERNET permission; nothing is requested while the switch is off.
- New launcher icon and logo: the plate with a place marker.
- Seven more origin towns for German codes (seats of dissolved districts, from Wikidata, CC0).
- Android Auto voice input (optional, off by default): a messaging style notification that the
  car reads out and lets you answer by voice (“Martha Anton Berta”); the reply collects the plate
  and the answer says what was found. Also works on the phone. The app picks up new finds when
  it is opened. Needs the notification permission, only asked for when the switch is turned on.
- Read-only screens for Android Auto: progress per country, states with what is still missing, and
  the latest finds. Only Android Auto itself may connect. Declared as a places app, as Android Auto
  has no category for collections, so it is meant for own use through the developer settings.
- Import reads the place of the newest observation from “License Plate Collection” files.
- Optional places for finds: "Remember where I spot plates" (off by default, approximate location
  permission only when turned on, last known position rounded to about 1 km, removable per find,
  open in a map app).
- Import of an export of the "License Plate Collection" app; codes that are not known are listed.
- Share progress as a picture: a country map with the found districts, or all countries as bars.
- A note, the last sighting and a counter per find, shown in the detail sheet.
- Tap a district on the atlas map to open its details.
- Statistics (countries, sightings, finds this week, most seen) and achievements in the Progress tab.
- Share a find as a picture (map, code, name, origin, date) through the system share sheet.
- Voice input through the system speech recogniser; spelled-out letters work, several recogniser
  alternatives are tried.
- Backups now also carry the last sighting and the note; older backups still import.

- Project skeleton with the platform-independent `core` module.
- `PlateParser`: recognises the origin code from plates ("M AB 123", "MAB123"), place names
  ("Landkreis Miesbach") and spelled-out letters ("Martha Anton Berta 12").
- `Country` and `Atlas`: immutable collection of sightings with per-country progress and the
  list of missing regions; countries without regions (NL, BE) count as one item.
- `CountryPack`: loads a country pack (code, names per language, source, licence, regions) from
  JSON and rejects incomplete or duplicate data.
- `AtlasExport`: JSON export and import of the collection (the only way data leaves the app).
- Dependency-free `Json` reader and writer, so `core` stays pure Kotlin.
- Offline district map for Germany (BKG VG250, dl-de/by-2-0, simplified with shared borders kept):
  the result card shows the district polygon with a marker at the origin town, and the Atlas tab
  shows all districts with the found ones highlighted. `GeoPack` and `MapScene` are independent of
  the renderer and the projection, so tile based variants can be added later.
- Special plates as a bonus category (does not count towards the total): Germany (FZV Anlage 2:
  Bundeswehr, THW, police, state bodies, diplomats, ...) and Austria (Bundesheer, police,
  diplomats, ... from oesterreich.gv.at). Codes that are also regular ones (B, HB, W, ...) stay places.
- More German special plates: BD 4, BD 8 and BD 16 (FZV), the head of state plates 0-1 to 0-4 and
  the diplomatic country codes 0-10 to 0-201 (Berlin open data, CC BY, status 2012). The car
  screens list them under "Bundesweit" and "Diplomaten" and sort numbers numerically.
- A drawn sample plate per country in that explanation, with the real background colour (yellow
  in the Netherlands, red characters in Belgium) and the collected part underlined.
- A short explanation of how a plate is built for every country (collapsible, German and English),
  open by default for the Netherlands and Belgium, where it also tells why there is only one entry.
- Data layout: one folder per country (`assets/countries/<code>/` with `pack.json` and `geo.json`)
  and one file per app language (`assets/i18n/<language>.json`), so a new language does not touch the
  country packs; the sample plates are data in the pack. States are referenced by stable keys, so
  a changed state name does not break its translations.
- Codes shared by two states (BK) are listed in both states.
- List tab: all codes of the selected country grouped by state with progress per state, found
  ones marked, optionally only the missing ones. Bonus codes follow the regular ones of a state.
- More tab: start country, in-app language (system, Deutsch, English), JSON backup (export, and
  import that merges without losing anything) and the sources and licences of all data.
- Remove a mistaken entry from the result card or from the list (tap a row for details and
  mark or remove it).
- Packs for the Netherlands and Belgium, collected as a whole (their plates carry no regional code).
- Choosable start country (switch below the country chips, stored on the device).
- Offline maps for Austria (Statistik Austria, CC BY 4.0), Switzerland (swisstopo) and France
  (IGN ADMIN EXPRESS, Licence Ouverte 2.0). The overseas departments of France have no shape.

- Android app module: entry screen with plate input (typed), per-country progress and
  JSON persistence in app-private storage; English and German strings, no INTERNET
  permission, cloud backup and device transfer excluded.

- German country pack (716 codes) from the official KBA leaflet of 16 April 2026, built by
  `tools/packs/build_de.py`, which also cross-checks the codes against Wikidata and corrects
  three typos of the source (Kelheim, Rastatt, Bad Windsheim).

- Retired ("auslaufende") plate codes: `Region.retired`. They are recognised and can be
  collected, but count as a bonus, not towards a country's progress. The German pack now
  contains the 53 expiring codes of the KBA leaflet.

- Country packs for Austria (98 codes, oesterreich.gv.at, CC BY 4.0), Switzerland (26 cantons, BFS)
  and France (101 départements, INSEE, Licence Ouverte), each built by `tools/packs/build_<country>.py`
  and cross-checked against Wikidata.
- Plate codes made of digits (France): a number alone, or at the end of an old plate ("123 ABC 75").
- Country selection on the home screen: codes overlap between countries (BE is Beckum and Bern),
  so each country is parsed on its own.

- State (or region) and origin town per code, shown on the result card with the code letters in
  bold (KÖThen). Germany: state from BKG VG250-EW, origin only if confirmed by the 2017 BMVI
  leaflet (326 of 716 current codes; the others stand for the district itself or are newer);
  Austria: state; France: region.

### Fixed

- Five parser tests were silently skipped because they returned a value; they run now.

### Changed

- Licence changed from GPL-2.0-or-later to PolyForm Noncommercial 1.0.0 for the code and
  CC BY-NC 4.0 for data, texts and logo (attribution, non-commercial).
- New logo: a European plate with EU band and origin code instead of the plain plate.
