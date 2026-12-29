#!/usr/bin/env python3
# SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
"""Builds the pack and the map of Poland.

A Polish plate code stands for a powiat (county or city with county rights), so:
  codes    the "District indicators" tables of the English Wikipedia article "Vehicle registration plates
           of Poland" (CC BY-SA 4.0), the revision is recorded; cross-check against Wikidata P395 (CC0)
  powiat   every table entry links to a Wikipedia article; its Wikidata item gives the TERYT code (P1653),
           where that is missing the item's coordinates are looked up in the boundaries. The voivodeship
           of the table column must agree with the first two digits of the TERYT code.
  names    the official names of the boundaries (PRG), English names from the article titles
  shapes   PRG, the State Register of Borders (GUGiK), layer "powiaty", EPSG:4326, simplified. The data
           "are available free of charge and for any use" (statement on the PRG page)

The 17 districts of Warsaw are no powiats and not in the PRG: their codes share the shape of the city.
Needs the network (Wikipedia, Wikidata, geoportal.gov.pl); the Wikidata lookups are rate limited and take
a few minutes, `--cache FILE` keeps them. Run it from the repository root.

Usage: tools/packs/build_pl.py [--prg FILE.gml] [--cache FILE.json] [--epsilon 0.004]
"""
import argparse
import json
import math
import re
import sys
import time
import urllib.parse
import xml.etree.ElementTree as ET
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
import common  # noqa: E402
import geo  # noqa: E402

ARTICLE = "Vehicle_registration_plates_of_Poland"
WIKI = "https://en.wikipedia.org/w/api.php?"
WIKIDATA = "https://www.wikidata.org/w/api.php?"
PRG_URL = ("https://mapy.geoportal.gov.pl/wss/service/PZGIK/PRG/WFS/AdministrativeBoundaries?service=WFS&version=2.0.0"
           "&request=GetFeature&typeNames=ms:A02_Granice_powiatow&srsName=urn:ogc:def:crs:EPSG::4326"
           "&outputFormat=application/gml%2Bxml;%20version=3.2")
PRG_PAGE = "https://www.geoportal.gov.pl/pl/dane/panstwowy-rejestr-granic-prg/"
SCALE = 10000
LAT = 52.0
NS = {"ms": "http://mapserver.gis.umn.edu/mapserver", "gml": "http://www.opengis.net/gml/3.2",
      "wfs": "http://www.opengis.net/wfs/2.0"}

# TERYT prefix -> (state key, Polish, English, German name of the voivodeship); the column heads of the article
# name them in English with "Voivodeship".
VOIVODESHIPS = {
    "02": ("dolnoslaskie", "Dolnośląskie", "Lower Silesia", "Niederschlesien", "Lower Silesian"),
    "04": ("kujawsko-pomorskie", "Kujawsko-Pomorskie", "Kuyavia-Pomerania", "Kujawien-Pommern", "Kuyavian-Pomeranian"),
    "06": ("lubelskie", "Lubelskie", "Lublin", "Lublin", "Lublin"),
    "08": ("lubuskie", "Lubuskie", "Lubusz", "Lebus", "Lubusz"),
    "10": ("lodzkie", "Łódzkie", "Łódź", "Łódź", "Łódź"),
    "12": ("malopolskie", "Małopolskie", "Lesser Poland", "Kleinpolen", "Lesser Poland"),
    "14": ("mazowieckie", "Mazowieckie", "Masovia", "Masowien", "Masovian"),
    "16": ("opolskie", "Opolskie", "Opole", "Oppeln", "Opole"),
    "18": ("podkarpackie", "Podkarpackie", "Subcarpathia", "Karpatenvorland", "Podkarpackie"),
    "20": ("podlaskie", "Podlaskie", "Podlaskie", "Podlachien", "Podlaskie"),
    "22": ("pomorskie", "Pomorskie", "Pomerania", "Pommern", "Pomeranian"),
    "24": ("slaskie", "Śląskie", "Silesia", "Schlesien", "Silesian"),
    "26": ("swietokrzyskie", "Świętokrzyskie", "Holy Cross", "Heiligkreuz", "Świętokrzyskie"),
    "28": ("warminsko-mazurskie", "Warmińsko-Mazurskie", "Warmia-Masuria", "Ermland-Masuren", "Warmian-Masurian"),
    "30": ("wielkopolskie", "Wielkopolskie", "Greater Poland", "Großpolen", "Greater Poland"),
    "32": ("zachodniopomorskie", "Zachodniopomorskie", "West Pomerania", "Westpommern", "West Pomeranian"),
}
BY_COLUMN = {v[4]: k for k, v in VOIVODESHIPS.items()}

