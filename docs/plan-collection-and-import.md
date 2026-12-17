<!-- SPDX-License-Identifier: CC-BY-SA-4.0 -->
# Plan: plaque history, imports, multi-country search, states, all of Europe, plate page

Ideas from the phone test of 0.7.3 that are bigger than a fix. Order = suggested order; each part ships on its own.
Sizes: S = a few hours, M = a day, L = several days.

## 1. Plaques remember how they were earned (M) — done (`reachedLog` holds time, country, region and key)

What: a plaque shows with which plate and when it was reached ("Reached with M on 3 Nov 2026"). Today `reachedLog` only holds keys.

- Store: `reachedLog` becomes a list of entries `{key, atMillis, countryCode?, regionCode?}`; the old string list is read as entries without a date (migration in `AtlasStore`, JSON export gets the new fields, old exports still import).
- New finds: `celebrate()` already knows what was added; it also knows the find that caused it, so it records code and time there.
- Plaques earned before the update: rebuild by replaying the finds in order of `firstSeenMillis`. Milestones (N-th find), country and state completion and collection goals are all derived from the set of finds, so the replay gives the real find and date. Hidden badges (night owl, early bird, poet, ...) cannot be replayed; they show no date.
- Imports: a find without a date has no `firstSeenMillis`. They are shown as "Date unknown (imported)" and never count as the cause of a plaque; the plaque is attributed to the first dated find that completes it, or stays undated.
- UI: the plaque dialog gets one more line; "Latest plaques" on the progress page shows the date.
- Tests: replay reproduces the live log for a seeded atlas; export/import round trip; migration of a 0.7.x file.

## 2. Imports: other apps, unknown plates (L; done for "License Plate Collection", "Kennzeichen" (JSON, CSV) and "Kennzeichenrallye" (CSV) in `AtlasImport`; the generic CSV is the same reader, the "Unrecognised" list with mapping remains)

What: take data from more apps, offer it in the introduction, and cope with plates the app does not know.

- Open question first: which apps and formats? Without a sample file nothing can be built. Candidates: a generic CSV (`country,code,date`), the JSON of this app, and the export of whatever app you used before.
- Design: an importer is a small function `(bytes) -> List<ImportedFind>`; a registry picks it by file name and content. Generic CSV first (also useful for spreadsheets).
- Unknown plates: an import never throws a plate away. Unknown codes go to an "Unrecognised" list in the import result (code, source text); the user can map one to a known region (suggestions by edit distance and by the places search) or leave it. Kept in the store as `unmatched` so that a later app update with more data can match them (every start tries once).
- Onboarding: an optional step "Bring your finds along" with the same file chooser; skipped by default, listed in the summary.
- Tests: golden files per importer; unknown codes survive an export/import round trip.

## 3. Search across countries on the capture page (M)

What: type a plate once, whatever the country; no switching of the country chip first.

- `PlateParser.suggest` takes a list of countries: results are ranked (home country and selected country first, then by match quality), each result carries its country.
- Ambiguous codes (AB is a German district and a Czech... ): show both with flags; one tap decides. The selected-country chip stays as a preference and as the way to browse; if search works everywhere, the chip row on the capture page can shrink to the home country and "more".
- Performance: about 3,000 regions in total; a linear scan per key stroke is fine; measure on the old test phone.
- Practicality check before the UI: run all codes of all countries through the new ranking in a unit test and list the collisions (how many codes exist in two or more countries).
- Open: do you want to keep the chips on the capture page at all?

## 4. States in the list and the map (L) — done differently in 0.10.0 (state tiles with a page per state, a state filter sheet on the map)

What: see per state what is still missing.

- List: a state selector (chips for the states of the selected country, "All" first) above the list; the selection filters the list and shows "x of y in Bavaria". The separate page that opens when a state header is tapped goes away; completed states get a check mark.
- Map: choosing a state zooms the map to it (`MapScenes.forState`, new) and hatches what is missing; tapping a hatched district opens the detail with the origin name (also asked for separately).
- Data: states are already stable keys per region; the geometry is per district, so the camera only needs the union of the districts of a state.
- Sorting: "Nationwide" group last or first? One rule for all countries, tested.

## 5. Small items that ride along (S)

