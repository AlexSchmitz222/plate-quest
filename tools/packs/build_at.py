#!/usr/bin/env python3
# SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
"""Builds the Austrian country pack from the official plate tables of oesterreich.gv.at.

Source: oesterreich.gv.at, "Abkürzungen auf österreichischen Kennzeichentafeln", one page per
state (texts under CC BY 4.0 according to the site's imprint). Cross-check: Wikidata P395.

Usage: tools/packs/build_at.py [--out FILE] [--no-wikidata]
"""
import argparse
import html
import re
import sys
from html.parser import HTMLParser
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
import common  # noqa: E402

PAGE = "https://www.oesterreich.gv.at/themen/mobilitaet/kfz/5/1/Seite.{}.html"
STATES = {"061402": "Burgenland", "061403": "Kärnten", "061404": "Niederösterreich",
          "061405": "Oberösterreich", "061406": "Salzburg", "061407": "Steiermark",
          "061408": "Tirol", "061409": "Vorarlberg", "061410": "Wien"}


class TableReader(HTMLParser):
    def __init__(self):
        super().__init__()
        self.rows: list[list[str]] = []
        self._row = None
        self._cell = None

    def handle_starttag(self, tag, attrs):
        if tag == "tr":
            self._row = []
        elif tag in ("td", "th") and self._row is not None:
            self._cell = ""

    def handle_endtag(self, tag):
        if tag in ("td", "th") and self._cell is not None:
            self._row.append(re.sub(r"\s+", " ", html.unescape(self._cell)).strip())
            self._cell = None
        elif tag == "tr" and self._row is not None:
            self.rows.append(self._row)
            self._row = None

    def handle_data(self, data):
        if self._cell is not None:
            self._cell += data


def read_state(page: str) -> list[tuple[str, str]]:
    reader = TableReader()
    reader.feed(common.fetch(PAGE.format(page)).decode("utf-8", errors="replace"))
    rows = [r for r in reader.rows if len(r) == 3 and not r[0].startswith("Abk")]
    return [(r[0], r[1]) for r in rows]


def main() -> int:
    ap = argparse.ArgumentParser()
    ap.add_argument("--out", type=Path, default=common.pack_path("at"))
    ap.add_argument("--no-wikidata", action="store_true")
    args = ap.parse_args()

    regions = []
    for page, state in STATES.items():
        rows = read_state(page)
        print(f"{state}: {len(rows)} codes", file=sys.stderr)
        regions += [{"code": c.upper(), "name": n, "state": state} for c, n in rows]
    problems = common.check(regions)
    if not all(re.fullmatch(r"[A-ZÄÖÜ]{1,2}", r["code"]) for r in regions):
        problems.append("unexpected code: " + ", ".join(r["code"] for r in regions
                                                         if not re.fullmatch(r"[A-ZÄÖÜ]{1,2}", r["code"])))
    if not args.no_wikidata:
        rows = common.wikidata("SELECT DISTINCT ?code WHERE { ?i wdt:P395 ?code ; wdt:P17 wd:Q40 . }")
        common.compare("Austria", {r["code"] for r in regions}, {b["code"]["value"].strip().upper() for b in rows})
    pack = {
        "code": "AT",
        "language": "de", "name": "Österreich",
        "license": "CC-BY-SA-4.0",
        "regions": sorted(regions, key=lambda r: r["code"]),
    }
    common.set_source(
        pack, "oesterreich", "oesterreich.gv.at: Abkürzungen auf österreichischen Kennzeichentafeln (Bundeskanzleramt)",
        "CC BY 4.0", "Plate codes and district names (one page per state)", PAGE.format(next(iter(STATES))),
        common.retrieved(), default=True)
    return common.write_pack(args.out, pack, problems)


if __name__ == "__main__":
    sys.exit(main())
