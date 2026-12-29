#!/usr/bin/env python3
# SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
"""Adds federal state and origin town to the German pack (run after build_de.py).

state   The state of the district, from the BKG administrative areas VG250-EW
        (© BKG, dl-de/by-2-0). Districts are matched by name to the KBA names.
origin  The town a code was first issued for (KÖT = Köthen). The KBA list names only the
        present district, so the candidates are municipalities of that district (VG250-EW) whose
        name contains the code letters in order, starting at a word. A candidate is only accepted
        if the BMVI leaflet "Kleines Verkehrs-ABC" (status August 2017) names the same town:
        the leaflet is a check, nothing is copied from it, and the spelling comes from VG250.
        Without confirmation (and for codes newer than 2017) no origin is stored.

Usage: tools/packs/enrich_de.py [--pack FILE] [--leaflet FILE]
Needs `pdftotext` (poppler-utils).
"""
import argparse
import collections
import json
import re
import subprocess
import sys
import tempfile
import unicodedata
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
import common  # noqa: E402

WFS = ("https://sgx.geodatenzentrum.de/wfs_vg250-ew?service=WFS&version=2.0.0&request=GetFeature"
       "&outputFormat=application/json&typeNames=vg250-ew:vg250_{}"
       "&propertyName=gen,bez,ars,sn_l,sn_r,sn_k,gf,ewz")
LEAFLET = "https://www.bmv.de/blaetterkatalog/catalogs/122810/pdf/complete.pdf"

# Words that are no part of a district's name.
NOISE = {"stadteregion", "universitats", "kreis", "landkreis", "stadtkreis", "stadt", "kreisfreie",
         "region", "regionalverband", "hansestadt", "freie", "und", "der", "die", "a", "d", "i", "in",
         "am", "an", "bei", "ob", "im", "kr", "lk", "sk", "st"}
# KBA spellings that differ from the VG250 district names.
ALIAS = {"neumarkt oberpfalz": "neumarkt opf", "weiden oberpfalz": "weiden opf",
         "alb donaukreis": "alb donau", "neunkirchen saar": "neunkirchen", "westerwald": "westerwaldkreis",
         "zulassungsstelle coburg zweckverband": "coburg"}
ABBREVIATIONS = [(r"\bi\.d\.\s*OPf\.", "in der Oberpfalz"), (r"\ba\.d\.\s*", "an der "),
                 (r"\bi\.d\.\s*", "in der "), (r"\bv\.d\.\s*", "vor der "), (r"\bUFr\.", "Unterfranken"),
                 (r"\ba\.\s*(?=[A-ZÄÖÜ])", "am "), (r"\bi\.\s*(?=[A-ZÄÖÜ])", "im "),
                 (r"\.(?=[A-ZÄÖÜ])", ". ")]
# Districts the name matching cannot resolve (cities that are part of a district, an exclave).
STATE_OVERRIDES = {"BRB": "Brandenburg", "BÜS": "Baden-Württemberg", "DON": "Bayern", "FB": "Hessen",
                   "FS": "Bayern", "HAL": "Sachsen-Anhalt", "LDK": "Hessen", "OL": "Niedersachsen",
                   "SB": "Saarland", "TR": "Rheinland-Pfalz", "VOF": "Bayern"}
STATES = {"BW", "BY", "BE", "BB", "HB", "HH", "HE", "MV", "NI", "NW", "RP", "SL", "SN", "ST", "SH", "TH"}


def fold(text: str) -> str:
    text = unicodedata.normalize("NFD", text.lower().replace("ß", "ss"))
    text = "".join(c for c in text if unicodedata.category(c) != "Mn")
    return re.sub(r"[^a-z0-9]+", " ", text).strip()


def key(text: str) -> str:
    return " ".join(w for w in fold(text).split() if w not in NOISE)


def letters(text: str) -> str:
    return re.sub(r"[^a-zäöü]", "", text.lower().replace("ß", "ss"))


def vg250(layer: str) -> list[dict]:
    features = json.loads(common.fetch(WFS.format(layer), timeout=300))["features"]
    return [f["properties"] for f in features if f["properties"]["gf"] == 4]


