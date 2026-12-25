#!/usr/bin/env python3
# SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
"""Builds the pack and the map of Slovenia.

A Slovenian plate starts with the code of one of 11 registration areas; each area is made of whole
administrative units (upravne enote), so:
  codes    the table "Location prefixes and regional divisions" of the English Wikipedia article "Vehicle
           registration plates of Slovenia" (CC BY-SA 4.0): code, name of the area, its administrative units;
           the revision is recorded; cross-check against Wikidata P395 (CC0)
  shapes   the 58 administrative units of the Register of Spatial Units of GURS (Geodetic Administration of
           Slovenia), WGS 84, published as open data under CC BY 4.0 (credit GURS), simplified; an area is
           the union of its units, a code points to their shapes

Needs the network; run it from the repository root.

Usage: tools/packs/build_si.py [--units FILE.json] [--epsilon 0.002]
"""
import argparse
import json
import math
import re
import sys
import urllib.parse
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
import common  # noqa: E402
import geo  # noqa: E402

ARTICLE = "Vehicle_registration_plates_of_Slovenia"
WIKI = "https://en.wikipedia.org/w/api.php?"
UNITS_URL = ("https://ipi.eprostor.gov.si/wfs-si-gurs-rpe/ogc/features/collections/SI.GURS.RPE:UPRAVNE_ENOTE/items"
             "?f=application/json&limit=100")
GURS_PAGE = "https://www.e-prostor.gov.si/en/access-to-geodetic-data/"
SCALE = 10000
LAT = 46.1

# The article's names of four units differ from the register's.
UNIT_NAMES = {"Šentjur": "Šentjur pri Celju", "Lenart v Slovenskih Goricah": "Lenart", "Pesnica pri Mariboru": "Pesnica",
              "Novo Mesto": "Novo mesto"}

PLATE = {"background": "#FFFFFF", "ink": "#1B1B1B", "eu": "SLO",
         "parts": [{"text": "LJ", "collected": True}, {"text": "898-KP"}]}
# Colours and samples as in the pictures of the article; "*" lets a sample replace the whole text.
PLATE_KINDS = [
    {"id": "export", "background": "#FFE600", "sample": "*MB LL-251", "noEu": True},
    {"id": "diplomatic", "sample": "*CD 08-05", "prefix": "CD"},
    {"id": "police", "ink": "#1E50C8", "sample": "*P 06-697", "prefix": "P"},
]


def wikitext() -> tuple[str, str]:
    data = json.loads(common.fetch(WIKI + urllib.parse.urlencode(
        dict(action="parse", page=ARTICLE, prop="wikitext|revid", format="json", formatversion=2))))["parse"]
    return data["wikitext"], str(data["revid"])


def areas(text: str) -> dict[str, dict]:
    """code -> {name, units} from the wikitable of the article."""
    table = text[text.index("!Code"):text.index("|}")]
    result: dict[str, dict] = {}
    current = None
    for row in table.split("\n|-\n")[1:]:
        code = re.search(r"'''([A-Z]{2})'''\s*\|\|\s*(?:rowspan=\"\d+\"\s*\|\s*)?\[\[([^\]|]+)", row)
        if code:
            current = result.setdefault(code.group(1), {"name": code.group(2), "units": []})
        links = re.findall(r"\[\[([^\]|]+)(?:\|([^\]]+))?\]\]", row)
        assert current and links, f"cannot read: {row}"
        unit = links[-1]
        name = unit[1] or unit[0]
        current["units"].append(UNIT_NAMES.get(name, name))
    return result


def build(args: argparse.Namespace) -> list[str]:
    problems = []
    text, revision = wikitext()
    by_code = areas(text)
    data = json.loads(args.units.read_bytes() if args.units else common.fetch(UNITS_URL))
    units = {f["properties"]["NAZIV"]: f for f in data["features"]}
    print(f"{len(by_code)} areas, {sum(len(a['units']) for a in by_code.values())} units in the article, "
          f"{len(units)} in the register", file=sys.stderr)

    used = [u for a in by_code.values() for u in a["units"]]
    for unit in used:
        if unit not in units:
            problems.append(f"unit {unit} is not in the register")
    for unit in sorted(set(units) - set(used)):
        problems.append(f"unit {unit} of the register belongs to no area")
    if len(used) != len(set(used)):
        problems.append("a unit is listed twice")

    regions = [{"code": code, "name": area["name"]} for code, area in sorted(by_code.items())]
    problems += common.check(regions)
    rows = common.wikidata("SELECT DISTINCT ?code WHERE { ?i wdt:P395 ?code ; wdt:P17 wd:Q215 . }")
    common.compare("Slovenia", set(by_code), {b["code"]["value"].strip().upper() for b in rows})

    pack = {"code": "SI", "language": "sl", "name": "Slovenija", "license": "CC-BY-SA-4.0", "regions": regions}
    if not common.pack_path("si").exists():  # later the hand-kept plate and kinds in the pack stay (write_pack)
        pack["plate"], pack["plateKinds"] = PLATE, PLATE_KINDS
    common.set_source(
        pack, "wikipedia", "Wikipedia: Vehicle registration plates of Slovenia", "CC BY-SA 4.0",
        "Plate codes, their areas and the administrative units each area is made of",
        f"https://en.wikipedia.org/wiki/{ARTICLE}", f"revision {revision}", default=True)
    common.write_pack(common.pack_path("si"), pack, [])

    shapes = {name: (name, geo.polygons(f["geometry"], 5)) for name, f in units.items()}
    codes = {code: area["units"] for code, area in by_code.items()}
    simplified = geo.simplify_shapes(shapes, args.epsilon, math.cos(math.radians(LAT)))
    geo.write_geo(common.shapes_path("si"), "SI", "© GURS (Register of Spatial Units), CC BY 4.0; simplified", SCALE, shapes,
                  simplified, codes, {})
    return problems


def main() -> int:
    ap = argparse.ArgumentParser()
    ap.add_argument("--units", type=Path, help="a saved GeoJSON answer of the register (see UNITS_URL)")
    ap.add_argument("--epsilon", type=float, default=0.002)
    problems = build(ap.parse_args())
    for p in problems:
        print("PROBLEM:", p, file=sys.stderr)
    return 1 if problems else 0


if __name__ == "__main__":
    sys.exit(main())
