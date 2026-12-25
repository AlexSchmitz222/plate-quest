<!-- SPDX-License-Identifier: CC-BY-SA-4.0 -->
# Towards Europe (and the world): sources and licences

Working notes, not a promise. The code scales; the data is the bottleneck, and what we may use
depends on the licence we put on the data (`LICENSE-DATA`, CC BY-SA 4.0 since 2026-12-14).

## Source classes and what they allow

Decided on 2026-12-14: data under CC BY-SA 4.0, code under PolyForm Noncommercial 1.0.0.

| Source | Licence | Usable | Notes |
|---|---|---|---|
| Official lists (ministries, registers) | per country: open data, Etalab, CC BY, "reproduction with attribution" | yes, after reading the terms | Best for correctness; record the terms per source. |
| Wikidata (e.g. property P395, licence plate code) | CC0 (to be confirmed on its terms of use page) | yes | Measure coverage per country; the SPARQL endpoint allows 1 request/minute at the moment, use dumps. |
| Wikipedia text and tables | CC BY-SA | yes, with attribution and share-alike | The reason for the change; sources named in an article should still be checked. |
| Natural Earth | public domain | yes | Coarse (admin 1); some attribute columns come from other databases, use the geometry only. |
| geoBoundaries | CC BY 4.0 in general, often ODbL per boundary set | per set | Read the metadata of every country set. |
| Eurostat GISCO (NUTS, LAU) | free reuse, credit "© EuroGeographics", source Eurostat/GISCO | probably, confirm the current licence PDF | Generalised versions are free for everyone; does not cover all countries. |
| OpenStreetMap | ODbL | no | Share-alike of ODbL is not compatible with CC BY-SA; the online map only displays tiles. |

Every datum must name its source (pack `source` and `license`, separate notes for data from other
sources); the app shows them under Settings, Licences.

## Things to settle before adding many countries

1. **Licence of the data** (see above); decides which sources are allowed.
2. **Delivery**: all packs in the APK will not scale. Downloadable country packs (Play Asset
   Delivery or an own download with a checksum) change the "offline, INTERNET only for the map"
   rule and need a decision.
3. **Plate systems**: many countries have no region in the plate (NL, BE), or use numbers,
   Cyrillic or Greek letters, or mixed formats. The parser needs alphabets per script and the
   voice input needs spoken alphabets.
4. **Geometry**: simplify boundaries per country; thumbnails in the list draw one path per row.
5. **Car screens**: more than 30 countries need grouping (continent, region).
6. **Process**: per country a script in `tools/packs/`, a source statement in the pack, a sample
   plate and an English text; German and other languages follow the key based i18n files.

## Survey (2026-12-14)

Checked against the English Wikipedia articles "Vehicle registration plates of <country>" and the
official pages named below. Geometry for first-level regions comes from Natural Earth admin 1
(public domain, confirmed on naturalearthdata.com/about/terms-of-use); region names from Wikidata
labels of the ISO 3166-2 subdivisions (CC0).

| Country | Plate has region | Codes | Geometry | Status |
|---|---|---|---|---|
| Czechia | yes, 2nd character = kraj (1A2 3456) | en Wikipedia, Wikidata P395 | Natural Earth | built (`build_ne.py`) |
| Romania | yes, county (CJ 12 ABC) | en Wikipedia; equal to ISO 3166-2 | Natural Earth (geo-spatial.org is CC BY-SA, ANCPI terms unread) | built |
| Bulgaria | yes, province, Cyrillic look-alikes (CA 1234 AB) | en Wikipedia, Wikidata P395 | Natural Earth (data.egov.bg not reachable) | built |
| Ireland | yes, county after the year (241-D-12345); LK, TN, TS, WD until 2014 | en Wikipedia, Wikidata P395 | Natural Earth (Tailte Éireann county data: "No licence specified") | built |
| Italy, Spain, Portugal, Hungary, Denmark, Sweden, Finland, Luxembourg, Lithuania, Estonia, Norway, Slovakia | no (Slovakia: district codes only until 2022; Norway: letter series by registration area, not listed) | none needed | none | built as whole countries (`build_whole.py`, 2026-12-17) |
| Poland | yes, powiat (2-3 letters, ~410 codes) | en Wikipedia "District indicators" (CC BY-SA), powiat of each code through Wikidata TERYT; 23 codes are not in Wikidata P395 | GUGiK PRG powiats via WFS (page states: free of charge and for any use) | built (`build_pl.py`, 2026-12-25) |
| Croatia | yes, town codes (ZG, ST, ...), NN 130/2017 annex lists towns per code | official regulation | no matching boundaries found (codes are groups of towns); DGU's reuse rule asks to publish data in its original form with credit, the licence of the boundary layers is unclear; GISCO (LAU) has a non-commercial clause and cannot be used | open |
| Slovenia | yes, 11 area codes (LJ, MB, ...) made of administrative units | en Wikipedia (table of units per code); equal to Wikidata P395 | GURS Register of Spatial Units, administrative units (OGC API at ipi.eprostor.gov.si; CC BY 4.0) | built (`build_si.py`, 2026-12-25) |
| Greece, Serbia, Ukraine, United Kingdom | yes (UK: memory tag = region of the former DVLA office) | to check | to check (UK areas match no administrative unit) | open |
| Latvia | unclear | | | open |

Delivery: 20 packs are still small (CZ/RO/BG/IE maps are a few hundred KiB together), so they stay
in the APK for now; the question comes back with Poland and beyond.
