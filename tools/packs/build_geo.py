#!/usr/bin/env python3
# SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
"""Builds the map data for Austria, Switzerland and France (same format as build_geo_de.py).

Sources, all open data that may be redistributed with attribution:
  AT  Statistik Austria, political districts 2026-01-01 (WFS), CC BY 4.0
  CH  swisstopo swissBOUNDARIES3D, cantons (geo.admin.ch REST), OGD with source reference
  FR  IGN ADMIN EXPRESS COG Carto, departments (Géoplateforme WFS), Licence Ouverte 2.0 (Etalab)
Overseas departments (971-976) get no shape: they lie too far away for one map.
Run after build_at.py, build_ch.py and build_fr.py.

Usage: tools/packs/build_geo.py at|ch|fr [--epsilon 0.004] [--source FILE.json]
"""
import argparse
import json
import math
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
import common  # noqa: E402
import geo  # noqa: E402

SCALE = 10000
AT_WFS = ("https://www.statistik.gv.at/gs-open/GEODATA/ows?service=WFS&version=1.0.0&request=GetFeature"
          "&typeName=GEODATA:STATISTIK_AUSTRIA_POLBEZ_20260101&outputFormat=application/json&srsName=EPSG:4326")
FR_WFS = ("https://data.geopf.fr/wfs/ows?service=WFS&version=2.0.0&request=GetFeature"
          "&typeNames=ADMINEXPRESS-COG-CARTO.LATEST:departement&outputFormat=application/json&srsName=EPSG:4326")
CH_REST = ("https://api3.geo.admin.ch/rest/services/api/MapServer/"
           "ch.swisstopo.swissboundaries3d-kanton-flaeche.fill/{id}?geometryFormat=geojson&sr=4326")

# Plate code -> Statistik Austria district id. Special codes lie inside another district:
# BA and GB in Liezen, KG in Tulln, SW in Bruck an der Leitha; LE and LN both mean Leoben.
AT_CODES = {
    "AM": 305, "B": 802, "BA": 612, "BL": 307, "BM": 621, "BN": 306, "BR": 404, "BZ": 801, "DL": 603,
    "DO": 803, "E": 101, "EF": 405, "EU": 103, "FE": 210, "FK": 804, "FR": 406, "G": 601, "GB": 612,
    "GD": 309, "GF": 308, "GM": 407, "GR": 408, "GS": 104, "GU": 606, "HA": 502, "HE": 203, "HF": 622,
    "HL": 310, "HO": 311, "I": 701, "IL": 703, "IM": 702, "JE": 105, "JO": 504, "K": 201, "KB": 704,
    "KG": 321, "KI": 409, "KL": 204, "KO": 312, "KR": 313, "KS": 301, "KU": 705, "L": 401, "LA": 706,
    "LB": 610, "LE": 611, "LF": 314, "LI": 612, "LL": 410, "LN": 611, "LZ": 707, "MA": 106, "MD": 317,
    "ME": 315, "MI": 316, "MT": 620, "MU": 614, "ND": 107, "NK": 318, "OP": 108, "OW": 109, "P": 302,
    "PE": 411, "PL": 319, "RE": 708, "RI": 412, "RO": 413, "S": 501, "SB": 320, "SD": 414, "SE": 415,
    "SL": 503, "SO": 623, "SP": 206, "SR": 402, "SV": 205, "SW": 307, "SZ": 709, "TA": 505, "TU": 321,
    "UU": 416, "VB": 417, "VI": 202, "VK": 208, "VL": 207, "VO": 616, "W": 900, "WB": 323, "WE": 403,
    "WL": 418, "WN": 304, "WO": 209, "WT": 322, "WY": 303, "WZ": 617, "ZE": 506, "ZT": 325,
}
AT_STATES = {"1": "Burgenland", "2": "Kärnten", "3": "Niederösterreich", "4": "Oberösterreich",
             "5": "Salzburg", "6": "Steiermark", "7": "Tirol", "8": "Vorarlberg", "9": "Wien"}


def load(country: str, source: Path | None) -> dict:
    if country == "ch":
        if source:
            return json.loads(source.read_text())
        return {"features": [json.loads(common.fetch(CH_REST.format(id=i)))["feature"] for i in range(1, 27)]}
    url = AT_WFS if country == "at" else FR_WFS
    return json.loads(source.read_text() if source else common.fetch(url, timeout=900))


def main() -> int:
    ap = argparse.ArgumentParser()
    ap.add_argument("country", choices=["at", "ch", "fr"])
    ap.add_argument("--epsilon", type=float, default=0.004)
    ap.add_argument("--source", type=Path, help="a previously downloaded GeoJSON file")
    args = ap.parse_args()
    country = args.country
    pack = json.loads((common.pack_path(country)).read_text(encoding="utf-8"))
    regions = {r["code"]: r for r in pack["regions"]}
    features = load(country, args.source)["features"]
    problems = []
    digits = 3 if country == "at" else 5  # AT: neighbouring districts are not digitised identically

    if country == "at":
        # The 23 Vienna city districts overlap Wien (900); only the city as a whole is used.
        shapes = {f["properties"]["g_id"]: (f["properties"]["g_name"], geo.polygons(f["geometry"], digits))
                  for f in features if not f["properties"]["g_id"].startswith("9") or f["properties"]["g_id"] == "900"}
        codes = {c: [str(i)] for c, i in AT_CODES.items() if c in regions}
        for special in ("WD", "WK"):  # diplomats and consuls in Vienna: the city
            if special in regions and "W" in codes:
                codes[special] = codes["W"]
        attribution, lat = "© Statistik Austria, CC BY 4.0; simplified", 47.5
        for code, ids in codes.items():
            state = AT_STATES[ids[0][0]]
            if common.state_names(pack, regions[code]) != [state]:
                problems.append(f"{code}: district lies in {state}, pack says {common.state_names(pack, regions[code])}")
    elif country == "ch":
        shapes = {f["properties"]["ak"]: (f["properties"]["name"], geo.polygons(f["geometry"], digits)) for f in features}
        codes = {c: [c] for c in regions if c in shapes}
        attribution, lat = "© swisstopo (swissBOUNDARIES3D); simplified", 46.8
    else:
        shapes = {f["properties"]["code_insee"]: (f["properties"]["nom_officiel"], geo.polygons(f["geometry"], digits))
                  for f in features if len(f["properties"]["code_insee"]) == 2 or f["properties"]["code_insee"] in ("2A", "2B")}
        codes = {c: [c] for c in regions if c in shapes}
        attribution, lat = "© IGN (ADMIN EXPRESS), Licence Ouverte 2.0; simplified", 46.5

    skipped = sorted(set(regions) - set(codes))
    unused = sorted(set(shapes) - {i for ids in codes.values() for i in ids})
    print(f"codes without a shape: {skipped}; shapes without a code: {unused}", file=sys.stderr)
    # Special plates that stand for the whole country (army, diplomats, ...) have no place on a map.
    missing = [c for c in skipped if not regions[c].get("special")]
    if country == "fr":
        problems += [f"{c}: no shape" for c in missing if not c.startswith("97")]
    else:
        problems += [f"{c}: no shape" for c in missing]
    simplified = geo.simplify_shapes(shapes, args.epsilon, math.cos(math.radians(lat)))
    out = common.shapes_path(country)
    geo.write_geo(out, country.upper(), attribution, SCALE, shapes, simplified, codes, {})
    for p in problems:
        print("PROBLEM:", p, file=sys.stderr)
    return 1 if problems else 0


if __name__ == "__main__":
    sys.exit(main())
