<img src="docs/logo.svg" alt="" width="96" align="right">

# Plate Quest

*German name: Kennzeichenatlas.* Collect the origin codes of licence plates you spot on the
road, track your progress per country and region, and enter finds by voice through Android
Auto while driving. Fully offline: no account, no backend, no internet permission.

## Features

- **Capture**: type or say a plate, a code or a place name and see where it comes from, with a map.
- **Collection**: all codes by state, as a list or as a tappable map; a date, a counter and a note
  per find; share a find as a picture.
- **Progress**: per country, statistics and achievements.
- Light, dark and dynamic colours; German and English; JSON backup that merges when imported.

Status: early development. The platform-independent core (`core/`) and a first app screen
(`app/`) exist; packs for DE, AT, CH, FR, NL and BE are included; Android Auto is still missing.

## Data sources

- Germany: Kraftfahrt-Bundesamt, *Kfz-Kennzeichen und auslaufende Kennzeichen in Deutschland*
  (source: Verkehrsblatt, status 16 April 2026). The KBA permits reproduction and distribution
  with attribution. Current codes count towards progress; expiring codes (still seen on old cars) are
  recognised and count as a bonus. The federal state and the origin town of a code (KÖT =
  Köthen) come from the BKG administrative areas VG250-EW (© BKG, dl-de/by-2-0); an origin is only
  stored if the BMVI leaflet *Kleines Verkehrs-ABC* (2017) confirms it, so newer codes have none.

- Austria: oesterreich.gv.at, *Abkürzungen auf österreichischen Kennzeichentafeln* (Bundeskanzleramt),
  CC BY 4.0.
- Switzerland: Federal Statistical Office (BFS), official commune register; the canton abbreviations
  are the plate codes. Open government data, attribution required.
- France: INSEE, Code officiel géographique (list of départements), Licence Ouverte 2.0 (Etalab).
  French plates show the département number in the regional band.

## Development

Needs JDK 21 and the Android SDK (platform 37.2).

```
tools/build.sh test    # unit tests of the core
tools/build.sh debug   # tests and debug APK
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
- Country packs, texts, logo and other content: [CC BY-NC 4.0](LICENSE-DATA). Free to share
  and adapt for non-commercial purposes with attribution. Packs state their own sources.
- The launcher icon and logo are drawn in the style of the Material Design Icons by
  [Pictogrammers](https://pictogrammers.com/library/mdi/) (Apache-2.0).

Both licences are non-commercial and therefore not open-source licences in the OSI sense.
