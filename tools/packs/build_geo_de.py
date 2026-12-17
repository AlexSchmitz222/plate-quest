#!/usr/bin/env python3
# SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
"""Builds the German map data: simplified district shapes, code -> districts, origin markers.

Source: BKG administrative areas VG250 (© BKG, dl-de/by-2-0), districts (Kreise) and, for the
markers, the municipalities of the origin towns. Run after build_de.py and enrich_de.py.

Output (app/src/main/assets/geo/de.json), coordinates are integers in 1e-4 degrees, each ring is
[x0, y0, dx1, dy1, ...] with deltas:
  {"version": 1, "country": "DE", "scale": 10000, "attribution": "...",
   "districts": [{"id": "05334", "name": "...", "polygons": [[ring, hole, ...], ...]}],
   "codes": {"KÖT": ["15001"]}, "points": {"KÖT": [x, y]}}

Usage: tools/packs/build_geo_de.py [--epsilon 0.004] [--preview FILE.png]
"""
import argparse
import json
import math
import sys
import urllib.parse
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
import common  # noqa: E402
import enrich_de  # noqa: E402
import geo  # noqa: E402

WFS = ("https://sgx.geodatenzentrum.de/wfs_vg250?service=WFS&version=2.0.0&request=GetFeature"
       "&outputFormat=application/json&srsName=EPSG:4326")
SCALE = 10000
X_SCALE = math.cos(math.radians(51))  # a degree of longitude is shorter than one of latitude
# Codes whose district the name matching cannot find: BKG keys (ARS) of the districts.
DISTRICTS = {"BRB": ["12051"], "BÜS": ["08335"], "DON": ["09779"], "FB": ["06440"], "FS": ["09178"],
             "HAL": ["15002"], "LDK": ["06532"], "OL": ["03403", "03458"], "SB": ["10041"],
             "TR": ["07211", "07235"], "VOF": ["09262", "09271"],
             # BKG draws Hanau, the district of Offenbach and Bremerhaven as districts of their own, but their plates
             # are those of the Main-Kinzig district (HU, GN, MKK, SLÜ), of Offenbach (OF, for the city and the district)
             # and of Bremen (HB, for both cities); without them the map had holes where Hanau, Rodgau and Bremerhaven are.
             "GN": ["06435", "06415"], "HU": ["06435", "06415"], "MKK": ["06435", "06415"], "SLÜ": ["06435", "06415"],
             "OF": ["06413", "06438"], "HB": ["04011", "04012"]}


def features(layer: str, extra: str = "") -> list[dict]:
    url = f"{WFS}&typeNames=vg250:vg250_{layer}&propertyName=gen,ars,ags,gf,geom{extra}"
    return [f for f in json.loads(common.fetch(url, timeout=600))["features"] if f["properties"]["gf"] == 4]


def centroid(rings: list[list[tuple[float, float]]]) -> tuple[float, float]:
    """Area centroid of the largest ring (an approximation that is good enough for a marker)."""
    ring = max(rings, key=len)
    area = cx = cy = 0.0
    for (x0, y0), (x1, y1) in zip(ring, ring[1:] + ring[:1]):
        cross = x0 * y1 - x1 * y0
        area += cross
        cx += (x0 + x1) * cross
        cy += (y0 + y1) * cross
    if area == 0:
        return ring[0]
    return cx / (3 * area), cy / (3 * area)


