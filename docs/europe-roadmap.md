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

## Next step

Measure, per country, what a free source offers (codes, names, regions, geometry) and record
source, licence and status here before building a pack. Nothing below is verified yet.

| Country | Plate has region | Candidate sources to check | Status |
|---|---|---|---|
| Italy, Spain, Poland, Czechia, Slovakia, Hungary, Denmark, Sweden, Norway, Finland, Ireland, UK, Portugal, Greece, Romania, Bulgaria, Croatia, Slovenia | to find out | official registers, Wikidata dump, Eurostat GISCO / Natural Earth geometry | unchecked |
