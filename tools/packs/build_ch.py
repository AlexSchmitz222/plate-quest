#!/usr/bin/env python3
# SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
"""Builds the Swiss country pack: the 26 canton abbreviations, which are the plate codes.

Source: Federal Statistical Office (BFS), official commune register (Amtliches Gemeindeverzeichnis,
level 1 = cantons), open government data with attribution. Cross-check: Wikidata P395.

Usage: tools/packs/build_ch.py [--out FILE] [--no-wikidata]
"""
import argparse
import csv
import io
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
import common  # noqa: E402

URL = "https://www.agvchapp.bfs.admin.ch/api/communes/snapshot?date={}"


def main() -> int:
    ap = argparse.ArgumentParser()
    ap.add_argument("--out", type=Path, default=common.pack_path("ch"))
    ap.add_argument("--date", default="01-01-2026", help="snapshot date, DD-MM-YYYY")
    ap.add_argument("--no-wikidata", action="store_true")
    args = ap.parse_args()

    text = common.fetch(URL.format(args.date)).decode("utf-8-sig")
    cantons = [r for r in csv.DictReader(io.StringIO(text)) if r["Level"] == "1" and not r["ValidTo"]]
    regions = [{"code": r["ShortName"], "name": r["Name"].strip()} for r in cantons]
    problems = common.check(regions)
    if len(regions) != 26:
        problems.append(f"expected 26 cantons, got {len(regions)}")
    if not args.no_wikidata:
        rows = common.wikidata("SELECT DISTINCT ?code WHERE { ?i wdt:P395 ?code ; wdt:P17 wd:Q39 . }")
        common.compare("Switzerland", {r["code"] for r in regions},
                       {b["code"]["value"].strip().upper() for b in rows})
    pack = {
        "code": "CH",
        "language": "de", "name": "Schweiz",
        "license": "CC-BY-SA-4.0",
        "regions": sorted(regions, key=lambda r: r["code"]),
    }
    common.set_source(
        pack, "bfs", "Bundesamt für Statistik (BFS): Amtliches Gemeindeverzeichnis der Schweiz",
        "Open government data, attribution required", "Canton names; the canton abbreviations are the plate codes",
        "https://www.agvchapp.bfs.admin.ch", f"status {'-'.join(reversed(args.date.split('-')))}", default=True)
    return common.write_pack(args.out, pack, problems)


if __name__ == "__main__":
    sys.exit(main())
