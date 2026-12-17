# SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
"""Topology-preserving simplification of administrative boundaries, without external libraries.

Rings are cut at junction vertices (where the neighbours of a vertex differ between rings) into
arcs. Every arc is simplified once, so a border shared by two districts stays identical on both
sides: no gaps and no overlaps appear.
"""
import json
import math
import sys
from pathlib import Path

import numpy as np

Point = tuple[float, float]


def douglas_peucker(points: list[Point], epsilon: float, x_scale: float) -> list[Point]:
    """Ramer-Douglas-Peucker; x is scaled so that degrees of longitude and latitude are comparable."""
    n = len(points)
    if n < 3:
        return list(points)
    xy = np.array(points, dtype=float)
    xy[:, 0] *= x_scale
    keep = np.zeros(n, dtype=bool)
    keep[0] = keep[-1] = True
    stack = [(0, n - 1)]
    while stack:
        a, b = stack.pop()
        if b <= a + 1:
            continue
        segment = xy[b] - xy[a]
        length = math.hypot(*segment)
        inner = xy[a + 1:b] - xy[a]
        if length == 0:
            distance = np.hypot(inner[:, 0], inner[:, 1])
        else:
            distance = np.abs(segment[0] * inner[:, 1] - segment[1] * inner[:, 0]) / length
        i = int(np.argmax(distance))
        if distance[i] > epsilon:
            index = a + 1 + i
            keep[index] = True
            stack.append((a, index))
            stack.append((index, b))
    return [points[i] for i in range(n) if keep[i]]


def simplify_rings(rings: list[list[Point]], epsilon: float, x_scale: float) -> list[list[Point]]:
    """Simplifies closed rings (first point not repeated) consistently along shared borders."""
    neighbours: dict[Point, set] = {}
    for ring in rings:
        n = len(ring)
        for i, point in enumerate(ring):
            neighbours.setdefault(point, set()).add(frozenset((ring[i - 1], ring[(i + 1) % n])))
    junction = {p for p, pairs in neighbours.items() if len(pairs) > 1}

    cache: dict[tuple, list[Point]] = {}

    def simplified(arc: list[Point]) -> list[Point]:
        forward = tuple(arc)
        backward = tuple(reversed(arc))
        key = min(forward, backward)
        if key not in cache:
            cache[key] = douglas_peucker(list(key), epsilon, x_scale)
        result = cache[key]
        return result if forward == key else list(reversed(result))

    output = []
    for ring in rings:
        n = len(ring)
        cuts = [i for i, p in enumerate(ring) if p in junction]
        if not cuts:  # an island or an exclave: not shared, any two anchors do
            far = max(range(n), key=lambda i: (ring[i][0] - ring[0][0]) ** 2 + (ring[i][1] - ring[0][1]) ** 2)
            cuts = sorted({0, far})
        result: list[Point] = []
        for k, start in enumerate(cuts):
            end = cuts[(k + 1) % len(cuts)]
            arc = [ring[(start + j) % n] for j in range(((end - start) % n or n) + 1)]
            result += simplified(arc)[:-1]
        if len(set(result)) >= 3:
            output.append(result)
        else:
            output.append([])
    return output


def polygons(geometry: dict, digits: int = 5) -> list[list[list[Point]]]:
    """GeoJSON (Multi)Polygon -> polygons of rings (outer ring first, first point not repeated).

    Coordinates are rounded to [digits] decimals; a coarser grid also merges the nearly equal
    vertices of sources whose neighbouring shapes are not digitised identically."""
    raw = geometry["coordinates"] if geometry["type"] == "MultiPolygon" else [geometry["coordinates"]]
    result = []
    for polygon in raw:
        rings = []
        for ring in polygon:
            points = [(round(x, digits), round(y, digits)) for x, y in ring]
            points = [p for i, p in enumerate(points) if i == 0 or p != points[i - 1]]
            points = points[:-1] if points[0] == points[-1] else points
            if len(points) >= 3:
                rings.append(points)
            elif not rings:
                break  # the outer ring vanished on the coarse grid: drop the whole polygon
        else:
            result.append(rings)
    return result


def encode(ring: list[Point], scale: int) -> list[int]:
    """Ring -> [x0, y0, dx1, dy1, ...] in integer units of 1/scale degree."""
    flat, previous = [], (0, 0)
    for x, y in ((round(x * scale), round(y * scale)) for x, y in ring):
        flat += [x - previous[0], y - previous[1]]
        previous = (x, y)
    return flat


def simplify_shapes(shapes: dict[str, tuple[str, list]], epsilon: float, x_scale: float) -> dict[str, list]:
    """{id: (name, polygons)} -> {id: simplified polygons}; borders shared between ids stay shared."""
    flat = [(key, pi, ri, ring) for key, (_, polys) in shapes.items()
            for pi, poly in enumerate(polys) for ri, ring in enumerate(poly)]
    simple = simplify_rings([r for *_, r in flat], epsilon, x_scale)
    result: dict[str, list] = {key: [] for key in shapes}
    for (key, pi, ri, _), ring in zip(flat, simple):
        polys = result[key]
        while len(polys) <= pi:
            polys.append([])
        if ring and (ri == 0 or polys[pi]):
            polys[pi].append(ring)
    return {key: [p for p in polys if p] for key, polys in result.items()}


def dump_shapes(data: dict) -> str:
    """One district per line, so that a change of the data shows as a change of single lines."""
    def dumps(value):
        return json.dumps(value, ensure_ascii=False, separators=(",", ":"))
    head = {k: v for k, v in data.items() if k not in ("districts", "codes", "points")}
    districts = data["districts"]
    lines = [dumps(head)[:-1] + ',"districts":[']
    lines += [dumps(d) + ("," if i < len(districts) - 1 else "") for i, d in enumerate(districts)]
    lines += ["],", f'"codes":{dumps(data["codes"])},', f'"points":{dumps(data["points"])}}}']
    return "\n".join(lines) + "\n"


def write_geo(out: Path, country: str, attribution: str, scale: int, shapes: dict, simplified: dict,
              codes: dict, points: dict) -> None:
    data = {
        "version": 1, "country": country, "scale": scale, "attribution": attribution,
        "districts": [{"id": key, "name": shapes[key][0],
                       "polygons": [[encode(r, scale) for r in p] for p in polys]}
                      for key, polys in sorted(simplified.items()) if polys],
        "codes": codes, "points": points,
    }
    out.parent.mkdir(parents=True, exist_ok=True)
    out.write_text(dump_shapes(data), encoding="utf-8")
    count = sum(len(r) // 2 for d in data["districts"] for p in d["polygons"] for r in p)
    print(f"{country}: {len(data['districts'])} shapes, {len(codes)} codes, {len(points)} markers, "
          f"{count} points, {out.stat().st_size // 1024} KiB", file=sys.stderr)
