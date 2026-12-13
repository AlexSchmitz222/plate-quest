#!/usr/bin/env python3
# SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
"""Adds origin towns the BMVI leaflet does not cover (run after enrich_de.py).

Source: Wikidata (CC0). A dissolved German district that carried the code and names a seat
(capital) gives the origin: the code KÖT of the old district Köthen stands for Köthen. It is only
accepted if the code letters occur in the seat's name in order, starting at a word, and if the seat
is not simply the name of the present district (then the code stands for the district itself).
Without such a confirmation no origin is stored.

Usage: tools/packs/add_origins_wikidata.py [--pack FILE] [--results FILE]
(--results takes the saved SPARQL JSON answer instead of asking Wikidata, which rate limits.)
"""
import argparse
import json
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
import common  # noqa: E402
from enrich_de import base, pretty, word_start_match  # noqa: E402

QUERY = """SELECT ?code ?cl WHERE {
  ?d wdt:P395 ?code ; wdt:P17 wd:Q183 ; wdt:P36 ?cap ; wdt:P576 ?end .
  ?cap rdfs:label ?cl . FILTER(LANG(?cl)="de")
}"""


def main() -> int:
    ap = argparse.ArgumentParser()
    ap.add_argument("--pack", type=Path, default=common.PACKS / "de.json")
    ap.add_argument("--results", type=Path)
    args = ap.parse_args()
    pack = json.loads(args.pack.read_text(encoding="utf-8"))
    seats: dict[str, set[str]] = {}
    rows = (json.loads(args.results.read_text(encoding="utf-8"))["results"]["bindings"]
            if args.results else common.wikidata(QUERY))
    for row in rows:
        seats.setdefault(row["code"]["value"], set()).add(row["cl"]["value"])
    added = []
    for region in pack["regions"]:
        if region.get("origin") or region.get("retired") or region.get("special"):
            continue
        found = {s for s in seats.get(region["code"], ()) if word_start_match(region["code"], s)
                 and base(s) not in base(region["name"])}
        if len(found) == 1:
            region["origin"] = pretty(found.pop(), region["code"])
            added.append(f'{region["code"]}={region["origin"]}')
    if "Wikidata" not in pack["source"]:
        pack["source"] += " | Further origin towns: Wikidata (CC0), seats of dissolved districts"
    print(f"{len(added)} origins added: " + "; ".join(added), file=sys.stderr)
    args.pack.write_text(json.dumps(pack, ensure_ascii=False, indent=1) + "\n", encoding="utf-8")
    return 0


if __name__ == "__main__":
    sys.exit(main())
