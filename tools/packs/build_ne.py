#!/usr/bin/env python3
# SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
"""Builds the packs and maps of Czechia, Romania, Bulgaria and Ireland.

In these countries the plate code stands for a first-level region (kraj, județ, oblast, county), so
one source each is enough:
  codes    the English Wikipedia article "Vehicle registration plates of <country>" (CC BY-SA 4.0);
           every code is looked up in the article's tables, the revision is recorded; cross-check
           against Wikidata P395 (CC0)
  names    Wikidata labels of the ISO 3166-2 subdivisions (CC0), in the country's language, English
           and German
  shapes   Natural Earth admin 1, 1:10m (public domain), simplified

The code table (code -> ISO 3166-2 subdivision) is written out below from the articles; the script
fails if the article no longer lists a code. Bulgarian plates use the Cyrillic letters that look like
Latin ones (А В Е К М Н О Р С Т У Х); the pack stores the Latin look-alikes, as people type them.

Usage: tools/packs/build_ne.py [cz ro bg ie] [--ne FILE.geojson] [--epsilon 0.004]
"""
import argparse
import html
import json
import math
import re
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
import common  # noqa: E402
import geo  # noqa: E402

NE_URL = ("https://raw.githubusercontent.com/nvkelso/natural-earth-vector/v5.1.1/geojson/"
          "ne_10m_admin_1_states_provinces.geojson")
WIKI_API = "https://en.wikipedia.org/w/api.php?action=parse&page={}&prop=text%7Crevid&format=json&formatversion=2"
SCALE = 10000
CYRILLIC = str.maketrans("ABEKMHOPCTYX", "АВЕКМНОРСТУХ")

# code -> (ISO 3166-2, Natural Earth features as (iso_3166_2, name) or None for all of the iso code)
COUNTRIES = {
    "cz": {
        "article": "Vehicle_registration_plates_of_the_Czech_Republic", "language": "cs", "name": "Česko",
        "adm0": "CZE", "lat": 49.8, "layout": "second-character", "qid": "Q213",
        "plate": {"background": "#FFFFFF", "ink": "#1B1B1B", "eu": "CZ",
                  "parts": [{"text": "1"}, {"text": "A", "collected": True, "joined": True}, {"text": "2 3456", "joined": True}]},
        "codes": {
            "A": ("CZ-10", ["CZ-PR"]), "S": ("CZ-20", ["CZ-ST"]), "C": ("CZ-31", ["CZ-JC"]), "P": ("CZ-32", ["CZ-PL"]),
            "K": ("CZ-41", ["CZ-KA"]), "U": ("CZ-42", ["CZ-US"]), "L": ("CZ-51", ["CZ-LI"]), "H": ("CZ-52", ["CZ-KR"]),
            "E": ("CZ-53", ["CZ-PA"]), "J": ("CZ-63", ["CZ-VY"]), "B": ("CZ-64", ["CZ-JM"]), "M": ("CZ-71", ["CZ-OL"]),
            "Z": ("CZ-72", ["CZ-ZL"]), "T": ("CZ-80", ["CZ-MO"]),
        },
        "strip": {"cs": [], "en": [], "de": []},
    },
    "ro": {
        "article": "Vehicle_registration_plates_of_Romania", "language": "ro", "name": "România",
        "adm0": "ROU", "lat": 45.9, "layout": "start", "qid": "Q218",
        "plate": {"background": "#FFFFFF", "ink": "#1B1B1B", "eu": "RO",
                  "parts": [{"text": "CJ", "collected": True}, {"text": "12 ABC"}]},
        # the county codes are the ISO 3166-2 codes
        "codes": {c: (f"RO-{c}", [f"RO-{c}"]) for c in (
            "AB AG AR B BC BH BN BR BT BV BZ CJ CL CS CT CV DB DJ GJ GL GR HD HR IF IL IS MH MM MS NT OT PH SB SJ SM SV "
            "TL TM TR VL VN VS").split()},
        "strip": {"ro": [], "en": [" County"], "de": ["Kreis "]},
    },
    "bg": {
        "article": "Vehicle_registration_plates_of_Bulgaria", "language": "bg", "name": "България",
        "adm0": "BGR", "lat": 42.7, "layout": "start", "qid": "Q219",
        "plate": {"background": "#FFFFFF", "ink": "#1B1B1B", "eu": "BG",
                  "parts": [{"text": "CA", "collected": True}, {"text": "1234 AB"}]},
        "codes": {
            "E": ("BG-01", None), "A": ("BG-02", None), "B": ("BG-03", None), "BT": ("BG-04", None), "BH": ("BG-05", None),
            "BP": ("BG-06", None), "EB": ("BG-07", None), "TX": ("BG-08", None), "K": ("BG-09", None), "KH": ("BG-10", None),
            "OB": ("BG-11", None), "M": ("BG-12", None), "PA": ("BG-13", None), "PK": ("BG-14", None), "EH": ("BG-15", None),
            "PB": ("BG-16", None), "PP": ("BG-17", None), "P": ("BG-18", None), "CC": ("BG-19", None), "CH": ("BG-20", None),
            "CM": ("BG-21", None), "C": ("BG-22", None), "CA": ("BG-22", None), "CB": ("BG-22", None), "CO": ("BG-23", None),
            "CT": ("BG-24", None), "T": ("BG-25", None), "X": ("BG-26", None), "H": ("BG-27", None), "Y": ("BG-28", None),
        },
        "strip": {"bg": [], "en": [" Province"], "de": ["Oblast "]},
        # "Sofia" alone would be ambiguous between the city and the province around it
        "keep": {"BG-22", "BG-23"},
    },
    "ie": {
        "article": "Vehicle_registration_plates_of_the_Republic_of_Ireland", "language": "en", "name": "Ireland",
        "adm0": "IRL", "lat": 53.4, "layout": "after-number", "qid": "Q27",
        "plate": {"background": "#FFFFFF", "ink": "#1B1B1B", "eu": "IRL",
                  "parts": [{"text": "241-"}, {"text": "D", "collected": True, "joined": True}, {"text": "-12345", "joined": True}]},
        "codes": {
            "C": ("IE-CO", None), "CE": ("IE-CE", None), "CN": ("IE-CN", None), "CW": ("IE-CW", None), "D": ("IE-D", None),
            "DL": ("IE-DL", None), "G": ("IE-G", None), "KE": ("IE-KE", None), "KK": ("IE-KK", None), "KY": ("IE-KY", None),
            "L": ("IE-LK", None), "LD": ("IE-LD", None), "LH": ("IE-LH", None), "LM": ("IE-LM", None), "LS": ("IE-LS", None),
            "MH": ("IE-MH", None), "MN": ("IE-MN", None), "MO": ("IE-MO", None), "OY": ("IE-OY", None), "RN": ("IE-RN", None),
            "SO": ("IE-SO", None), "T": ("IE-TA", None), "W": ("IE-WD", None), "WH": ("IE-WH", None), "WX": ("IE-WX", None),
            "WW": ("IE-WW", None),
        },
        # Codes of the councils that were merged in 2014; still on older cars, a bonus like retired German codes.
        "retired": {
            "LK": ("Limerick (county council, until 2014)", [("IE-LK", "Limerick", "County")]),
            "TN": ("North Tipperary (until 2014)", [("IE-TA", "North Tipperary", None)]),
            "TS": ("South Tipperary (until 2014)", [("IE-TA", "South Tipperary", None)]),
            "WD": ("Waterford (county council, until 2014)", [("IE-WD", "Waterford", "County")]),
        },
        "strip": {"en": ["County "], "de": ["County "]},
    },
}


