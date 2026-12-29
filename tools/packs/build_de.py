#!/usr/bin/env python3
# SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
"""Builds the German country pack from the official KBA list and cross-checks it with Wikidata.

Primary source: Kraftfahrt-Bundesamt, "Kfz-Kennzeichen und auslaufende Kennzeichen in
Deutschland" (leaflet, source: Verkehrsblatt). The KBA permits reproduction and distribution,
also in digital form and in extracts, with attribution.
Cross-check: Wikidata property P395 (CC0). Differences are only reported, never merged.

Usage: tools/packs/build_de.py [--pdf FILE] [--out FILE]
Needs `pdftotext` (poppler-utils). Without --pdf the leaflet is downloaded.
"""
import argparse
import json
import re
import subprocess
import sys
import tempfile
import time
import urllib.error
import urllib.parse
import urllib.request
from pathlib import Path
from html import unescape

sys.path.insert(0, str(Path(__file__).parent))
import common  # noqa: E402

KBA_URL = ("https://www.kba.de/SharedDocs/Downloads/DE/Presse/"
           "kfz_kennzeichenliste_faltblatt.pdf?__blob=publicationFile")
UA = {"User-Agent": "plate-data-check/0.1"}
COLUMNS = ((0, 300, 42.5, 85.0), (300, 600, 311.8, 354.3))  # x range, code x, name x
CODE_RE = re.compile(r"^[A-ZÄÖÜ]{1,3}$")
# The leaflet leaves this former district empty; the code stands for Hünfeld (district of Fulda).
FORMER_FIXES = {"HÜN": "Hünfeld"}
# Typos in the KBA leaflet (checked against Wikidata labels); applied to (code, name).
CORRECTIONS = {
    ("PAR", "Kehlheim"): "Kelheim",
    ("BH", "Raststatt"): "Rastatt",
    ("NEA", "Neustadt an der Aisch-Bad Winsheim"): "Neustadt an der Aisch-Bad Windsheim",
}


def words(pdf: Path):
    """Yields (page, x, y, text) for every word of the leaflet."""
    html = subprocess.run(["pdftotext", "-bbox", str(pdf), "-"], check=True, capture_output=True,
                          text=True).stdout
    number = 0
    for m in re.finditer(r'<page |<word xMin="([\d.]+)" yMin="([\d.]+)"[^>]*>([^<]*)</word>', html):
        if m[0] == "<page ":
            number += 1
        else:
            yield number, float(m[1]), float(m[2]), unescape(m[3])


def issued(pdf: Path) -> str | None:
    text = subprocess.run(["pdftotext", str(pdf), "-"], check=True, capture_output=True, text=True).stdout
    m = re.search(r"Stand:\s*(\d\d)\.(\d\d)\.(\d{4})", text)
    return f"{m[3]}-{m[2]}-{m[1]}" if m else None


def parse_table(pdf: Path) -> list[tuple[str, str, list[str]]]:
    """Returns (code, name, notes) of the table "Festgelegte Unterscheidungszeichen"."""
    all_words = list(words(pdf))
    # The table ends at the footnote "1)" that stands alone at the left margin.
    end = next((p, y) for p, x, y, t in all_words if t == "1)" and x < 60)
    entries: list[tuple[str, list[str]]] = []
    for lo, hi, code_x, name_x in COLUMNS:
        for page in sorted({p for p, *_ in all_words if p >= 3}):
            col = [(y, x, t) for p, x, y, t in all_words if p == page and lo <= x < hi and (p, y) < (end[0], end[1] - 8)]
            codes = sorted((y, t) for y, x, t in col if abs(x - code_x) < 4 and CODE_RE.match(t))
            owned: dict[float, list[tuple[int, float, str]]] = {y: [] for y, _ in codes}
            for y, x, t in col:
                if x < name_x - 4:
                    continue
                # Superscript footnote marks sit a few points above the baseline, so the owner
                # is the last code that starts at most 5 points below the word.
                owners = [cy for cy, _ in codes if cy <= y + 5]
                if owners:
                    line = round((y - owners[-1]) / 14)
                    owned[owners[-1]].append((line, x, t))
            for y, code in codes:
                entries.append((code, [t for _, _, t in sorted(owned[y])]))
    result = []
    for code, parts in entries:
        notes = []
        if "auslaufend" in parts:
            notes.append("auslaufend " + " ".join(parts[parts.index("auslaufend") + 1:]))
            parts = parts[:parts.index("auslaufend")]
        districts: list[list[str]] = [[]]
        for token in parts:
            token = token.strip()
            if token == ",":
                continue
            if re.fullmatch(r"\d\)", token):  # footnote that closes one of several districts
                if districts[-1]:
                    districts.append([])
            elif re.fullmatch(r"\d|[a-z]\)", token):  # stray footnote marker
                continue
            else:
                districts[-1].append(token.lstrip(", "))
        names = [" ".join(d) for d in districts if d]
        names = [re.sub(r"-\s+(?=[A-ZÄÖÜ])", "-", re.sub(r"-\s+(?=[a-zäöü])", "", n)) for n in names]  # line-break hyphens
        names = [CORRECTIONS.get((code, n), n) for n in names]
        result.append((code, " / ".join(names), notes))
    return result


