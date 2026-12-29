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
import bd_wikipedia  # noqa: E402
import state_bodies  # noqa: E402
import diplomats_wikipedia  # noqa: E402

DE_URL = "https://www.gesetze-im-internet.de/fzv_2023/anlage_2.html"
DIPLOMATS_URL = "https://berlinonline.github.io/berlin-legacy-datasets/data/kfz-kennz-diplomat.csv"
ARTICLE_URL = diplomats_wikipedia.ARTICLE_URL
DIPLOMATS_SOURCE = dict(
    id="berlin-diplomats", name="Senatsverwaltung für Wirtschaft Berlin: Liste der Diplomaten-Kennzeichen in Deutschland",
    license="CC BY", covers="Diplomatic codes 0-<code> and the countries they stand for", url=DIPLOMATS_URL, version="status 2012")
LEADERS_SOURCE = dict(
    id="maintainer", name="Maintainer's knowledge from a previous plate collecting app",
    license="Facts only; not independently verified", covers="0-1 to 0-4 (federal president, chancellor, foreign minister, first state secretary)")
AT_URL = "https://www.oesterreich.gv.at/de/themen/mobilitaet/kfz/5/1/Seite.061411"
CH_URL = "https://de.wikipedia.org/wiki/Kontrollschild_(Schweiz)"
FR_URL = "https://de.wikipedia.org/wiki/Kfz-Kennzeichen_(Frankreich)"
# What a country calls "all over the country" in its pack language
NATIONWIDE = {"de": "Bundesweit", "at": "Bundesweit", "ch": "Schweizweit", "fr": "National"}

# Where the descriptions of plate varieties (assets/texts, "plateKinds") come from; they are texts, not regions.
PLATE_TYPE_SOURCES = {
    "de": dict(id="plate-types", name="Wikipedia: Vehicle registration plates of Germany (plate varieties)", license="CC BY-SA 4.0",
               covers="Electric, historic, seasonal, green, red and short-term plates", url="https://en.wikipedia.org/wiki/Vehicle_registration_plates_of_Germany", version=common.NOT_RECORDED),
    "at": dict(id="plate-types", name="oesterreich.gv.at: Kennzeichen", license="Official work, free of copyright (§ 7 UrhG)",
               covers="Electric, personalised and interchangeable plates", url="https://www.oesterreich.gv.at/themen/mobilitaet/kfz/5/Seite.060600.html", version=common.NOT_RECORDED),
    "ch": dict(id="plate-types", name="Wikipedia: Vehicle registration plates of Switzerland (plate colours)", license="CC BY-SA 4.0",
               covers="Colours of the standard, moped and farm plates", url="https://en.wikipedia.org/wiki/Vehicle_registration_plates_of_Switzerland", version=common.NOT_RECORDED),
    "fr": dict(id="plate-types", name="service-public.gouv.fr and Wikipedia: Vehicle registration plates of France", license="Licence Ouverte 2.0 (Etalab), CC BY-SA 4.0",
               covers="Temporary and garage plates (pink since 2026), collection and diplomatic plates", url="https://www.service-public.gouv.fr/particuliers/vosdroits/F20319?lang=en", version=common.NOT_RECORDED),
}

