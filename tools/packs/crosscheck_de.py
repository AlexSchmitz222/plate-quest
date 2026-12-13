#!/usr/bin/env python3
# SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
"""Compares the German pack with a second source: the Berlin open data list of plates (July 2012, CC BY).

Prints every code that both lists have but that disagrees in the state, and the codes that only one
list has. Nothing is written; the 2012 list is older, so differences are hints, not corrections.

Usage: tools/packs/crosscheck_de.py
"""
import csv
import io
import json
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
import common  # noqa: E402

URL = "https://berlinonline.github.io/berlin-legacy-datasets/data/kfz-kennz-d.csv"


def main() -> int:
    pack = json.loads((common.PACKS / "de.json").read_text(encoding="utf-8"))
    mine = {r["code"]: r for r in pack["regions"] if not r.get("special")}
    rows = list(csv.reader(io.StringIO(common.fetch(URL).decode("utf-8"))))[1:]
    old = {r[0]: (r[1], r[2]) for r in rows if len(r) == 3}
    def states(code):
        return mine[code].get("states") or ([mine[code]["state"]] if mine[code].get("state") else [])

    different = [(c, states(c), old[c][1], old[c][0]) for c in old
                 if c in mine and states(c) and old[c][1] not in states(c)]
    for code, now, then, name in sorted(different):
        print(f"state differs: {code} ({name}) pack={now} 2012={then}")
    print(f"{len(old)} codes in 2012, {len(mine)} now, {len(different)} state differences; "
          f"gone since 2012: {len(set(old) - set(mine))}, new: {len(set(mine) - set(old))}", file=sys.stderr)
    return 0


if __name__ == "__main__":
    sys.exit(main())
