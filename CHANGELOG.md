# Changelog

All notable changes to this project are documented in this file.
The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [Unreleased]

### Added

- Project skeleton with the platform-independent `core` module.
- `PlateParser`: recognises the origin code from plates ("M AB 123", "MAB123"), place names
  ("Landkreis Miesbach") and spelled-out letters ("Martha Anton Berta 12").
- `Country` and `Atlas`: immutable collection of sightings with per-country progress and the
  list of missing regions; countries without regions (NL, BE) count as one item.
- `CountryPack`: loads a country pack (code, names per language, source, licence, regions) from
  JSON and rejects incomplete or duplicate data.
- `AtlasExport`: JSON export and import of the collection (the only way data leaves the app).
- Dependency-free `Json` reader and writer, so `core` stays pure Kotlin.

- Android app module: entry screen with plate input (typed), per-country progress and
  JSON persistence in app-private storage; English and German strings, no INTERNET
  permission, cloud backup and device transfer excluded.

- German country pack (716 codes) from the official KBA leaflet of 16 April 2026, built by
  `tools/packs/build_de.py`, which also cross-checks the codes against Wikidata and corrects
  three typos of the source (Kelheim, Rastatt, Bad Windsheim).

- Retired ("auslaufende") plate codes: `Region.retired`. They are recognised and can be
  collected, but count as a bonus, not towards a country's progress. The German pack now
  contains the 53 expiring codes of the KBA leaflet.

### Changed

- Licence changed from GPL-2.0-or-later to PolyForm Noncommercial 1.0.0 for the code and
  CC BY-NC 4.0 for data, texts and logo (attribution, non-commercial).
- New logo: a European plate with EU band and origin code instead of the plain plate.