- Capture and collection: the chip of the selected country is always visible (scroll it into view); chips alphabetical by the shown name.
- Collection list: sort inside a state by code; completed groups marked.
- Detail: "when seen" as a column in the list (last seen), if wanted.

## 6. All of Europe (L, ongoing)

Goal: every European country. The survey with sources and licences is `docs/europe-roadmap.md`; the open list there is the work list.

- Order: countries with a plate region and usable open data first (Poland, Slovenia, Croatia, Norway, Greece, Slovakia, Serbia, Latvia, UK), then the small states and the rest as whole countries (Austria-style sources first, otherwise `build_whole.py`).
- Each country: a build script, a source statement, a sample plate, English and German texts, and the plate kinds list (`types` in `assets/texts` and `plateKinds` in the packs, sources in `common.PLATE_TYPE_SOURCES`).
- Decision needed at about 30 countries: delivery (all in the APK vs. downloadable packs, which touches the offline rule), grouping in the country chips, the car screens and the multi-country search (part 3).
- Whole-country packs (no region on the plate) take about an hour each; countries with regions need codes plus geometry and take a day or more.

## 7. "How plates are built" on its own page, more graphic (M) — done (0.9.1: parts are numbered from the sample plate, kinds carry colours in `assets/texts` and `plateKinds` in the packs)

Why: the folded card holds a long text plus the list of plate kinds; it is too much text for a card.

- A page of its own, opened from the card (which then only shows the sample plate and a button "How plates are built").
- Top: the sample plate large, with numbered callouts on its parts (code that is collected, state coat of arms, seal, serial number, EU strip), each with one short line. `PlatePreview` already draws the plate from `plate.parts`; the callouts need the part roles in the pack (`role`: code, badge, serial, strip) and the texts per language.
- Below: one small card per plate kind, each with a mini plate in the kind's colours (yellow, green, red, blue, black) and one line of text instead of a paragraph; colours come from the `types` data (add `background` and `ink` per type).
- The description text shrinks to two or three sentences; details move into the callouts and cards.
- Needs: a data step per country (roles and colours for the plates already listed under `types`), strings en/de, a check that every kind has a colour. Countries without kinds show only the annotated plate.

### Still to check after 0.9.1

- (Checked 2026-12-16, see below.) Go through every kind of plate of every country and check that its drawing is correct (colours, the characters after the serial such as E, H or the stacked months of a German seasonal plate, stripes, the EU strip). Only the German kinds E, H and seasonal got a `sfx` (suffix) so far; other countries may need it too, and kinds without a drawing of their own look like the standard plate.

Result of the check: kinds now may change the sample text (`sample`) or drop the EU strip (`noeu`) in `assets/texts` and `plateKinds` in the packs: BG electric (EA), ES historic (H), FR temporary (WW), HU diplomatic (CD-123456), LT electric and historic, NL diplomatic (CD-12-34), SE diplomatic (AB 123 C), LU historic (no strip). Still drawn like the standard plate because the packs state no format that could be drawn without guessing: BE W and CD, ES diplomatic and temporary (CD, CC, OI), FI historic (M) and CD, IE ZV and ZZ, IT CD and EE, PT CD/CC/FM, RO temporary and CD/TC, HU OT, BG diplomatic (C, CC, CT), DK commercial; research the formats before drawing them.

## 8. Findings from use (2026-12-16) — done (0.9.2 / 0.10.0: voice input, gamification switch, feminine forms); open: the automatic Android Auto message

- (Voice recognition made robust in 0.9.2: filler words, country in the sentence, fuzzy places, check page. Open: the automatic notification at Android Auto connect.) Voice input works only when the notification is started by hand (check: is the car voice message not shown or not reacting otherwise?).
- Voice input hears "M E" instead of "ME" and then picks München: join single letters (and spelled-out letters) before the search; test with "M E", "M U", "B A".
- A switch to turn gamification off (ranks, achievements, confetti, sound, streaks), keeping the plain collection.
- Optional feminine forms for the rank names and similar texts (German; decide on a style: "Sammlerin", pair forms or neutral); make it a setting.

## Risks

- Data model change in part 1 touches the export format: keep a version field and test old files.
- Part 3 changes the most used screen; ship behind the existing chips first (additive), remove chips only if it works in practice.
- Part 2 depends on sample files from you.