# German names of the big cities that Germans know by another name (the rest is written as in Polish).
GERMAN_CITIES = {"Warsaw": "Warschau", "Kraków": "Krakau", "Wrocław": "Breslau", "Gdańsk": "Danzig", "Poznań": "Posen",
                 "Szczecin": "Stettin", "Toruń": "Thorn", "Bydgoszcz": "Bromberg"}

# NOG was the powiat Olecko-Gołdap until 2002, now the two powiats below (Wikipedia notes the split).
RETIRED = {"NOG": ("powiat olecko-gołdapski (do 2002)", "Olecko-Gołdap County (until 2002)",
                   "Powiat Olecko-Gołdap (bis 2002)", ["NOE", "NGO"], "warminsko-mazurskie")}

PLATE = {"background": "#FFFFFF", "ink": "#1B1B1B", "eu": "PL",
         "parts": [{"text": "WI", "collected": True}, {"text": "255RY"}]}

# The look of the plate varieties the article describes (colours and samples as in its pictures); the leading
# "*" lets a sample replace the whole text of the plate (it has two parts: the code and the serial).
PLATE_KINDS = [
    {"id": "electric", "background": "#A5E5A0", "sample": "*DWR 7545G"},
    {"id": "classic", "background": "#F9B233", "sample": "*CBR 7C"},
    {"id": "temporary", "ink": "#D32F2F", "sample": "*D6 5889"},
    {"id": "testing", "ink": "#D32F2F", "sample": "*S1 355B"},
    {"id": "professional", "ink": "#2E7D32", "sample": "*P35 01P07"},
    {"id": "custom", "sample": "*K1 PLATE"},
    {"id": "diplomatic", "background": "#1E50C8", "ink": "#FFFFFF", "sample": "*W 005761", "prefix": "W", "noEu": True},
    {"id": "service", "sample": "*HPPE 057", "prefix": "H"},
    {"id": "military", "sample": "*UA 03271", "prefix": "U"},
]


def fetch_json(url: str) -> dict:
    for _ in range(6):
        try:
            return json.loads(common.fetch(url))
        except Exception as error:  # the Wikimedia APIs answer 429 while they are busy
            print(f"retry after {error}", file=sys.stderr)
            time.sleep(30)
    raise SystemExit(f"giving up on {url}")


def wikitext() -> tuple[str, str]:
    data = fetch_json(WIKI + urllib.parse.urlencode(
        dict(action="parse", page=ARTICLE, prop="wikitext|revid", format="json", formatversion=2)))["parse"]
    return data["wikitext"], str(data["revid"])


