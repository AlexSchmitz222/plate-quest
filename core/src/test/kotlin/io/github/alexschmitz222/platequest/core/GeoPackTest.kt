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

    @Test fun `a tap finds the district under it`() {
        val geo = GeoPack.parse(tiny)
        val scene = MapScenes.atlas(geo, emptySet())
        // Tiny squares: find the centre of each shape and expect the same shape back.
        for (shape in scene.shapes) {
            val ring = shape.rings.single()
            val cx = ring.filterIndexed { i, _ -> i % 2 == 0 }.average().toFloat()
            val cy = ring.filterIndexed { i, _ -> i % 2 == 1 }.average().toFloat()
            assertEquals(shape.id, scene.hit(cx, cy)?.id)
        }
        assertNull(scene.hit(-5f, -5f))
        assertEquals(listOf("AA", "AB"), geo.codesOf("A"))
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

    @Test fun `mercator scene carries the camera of its base map`() {
        val scene = assertNotNull(MapScenes.forRegion(GeoPack.parse(tiny), "AA", mercator = true, place = 0.5 to 0.5))
        val camera = assertNotNull(scene.camera)
        // The square 0..1 degrees is centred in the view, so is the marker; the world is 360 degrees wide.
        assertEquals(0.5, camera.centerLon, 0.01)
        assertEquals(0.5, camera.centerLat, 0.01)
        assertTrue(camera.worldWidth > 1.0 / 360 && camera.worldWidth < 4.0 / 360)
        val marker = assertNotNull(scene.marker)
        assertEquals(0.5f, marker[0], 0.01f)
        assertNull(MapScenes.forRegion(GeoPack.parse(tiny), "AA")!!.camera)
    }

    @Test fun `camera finds the point under a scene position`() {
        val camera = SceneCamera(11.0, 48.0, 0.01)
        val (lon, lat) = camera.at(0.5, 0.375, 0.75)
        assertEquals(11.0, lon, 1e-9)
        assertEquals(48.0, lat, 1e-9)
        val (x, y) = camera.at(0.8, 0.5, 0.75).let { camera.sceneOf(it.first, it.second, 0.75) }
        assertEquals(0.8, x, 1e-9)
        assertEquals(0.5, y, 1e-9)
        assertTrue(camera.at(1.0, 0.375, 0.75).first > 11.0)  // east of the centre
        assertTrue(camera.at(0.5, 0.75, 0.75).second < 48.0)  // south of the centre
    }

    @Test fun `web mercator is its own inverse`() {
        val p = WebMercatorProjection
        assertEquals(48.14, p.lat(p.y(11.58, 48.14)), 1e-9)
        assertEquals(11.58, p.lon(p.x(11.58, 48.14)), 1e-9)
        assertEquals(0.5, p.x(0.0, 0.0), 1e-12)
    }

    @Test fun `outline shows neighbours only when asked and keeps the frame`() {
        val geo = GeoPack.parse(tiny)
        val plain = assertNotNull(MapScenes.outline(geo, "AA"))
        val with = assertNotNull(MapScenes.outline(geo, "AA", neighbours = true))
        assertEquals(listOf("A"), plain.shapes.map { it.id })
        assertEquals(listOf("B", "A"), with.shapes.map { it.id })
        assertEquals(ShapeRole.CONTEXT, with.shapes.first().role)
        assertEquals(plain.aspect, with.aspect)
    }

    @Test fun `the outline of several codes draws all their districts in one frame`() {
        val geo = GeoPack.parse(tiny)
        val both = assertNotNull(MapScenes.outline(geo, setOf("AA", "BB")))
        assertEquals(listOf("A", "B"), both.shapes.map { it.id }.sorted())
        assertEquals(listOf("B"), assertNotNull(MapScenes.outline(geo, setOf("BB", "ZZ"))).shapes.map { it.id })
        assertNull(MapScenes.outline(geo, setOf("ZZ")))
        assertNull(MapScenes.outline(geo, emptySet()))
    }

    @Test fun `mercator atlas carries a camera`() {
        assertNotNull(MapScenes.atlas(GeoPack.parse(tiny), emptySet(), mercator = true).camera)
        assertNull(MapScenes.atlas(GeoPack.parse(tiny), emptySet()).camera)
    }

    @Test fun `unknown code has no scene`() = assertNull(MapScenes.forRegion(GeoPack.parse(tiny), "ZZ"))

    @Test fun `atlas marks the districts of found codes`() {
        // AB is a special code over both districts and does not count.
        val scene = MapScenes.atlas(GeoPack.parse(tiny), setOf("BB"), countedCodes = setOf("AA", "BB"))
        assertEquals(ShapeRole.FOUND, scene.shapes.single { it.id == "B" }.role)
        assertEquals(ShapeRole.CONTEXT, scene.shapes.single { it.id == "A" }.role)
    }

    @Test fun `a district with several codes is partial until all are found`() {
        val geo = GeoPack.parse(tiny)
        fun role(found: Set<String>) = MapScenes.atlas(geo, found).shapes.single { it.id == "B" }.role
        assertEquals(ShapeRole.PARTIAL, role(setOf("BB")))   // BB and AB stand for B
        assertEquals(ShapeRole.PARTIAL, role(setOf("AB")))
        assertEquals(ShapeRole.FOUND, role(setOf("BB", "AB")))
        assertEquals(ShapeRole.CONTEXT, role(emptySet()))
    }

    @Test fun `a chosen state shows only its own districts`() {
        val geo = GeoPack.parse(tiny)
        val scene = MapScenes.atlas(geo, setOf("AA", "AB"), focusCodes = setOf("AA"))
        assertEquals(listOf("A"), scene.shapes.map { it.id })
        assertEquals(ShapeRole.FOUND, scene.shapes.single().role)
        assertEquals(ShapeRole.CONTEXT, MapScenes.atlas(geo, emptySet(), focusCodes = setOf("AA")).shapes.single().role)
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
    private val geo = GeoPack.parse(File("../app/src/main/assets/countries/de/shapes.json").readText())
    private val pack = CountryPack.parse(File("../app/src/main/assets/countries/de/pack.json").readText())

    @Test fun `all 401 districts are there`() = assertEquals(401, geo.districts.size)

    @Test fun `every code of the pack has districts`() =
        assertEquals(emptyList(), pack.regions.filter { !it.special && geo.districtsOf(it.code).isEmpty() }.map { it.code })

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

class OtherGeoTest {
    private fun geo(code: String) = GeoPack.parse(File("../app/src/main/assets/countries/$code/shapes.json").readText())
    private fun pack(code: String) = CountryPack.parse(File("../app/src/main/assets/countries/$code/pack.json").readText())

    @Test fun `every Austrian and Swiss code has a shape`() {
        for (c in listOf("at", "ch")) {
            val g = geo(c)
            assertEquals(emptyList(), pack(c).regions.filter { !it.special && g.districtsOf(it.code).isEmpty() }.map { it.code }, c)
        }
    }

    @Test fun `every metropolitan French department has a shape, overseas ones have none`() {
        val g = geo("fr")
        val missing = pack("fr").regions.filter { !it.special && g.districtsOf(it.code).isEmpty() }.map { it.code }
        assertEquals(listOf("971", "972", "973", "974", "976"), missing)
        assertEquals(96, g.districts.size)
    }

    @Test fun `special Austrian codes map to the surrounding district`() {
        val g = geo("at")
        assertEquals(g.districtsOf("LI").map { it.id }, g.districtsOf("BA").map { it.id })
        assertEquals(g.districtsOf("TU").map { it.id }, g.districtsOf("KG").map { it.id })
        assertEquals(g.districtsOf("LN").map { it.id }, g.districtsOf("LE").map { it.id })
    }

    @Test fun `scenes build for every country`() {
        assertNotNull(MapScenes.forRegion(geo("at"), "W"))
        assertNotNull(MapScenes.forRegion(geo("ch"), "ZH"))
        assertNotNull(MapScenes.forRegion(geo("fr"), "2A"))
        assertEquals(26, MapScenes.atlas(geo("ch"), setOf("ZH")).shapes.size)
    }
}
