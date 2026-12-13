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
  DE  diplomatic country codes "0-<code>": "Liste der Diplomaten-Kennzeichen in Deutschland"
      (Senatsverwaltung für Wirtschaft, Berlin; status 2012), CC BY:
      https://datenregister.berlin.de/dataset/liste-der-diplomaten-kennzeichen-in-d
      0-1 to 0-4 (head of state, chancellor, foreign minister, first state secretary of the Auswärtiges
      Amt) are reserved for the German state leadership; the fourth is not backed by a source.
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
import special_en  # noqa: E402

DE_URL = "https://www.gesetze-im-internet.de/fzv_2023/anlage_2.html"
DIPLOMATS_URL = "https://berlinonline.github.io/berlin-legacy-datasets/data/kfz-kennz-diplomat.csv"
DIPLOMATS_NOTE = ("Diplomatic codes: Senatsverwaltung für Wirtschaft Berlin, Liste der Diplomaten-Kennzeichen "
                  "in Deutschland (status 2012), CC BY")
AT_URL = "https://www.oesterreich.gv.at/de/themen/mobilitaet/kfz/5/1/Seite.061411"

SPECIALS = {
    "de": {
        "url": DE_URL,
        "note": "Special plates: FZV Anlage 2 (BGBl. 2023 I Nr. 199), official work, § 5 UrhG",
        "regions": [
            ("BD", "Bundesorgane (Bundestag, Bundesrat, Bundesregierung, Ministerien, Zoll u. a.)"),
            ("BD 4", "Bundesorgane (Zulassungsbehörde Karlsruhe)"),
            ("BD 8", "Bundesorgane (Zoll, Offenbach)"),
            ("BD 16", "Bundesorgane (Zoll, Offenbach)"),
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
    # DE: "BD 4 ..." and "BD 8 und 16 ..." name numbered BD plates.
    bd = {f"BD {n}" for m in re.finditer(r"\bBD (\d+)(?: und (\d+))?", text) for n in m.groups() if n}
    return cells | {c.split(" ")[0] for c in cells} | words | bd


STATE_LEADERS = [
    ("0-1", "Bundespräsident"),
    ("0-2", "Bundeskanzler"),
    ("0-3", "Außenminister"),
    ("0-4", "Erster Staatssekretär im Auswärtigen Amt"),
]


def diplomats() -> list[tuple[str, str]]:
    """"0-<code>" plates of the missions, from the Berlin open data list (code, country)."""
    rows = common.fetch(DIPLOMATS_URL).decode("utf-8").replace("\r", "").splitlines()[1:]
    out = []
    for row in rows:
        code, _, country = row.partition(",")
        if code.isdigit() and country:
            out.append((f"0-{code}", f"Diplomaten: {country.strip()}"))
    return out


def state_of(code: str, name: str) -> str:
    """The "district" of a special plate: its state if it belongs to one, otherwise nationwide."""
    if ":" in name:  # "Brandenburg: Landesregierung, ..."
        return name.split(":")[0]
    return "Wien" if code in ("WD", "WK") else "Bundesweit"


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
        extra = []
        if country == "de":
            extra = STATE_LEADERS + ([] if args.offline else diplomats())
            if not args.offline and len(extra) < 100:
                problems.append("de: diplomat list looks incomplete")
            clash = {c for c, _ in extra} & set(codes) | ({c for c, _ in extra} & regular)
            problems += [f"de: {c} duplicated" for c in sorted(clash)]
        pack["regions"] = regions + [{"code": c, "name": n, "special": True, "state": state_of(c, n)}
                                     for c, n in spec["regions"] + extra]
        english = {"de": special_en.DE_NAMES, "at": special_en.AT_NAMES}[country]
        names_en = {}
        for r in pack["regions"]:
            if not r.get("special"):
                continue
            if r["code"].startswith("0-") and r["name"].startswith("Diplomaten: "):
                land = r["name"].removeprefix("Diplomaten: ")
                if land not in special_en.COUNTRIES:
                    problems.append(f"de: no English name for {land}")
                    continue
                names_en[r["code"]] = f"Diplomats: {special_en.COUNTRIES[land]}"
            elif r["code"] in english:
                names_en[r["code"]] = english[r["code"]]
            else:
                problems.append(f"{country}: no English name for {r['code']}")
        # all of them, or the groups would split
        used = {s for r in pack["regions"] for s in (r.get("states") or [r.get("state")]) if s}
        states_en = {}
        for state in sorted(used):
            if state in special_en.STATES:
                states_en[state] = special_en.STATES[state]
            else:
                problems.append(f"{country}: no English name for the state {state}")
        pack["translations"] = {"en": {"names": names_en, "states": states_en}}
        note = spec["note"] + (f" | {DIPLOMATS_NOTE}" if country == "de" else "")
        pack["source"] = re.sub(r" \| Diplomatic codes:[^|]*?(?= \||$)", "", pack["source"])
        if " | Special plates:" in pack["source"]:  # keep what other scripts appended after it
            pack["source"] = re.sub(r" \| Special plates:[^|]*?(?= \||$)", lambda _: f" | {note}", pack["source"])
        else:
            pack["source"] = f"{pack['source']} | {note}"
        path.write_text(json.dumps(pack, ensure_ascii=False, indent=1) + "\n", encoding="utf-8")
        print(f"{country}: {len(spec['regions'])} special plates", file=sys.stderr)
    for p in problems:
        print("PROBLEM:", p, file=sys.stderr)
    return 1 if problems else 0


if __name__ == "__main__":
    sys.exit(main())