def district_entries(text: str) -> tuple[list[dict], list[str]]:
    """The table of the article: one entry per line, {voivodeship, codes, title, district}; and the retired codes."""
    start = text.index("District indicators==")
    section = text[start:]
    end = re.search(r"\n==[^=]", section[30:])
    section = section[:end.start() + 30] if end else section
    entries, retired, columns = [], [], []
    for row in re.split(r"\n\|-\n", section):
        heads = re.findall(r"^!.*?\[\[([^\]|]+)(?:\|[^\]]*)?\]\]", row, flags=re.M)
        if heads:
            columns = heads
            continue
        cells = re.split(r'^\| align="left" valign="top" \|\n', row, flags=re.M)[1:]
        if not cells:
            continue
        assert len(cells) == len(columns), f"{len(cells)} cells for {columns}"
        for column, cell in zip(columns, cells):
            for line in re.split(r"\n|<br />", cell):
                line = line.strip()
                if not line or line.startswith("|}"):
                    continue
                if " – former " in line:
                    retired += re.findall(r"'''([A-Z]+)", line)[:1]
                    continue
                m = re.match(r"^(.*?) [–-] (.*)$", line)
                head = re.sub(r"\(last.*", "", m.group(1))  # "WW ****(last K, L ...)": a Warsaw district pattern
                codes = [c.split()[0] for p in re.findall(r"'''([^']+)'''", head) for c in p.split(",") if c.strip()]
                link = re.match(r"\[\[([^\]|]+)(?:\|([^\]]+))?\]\]", m.group(2))
                assert codes and link, f"cannot read: {line}"
                district = re.findall(r"\(\[\[(?:[^\]|]+\|)?([^\]|]+)\]\] \[\[Districts of Warsaw", m.group(2))
                voivodeship = column.replace(" Voivodeship", "")
                entries.append(dict(voivodeship=voivodeship, codes=codes, title=link.group(1),
                                    district=district[0] if district else None))
    return entries, retired


def resolve(titles: list[str], cache: Path | None) -> dict:
    """Article title -> {teryt, coords} through the Wikipedia redirects and the Wikidata items."""
    if cache and cache.exists():
        stored = json.loads(cache.read_text(encoding="utf-8"))
        if set(titles) <= set(stored["qid"]):
            return stored
    qid = {}
    for i in range(0, len(titles), 40):
        chunk = titles[i:i + 40]
        data = fetch_json(WIKI + urllib.parse.urlencode(dict(
            action="query", format="json", redirects=1, prop="pageprops", ppprop="wikibase_item", titles="|".join(chunk))))["query"]
        normalized = {n["from"]: n["to"] for n in data.get("normalized", [])}
        redirects = {r["from"]: r["to"] for r in data.get("redirects", [])}
        pages = {p["title"]: p.get("pageprops", {}).get("wikibase_item") for p in data["pages"].values()}
        for title in chunk:
            name = normalized.get(title, title)
            qid[title] = pages.get(redirects.get(name, name))
    items = {}
    ids = sorted({q for q in qid.values() if q})
    for i in range(0, len(ids), 40):
        time.sleep(3)
        data = fetch_json(WIKIDATA + urllib.parse.urlencode(
            dict(action="wbgetentities", format="json", props="claims", ids="|".join(ids[i:i + 40]))))
        for item, entity in data["entities"].items():
            claims = entity.get("claims", {})
            value = lambda p: [c["mainsnak"]["datavalue"]["value"] for c in claims.get(p, []) if "datavalue" in c["mainsnak"]]
            items[item] = {"teryt": value("P1653"), "coords": [(v["latitude"], v["longitude"]) for v in value("P625")]}
    result = {"qid": qid, "items": items}
    if cache:
        cache.write_text(json.dumps(result, ensure_ascii=False), encoding="utf-8")
    return result


def read_prg(gml: bytes) -> dict[str, dict]:
    """TERYT code -> {name, polygons (GeoJSON-like rings of (lon, lat))} of the GML answer of the WFS."""
    powiats = {}
    for member in ET.fromstring(gml).findall("wfs:member", NS):
        feature = member[0]
        attrs = {c.tag.split("}")[1]: (c.text or "").strip() for c in feature if len(c) == 0}
        polygons = []
        for polygon in feature.iter("{%s}Polygon" % NS["gml"]):
            rings = []
            for pos in polygon.iter("{%s}posList" % NS["gml"]):
                v = [float(x) for x in pos.text.split()]
                rings.append([[v[i + 1], v[i]] for i in range(0, len(v), 2)])  # the axis order is lat, lon
            polygons.append(rings)
        powiats[attrs["JPT_KOD_JE"]] = {"name": attrs["JPT_NAZWA_"], "geometry": {"type": "MultiPolygon", "coordinates": polygons}}
    return powiats