def main() -> int:
    ap = argparse.ArgumentParser()
    ap.add_argument("--pack", type=Path, default=common.pack_path("de"))
    ap.add_argument("--out", type=Path, default=common.shapes_path("de"))
    ap.add_argument("--epsilon", type=float, default=0.004)
    ap.add_argument("--preview", type=Path)
    args = ap.parse_args()

    shapes = {f["properties"]["ars"]: (f["properties"]["gen"], geo.polygons(f["geometry"]))
              for f in features("krs")}
    districts = geo.simplify_shapes(shapes, args.epsilon, X_SCALE)
    lost = [shapes[a][0] for a, p in districts.items() if not p]
    if lost:
        print("districts without any shape left:", lost, file=sys.stderr)

    pack = json.loads(args.pack.read_text(encoding="utf-8"))
    geo_districts = enrich_de.Districts()
    codes, problems = {}, []
    for region in pack["regions"]:
        code = region["code"]
        if region.get("special"):  # special plates are no places
            continue
        ids = DISTRICTS.get(code) or sorted({d["ars"] for d in geo_districts.of(region)})
        ids = [i for i in ids if i in shapes]
        if not ids:
            problems.append(f"{code}: no district found")
            continue
        states = {geo_districts.states[i[:2]] for i in ids}
        pack_states = set(common.state_names(pack, region))
        if pack_states and states != pack_states:
            problems.append(f"{code}: districts lie in {sorted(states)}, pack says {sorted(pack_states)}")
        codes[code] = ids

    wanted = sorted({r["originId"] for r in pack["regions"] if r.get("originId")})
    points = {}
    if wanted:
        # The 12 digit key (ARS) of a town differs between VG250 and VG250-EW when a municipal
        # association changes (Schmölln); the 8 digit AGS = ARS[:5] + ARS[-3:] stays the same.
        ags = lambda ars: ars[:5] + ars[-3:]  # noqa: E731
        towns = {}
        wanted_ags = sorted({ags(a) for a in wanted})
        for i in range(0, len(wanted_ags), 25):  # keep the request URL short
            cql = urllib.parse.quote("ags IN (" + ",".join(f"'{a}'" for a in wanted_ags[i:i + 25]) + ")")
            towns |= {f["properties"]["ags"]: geo.polygons(f["geometry"]) for f in features("gem", "&cql_filter=" + cql)}
        for region in pack["regions"]:
            ars = region.get("originId")
            if ars and ags(ars) in towns:
                x, y = centroid(max(towns[ags(ars)], key=lambda p: len(p[0]))[:1])
                points[region["code"]] = [round(x * SCALE), round(y * SCALE)]
            elif ars:
                problems.append(f"{region['code']}: origin town {ars} not found")

    geo.write_geo(args.out, "DE", "© BKG (VG250), dl-de/by-2-0; simplified", SCALE, shapes, districts, codes, points)
    out = json.loads(args.out.read_text(encoding="utf-8"))
    for p in problems:
        print("PROBLEM:", p, file=sys.stderr)
    if args.preview:
        preview(out, args.preview)
    return 0


def preview(data: dict, path: Path) -> None:
    import cairo
    width, height = 700, 900
    surface = cairo.ImageSurface(cairo.FORMAT_ARGB32, width, height)
    c = cairo.Context(surface)
    c.set_source_rgb(1, 1, 1)
    c.paint()
    lo_x, hi_x, lo_y, hi_y = 55000, 150000, 470000, 550000
    k = min(width / ((hi_x - lo_x) * X_SCALE), height / (hi_y - lo_y))
    for d in data["districts"]:
        for polygon in d["polygons"]:
            for ring in polygon:
                x = y = 0
                for i in range(0, len(ring), 2):
                    x += ring[i]
                    y += ring[i + 1]
                    px, py = (x - lo_x) * X_SCALE * k, (hi_y - y) * k
                    (c.line_to if i else c.move_to)(px, py)
                c.close_path()
        c.set_source_rgb(0.85, 0.92, 0.95)
        c.fill_preserve()
        c.set_source_rgb(0.2, 0.3, 0.4)
        c.set_line_width(0.4)
        c.stroke()
    c.set_source_rgb(0.9, 0.2, 0.1)
    for x, y in data["points"].values():
        c.arc((x - lo_x) * X_SCALE * k, (hi_y - y) * k, 1.6, 0, 6.3)
        c.fill()
    surface.write_to_png(str(path))


if __name__ == "__main__":
    sys.exit(main())