def article(page: str) -> tuple[str, str]:
    """The text of the article's tables, and its revision."""
    data = json.loads(common.fetch(WIKI_API.format(page)))["parse"]
    tables = re.findall(r"<table.*?</table>", data["text"], flags=re.S)
    text = " ".join(html.unescape(re.sub(r"<[^>]+>", " ", t)) for t in tables)
    return re.sub(r"\s+", " ", text), str(data["revid"])


def labels(isos: list[str]) -> dict[str, dict[str, str]]:
    """ISO 3166-2 code -> {language: label} from Wikidata."""
    values = " ".join(f'"{i}"' for i in sorted(set(isos)))
    rows = common.wikidata(
        "SELECT ?iso ?l WHERE { VALUES ?iso { " + values + " } ?item wdt:P300 ?iso . "
        "FILTER NOT EXISTS { ?item wdt:P576 ?end } ?item rdfs:label ?l . "
        "FILTER(lang(?l) IN ('cs', 'ro', 'bg', 'en', 'de')) }")
    result: dict[str, dict[str, str]] = {}
    for r in rows:
        result.setdefault(r["iso"]["value"], {})[r["l"]["xml:lang"]] = r["l"]["value"]
    return result


def short(label: str, strip: list[str]) -> str:
    for s in strip:
        label = label.replace(s, "")
    return label.strip()