def inside(point: tuple[float, float], ring: list[list[float]]) -> bool:
    x, y = point
    odd = False
    for (x1, y1), (x2, y2) in zip(ring, ring[1:] + ring[:1]):
        if (y1 > y) != (y2 > y) and x < (x2 - x1) * (y - y1) / (y2 - y1) + x1:
            odd = not odd
    return odd


def powiat_at(point: tuple[float, float], powiats: dict) -> str | None:
    for teryt, powiat in powiats.items():
        for rings in powiat["geometry"]["coordinates"]:
            if inside(point, rings[0]) and not any(inside(point, hole) for hole in rings[1:]):
                return teryt
    return None


def teryt_of(entry: dict, looked_up: dict, powiats: dict) -> str | None:
    item = looked_up["items"].get(looked_up["qid"].get(entry["title"]) or "", {})
    if entry["title"] == "Warsaw":
        return "1465"
    found = {t.strip()[:4] for t in item.get("teryt", []) if len(t.strip()) >= 4 and t.strip()[:4] in powiats}
    if len(found) != 1:
        found = {powiat_at((lon, lat), powiats) for lat, lon in item.get("coords", [])} - {None}
    return found.pop() if len(found) == 1 else None


def polish_name(prg_name: str) -> tuple[str, bool]:
    """('powiat wałbrzyski' -> 'Powiat wałbrzyski', False), ('powiat Wałbrzych' -> 'Wałbrzych', True)."""
    rest = prg_name.removeprefix("powiat ")
    return (rest, True) if rest[:1].isupper() else ("Powiat " + rest, False)


