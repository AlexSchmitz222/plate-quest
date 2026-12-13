# SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
"""Topology-preserving simplification of administrative boundaries, without external libraries.

Rings are cut at junction vertices (where the neighbours of a vertex differ between rings) into
arcs. Every arc is simplified once, so a border shared by two districts stays identical on both
sides: no gaps and no overlaps appear.
"""
import math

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
