#!/usr/bin/env python3
# SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
"""Builds the French country pack: the départements, identified by their number, with their region.

French plates carry the département number in the regional band (and on plates before 2009).
Source: INSEE, Code officiel géographique (COG), list of départements, Licence Ouverte 2.0
(Etalab). Cross-check: Wikidata P2586 (INSEE département code).

Usage: tools/packs/build_fr.py [--out FILE] [--year 2026] [--no-wikidata]
"""
import argparse
import csv
import io
import json
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
import common  # noqa: E402

DATASET = "https://www.data.gouv.fr/api/1/datasets/58c984b088ee386cdb1261f3/"


def cog_csv(kind: str, year: str) -> tuple[str, str]:
    """Finds the file ("départements" or "régions") of the given COG vintage through the data.gouv.fr API."""
    resources = json.loads(common.fetch(DATASET))["resources"]
    for r in resources:
        if f"{kind} au 01/01/{year}" in r["title"]:
            return r["url"], r["title"]
    raise SystemExit(f"no list of {kind} for {year} in the COG dataset")


def main() -> int:
    ap = argparse.ArgumentParser()
    ap.add_argument("--out", type=Path, default=common.pack_path("fr"))
    ap.add_argument("--year", default="2026")
    ap.add_argument("--no-wikidata", action="store_true")
    args = ap.parse_args()

    url, title = cog_csv("départements", args.year)
    rows = list(csv.DictReader(io.StringIO(common.fetch(url).decode("utf-8-sig"))))
    region_url, _ = cog_csv("régions", args.year)
    region_names = {r["REG"]: r["LIBELLE"].strip()
                    for r in csv.DictReader(io.StringIO(common.fetch(region_url).decode("utf-8-sig")))}
    regions = [{"code": r["DEP"], "name": r["LIBELLE"].strip(), "state": region_names[r["REG"]]} for r in rows]
    problems = common.check(regions)
    if len(regions) != 101:
        problems.append(f"expected 101 départements, got {len(regions)}")
    if not args.no_wikidata:
        found = common.wikidata("SELECT DISTINCT ?code WHERE { ?i wdt:P31 wd:Q6465 ; wdt:P2586 ?code . }")
        common.compare("France", {r["code"] for r in regions}, {b["code"]["value"].strip().upper() for b in found})
    pack = {
        "code": "FR",
        "language": "fr", "name": "France",
        "license": "CC-BY-SA-4.0",
        "regions": sorted(regions, key=lambda r: (len(r["code"]), r["code"])),
    }
    common.set_source(
        pack, "insee", f"INSEE: Code officiel géographique, {title}", "Licence Ouverte 2.0 (Etalab)",
        "Département codes (the plate codes) and names", DATASET, f"status {args.year}-01-01", default=True)
    return common.write_pack(args.out, pack, problems)


if __name__ == "__main__":
    sys.exit(main())
