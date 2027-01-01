// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.platequest.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CarSignalsTest {
    private val everything = 1
    private val priority = 2

    @Test
    fun `a message pops up with full importance and without do not disturb`() {
        assertNull(CarObstacle.of(allowed = true, importance = 4, filter = everything, overrides = false))
        assertNull(CarObstacle.of(allowed = true, importance = 5, filter = everything, overrides = false))
        // Before the first message there is no channel, and a phone may not know its filter.
        assertNull(CarObstacle.of(allowed = true, importance = null, filter = 0, overrides = false))
    }

    @Test
    fun `a notification that is off, silent or does not pop up is an obstacle`() {
        for (importance in 0..3) assertEquals(CarObstacle.SILENT, CarObstacle.of(true, importance, everything, false), "importance $importance")
        assertEquals(CarObstacle.SILENT, CarObstacle.of(allowed = false, importance = 4, filter = everything, overrides = false))
        // The first thing to put right, whatever else is on.
        assertEquals(CarObstacle.SILENT, CarObstacle.of(allowed = true, importance = 2, filter = priority, overrides = false))
    }

    @Test
    fun `do not disturb is an obstacle unless the message may pass it`() {
        assertEquals(CarObstacle.DO_NOT_DISTURB, CarObstacle.of(true, 4, priority, overrides = false))
        assertNull(CarObstacle.of(true, 4, priority, overrides = true))
        // Total silence and "alarms only" let no message through.
        for (filter in 3..4) assertEquals(CarObstacle.DO_NOT_DISTURB, CarObstacle.of(true, 4, filter, overrides = true), "filter $filter")
    }

    @Test
    fun `car radios and hands-free kits are cars`() {
        for (car in listOf(0x0420, 0x0408)) { assertTrue(CarSignals.isCar(car)); assertTrue(CarSignals.mayBeCar(car)) }
        assertFalse(CarSignals.isCar(0x0404))
        assertFalse(CarSignals.isCar(null))
    }

    @Test
    fun `what does not say what it is may be a car`() {
        // Unknown, uncategorised, miscellaneous, a computer (wireless adapters), a headset, a loudspeaker.
        for (unsure in listOf(null, 0x1F00, 0x0000, 0x0104, 0x0404, 0x0414)) assertTrue(CarSignals.mayBeCar(unsure), "$unsure")
    }

    @Test
    fun `headphones, watches and other small devices are no cars`() {
        for (other in listOf(0x0418, 0x0704, 0x0540, 0x0580, 0x020C, 0x0680, 0x0804, 0x0904)) assertFalse(CarSignals.mayBeCar(other), other.toString(16))
    }
}
