// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.platequest.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class RankDriveTest {
    private val frame = 1f / 60

    /** Lets [seconds] pass in frames and returns the ranks where the vehicle arrived; [each] looks at every frame. */
    private fun RankDrive.pass(seconds: Float, each: () -> Unit = {}): List<Int> =
        (1..(seconds / frame).toInt()).mapNotNull { advance(frame).also { each() } }

    @Test
    fun `at its own rank the vehicle stands and the road runs`() {
        val drive = RankDrive(own = 3, last = 6)
        assertEquals(emptyList(), drive.pass(5f))
        assertEquals(3f, drive.position)
        assertEquals(0f, drive.heading)
        assertTrue(drive.run > 1f)
    }

    @Test
    fun `at the goal it is parked`() {
        val drive = RankDrive(own = 6, last = 6)
        drive.pass(5f)
        assertEquals(0f, drive.run)
    }

    @Test
    fun `a visit arrives once, stays and comes back by itself`() {
        val drive = RankDrive(own = 4, last = 6)
        drive.visit(1, stay = 2f)
        assertEquals(listOf(1), drive.pass(3f))
        assertEquals(1f, drive.position)
        // Back home it has not "arrived": only a visit has its sound.
        assertEquals(emptyList(), drive.pass(5f))
        assertEquals(4f, drive.position)
        assertEquals(0f, drive.heading)
    }

    @Test
    fun `a visit where it stands arrives at once, even if no time has passed`() {
        val drive = RankDrive(own = 2, last = 6)
        drive.visit(2, stay = 1f)
        assertEquals(2, drive.advance(0f))
        assertEquals(2f, drive.position)
        assertNull(drive.advance(frame))
    }

    @Test
    fun `on the way it passes every stop between and turns round only to drive up`() {
        val drive = RankDrive(own = 5, last = 6)
        val way = ArrayList<Float>()
        var turned = 0f
        drive.visit(0, stay = 60f)
        drive.pass(6f) { way += drive.position; turned = maxOf(turned, drive.heading) }
        assertEquals(way.sortedDescending(), way)
        for (rank in 1..4) assertTrue(way.any { it > rank - 0.2f && it < rank + 0.2f }, "stop $rank")
        assertEquals(1f, turned)
        assertEquals(0f, drive.heading)
        drive.visit(5, stay = 1f)
        drive.pass(6f) { assertEquals(0f, drive.heading) }
        assertEquals(5f, drive.position)
    }

    @Test
    fun `another tap on the way changes the destination without a jump`() {
        val drive = RankDrive(own = 6, last = 6)
        drive.visit(0, stay = 1f)
        drive.pass(1f)
        val where = drive.position
        drive.visit(3, stay = 1f)
        drive.advance(frame)
        assertEquals(where, drive.position, 0.1f)
        assertEquals(listOf(3), drive.pass(3f))
    }

    @Test
    fun `a tap on the stop where it stands arrives at once`() {
        val drive = RankDrive(own = 2, last = 6)
        drive.visit(2, stay = 1f)
        assertEquals(2, drive.advance(frame))
        assertNull(drive.advance(frame))
        assertEquals(2f, drive.position)
    }

    @Test
    fun `without animations it is there at once`() {
        val drive = RankDrive(own = 5, last = 6)
        drive.place(2)
        assertEquals(2f, drive.position)
    }

    @Test
    fun `the vehicle changes in the middle between two stops`() {
        assertEquals(0f, RankDrive.change(2f))
        assertEquals(0f, RankDrive.change(2.1f))
        assertEquals(0.5f, RankDrive.change(2.5f), 0.001f)
        assertEquals(1f, RankDrive.change(2.9f))
    }

    @Test
    fun `a morph starts and ends with exactly the two vehicles`() {
        for (from in Vehicle.entries) for (to in Vehicle.entries) {
            val (a, b) = iconParts(from, 0.3f) to iconParts(to, 0.3f)
            assertEquals(a, morph(a, b, 0f))
            assertEquals(b, morph(a, b, 1f))
            // Close to its ends it already looks like them: nothing jumps and no part is left out.
            assertEquals(a.toSet(), morph(a, b, 1e-7f).map { part -> a.minBy { it.distance(part) } }.toSet(), "$from to $to")
            assertEquals(b.toSet(), morph(a, b, 1f - 1e-6f).map { part -> b.minBy { it.distance(part) } }.toSet(), "$from to $to")
            assertEquals(1, morph(a, b, 0.5f).count { it.colour ushr 24 != 0xFF }, "one shadow")
        }
    }

    private fun VehiclePart.distance(other: VehiclePart): Float =
        listOf(x - other.x, y - other.y, width - other.width, height - other.height, corner - other.corner).sumOf { (it * it).toDouble() }.toFloat() + if (colour == other.colour) 0f else 1e-3f
}
