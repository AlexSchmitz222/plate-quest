# SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
"""Helpers shared by the country pack builders."""
import json
import sys
import time
import urllib.error
import urllib.parse
import urllib.request
from pathlib import Path

UA = {"User-Agent": "plate-data-check/0.1"}
COUNTRIES = Path("app/src/main/assets/countries")
I18N = Path("app/src/main/assets/i18n")


def pack_path(code: str) -> Path:
    """The raw data of a country: assets/countries/<code>/pack.json (the offline map is geo.json next to it)."""
    return COUNTRIES / code.lower() / "pack.json"


def geo_path(code: str) -> Path:
    return COUNTRIES / code.lower() / "geo.json"


def fetch(url: str, timeout: int = 120) -> bytes:
    with urllib.request.urlopen(urllib.request.Request(url, headers=UA), timeout=timeout) as response:
        return response.read()


def wikidata(query: str) -> list[dict]:
    """Runs a SPARQL query on Wikidata (CC0). The endpoint allows about one request per minute."""
    url = "https://query.wikidata.org/sparql?" + urllib.parse.urlencode({"query": query})
    request = urllib.request.Request(url, headers={**UA, "Accept": "application/sparql-results+json"})
    for attempt in range(5):
        try:
            with urllib.request.urlopen(request, timeout=120) as response:
                return json.load(response)["results"]["bindings"]
        except urllib.error.HTTPError as error:
            if error.code != 429 or attempt == 4:
                raise
            print("Wikidata is rate limiting, waiting a minute ...", file=sys.stderr)
            time.sleep(70)
    raise AssertionError("unreachable")


def compare(label: str, ours: set[str], theirs: set[str]) -> None:
    """Reports the differences between our codes and a second source; changes nothing."""
    print(f"{label}: {len(ours)} codes, second source {len(theirs)}", file=sys.stderr)
    print(f"  only here ({len(ours - theirs)}): {' '.join(sorted(ours - theirs))}", file=sys.stderr)
    print(f"  only in the second source ({len(theirs - ours)}): {' '.join(sorted(theirs - ours))}",
          file=sys.stderr)


def check(regions: list[dict]) -> list[str]:
    """Structural problems of a region list."""
    codes = [r["code"] for r in regions]
    problems = []
    dup = sorted({c for c in codes if codes.count(c) > 1})
    if dup:
        problems.append("duplicate codes: " + ", ".join(dup))
    empty = [r["code"] for r in regions if not r["name"].strip()]
    if empty:
        problems.append("codes without a name: " + ", ".join(empty))
    return problems


def write_pack(out: Path, pack: dict, problems: list[str]) -> int:
    for problem in problems:
        print("PROBLEM:", problem, file=sys.stderr)
    out.parent.mkdir(parents=True, exist_ok=True)
    if out.exists():  # data that is written by hand stays when a pack is built again
        old = json.loads(out.read_text(encoding="utf-8"))
        for key in ("plate",):
            if key in old and key not in pack:
                pack[key] = old[key]
    out.write_text(json.dumps(pack, ensure_ascii=False, indent=1) + "\n", encoding="utf-8")
    print(f"written {out} ({len(pack['regions'])} regions)", file=sys.stderr)
    return 1 if problems else 0
