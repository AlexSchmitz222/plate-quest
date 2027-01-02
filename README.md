<img src="docs/logo.svg" alt="" width="96" align="right">

# Plate Quest

*German name: Kennzeichenatlas.* Collect the origin codes of licence plates you spot on the
road, track your progress per country and region, and enter finds by voice through Android
Auto while driving. Offline by default: no account, no backend, no analytics; the only network
features are an optional map (off until you turn it on) and an update notice (on, can be switched off).

## Features

- **Capture**: type or say a plate, a code or a place name and see where it comes from, with a map. A whole plate
  of a country without regions (“1-ABC-123”) is recognised by its format.
- **Collection**: all codes by state, as a list or as a tappable map; a date, a counter and a note
  per find; share a find as a picture.
- **Progress**: per country, statistics and achievements.
- **Countries**: Germany, Austria, Switzerland, France, Czechia, Romania, Bulgaria, Ireland, Poland and
  Slovenia by region; fourteen more European countries as a whole (Åland counts with Finland). Countries you
  do not collect can be switched off.
- *Reset app* (Settings, with confirmation) deletes all finds, places and settings on the device.
- Update notice (on by default, off if you skip the introduction, can be switched off): a card with a link when GitHub has a newer release, plus a button to look by hand and a link to the project.
- Confetti shot up from three horns with a short party-horn sound (switchable) and a dialog that says what it is for.
- Optional online maps (VersaTiles, based on OpenStreetMap, off by default): the district on a base map; a saved place is only drawn when asked for.
- Optional places: remember roughly where a plate was spotted (off by default, see Data and privacy).
- Android Auto: optional voice input through a notification that the car reads out; it appears by itself when the
  phone is connected to the car. Outside the Play Store this needs “Unknown sources” in Android Auto's developer
  settings (the app explains it under Settings, Voice input, *Nothing appears in the car?*). Read-only screens for
  progress, missing codes and the latest finds are built too, but Android Auto only opens them for an app that was
  installed from the Play Store.
