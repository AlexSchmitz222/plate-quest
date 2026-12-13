#!/usr/bin/env python3
# SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
"""Adds the special plates (army, police, authorities, diplomats, ...) to the country packs.

They are bonus entries ("special": true) and do not count towards a country's total. Run it after
build_*.py and enrich_de.py; it removes earlier special entries first, so it can be repeated.

Sources:
  DE  Fahrzeug-Zulassungsverordnung (FZV), Anlage 2 (BGBl. 2023 I Nr. 199), an official work
      without copyright (§ 5 UrhG): https://www.gesetze-im-internet.de/fzv_2023/anlage_2.html
  AT  oesterreich.gv.at, "Sonderkennzeichen auf österreichischen Kraftfahrzeugen" (§ 26 KDV),
      CC BY 4.0: https://www.oesterreich.gv.at/de/themen/mobilitaet/kfz/5/1/Seite.061411
Only codes that are no regular code of the same country are added: B, HB, HH and BN in Germany or
B, K, S and W in Austria are also used for state bodies or diplomats, but are collected as the
place they stand for. Every code is checked against the source page when the script runs.

Usage: tools/packs/add_specials.py [--offline]
"""
import argparse
import html
import json
import re
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
import common  # noqa: E402

DE_URL = "https://www.gesetze-im-internet.de/fzv_2023/anlage_2.html"
AT_URL = "https://www.oesterreich.gv.at/de/themen/mobilitaet/kfz/5/1/Seite.061411"

SPECIALS = {
    "de": {
        "url": DE_URL,
        "note": "Special plates: FZV Anlage 2 (BGBl. 2023 I Nr. 199), official work, § 5 UrhG",
        "regions": [
            ("BD", "Bundesorgane (Bundestag, Bundesrat, Bundesregierung, Ministerien, Zoll u. a.)"),
            ("BG", "Bundespolizei, alte Zeichen (nicht mehr zugeteilt, noch gültig)"),
            ("BP", "Bundespolizei"),
            ("BW", "Wasserstraßen- und Schifffahrtsverwaltung des Bundes"),
            ("THW", "Technisches Hilfswerk"),
            ("Y", "Bundeswehr"),
            ("X", "NATO-Hauptquartiere in Deutschland"),
            ("BBL", "Brandenburg: Landesregierung, Landtag und Polizei"),
            ("BWL", "Baden-Württemberg: Landesregierung, Landtag und Polizei"),
            ("BYL", "Bayern: Landesregierung und Landtag"),
            ("HEL", "Hessen: Landesregierung und Landtag"),
            ("LSA", "Sachsen-Anhalt: Landesregierung, Landtag und Polizei"),
            ("LSN", "Sachsen: Landesregierung und Landtag"),
            ("MVL", "Mecklenburg-Vorpommern: Landesregierung und Landtag"),
            ("NL", "Niedersachsen: Landesregierung und Landtag"),
            ("NRW", "Nordrhein-Westfalen: Landesregierung, Landtag und Polizei"),
            ("RPL", "Rheinland-Pfalz: Landesregierung, Landtag und Polizei"),
            ("SAL", "Saarland: Landesregierung, Landtag und Polizei"),
            ("SH", "Schleswig-Holstein: Landesregierung, Landtag und Polizei"),
            ("THL", "Thüringen: Landesregierung und Landtag"),
            ("0", "Diplomatisches Corps und internationale Organisationen"),
            ("1-1", "Präsident des Deutschen Bundestages"),
        ],
    },
    "at": {
        "url": AT_URL,
        "note": "Special plates: oesterreich.gv.at, Sonderkennzeichen (§ 26 KDV), CC BY 4.0",
        "regions": [
            ("A", "Bundesorgane (Bundespräsident, Nationalrat, Bundesregierung u. a.)"),
            ("N", "Niederösterreich: Landesorgane"),
            ("O", "Oberösterreich: Landesorgane"),
            ("ST", "Steiermark: Landesorgane"),
            ("V", "Vorarlberg: Landesorgane"),
            ("BD", "Bundesbusdienst"),
            ("BH", "Bundesheer"),
            ("BP", "Bundespolizei"),
            ("FV", "Finanzverwaltung"),
            ("FW", "Feuerwehr"),
            ("JW", "Justizwache"),
            ("PT", "Post"),
            ("CD", "Diplomatisches Korps und internationale Organisationen"),
            ("CC", "Konsularkorps (Berufskonsuln)"),
            ("WD", "Diplomaten in Wien"),
            ("WK", "Konsularkorps in Wien"),
        ],
    },
}


# Codes the source names inside a cell or a sentence, not as a cell of their own
# ("0, B oder BN"; "Abkürzung "WD" für Fahrzeuge von Wiener Diplomaten").
LOOSE = {"de": {"0"}, "at": {"WD", "WK"}}


def page_codes(url: str, loose: set[str]) -> set[str]:
    """Table cells of the source page; a code is accepted if it stands alone in one of them."""
    text = common.fetch(url).decode("utf-8", errors="replace")
    text = re.sub(r"(?s)<(script|style)\b.*?</\1>", "", text)
    text = re.sub(r"</?(td|th|tr|p|br|li)[^>]*>", "\n", text)
    text = html.unescape(re.sub(r"<[^>]+>", "", text))
    cells = {line.strip() for line in text.splitlines() if line.strip()}
    # DE: the code and its text share a cell ("BD | ..."), the table has the code first.
    words = {w for w in re.findall(r"(?<![\w-])[A-Z0-9]+(?![\w-])", text) if w in loose}
    return cells | {c.split(" ")[0] for c in cells} | words


def state_of(code: str, name: str) -> str:
    """The "district" of a special plate: its state if it belongs to one, otherwise nationwide."""
    if ":" in name:  # "Brandenburg: Landesregierung, ..."
        return name.split(":")[0]
    return "Wien" if code in ("WD", "WK") else "Landesweit"


def main() -> int:
    ap = argparse.ArgumentParser()
    ap.add_argument("--offline", action="store_true", help="skip the check against the source pages")
    args = ap.parse_args()
    problems = []
    for country, spec in SPECIALS.items():
        path = common.PACKS / f"{country}.json"
        pack = json.loads(path.read_text(encoding="utf-8"))
        regions = [r for r in pack["regions"] if not r.get("special")]
        regular = {r["code"] for r in regions}
        codes = [c for c, _ in spec["regions"]]
        for clash in sorted(regular & set(codes)):
            problems.append(f"{country}: {clash} is a regular code")
        if len(set(codes)) != len(codes):
            problems.append(f"{country}: duplicate special codes")
        if not args.offline:
            seen = page_codes(spec["url"], LOOSE[country])
            problems += [f"{country}: {c} not found on {spec['url']}" for c in codes if c not in seen]
        pack["regions"] = regions + [{"code": c, "name": n, "special": True, "state": state_of(c, n)}
                                     for c, n in spec["regions"]]
        source = re.sub(r" \| Special plates:.*$", "", pack["source"])
        pack["source"] = f"{source} | {spec['note']}"
        path.write_text(json.dumps(pack, ensure_ascii=False, indent=1) + "\n", encoding="utf-8")
        print(f"{country}: {len(spec['regions'])} special plates", file=sys.stderr)
    for p in problems:
        print("PROBLEM:", p, file=sys.stderr)
    return 1 if problems else 0


if __name__ == "__main__":
    sys.exit(main())