def build(args: argparse.Namespace) -> list[str]:
    problems = []
    text, revision = wikitext()
    entries, retired = district_entries(text)
    gml = args.prg.read_bytes() if args.prg else common.fetch(PRG_URL, timeout=600)
    powiats = read_prg(gml)
    print(f"{len(entries)} table entries, {len(powiats)} powiats in the PRG", file=sys.stderr)
    cached = bool(args.cache and args.cache.exists())  # lookups of an earlier run have no known date
    looked_up = resolve(sorted({e["title"] for e in entries}), args.cache)

    # Which powiat does every entry stand for.
    by_code: dict[str, dict] = {}
    for entry in entries:
        teryt = teryt_of(entry, looked_up, powiats)
        if teryt is None or teryt[:2] != BY_COLUMN.get(entry["voivodeship"]):
            problems.append(f"{entry['codes']}: {entry['title']} -> {teryt} does not fit {entry['voivodeship']}")
            continue
        for code in entry["codes"]:
            slot = by_code.setdefault(code, {"teryt": teryt, "titles": [], "districts": []})
            if slot["teryt"] != teryt:
                problems.append(f"{code} stands for two powiats: {slot['teryt']} and {teryt}")
            slot["titles"].append(entry["title"])
            if entry["district"]:
                slot["districts"].append(entry["district"])
    missing = sorted(set(powiats) - {s["teryt"] for s in by_code.values()})
    if missing:
        problems.append("powiats without a plate code: " + ", ".join(f"{t} {powiats[t]['name']}" for t in missing))
    for code in retired:
        if code not in RETIRED:
            problems.append(f"retired code {code} is not described in RETIRED")

    regions, english, german = [], {}, {}
    for code, slot in sorted(by_code.items()):
        name, city = polish_name(powiats[slot["teryt"]]["name"])
        title = slot["titles"][0]
        en_stem = title.split(",")[0]
        en = en_stem
        de = en_stem if city else "Powiat " + en_stem.removesuffix(" County")
        if title == "Warsaw":
            districts = sorted(set(slot["districts"]))
            name, en, de = (f"{base} – {' / '.join(districts)}" for base in ("Warszawa", "Warsaw", "Warschau"))
        elif city and en_stem in GERMAN_CITIES:
            de = GERMAN_CITIES[en_stem]
        state = VOIVODESHIPS[slot["teryt"][:2]][0]
        regions.append({"code": code, "name": name, "state": state})
        for out, value in ((english, en), (german, de)):
            if value != name:
                out[code] = value
    for code, (name, en, de, parts, state) in sorted(RETIRED.items()):
        regions.append({"code": code, "name": name, "state": state, "retired": True})
        english[code], german[code] = en, de
    problems += common.check(regions)

    rows = common.wikidata("SELECT DISTINCT ?code WHERE { ?i wdt:P395 ?code ; wdt:P17 wd:Q36 . }")
    common.compare("Poland", {r["code"] for r in regions}, {b["code"]["value"].strip().upper() for b in rows})

    pack = {"code": "PL", "language": "pl", "name": "Polska", "license": "CC-BY-SA-4.0",
            "states": {v[0]: v[1] for v in VOIVODESHIPS.values()}, "regions": regions}
    if not common.pack_path("pl").exists():  # later the hand-kept plate and kinds in the pack stay (write_pack)
        pack["plate"], pack["plateKinds"] = PLATE, PLATE_KINDS
    common.set_source(
        pack, "wikipedia", "Wikipedia: Vehicle registration plates of Poland", "CC BY-SA 4.0",
        "Plate codes and the powiats they stand for", f"https://en.wikipedia.org/wiki/{ARTICLE}", f"revision {revision}",
        default=True)
    common.set_source(
        pack, "wikidata", "Wikidata: TERYT codes of the powiats (P1653)", "CC0 1.0",
        "Which boundary a Wikipedia article's powiat is", "https://www.wikidata.org",
        common.NOT_RECORDED if cached else common.retrieved(), default=True)
    common.set_source(
        pack, "prg", "GUGiK: Państwowy Rejestr Granic (names of the powiats)", "free of charge and for any use (GUGiK)",
        "Names of the powiats, in Polish", PRG_PAGE, common.NOT_RECORDED if args.prg else common.retrieved(), default=True)
    for r in regions:
        if r.get("retired"):
            common.tag(r, "wikipedia")
    common.write_pack(common.pack_path("pl"), pack, [])

    for lang, names, states in (("en", english, {v[0]: v[2] for v in VOIVODESHIPS.values()}),
                                ("de", german, {v[0]: v[3] for v in VOIVODESHIPS.values()})):
        path = common.TEXTS / f"{lang}.json"
        texts = json.loads(path.read_text(encoding="utf-8"))
        entry = texts["countries"].setdefault("PL", {})
        entry["names"] = dict(sorted(names.items()))
        entry["states"] = states
        path.write_text(json.dumps(texts, ensure_ascii=False, indent=1) + "\n", encoding="utf-8")

    # Map: one shape per powiat; a code points to the shape of its powiat (Warsaw: all districts to the city).
    shapes = {t: (polish_name(p["name"])[0], geo.polygons(p["geometry"], 5)) for t, p in powiats.items()}
    codes = {code: [slot["teryt"]] for code, slot in by_code.items()}
    for code, (_, _, _, parts, _) in RETIRED.items():
        codes[code] = [by_code[p]["teryt"] for p in parts]
    simplified = geo.simplify_shapes(shapes, args.epsilon, math.cos(math.radians(LAT)))
    geo.write_geo(common.shapes_path("pl"), "PL", "© GUGiK (PRG), free for any use; simplified", SCALE, shapes, simplified,
                  codes, {})
    print(f"pl: {len(regions)} codes, {len(shapes)} shapes", file=sys.stderr)
    return problems


def main() -> int:
    ap = argparse.ArgumentParser()
    ap.add_argument("--prg", type=Path, help="a saved GML answer of the PRG WFS (see PRG_URL)")
    ap.add_argument("--cache", type=Path, help="keeps the Wikidata lookups between runs")
    ap.add_argument("--epsilon", type=float, default=0.004)
    problems = build(ap.parse_args())
    for p in problems:
        print("PROBLEM:", p, file=sys.stderr)
    return 1 if problems else 0


if __name__ == "__main__":
    sys.exit(main())
