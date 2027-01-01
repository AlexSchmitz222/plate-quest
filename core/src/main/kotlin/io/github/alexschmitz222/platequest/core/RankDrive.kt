// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.platequest.core

import kotlin.math.abs

/**
 * The drive on the page of the ranks. The vehicle stands at the [own] rank; [visit] sends it along the road to another stop, where it
 * stays for a while and then comes back by itself. At the [last] rank, the goal, it is parked; elsewhere the road runs under it.
 */
class RankDrive(private val own: Int, private val last: Int) {
    /** Where the vehicle is, counted in ranks: 2.5 is half way between the stops 2 and 3. */
    var position = own.toFloat()
        private set

    /** How far the road has run under the vehicle, in stripes. */
    var run = 0f
        private set

    private var turned = 0f

    /** Where its nose points: 0 down the road, 1 back up. */
    val heading get() = ease(turned)

    /** 1 while the road runs under the standing vehicle, 0 on the way, when the vehicle itself moves along the road. */
    private var pace = 1f

    private var from = position
    private var target = own
    private var elapsed = 0f
    private var travelling = false
    private var returning = false
    private var stay = 0f

    /** Sends the vehicle to the stop of [rank], from wherever it is, and lets it stay there for [stay] seconds. */
    fun visit(rank: Int, stay: Float) {
        head(rank)
        this.stay = stay
        returning = false
    }

    private fun head(rank: Int) {
        from = position
        target = rank
        elapsed = 0f
        travelling = true
    }

    /** Lets [seconds] pass. Returns the rank where the vehicle has just arrived on a visit, else null. */
    fun advance(seconds: Float): Int? {
        val arrived = if (travelling) travel(seconds) else { rest(seconds); false }
        // It turns round where it sets off and, a little before the stop, back again.
        val up = travelling && target < from && elapsed < duration() - TURN_SECONDS
        turned = if (up) minOf(1f, turned + seconds / TURN_SECONDS) else maxOf(0f, turned - seconds / TURN_SECONDS)
        pace = if (travelling) maxOf(0f, pace - seconds / TURN_SECONDS) else minOf(1f, pace + seconds / TURN_SECONDS)
        run = (run + seconds * STRIPES_PER_SECOND * pace * (1f - closeness(position, last))) % STRIPES_KEPT
        return target.takeIf { arrived && !returning }
    }

    private fun travel(seconds: Float): Boolean {
        elapsed += seconds
        val duration = duration()
        // No way to go takes no time; 0 / 0 would be no number.
        val share = if (duration > 0f) (elapsed / duration).coerceAtMost(1f) else 1f
        position = if (share >= 1f) target.toFloat() else from + (target - from) * ease(share)
        travelling = share < 1f
        return !travelling
    }

    private fun rest(seconds: Float) {
        if (target == own) return
        stay -= seconds
        if (stay <= 0f) { returning = true; head(own) }
    }

    /** Without animations: the vehicle is at the stop of [rank] at once. */
    fun place(rank: Int) {
        head(rank)
        position = rank.toFloat()
        travelling = false
    }

    private fun duration() = if (from == target.toFloat()) 0f else FIRST_SECONDS + NEXT_SECONDS * (abs(target - from) - 1f).coerceAtLeast(0f)

    companion object {
        private const val FIRST_SECONDS = 1.3f
        private const val NEXT_SECONDS = 0.45f
        private const val TURN_SECONDS = 0.35f
        private const val STRIPES_PER_SECOND = 1.1f

        /** The pattern repeats with every stripe; starting over at a whole number keeps [run] small. */
        private const val STRIPES_KEPT = 1000f

        /** How close [position] is to the stop of [rank]: 1 there, 0 from the next stop on. */
        fun closeness(position: Float, rank: Int): Float = (1f - abs(position - rank)).coerceAtLeast(0f)

        /** Slow at both ends, quick in the middle. */
        fun ease(share: Float): Float = share * share * (3 - 2 * share)

        /** How much of the vehicle of the next stop is seen at [position] between two stops: it changes in the middle of the way. */
        fun change(position: Float): Float = ease(((position - position.toInt() - CHANGE_FROM) / (1 - 2 * CHANGE_FROM)).coerceIn(0f, 1f))

        private const val CHANGE_FROM = 0.15f
    }
}