def parse_expiring(pdf: Path) -> list[tuple[str, str, str]]:
    """Returns (code, former district, successor) of the table "auslaufende Kennzeichen"."""
    all_words = [w for w in words(pdf) if w[0] in (12, 13) and not re.fullmatch(r"\d+", w[3])]
    result = []
    for page in (12, 13):
        col = [(y, x, t) for p, x, y, t in all_words if p == page and y > (200 if page == 12 else 90)]
        codes = sorted((y, t) for y, x, t in col if abs(x - 43) < 4 and CODE_RE.match(t))
        owned: dict[float, list[tuple[int, float, str]]] = {y: [] for y, _ in codes}
        for y, x, t in col:
            owners = [cy for cy, _ in codes if cy <= y + 5]
            if x > 100 and owners:
                owned[owners[-1]].append((round((y - owners[-1]) / 14), x, t))
        for y, code in codes:
            parts = sorted(owned[y])
            former = " ".join(t for _, x, t in parts if x < 350)
            successor = " ".join(t for _, x, t in parts if x >= 350)
            former = re.sub(r"-\s+(?=[A-ZÄÖÜ])", "-", re.sub(r"-\s+(?=[a-zäöü])", "", former))
            result.append((code, FORMER_FIXES.get(code, former), successor))
    return result


def wikidata_codes() -> set[str]:
    query = "SELECT DISTINCT ?code WHERE { ?i wdt:P395 ?code ; wdt:P17 wd:Q183 . }"
    url = "https://query.wikidata.org/sparql?" + urllib.parse.urlencode({"query": query})
    request = urllib.request.Request(url, headers={**UA, "Accept": "application/sparql-results+json"})
    for attempt in range(4):
        try:
            with urllib.request.urlopen(request, timeout=120) as response:
                data = json.load(response)
            break
        except urllib.error.HTTPError as error:
            if error.code != 429 or attempt == 3:
                raise
            time.sleep(70)  # the endpoint allows about one request per minute
    return {b["code"]["value"].strip().upper() for b in data["results"]["bindings"]}


def main() -> int:
    ap = argparse.ArgumentParser()
    ap.add_argument("--pdf", type=Path)
    ap.add_argument("--out", type=Path, default=common.pack_path("de"))
    ap.add_argument("--no-wikidata", action="store_true")
    args = ap.parse_args()

    with tempfile.TemporaryDirectory() as tmp:
        pdf = args.pdf
        if pdf is None:
            pdf = Path(tmp) / "kba.pdf"
            request = urllib.request.Request(KBA_URL, headers=UA)
            with urllib.request.urlopen(request, timeout=120) as response:
                pdf.write_bytes(response.read())
        entries = parse_table(pdf)
        expiring = parse_expiring(pdf)
        stand = issued(pdf)

    codes = [c for c, _, _ in entries]
    problems = []
    if len(codes) != len(set(codes)):
        problems.append("duplicate codes: " + ", ".join(sorted({c for c in codes if codes.count(c) > 1})))
    empty = [c for c, n, _ in entries if not n]
    if empty:
        problems.append("codes without a name: " + ", ".join(empty))
    # HZ and L are current and expiring at once (leaflet footnotes a and b): keep the current entry.
    shadowed = [c for c, _, _ in expiring if c in codes]
    expiring = [e for e in expiring if e[0] not in codes]
    if any(not name for _, name, _ in expiring):
        problems.append("expiring codes without a name: " + ", ".join(c for c, n, _ in expiring if not n))
    print(f"expiring: {len(expiring)} codes, skipped as also current: {' '.join(shadowed)}", file=sys.stderr)
    by_len = {n: sum(len(c) == n for c in codes) for n in (1, 2, 3)}
    print(f"KBA leaflet of {stand}: {len(codes)} codes {by_len}", file=sys.stderr)

    if not args.no_wikidata:
        wd = wikidata_codes()
        only_kba, only_wd = sorted(set(codes) - wd), sorted(wd - set(codes))
        print(f"Wikidata: {len(wd)} codes; only in KBA ({len(only_kba)}): {' '.join(only_kba)}", file=sys.stderr)
        print(f"only in Wikidata ({len(only_wd)}): {' '.join(only_wd)}", file=sys.stderr)

    for p in problems:
        print("PROBLEM:", p, file=sys.stderr)
    pack = {
        "code": "DE",
        "language": "de", "name": "Deutschland",
        "license": "CC-BY-SA-4.0",
        "regions": [{"code": c, "name": n} for c, n, _ in sorted(entries)]
        + [{"code": c, "name": n, "retired": True, "successor": succ} for c, n, succ in sorted(expiring)],
    }
    common.set_source(
        pack, "kba", "Kraftfahrt-Bundesamt: Kfz-Kennzeichen und auslaufende Kennzeichen in Deutschland (Verkehrsblatt)",
        "KBA permits reproduction and distribution with attribution", "Plate codes, district names and retired codes",
        KBA_URL, f"status {stand}" if stand else common.NOT_RECORDED, default=True)
    args.out.parent.mkdir(parents=True, exist_ok=True)
    common.dump_pack(args.out, pack)
    print(f"written {args.out}", file=sys.stderr)
    return 1 if problems else 0


if __name__ == "__main__":
    sys.exit(main())