SPECIALS = {
    "de": {
        "url": DE_URL,
        "source": dict(
            id="fzv", name="Fahrzeug-Zulassungsverordnung (FZV), Anlage 2 (BGBl. 2023 I Nr. 199)",
            license="Official work, no copyright (§ 5 UrhG)", covers="Special plates (federal bodies, police, army, NATO, THW, state governments)",
            url=DE_URL),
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
        "source": dict(
            id="oesterreich-special", name="oesterreich.gv.at: Sonderkennzeichen (§ 26 KDV)", license="CC BY 4.0",
            covers="Special plates (federal bodies, army, police, diplomats)", url=AT_URL),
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
    "ch": {
        "url": CH_URL,
        "source": dict(
            id="wikipedia-ch", name="Wikipedia: Kontrollschild (Schweiz)", license="CC BY-SA 4.0",
            covers="Special plate types (military, diplomatic, consular, garage); the article cites the VFBF ordinance",
            url=CH_URL, version="revision 272764271"),
        "regions": [
            ("M", "Militärfahrzeuge (Armee, Grenzwachtkorps u. a.)"),
            ("CD", "Diplomatisches Korps und internationale Organisationen"),
            ("CC", "Konsularisches Korps"),
            ("AT", "Verwaltungs- und technisches Personal von Vertretungen"),
            ("U", "Garagen- und Händlerschilder"),
        ],
    },
    "fr": {
        "url": FR_URL,
        "source": dict(
            id="wikipedia-fr", name="Wikipedia: Kfz-Kennzeichen (Frankreich)", license="CC BY-SA 4.0",
            covers="Special plate series (dealer, provisional, diplomatic and consular)", url=FR_URL,
            version="revision 273007176"),
        "regions": [
            ("W", "Plaques de garage (essais et démonstrations)"),
            ("WW", "Plaques provisoires"),
            ("CMD", "Corps diplomatique, chef de mission"),
            ("CD", "Corps diplomatique"),
            ("C", "Corps consulaire"),
            ("K", "Personnel des missions et des organisations internationales"),
        ],
    },
}


# Codes the source names inside a cell or a sentence, not as a cell of their own
# ("0, B oder BN"; "Abkürzung "WD" für Fahrzeuge von Wiener Diplomaten").
LOOSE = {"de": {"0"}, "at": {"WD", "WK"}, "ch": {"M", "CD", "CC", "AT", "U"}, "fr": {"W", "WW", "CMD", "CD", "C", "K"}}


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


def state_of(code: str, name: str, country: str = "de") -> str:
    """The "district" of a special plate: its state if it belongs to one, otherwise nationwide."""
    if ":" in name:  # "Brandenburg: Landesregierung, ..."
        return name.split(":")[0]
    return "Wien" if code in ("WD", "WK") else NATIONWIDE[country]


def main() -> int:
    ap = argparse.ArgumentParser()
    ap.add_argument("--offline", action="store_true", help="skip the check against the source pages; the German pack is then left as it is")
    args = ap.parse_args()
    problems = []
    for country, spec in SPECIALS.items():
        path = common.pack_path(country)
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
            wikipedia_codes: set[str] = set()
            confirmed: set[str] = set()
            state_body_codes: set[str] = set()
            if not args.offline:
                bodies, leaders_listed, kfz_revision = bd_wikipedia.fetch()
                have = {c for c, _ in spec["regions"]}
                extra += [(f"BD {n}", f"Bundesorgane ({name})") for n, name in sorted(bodies.items(), key=lambda kv: int(kv[0]))
                          if f"BD {n}" not in have]
                confirmed = set(leaders_listed) & {c for c, _ in STATE_LEADERS + [("1-1", "")]}
                en_path = common.TEXTS / "en.json"
                en_all = json.loads(en_path.read_text(encoding="utf-8"))
                body_codes, body_english, _ = state_bodies.entries(pack["states"], en_all["countries"]["DE"]["states"])
                extra += body_codes
                state_body_codes = {c for c, _ in body_codes}
                en_all["countries"]["DE"]["names"].update(body_english)
                en_path.write_text(json.dumps(en_all, ensure_ascii=False, indent=1) + "\n", encoding="utf-8")
                kfz_codes = {f"BD {n}" for n in bodies} - have

                listed, revision = diplomats_wikipedia.fetch()
                known = {c for c, _ in extra} | regular
                more = [(f"0-{n}", f"Diplomaten: {name}") for n, name in sorted(listed.items(), key=lambda kv: int(kv[0]))
                        if f"0-{n}" not in known]
                wikipedia_codes = {c for c, _ in more}
                extra += more
            if not args.offline and len(extra) < 100:
                problems.append("de: diplomat list looks incomplete")
            clash = {c for c, _ in extra} & set(codes) | ({c for c, _ in extra} & regular)
            problems += [f"de: {c} duplicated" for c in sorted(clash)]
        leaders = {c for c, _ in STATE_LEADERS} if country == "de" else set()
        kfz_new = kfz_codes if country == "de" and not args.offline else set()
        diplomat_codes = {c for c, _ in extra} - leaders - (wikipedia_codes if country == "de" else set()) \
            - (state_body_codes if country == "de" else set())
        pack["regions"] = regions + [{"code": c, "name": n, "special": True, "state": state_of(c, n, country)}
                                     for c, n in spec["regions"] + extra]
        for r in pack["regions"]:
            if r["code"] in kfz_new or (country == "de" and r["code"] in state_body_codes) or (country == "de" and r["code"] in confirmed and r["code"] in leaders):
                common.tag(r, "wikipedia-kfz")
            elif r["code"] in leaders:
                common.tag(r, "maintainer")
            elif r["code"] in diplomat_codes:
                common.tag(r, "berlin-diplomats")
            elif country == "de" and r["code"] in wikipedia_codes:
                common.tag(r, "wikipedia-diplomats")
            elif r.get("special"):
                common.tag(r, spec["source"]["id"])
        common.keyify_states(pack)
        # English is the fallback of every language: it has to name every special plate and its state (by key)
        en = json.loads((common.TEXTS / "en.json").read_text(encoding="utf-8"))["countries"].get(country.upper(), {})
        for r in pack["regions"]:
            if r.get("special") and r["code"] not in en.get("names", {}):
                problems.append(f"{country}: no English name for {r['code']} in assets/texts/en.json")
        for state in {s for r in pack["regions"] if r.get("special") for s in (r.get("states") or [r.get("state")]) if s}:
            if state not in en.get("states", {}):
                problems.append(f"{country}: no English name for the state key {state} in assets/texts/en.json")
        source = dict(spec["source"])
        if "version" not in source:  # a page that is read when the check runs
            old = next((s for s in pack.get("sources", []) if s["id"] == source["id"]), {})
            source["version"] = old.get("version", common.NOT_RECORDED) if args.offline else common.retrieved()
        common.set_source(pack, **source)
        if country in PLATE_TYPE_SOURCES:
            common.set_source(pack, **PLATE_TYPE_SOURCES[country])
        if country == "de":
            common.set_source(pack, **DIPLOMATS_SOURCE)
            if any(r.get("src") == ["maintainer"] for r in pack["regions"]):
                common.set_source(pack, **LEADERS_SOURCE)
            else:
                pack["sources"] = [s for s in pack["sources"] if s["id"] != "maintainer"]
            if kfz_new or confirmed or state_body_codes:
                common.set_source(
                    pack, id="wikipedia-kfz", name="Wikipedia: Kfz-Kennzeichen (Deutschland)", license="CC BY-SA 4.0",
                    covers="Numbered BD plates of the federal bodies; confirms 0-1 to 0-4 (state leadership); "
                    "ministry names as the article gives them; the digit after a state code (NRW 5, BWL 4, ...): the "
                    "rule for NRW, the police patterns of some states, for the others the recommended assignment, "
                    "which is not binding", url=bd_wikipedia.ARTICLE_URL, version=f"revision {kfz_revision}")
            if wikipedia_codes:
                common.set_source(
                    pack, id="wikipedia-diplomats", name="Wikipedia: Diplomatenkennzeichen (Deutschland)",
                    license="CC BY-SA 4.0", covers="Diplomatic codes the Berlin list lacks (Kosovo, Montenegro, newer states, "
                    "international organisations 170 to 199 and 300 and up); the article cites the Federal Ministry of Transport",
                    url=ARTICLE_URL, version=f"revision {revision}")
        if args.offline and country == "de":
            # Diplomats, BD numbers and state body plates only come from the online sources: writing now
            # would drop them from the pack.
            print("de: not written (--offline cannot rebuild the online-only special plates)", file=sys.stderr)
            continue
        common.dump_pack(path, pack)
        print(f"{country}: {len(spec['regions'])} special plates", file=sys.stderr)
    for p in problems:
        print("PROBLEM:", p, file=sys.stderr)
    return 1 if problems else 0


if __name__ == "__main__":
    sys.exit(main())
