#!/usr/bin/env python3
# SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
"""Finds fixed spacing and colours in the app code: they belong in Theme.kt (Spacing, colour scheme).

Reported are `<number>.dp` and `Color(0x...)` outside Theme.kt, except sizes of icons and minimum heights, which are
part of the component itself. Existing hits are listed per file in tools/check_ui_baseline.json; the check fails when a
file has more than its baseline, so the number can only go down. `--update` writes the current numbers as the baseline.
"""
import json
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
SOURCES = ROOT / "app/src/main/kotlin"
BASELINE = Path(__file__).with_name("check_ui_baseline.json")
HIT = re.compile(r"\b\d+(\.\d+)?\.dp\b|\bColor\(0x")
ALLOWED = re.compile(r"\bsize\s*=|heightIn\(min|widthIn\(min|\.size\(|\bwidth\(|\bheight\(|\.sizeIn\(")


def count() -> dict[str, int]:
    found = {}
    for path in sorted(SOURCES.rglob("*.kt")):
        if path.name == "Theme.kt":
            continue
        hits = sum(1 for line in path.read_text(encoding="utf-8").splitlines()
                   if HIT.search(line) and not ALLOWED.search(line) and not line.lstrip().startswith(("//", "*", "/*")))
        if hits:
            found[path.name] = hits
    return found


def main() -> int:
    current = count()
    if "--update" in sys.argv:
        BASELINE.write_text(json.dumps(current, indent=1, sort_keys=True) + "\n", encoding="utf-8")
        print(f"baseline written: {sum(current.values())} hits in {len(current)} files")
        return 0
    base = json.loads(BASELINE.read_text(encoding="utf-8")) if BASELINE.exists() else {}
    worse = {f: (n, base.get(f, 0)) for f, n in current.items() if n > base.get(f, 0)}
    for f, (n, b) in sorted(worse.items()):
        print(f"{f}: {n} fixed dp values or colours (allowed {b}); use Spacing or the theme", file=sys.stderr)
    better = sum(base.values()) - sum(min(current.get(f, 0), b) for f, b in base.items())
    if better:
        print(f"{better} fewer than the baseline: run tools/check_ui.py --update")
    print(f"check_ui: {sum(current.values())} hits, baseline {sum(base.values())}")
    return 1 if worse else 0


if __name__ == "__main__":
    sys.exit(main())