- Assistants: an app shortcut “Say a plate”, text shared to the app fills the capture field, and on
  Android 16 and later an AppFunction `collectPlate` that an assistant such as Gemini may call (Gemini
  only offers it to apps in Google's Connected Apps programme, which needs a Play release).
- Import of collections from the apps “License Plate Collection” (JSON), “Kennzeichen” (JSON or CSV) and “Kennzeichenrallye” (CSV), next to the app's own backup.
- A short introduction on the first start: one decision per page (home country, places, online maps,
  Android Auto voice input, appearance), each with what it means; everything optional stays off until chosen. A short
  animated guide, *How to use the app*, follows; it is also under Settings, Help.
- Light, dark and dynamic colours; German and English; JSON backup that merges when imported; you can also [write such a file yourself](docs/import-format.md), for example with an AI assistant.

Screenshots (sample collection; German versions in `docs/screenshots/de/`):

<p>
<img src="docs/screenshots/01-capture.png" alt="Capture: a new find with its district map and the progress in Bavaria" width="200">
<img src="docs/screenshots/02-collection.png" alt="Collection: codes by state, Bavaria unfolded" width="200">
<img src="docs/screenshots/07-collection-map.png" alt="Collection map of Germany with the found districts" width="200">
<img src="docs/screenshots/08-find-details.png" alt="Details of a find with map, origin town, place and note" width="200">
<img src="docs/screenshots/03-progress.png" alt="Progress per country" width="200">
<img src="docs/screenshots/09-introduction.png" alt="First start: the welcome step of the introduction" width="200">
</p>

Android Auto, tested with the Desktop Head Unit (German interface):

<p>
<img src="docs/screenshots/car/01-home.png" alt="Android Auto: countries with progress" width="320">
<img src="docs/screenshots/car/02-recent.png" alt="Android Auto: latest finds" width="320">
<img src="docs/screenshots/car/03-country.png" alt="Android Auto: states, nationwide and diplomat plates" width="320">
<img src="docs/screenshots/car/04-nationwide.png" alt="Android Auto: nationwide special plates" width="320">
<img src="docs/screenshots/car/05-diplomats.png" alt="Android Auto: diplomat plates" width="320">
<img src="docs/screenshots/car/06-state.png" alt="Android Auto: codes of a state" width="320">
</p>

Status: in development, used on the author's own phone; not in the Play Store yet. The
platform-independent core is in `core/`, the Android app in `app/`.

## Voice input

Say or type any of these; the page Settings, Voice input, What you can say lists them, lets you try a sentence and shows what was heard last, also from the car:

- the code, spelled: “M AB 123”, “M as in Martha”, or with a spelling alphabet or common first names: “Martha Anton Berta 123”, “Marie Anton 12”;
- a question: “How do plates work in Austria?” opens the plate guide of that country;
- a place: “Hamburg”, “Miesbach” (small mishearings are forgiven);
- with words around it: “plate M AB 123”, “Kennzeichen M AB 123”;
- with a country, in front or behind, to look in that country: “Luxembourg AB 1234”, “Austria W 123”, “M AB 123 Germany”; a country code such as “DE M AB 123” works when digits follow;
- single letters that are heard apart (“M E”) count as one code (ME).

In the car, reply to the notification with the same sentences.

## Data sources

- Germany: Kraftfahrt-Bundesamt, *Kfz-Kennzeichen und auslaufende Kennzeichen in Deutschland*
  (source: Verkehrsblatt, status 16 April 2026). The KBA permits reproduction and distribution
  with attribution. Current codes count towards progress; expiring codes (still seen on old cars) are
  recognised and count as a bonus. The federal state and the origin town of a code (KÖT =
  Köthen) come from the BKG administrative areas VG250-EW (© BKG, dl-de/by-2-0); an origin is only
  stored if the BMVI leaflet *Kleines Verkehrs-ABC* (2017) confirms it, so newer codes have none.
  Special plates (Bundeswehr, THW, police, BD 4/8/16, state bodies) come from the FZV, Anlage 2
  (an official work); the digit after a state code (`NRW 5`, `NRW 8`, `BWL 4`) and the body it stands
  for come from the German Wikipedia (CC BY-SA, `state_bodies.py`; a rule for NRW, a recommendation elsewhere). The diplomatic country codes (`0-11` Egypt, `0-17` USA, ...) come from the
  Berlin open data list *Liste der Diplomaten-Kennzeichen in Deutschland* (Senatsverwaltung für
  Wirtschaft, status 2012, CC BY); newer codes and renamed states are not in it.

- Austria: oesterreich.gv.at, *Abkürzungen auf österreichischen Kennzeichentafeln* (Bundeskanzleramt),
  CC BY 4.0.
- Switzerland: Federal Statistical Office (BFS), official commune register; the canton abbreviations
  are the plate codes. Open government data, attribution required.
- France: INSEE, Code officiel géographique (list of départements), Licence Ouverte 2.0 (Etalab).
  French plates show the département number in the regional band.
- Czechia, Romania, Bulgaria, Ireland: the codes from the English Wikipedia articles *Vehicle
  registration plates of …* (CC BY-SA 4.0, revision in the pack), checked against Wikidata; region
  names from Wikidata (CC0); maps from Natural Earth (public domain).
- Poland: the codes from the English Wikipedia (CC BY-SA 4.0, revision in the pack), the powiat of each
  code from Wikidata (TERYT, CC0), boundaries from the State Register of Borders (GUGiK PRG, free for any
  use). Slovenia: the codes and the administrative units of each area from the English Wikipedia, the
  boundaries of the 58 units from GURS (Register of Spatial Units, CC BY 4.0).
- Italy, Spain, Portugal, Hungary, Denmark, Sweden, Finland, Luxembourg, Lithuania, Estonia, Norway, Slovakia (and the
  Netherlands and Belgium): their plates show no region, so each counts as one entry; no external data.

## Data and privacy

There is no account, no analytics and no cloud: Android's cloud backup gets nothing from this app. When you set up a new
device and copy your data directly from the old one, Android takes the finds and the settings along (crash reports and
permissions stay behind). The backup file under *Import & export* is the other way. The app declares the
internet permission for two optional features only. *Online maps* (Settings, off by default) shows
a VersaTiles base map (OpenStreetMap data) under the district shapes. While it is on, the tile server sees which
area is shown and the device's IP address. *Check for new versions* (Settings, on by default, but off if you skip the introduction before it shows this choice; the first request comes only after the introduction) asks GitHub's public release API at every start whether a newer release exists (or on the button *Check for updates now*, which works with the switch off) and shows a card with a link; GitHub sees the IP address, and nothing is downloaded or installed. With both off, the app makes no network request. *Report a problem or suggest something* (Settings) only opens the project's GitHub issue page in the browser with the app and Android version filled in; the app sends nothing itself. After a crash the app keeps a report on the device (version, device model, Android version, the last screens and switches, the stack trace; when it is reported, shared or copied the messages of the errors are left out, so that it holds no finds, notes or places) and on the next start offers to open it as a GitHub issue, to share or to copy it. The last five are under Settings, *Crash reports*.
*Android Auto voice input* (Settings, off by default) asks for two permissions: notifications, to show the message, and
nearby devices (Android 12 and newer). With the second one Android tells the app that a Bluetooth device was connected,
so that it can look whether Android Auto is running, even while the app is closed. The app searches for no devices, and it stores
nothing about the connected ones. Without this permission the message is shown with a button.
The other optional sensitive feature is *Remember where I spot plates* (Settings, off by default):
once turned on, the app asks for the approximate location permission and stores, with a new find,
the last position the system already knows, rounded to about 1 km. It never starts location
tracking itself. The AppFunction (Android 16+) can only be called by system assistants that Android
grants the permission to; it stores the find on the device and returns what was found. A stored place can be removed per find, and it is part of the JSON backup and
of nothing else.

## Development

Needs JDK 21 and the Android SDK (platform 37.2).

```
tools/build.sh test    # unit tests of the core
tools/build.sh lint    # Android lint
tools/build.sh debug   # tests and debug APK
tools/build.sh release # tests, lint and a signed, minified APK in dist/ (needs keystore.properties, not in git)
python3 tools/packs/build_de.py   # rebuild a country pack (de needs pdftotext; also at, ch, fr)
python3 tools/packs/enrich_de.py  # then add state and origin to the German pack
python3 tools/packs/add_specials.py   # last: add the special plates (bonus) to the de and at packs
python3 tools/packs/build_geo_de.py  # district outlines for the offline map (--preview writes a PNG)
python3 tools/packs/build_geo.py at   # the same for at, ch and fr
```

## License

Copyright (c) 2026 Alex Schmitz.

- Code: [PolyForm Noncommercial 1.0.0](LICENSE). Free for any non-commercial use, credit is
  required (see the `Required Notice` line).
- Country packs, texts, logo and other content: [CC BY-SA 4.0](LICENSE-DATA). Free to share
  and adapt, also commercially, with attribution and under the same licence. Packs state their
  own sources; the app shows them under Settings, Licences.
- The launcher icon and logo are drawn in the style of the Material Design Icons by
  [Pictogrammers](https://pictogrammers.com/library/mdi/) (Apache-2.0).
- Optional online maps show [VersaTiles](https://versatiles.org) tiles with data © [OpenStreetMap contributors](https://www.openstreetmap.org/copyright)
  (ODbL 1.0); the tiles are only displayed, never part of the packs. The style is generated with
  VersaTiles Style (MIT) and Noto Sans (SIL OFL 1.1), drawn with MapLibre Native (BSD-2-Clause).

The code licence is non-commercial and therefore not an open-source licence in the OSI sense; the data licence is a free content licence.