def leaflet_origins(pdf: Path) -> dict[str, str]:
    """Code -> origin as named by the leaflet (used for confirmation only)."""
    html = subprocess.run(["pdftotext", "-bbox", str(pdf), "-"], check=True, capture_output=True,
                          text=True).stdout
    result = {}
    for page in html.split("<page ")[1:]:
        if "KFZ-KENNZEICHEN" not in page:
            continue
        words = [(float(x), float(y), t) for x, y, t in
                 re.findall(r'<word xMin="([\d.]+)" yMin="([\d.]+)"[^>]*>([^<]*)</word>', page)]
        for code_x, name_x, right in ((28, 48, 150), (155, 175, 300)):
            col = [(y, x, t) for x, y, t in words if code_x - 3 <= x < right and y > 45]
            codes = sorted((y, t) for y, x, t in col if abs(x - code_x) < 4
                           and re.fullmatch(r"[A-ZÄÖÜ]{1,3}\*?", t))
            owned = {y: [] for y, _ in codes}
            for y, x, t in col:
                owners = [cy for cy, _ in codes if cy <= y + 3]
                if x >= name_x - 4 and owners:
                    owned[owners[-1]].append((round(y, 1), x, t))
            for y, code in codes:
                tokens = [t for _, _, t in sorted(owned[y])]
                if tokens and tokens[-1] in STATES:
                    tokens.pop()
                result[code.rstrip("*")] = re.sub(r"\s*\(.*", "", " ".join(tokens)).strip()
    return result


LOCATIVE = re.compile(r"\s*(?:/|\b[aiv]\.|\b(?:am|an|im|in|vor|auf|ob|bei)\b)")


def base(name: str) -> str:
    """The town name without locative additions: 'Esslingen a. Neckar' and 'Horb/Neckar' -> 'horb'."""
    name = re.sub(r"\(.*?\)|,.*$", "", name).strip()
    name = re.sub(r"^(?:Bad|Sankt|St\.)\s+", "", LOCATIVE.split(name, maxsplit=1)[0].strip())
    return letters(name)


def pretty(name: str, code: str) -> str:
    """Readable spelling; a bracket stays if it holds a code letter: 'Winsen (Luhe)' for WL."""
    plain = re.sub(r"\s*\(.*?\)", "", name)
    if not word_start_match(code, plain):
        plain = name
    for pattern, replacement in ABBREVIATIONS:
        plain = re.sub(pattern, replacement, plain)
    return re.sub(r"\s+", " ", plain).strip()


def word_start_match(code: str, name: str) -> bool:
    """Do the code letters occur in order, starting at the beginning of some word of the name?"""
    words = [w for w in re.split(r"[\s\-/.()]+", re.sub(r",.*$", "", name)) if w]
    code_letters = letters(code)
    for start in range(len(words)):
        rest = "".join(letters(w) for w in words[start:])
        position = 0
        for ch in code_letters:
            position = rest.find(ch, position)
            if position < 0:
                break
            position += 1
        else:
            if rest.startswith(code_letters[0]):
                return True
    return False


class Districts:
    def __init__(self):
        self.states = {s["sn_l"]: s["gen"] for s in vg250("lan")}
        self.districts = vg250("krs")
        for d in self.districts:
            d["key"] = key(d["gen"])
            d["city"] = d["bez"] in ("Kreisfreie Stadt", "Stadtkreis")
        self.by_key = collections.defaultdict(list)
        for d in self.districts:
            self.by_key[d["key"]].append(d)
        self.towns = vg250("gem")
        self.towns_by_key = collections.defaultdict(list)
        for t in self.towns:
            self.towns_by_key[key(re.sub(r"\(.*?\)", "", t["gen"]))].append(t)

    def match(self, name: str) -> list[dict]:
        city = bool(re.search(r",\s*Stadt\b|^Stadt\s", name))
        county = bool(re.search(r"\bLandkreis\b|, Kreis\b|\bKreis$", name))
        k = ALIAS.get(key(name), key(name))
        found = self.by_key.get(k, [])
        if not found and len(self.towns_by_key.get(k, [])) == 1:  # a town without a district of its own
            t = self.towns_by_key[k][0]
            found = [d for d in self.districts if (d["sn_l"], d["sn_r"], d["sn_k"]) == (t["sn_l"], t["sn_r"], t["sn_k"])]
        if len(found) > 1 and (city or county):
            found = [d for d in found if d["city"] == city] or found
        return found

    def of(self, region: dict) -> list[dict]:
        parts = (region.get("successor") or region["name"]) if region.get("retired") else region["name"]
        found = []
        for part in parts.split(" / "):
            if region.get("retired"):
                part = re.sub(r"\s+in\s+.*$", "", part)
            found += self.match(re.sub(r"\s+außer\s+.*$", "", part))
        return found


