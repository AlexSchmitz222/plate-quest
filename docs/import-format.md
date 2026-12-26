<!-- SPDX-License-Identifier: CC-BY-SA-4.0 -->
# Make your own import file for Plate Quest

Plate Quest (German: Kennzeichenatlas) is an Android app for collecting where licence plates come from. You can bring
in a list you kept elsewhere (notes, a spreadsheet, a photo of a paper list, the export of another app).

**How to use this page:** give it to an AI assistant such as Claude together with your list and say "Make a Plate
Quest import file from this". You can also write the file by hand.

The rest of this page is addressed to the assistant.

## Your task

Turn the user's list into one JSON file in the format below. Do not invent anything: no codes, dates, counts or notes
that are not in the list. When an entry is unclear or could mean several codes, ask, or leave it out and say so. At the
end, tell the user how many entries you wrote and list everything you left out.

## The file

UTF-8, one JSON object. `format` and `version` must be exactly as shown. Needs Plate Quest 0.15.1 or newer.

```json
{
  "format": "plate-quest-atlas",
  "version": 1,
  "sightings": [
    { "country": "DE", "region": "M", "firstSeen": "2025-03-01" },
    { "country": "DE", "region": "KR", "firstSeen": "2025-03-14", "lastSeen": "2025-08-02", "count": 3, "note": "on the A57" },
    { "country": "AT", "region": "W" },
    { "country": "FR", "region": "2A", "firstSeen": "2024-07-19" },
    { "country": "NL", "firstSeen": "2025-05-05" },
    { "country": "IT" }
  ]
}
```

One entry in `sightings` per code, or per country without regions:

| Key | Content |
|---|---|
| `country` | Required. A country code from the tables below. |
| `region` | The plate code, as text (`"01"`, not `1`). Leave it out for a country without regions. |
| `firstSeen` | The date it was first seen, as `"2025-03-01"`. Leave it out if unknown. |
| `lastSeen` | The date it was last seen, only if it differs from `firstSeen`. |
| `count` | How often it was seen, a whole number of at least 1. Leave it out for once. |
| `note` | The user's own text about it. Leave it out if there is none. |

If the list names the same code several times, write one entry with the `count`, the earliest and the latest date.

## Countries

With regions (one entry per plate code; the country as a whole cannot be entered, it counts through its codes):

| `country` | Country | What the code is |
|---|---|---|
| AT | Austria | district letters (`W`, `AM`) |
| BG | Bulgaria | province letters, written with Latin letters that look like the Cyrillic ones (`CB` for Sofia) |
| CH | Switzerland | canton letters (`ZH`) |
| CZ | Czechia | one letter, the second character of the plate (`A` for Prague) |
| DE | Germany | district code, with umlauts where the plate has them (`M`, `TÖL`) |
| FR | France | department number with leading zero (`01`, `2A`, `971`) |
| IE | Ireland | county letters (`D`, `CE`) |
| PL | Poland | county letters (`BBI`) |
| RO | Romania | county letters (`B`, `AB`) |
| SI | Slovenia | area letters (`CE`) |

Without regions (one entry per country, without `region`):

AX Åland, BE Belgium, DK Denmark, EE Estonia, ES Spain, FI Finland, HU Hungary, IT Italy, LT Lithuania,
LU Luxembourg, NL Netherlands, NO Norway, PT Portugal, SE Sweden, SK Slovakia.

Note that these are the app's country codes, not the letters on the oval sticker (Belgium is `BE`, not `B`).
Countries that are not listed here are not in the app.

## Where to look up valid codes

Each country with regions has a file with all its codes (`regions`, each with `code` and `name`), including retired and
special ones. Replace `de` with the country code in lower case:

<https://raw.githubusercontent.com/AlexSchmitz222/plate-quest/main/app/src/main/assets/countries/de/pack.json>

If the list names places instead of codes ("Krefeld"), look the code up there. If you cannot open the file, use what
you know, and tell the user that the codes are unchecked. The German file is large: check that you read all of it.

## Import it

In the app: **Settings → Data and about → Import & export → Import backup**, then pick the file
(German: **Einstellungen → Daten und Info → Import & Export → Backup importieren**).

- The app checks every entry and shows the ones it could not match under **Show details**. Correct them and import
  again.
- Importing adds to the collection and never removes anything. Importing the same file twice does not double the
  counts. But the app cannot tell a wrong code that happens to exist from a right one, so check the result.
- Finds of a country that is switched off in the app stay hidden until it is switched on.
