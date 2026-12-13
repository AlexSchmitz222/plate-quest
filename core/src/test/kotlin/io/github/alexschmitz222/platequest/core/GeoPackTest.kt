// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.platequest.core

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class GeoPackTest {
    // Two squares side by side: district A (0..1, 0..1) and B (1..2, 0..1), scale 1.
    private val tiny = """{"version":1,"country":"XX","scale":1,"attribution":"test",
        "districts":[
          {"id":"A","name":"A","polygons":[[[0,0,1,0,0,1,-1,0]]]},
          {"id":"B","name":"B","polygons":[[[1,0,1,0,0,1,-1,0]]]}],
        "codes":{"AA":["A"],"BB":["B"],"AB":["A","B"]},"points":{"AA":[0.5,0.5]}}"""

    @Test fun `parses districts, codes and points`() {
        val geo = GeoPack.parse(tiny)
        assertEquals(setOf("A", "B"), geo.districts.keys)
        assertEquals(listOf("A", "B"), geo.districtsOf("AB").map { it.id })
        assertEquals(Bounds(0.0, 0.0, 1.0, 1.0), geo.districts.getValue("A").bounds)
        assertEquals(0.5 to 0.5, geo.points["AA"])
    }

    @Test fun `region scene highlights its districts and keeps neighbours`() {
        val scene = assertNotNull(MapScenes.forRegion(GeoPack.parse(tiny), "AA"))
        assertEquals(ShapeRole.HIGHLIGHT, scene.shapes.single { it.id == "A" }.role)
        assertEquals(ShapeRole.CONTEXT, scene.shapes.single { it.id == "B" }.role)
        assertEquals(ShapeRole.HIGHLIGHT, scene.shapes.last().role)  // drawn on top
        val marker = assertNotNull(scene.marker)
        assertTrue(marker[0] in 0f..1f && marker[1] in 0f..scene.aspect)
    }

    @Test fun `several districts are all highlighted`() {
        val scene = assertNotNull(MapScenes.forRegion(GeoPack.parse(tiny), "AB"))
        assertEquals(2, scene.shapes.count { it.role == ShapeRole.HIGHLIGHT })
    }

    @Test fun `unknown code has no scene`() = assertNull(MapScenes.forRegion(GeoPack.parse(tiny), "ZZ"))

    @Test fun `atlas marks the districts of found codes`() {
        val scene = MapScenes.atlas(GeoPack.parse(tiny), setOf("BB"))
        assertEquals(ShapeRole.FOUND, scene.shapes.single { it.id == "B" }.role)
        assertEquals(ShapeRole.CONTEXT, scene.shapes.single { it.id == "A" }.role)
    }

    @Test fun `scene keeps the requested proportions`() {
        val scene = assertNotNull(MapScenes.forRegion(GeoPack.parse(tiny), "AA", aspect = 0.5))
        assertEquals(0.5f, scene.aspect, 0.001f)
    }

    @Test fun `rejects unknown versions`() {
        kotlin.test.assertFailsWith<JsonException> { GeoPack.parse("""{"version":2,"scale":1,"districts":[]}""") }
    }
}

class GermanGeoTest {
    private val geo = GeoPack.parse(File("../app/src/main/assets/geo/de.json").readText())
    private val pack = CountryPack.parse(File("../app/src/main/assets/packs/de.json").readText())

    @Test fun `all 401 districts are there`() = assertEquals(401, geo.districts.size)

    @Test fun `every code of the pack has districts`() =
        assertEquals(emptyList(), pack.regions.filter { geo.districtsOf(it.code).isEmpty() }.map { it.code })

    @Test fun `known codes point at the right districts`() {
        assertEquals(listOf("Anhalt-Bitterfeld"), geo.districtsOf("KÖT").map { it.name })
        assertEquals(setOf("Düren", "Euskirchen"), geo.districtsOf("SLE").map { it.name }.toSet())
    }

    @Test fun `origin markers lie in their districts' neighbourhood`() {
        for ((code, point) in geo.points) {
            val b = geo.districtsOf(code).map { it.bounds }.reduce(Bounds::union)
            val pad = 0.5
            assertTrue(
                point.first in b.minLon - pad..b.maxLon + pad && point.second in b.minLat - pad..b.maxLat + pad,
                "$code marker $point outside $b",
            )
        }
    }

    @Test fun `scenes build for a code and for the atlas`() {
        assertNotNull(MapScenes.forRegion(geo, "KÖT")).also { assertNotNull(it.marker) }
        assertEquals(401, MapScenes.atlas(geo, setOf("KÖT")).shapes.size)
    }
}
