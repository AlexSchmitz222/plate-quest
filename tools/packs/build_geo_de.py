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
             "TR": ["07211", "07235"], "VOF": ["09262", "09271"]}


def features(layer: str, extra: str = "") -> list[dict]:
    url = f"{WFS}&typeNames=vg250:vg250_{layer}&propertyName=gen,ars,gf,geom{extra}"
    return [f for f in json.loads(common.fetch(url, timeout=600))["features"] if f["properties"]["gf"] == 4]


def polygons(geometry: dict) -> list[list[list[tuple[float, float]]]]:
    raw = geometry["coordinates"] if geometry["type"] == "MultiPolygon" else [geometry["coordinates"]]
    result = []
    for polygon in raw:
        rings = []
        for ring in polygon:
            points = [(round(x, 5), round(y, 5)) for x, y in ring]
            rings.append(points[:-1] if points[0] == points[-1] else points)
        result.append(rings)
    return result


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


def encode(ring: list[tuple[float, float]]) -> list[int]:
    points = [(round(x * SCALE), round(y * SCALE)) for x, y in ring]
    flat, previous = [], (0, 0)
    for x, y in points:
        flat += [x - previous[0], y - previous[1]]
        previous = (x, y)
    return flat


def main() -> int:
    ap = argparse.ArgumentParser()
    ap.add_argument("--pack", type=Path, default=common.PACKS / "de.json")
    ap.add_argument("--out", type=Path, default=Path("app/src/main/assets/geo/de.json"))
    ap.add_argument("--epsilon", type=float, default=0.004)
    ap.add_argument("--preview", type=Path)
    args = ap.parse_args()

    shapes = {f["properties"]["ars"]: (f["properties"]["gen"], polygons(f["geometry"]))
              for f in features("krs")}
    flat = [(ars, pi, ri, ring) for ars, (_, polys) in shapes.items()
            for pi, poly in enumerate(polys) for ri, ring in enumerate(poly)]
    simple = geo.simplify_rings([r for *_, r in flat], args.epsilon, X_SCALE)
    districts: dict[str, list[list[list]]] = {ars: [] for ars in shapes}
    for (ars, pi, ri, _), ring in zip(flat, simple):
        polys = districts[ars]
        while len(polys) <= pi:
            polys.append([])
        if ring and (ri == 0 or polys[pi]):
            polys[pi].append(ring)
    for ars, polys in districts.items():
        districts[ars] = [p for p in polys if p]
    lost = [shapes[a][0] for a, p in districts.items() if not p]
    if lost:
        print("districts without any shape left:", lost, file=sys.stderr)

    pack = json.loads(args.pack.read_text(encoding="utf-8"))
    geo_districts = enrich_de.Districts()
    codes, problems = {}, []
    for region in pack["regions"]:
        code = region["code"]
        ids = DISTRICTS.get(code) or sorted({d["ars"] for d in geo_districts.of(region)})
        ids = [i for i in ids if i in shapes]
        if not ids:
            problems.append(f"{code}: no district found")
            continue
        states = {geo_districts.states[i[:2]] for i in ids}
        if region.get("state") and states != set(region["state"].split(" / ")):
            problems.append(f"{code}: districts lie in {sorted(states)}, pack says {region['state']}")
        codes[code] = ids

    wanted = sorted({r["originId"] for r in pack["regions"] if r.get("originId")})
    points = {}
    if wanted:
        towns = {}
        for i in range(0, len(wanted), 25):  # keep the request URL short
            cql = urllib.parse.quote("ars IN (" + ",".join(f"'{a}'" for a in wanted[i:i + 25]) + ")")
            towns |= {f["properties"]["ars"]: polygons(f["geometry"]) for f in features("gem", "&cql_filter=" + cql)}
        for region in pack["regions"]:
            ars = region.get("originId")
            if ars in towns:
                x, y = centroid(max(towns[ars], key=lambda p: len(p[0]))[:1])
                points[region["code"]] = [round(x * SCALE), round(y * SCALE)]
            elif ars:
                problems.append(f"{region['code']}: origin town {ars} not found")

    out = {
        "version": 1, "country": "DE", "scale": SCALE,
        "attribution": "© BKG (VG250), dl-de/by-2-0; simplified",
        "districts": [{"id": a, "name": shapes[a][0], "polygons": [[encode(r) for r in p] for p in polys]}
                      for a, polys in sorted(districts.items()) if polys],
        "codes": codes, "points": points,
    }
    args.out.parent.mkdir(parents=True, exist_ok=True)
    args.out.write_text(json.dumps(out, ensure_ascii=False, separators=(",", ":")) + "\n", encoding="utf-8")
    size = args.out.stat().st_size
    print(f"{len(out['districts'])} districts, {len(codes)} codes, {len(points)} markers, "
          f"{sum(len(r) // 2 for d in out['districts'] for p in d['polygons'] for r in p)} points, {size // 1024} KiB",
          file=sys.stderr)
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
