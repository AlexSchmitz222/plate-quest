#!/usr/bin/env python3
# SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
"""Adds origin towns from the German Wikipedia (CC BY-SA 4.0), run after enrich_de.py.

The article "Liste der Kfz-Kennzeichen in Deutschland" gives for every code the town it stands
for, with the letters of the code in capitals ("HaMeln"). Only towns that the BKG/BMVI data
and Wikidata did not give are taken, and only if the capitals are the letters of the code in
order. A code that simply stands for its district (Augsburg for A) gets no origin, as before.

Usage: tools/packs/add_origins_wikipedia.py [--pack FILE] [--page FILE.json]
(--page takes a saved API answer of the article instead of fetching it.)
"""
import argparse
import html
import json
import re
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
import common  # noqa: E402
from enrich_de import base, letters, pretty, word_start_match  # noqa: E402

PAGE = "Liste_der_Kfz-Kennzeichen_in_Deutschland"
API = ("https://de.wikipedia.org/w/api.php?action=parse&page=" + PAGE + "&prop=text%7Crevid&format=json&formatversion=2")
ARTICLE_URL = "https://de.wikipedia.org/wiki/" + PAGE


def text(cell: str) -> str:
    cell = re.sub(r"<sup.*?</sup>", "", cell, flags=re.S)
    return re.sub(r"\s+", " ", html.unescape(re.sub(r"<[^>]+>", "", cell))).strip()


def rows(page_html: str) -> dict[str, tuple[str, str]]:
    """Code to (district as the article names it, origin town with the code letters in capitals)."""
    found: dict[str, tuple[str, str]] = {}
    for row in re.findall(r"<tr>(.*?)</tr>", page_html, re.S):
        cells = [text(c) for c in re.findall(r"<t[dh][^>]*>(.*?)</t[dh]>", row, re.S)]
        if len(cells) == 4 and re.fullmatch(r"[A-ZÄÖÜ]{1,3}", cells[0]):
            found.setdefault(cells[0], (cells[1], cells[2]))
    return found


def unmark(origin: str) -> str:
    """'AschaffenBurg' -> 'Aschaffenburg'; of 'AaChen / Aix la Chapelle' only the first name."""
    origin = origin.split(" / ")[0].strip()
    return re.sub(r"(?<=[^\W\d_])([A-ZÄÖÜ])", lambda m: m.group(1).lower(), origin)


def district_name(name: str) -> str:
    return re.sub(r"^(?:Stadt|Landkreis|Kreis|Städteregion|Regionalverband|Region|Landeshauptstadt|Hansestadt)\s+", "", name)


# The article names regions, landscapes, lakes and old districts for these codes, not a town.
NOT_A_TOWN = {
    "AZE", "EE", "EN", "ERZ", "KYF", "LDS", "LOS", "LRO", "MEK", "ML", "MST", "MTL", "MU", "MUC", "MÜR", "NOL", "NVP",
    "OK", "OPR", "OSL", "OVL", "PM", "RP", "RÜG", "V", "VB", "WTL",
    "WÜM",  # the article itself notes a swapped letter
}


def main() -> int:
    ap = argparse.ArgumentParser()
    ap.add_argument("--pack", type=Path, default=common.pack_path("de"))
    ap.add_argument("--page", type=Path)
    args = ap.parse_args()
    pack = json.loads(args.pack.read_text(encoding="utf-8"))
    data = json.loads(args.page.read_text(encoding="utf-8") if args.page else common.fetch(API))["parse"]
    listed = rows(data["text"])
    added, itself, doubtful = [], [], []
    for region in pack["regions"]:
        if region.get("origin") or region.get("retired") or region.get("special") or region["code"] not in listed:
            continue
        district, raw = listed[region["code"]]
        origin = pretty(unmark(raw), region["code"])
        capitals = letters("".join(c for c in raw.split(" / ")[0] if c.isupper()))
        if region["code"] in NOT_A_TOWN or "," in origin or re.match(r"(?:Landkreis|Kreis|Hansestadt|Stadt)\s", origin):
            doubtful.append(f'{region["code"]}={raw}')
        elif base(origin) in (base(district_name(district)), base(region["name"])):
            itself.append(region["code"])  # the code stands for the district itself
        elif not word_start_match(region["code"], origin) or not capitals.startswith(letters(region["code"])[:1]):
            doubtful.append(f'{region["code"]}={raw}')
        else:
            region["origin"] = origin
            common.tag(region, *pack["defaultSources"], "wikipedia-origins")
            added.append(f'{region["code"]}={origin}')
    common.set_source(
        pack, "wikipedia-origins", "Wikipedia: Liste der Kfz-Kennzeichen in Deutschland", "CC BY-SA 4.0",
        "Origin towns that the BKG data and the BMVI leaflet do not give", ARTICLE_URL, f"revision {data['revid']}")
    print(f"{len(added)} origins added, {len(itself)} codes stand for their district, "
          f"{len(doubtful)} doubtful (not added): " + "; ".join(doubtful), file=sys.stderr)
    print("added: " + "; ".join(added), file=sys.stderr)
    common.dump_pack(args.pack, pack)
    return 0


if __name__ == "__main__":
    sys.exit(main())