def main() -> int:
    ap = argparse.ArgumentParser()
    ap.add_argument("--pack", type=Path, default=common.pack_path("de"))
    ap.add_argument("--leaflet", type=Path)
    args = ap.parse_args()

    pack = json.loads(args.pack.read_text(encoding="utf-8"))
    with tempfile.TemporaryDirectory() as tmp:
        pdf = args.leaflet or Path(tmp) / "leaflet.pdf"
        if not args.leaflet:
            pdf.write_bytes(common.fetch(LEAFLET, timeout=300))
        reference = leaflet_origins(pdf)

    geo = Districts()
    stats = collections.Counter()
    unconfirmed = []
    for region in pack["regions"]:
        code = region["code"]
        region.pop("state", None)
        region.pop("states", None)
        region.pop("origin", None)
        region.pop("originId", None)
        districts = geo.of(region)
        states = {geo.states[d["sn_l"]] for d in districts}
        if code in STATE_OVERRIDES:
            states = {STATE_OVERRIDES[code]}
        if states:
            if len(states) == 1:
                region["state"] = next(iter(states))
            else:  # a code shared by districts of several states
                region["states"] = sorted(states)
            stats["state"] += 1
        if region.get("retired") or code not in reference:
            continue
        ref = base(reference[code])
        if not ref or ref in {base(d["gen"]) for d in districts} or ref == base(region["name"]):
            continue  # the code stands for the district itself: no separate origin
        keys = {(d["sn_l"], d["sn_r"], d["sn_k"]) for d in districts}
        candidates = [t for t in geo.towns if (t["sn_l"], t["sn_r"], t["sn_k"]) in keys
                      and word_start_match(code, t["gen"]) and base(t["gen"]) == ref]
        if candidates:
            best = max(candidates, key=lambda t: t["ewz"] or 0)
            region["origin"] = pretty(best["gen"], code)
            region["originId"] = best["ars"]  # BKG municipality key, used to place the map marker
            stats["origin"] += 1
        else:
            unconfirmed.append((code, reference[code]))
    common.set_source(
        pack, "bkg", "BKG: Verwaltungsgebiete 1:250 000 mit Einwohnerzahlen (VG250-EW)", "dl-de/by-2-0",
        "States of the districts and the municipalities that origin towns are taken from",
        "https://sgx.geodatenzentrum.de/wfs_vg250-ew", common.retrieved(), default=True)
    common.set_source(
        pack, "bmvi", "Bundesministerium für Verkehr (BMVI): Kleines Verkehrs-ABC (2017)",
        "Facts only, checked against the open data above; no text copied",
        "Origin of the codes (which town a code was first issued for)", LEAFLET, "status 2017")
    for r in pack["regions"]:
        if r.get("originId") and not r.get("special") and not r.get("retired"):
            common.tag(r, *pack["defaultSources"], "bmvi")
    print(dict(stats), file=sys.stderr)
    print(f"leaflet origin not found among open data ({len(unconfirmed)}): "
          + "; ".join(f"{c}={o}" for c, o in unconfirmed), file=sys.stderr)
    common.dump_pack(args.pack, pack)
    return 0


if __name__ == "__main__":
    sys.exit(main())