def build(country: str, spec: dict, features: list[dict], epsilon: float) -> list[str]:
    problems = []
    tables, revision = article(spec["article"])
    shown = (lambda c: c.translate(CYRILLIC)) if country == "bg" else (lambda c: c)
    for code in list(spec["codes"]) + list(spec.get("retired", {})):
        if not re.search(rf"(?<![\w-]){re.escape(shown(code))}(?![\w-])", tables):
            problems.append(f"{country}: {code} is not in the tables of {spec['article']} (revision {revision})")

    isos = [iso for iso, _ in spec["codes"].values()]
    names = labels(isos)
    own, keep = spec["language"], spec.get("keep", set())
    regions, english, german = [], {}, {}
    for code, (iso, _) in sorted(spec["codes"].items()):
        label = names.get(iso, {})
        if own not in label or "en" not in label:
            problems.append(f"{country}: no Wikidata label for {iso}")
            continue
        name = label[own] if iso in keep else short(label[own], spec["strip"][own])
        if country == "bg" and iso == "BG-23":
            name += " област"  # the label is the adjective only ("Софийска")
        regions.append({"code": code, "name": name})
        for lang, out in (("en", english), ("de", german)):
            text = label.get(lang)
            if text:
                text = text if iso in keep else short(text, spec["strip"][lang])
                if text != name:
                    out[code] = text
    for code, (name, _) in spec.get("retired", {}).items():
        regions.append({"code": code, "name": name, "retired": True})
    problems += common.check(regions)

    # Cross-check: Wikidata P395 of anything in the country (Latin look-alikes for Bulgaria).
    rows = common.wikidata(f"SELECT DISTINCT ?code WHERE {{ ?i wdt:P395 ?code ; wdt:P17 wd:{spec['qid']} . }}")
    theirs = {b["code"]["value"].strip().upper().translate(str.maketrans("АВЕКМНОРСТУХ", "ABEKMHOPCTYX")) for b in rows}
    common.compare(spec["name"], {r["code"] for r in regions}, theirs)

    pack = {"code": country.upper(), "language": own, "name": spec["name"], "license": "CC-BY-SA-4.0",
            "layout": spec["layout"], "regions": regions}
    if not common.pack_path(country).exists():  # later the hand-kept plate in the pack stays (write_pack)
        pack["plate"] = spec["plate"]
    if spec["layout"] == "start":
        del pack["layout"]
    common.set_source(
        pack, "wikipedia", f"Wikipedia: {spec['article'].replace('_', ' ')}", "CC BY-SA 4.0",
        "Plate codes and the regions they stand for" + (" (Cyrillic letters stored as their Latin look-alikes)" if country == "bg" else ""),
        f"https://en.wikipedia.org/wiki/{spec['article']}", f"revision {revision}", default=True)
    common.set_source(pack, "wikidata", "Wikidata: labels of the ISO 3166-2 subdivisions", "CC0 1.0",
                      "Region names in the country's language, English and German", "https://www.wikidata.org",
                      common.retrieved(), default=True)
    for r in regions:
        if r.get("retired"):
            common.tag(r, "wikipedia")  # the names of the former councils come from the article
    common.write_pack(common.pack_path(country), pack, [])

    # Names for the other app languages.
    for lang, names_out in (("en", english), ("de", german)):
        path = common.TEXTS / f"{lang}.json"
        texts = json.loads(path.read_text(encoding="utf-8"))
        entry = texts["countries"].setdefault(country.upper(), {})
        if names_out:
            entry["names"] = dict(sorted(names_out.items()))
        else:
            entry.pop("names", None)
        path.write_text(json.dumps(texts, ensure_ascii=False, indent=1) + "\n", encoding="utf-8")

    # Map: Natural Earth features of the country, keyed by iso code and name.
    mine = [f for f in features if f["properties"]["adm0_a3"] == spec["adm0"]]
    shapes, by_iso = {}, {}
    for f in mine:
        p = f["properties"]
        key = f"{p['iso_3166_2']}|{p['name']}|{p['type_en']}"
        shapes[key] = (p["name"], geo.polygons(f["geometry"]))
        by_iso.setdefault(p["iso_3166_2"], []).append(key)
    codes = {}
    for code, (_, ne) in spec["codes"].items():
        keys = [k for i in (ne or [spec["codes"][code][0]]) for k in by_iso.get(i, [])]
        if not keys:
            problems.append(f"{country}: no shape for {code}")
        codes[code] = keys
    for code, (_, parts) in spec.get("retired", {}).items():
        keys = [k for iso, name, kind in parts for k in by_iso.get(iso, [])
                if k.split("|")[1] == name and (kind is None or k.split("|")[2] == kind)]
        if not keys:
            problems.append(f"{country}: no shape for {code}")
        codes[code] = keys
    unused = set(shapes) - {k for ks in codes.values() for k in ks}
    if unused:
        problems.append(f"{country}: shapes without a code: {sorted(unused)}")
    simplified = geo.simplify_shapes(shapes, epsilon, math.cos(math.radians(spec["lat"])))
    geo.write_geo(common.shapes_path(country), country.upper(), "Natural Earth (public domain); simplified",
                  SCALE, shapes, simplified, codes, {})
    print(f"{country}: {len(regions)} codes, {len(shapes)} shapes", file=sys.stderr)
    return problems


def main() -> int:
    ap = argparse.ArgumentParser()
    ap.add_argument("countries", nargs="*", default=list(COUNTRIES))
    ap.add_argument("--ne", type=Path, help="a downloaded ne_10m_admin_1_states_provinces.geojson")
    ap.add_argument("--epsilon", type=float, default=0.004)
    args = ap.parse_args()
    data = json.loads(args.ne.read_text() if args.ne else common.fetch(NE_URL, timeout=600))
    problems = []
    for country in args.countries:
        problems += build(country, COUNTRIES[country], data["features"], args.epsilon)
    for p in problems:
        print("PROBLEM:", p, file=sys.stderr)
    return 1 if problems else 0


if __name__ == "__main__":
    sys.exit(main())
