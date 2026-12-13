<img src="docs/logo.svg" alt="" width="96" align="right">

# Plate Quest

*German name: Kennzeichenatlas.* Collect the origin codes of licence plates you spot on the
road, track your progress per country and region, and enter finds by voice through Android
Auto while driving. Fully offline: no account, no backend, no internet permission.

Status: early development. The platform-independent core (`core/`) and a first app screen
(`app/`) exist; the German country pack is included; other countries and Android Auto are still missing.

## Data sources

- Germany: Kraftfahrt-Bundesamt, *Kfz-Kennzeichen und auslaufende Kennzeichen in Deutschland*
  (source: Verkehrsblatt, status 16 April 2026). The KBA permits reproduction and distribution
  with attribution. Current codes count towards progress; expiring codes (still seen on old cars) are
  recognised and count as a bonus.

## Development

Needs JDK 21 and the Android SDK (platform 37.2).

```
tools/build.sh test    # unit tests of the core
tools/build.sh debug   # tests and debug APK
python3 tools/packs/build_de.py   # rebuild the German pack (needs pdftotext)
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
