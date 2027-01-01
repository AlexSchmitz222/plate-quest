// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.platequest

import android.media.AudioTrack
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.util.lerp
import io.github.alexschmitz222.platequest.core.RankDrive
import io.github.alexschmitz222.platequest.core.Ranks
import io.github.alexschmitz222.platequest.core.iconParts
import io.github.alexschmitz222.platequest.core.morph
import io.github.alexschmitz222.platequest.core.rideSeconds
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import kotlin.random.Random

private val LAST = Ranks.thresholds.lastIndex

/** How long the vehicle stays at a stop when it makes no sound. */
private const val QUIET_STAY = 4f

/** What the road shows at one moment. Read only while measuring and drawing, so that a moving vehicle composes nothing again. */
private class RoadFrame(own: Int) {
    var position by mutableFloatStateOf(own.toFloat())
    var run by mutableFloatStateOf(0f)
    var heading by mutableFloatStateOf(0f)
    var time by mutableFloatStateOf(0f)

    /** Top of the row of every stop, and the height each has without the vehicle; set by the layout. */
    var rows by mutableStateOf(Rows(IntArray(0), IntArray(0)))

    class Rows(val tops: IntArray, val resting: IntArray)

    fun show(drive: RankDrive) {
        position = drive.position
        run = drive.run
        heading = drive.heading
    }
}

/**
 * The road through the ranks with the vehicle of the [current] one on it, and the [text] of every rank beside its stop. Tapping a stop
 * that was reached sends the vehicle there: the road opens at that stop, the vehicle turns into the one of that rank, makes its sound
 * (if [sounds]) and drives back after a while. Tapping the vehicle where it stands only plays the sound.
 */
@Composable
internal fun RankRoad(current: Int, sounds: Boolean, modifier: Modifier = Modifier, text: @Composable (Int) -> Unit) {
    val context = LocalContext.current
    val motion = rememberMotion()
    val scope = rememberCoroutineScope()
    // Now and then the car is a police car and the lorry an ambulance.
    val surprise = remember { Random.nextInt(4) == 0 }
    val drive = remember(current) { RankDrive(current, LAST) }
    val frame = remember(current) { RoadFrame(current) }
    val playing = remember { PlayingSound() }
    DisposableEffect(Unit) { onDispose { playing.stop() } }
    fun arrived(rank: Int) { if (sounds) playing.start(playVehicleSound(context, rankVehicle(rank, surprise))) }

    if (motion) LaunchedEffect(drive) {
        var last = withFrameNanos { it }
        while (true) withFrameNanos { now ->
            // After a pause (another app in front) it goes on where it was.
            val seconds = ((now - last) / 1e9f).coerceAtMost(0.1f)
            last = now
            frame.time += seconds
            drive.advance(seconds)?.let(::arrived)
            frame.show(drive)
        }
    }
    val still = remember { arrayOfNulls<Job>(1) }
    val visit = { rank: Int ->
        playing.stop()
        val vehicle = rankVehicle(rank, surprise)
        val stay = if (sounds) rideSeconds(vehicle) else QUIET_STAY
        if (motion) {
            if (sounds) scope.launch(Dispatchers.Default) { prepareVehicleSound(vehicle) }
            drive.visit(rank, stay)
        } else {
            still[0]?.cancel()
            still[0] = scope.launch {
                drive.place(rank); frame.show(drive); arrived(rank)
                delay((stay * 1000).toLong())
                drive.place(current); frame.show(drive)
            }
        }
    }

    val scheme = MaterialTheme.colorScheme
    val colours = RoadColours(scheme.primary, scheme.outlineVariant, scheme.onSurface.copy(alpha = if (scheme.background.luminance() < 0.5f) 0.26f else 0.16f))
    val count = LAST + 1
    Layout(
        {
            Canvas(Modifier.clearAndSetSemantics {}) { drawRankRoad(frame, current, colours) { rankVehicle(it, surprise) } }
            repeat(count) { rank -> Stop(rank, reached = rank <= current, own = rank == current) { visit(rank) } }
            repeat(count) { rank -> Box { text(rank) } }
        },
        modifier,
    ) { measurables, constraints ->
        val road = RankSizes.road.roundToPx()
        val texts = measurables.drop(1 + count).map { it.measure(Constraints.fixedWidth((constraints.maxWidth - road).coerceAtLeast(0))) }
        val resting = IntArray(count) { maxOf(texts[it].height, RankSizes.stop.roundToPx()) }
        val tops = IntArray(count + 1)
        for (rank in 0 until count) {
            val stage = (if (rank == LAST) RankSizes.goal else RankSizes.stage).toPx()
            val height = lerp(RankSizes.stop.toPx(), stage, RankDrive.closeness(frame.position, rank)).roundToInt()
            tops[rank + 1] = tops[rank] + maxOf(height, resting[rank])
        }
        frame.rows = RoadFrame.Rows(tops, resting)
        val drawn = measurables[0].measure(Constraints.fixed(road, tops[count]))
        val stops = List(count) { measurables[1 + it].measure(Constraints.fixed(road, tops[it + 1] - tops[it])) }
        layout(constraints.maxWidth, tops[count]) {
            drawn.place(0, 0)
            stops.forEachIndexed { rank, stop -> stop.place(0, tops[rank]) }
            texts.forEachIndexed { rank, it -> it.place(road, tops[rank]) }
        }
    }
}

/** One sound at a time: a new one ends the one before, and leaving the page ends it too. */
private class PlayingSound {
    private var track: AudioTrack? = null

    fun start(next: AudioTrack?) { stop(); track = next }

    fun stop() {
        track?.let { runCatching { it.stop(); it.release() } }
        track = null
    }
}

/** The place on the road that is tapped; the stop itself is drawn on the road. One that was not reached is no button. */
@Composable
private fun Stop(rank: Int, reached: Boolean, own: Boolean, onTap: () -> Unit) {
    if (!reached) { Box(Modifier); return }
    val name = stringResource(rankRes(rank))
    val description = if (own) name else stringResource(R.string.rank_ride, name)
    Box(
        Modifier.semantics { contentDescription = description }
            // No ripple: the vehicle that sets off is the answer.
            .clickable(
                remember { MutableInteractionSource() }, indication = null, role = Role.Button,
                onClickLabel = if (own) stringResource(R.string.vehicle_sound) else null, onClick = onTap,
            ),
    )
}

private class RoadColours(val done: Color, val open: Color, val band: Color)

private fun DrawScope.drawRankRoad(frame: RoadFrame, current: Int, colours: RoadColours, vehicleOf: (Int) -> Vehicle) {
    val tops = frame.rows.tops
    if (tops.isEmpty()) return
    val position = frame.position
    val before = position.toInt()
    val after = minOf(before + 1, LAST)
    val share = position - before
    fun dot(rank: Int) = tops[rank] + RankSizes.dotAt.toPx()
    fun radius(rank: Int) = (if (rank <= current) RankSizes.reached else RankSizes.open).toPx()
    // At a stop the road runs from the one before to the one after; on the way both of its ends move along.
    fun roadFrom(rank: Int) = if (rank == 0) 0f else dot(rank - 1) + radius(rank - 1)
    fun roadTo(rank: Int) = if (rank == LAST) tops[LAST] + RankSizes.finishAt.toPx() else dot(rank + 1) - radius(rank + 1)
    val from = lerp(roadFrom(before), roadFrom(after), share)
    val to = lerp(roadTo(before), roadTo(after), share)
    val x = size.width / 2

    for (rank in 0 until LAST) {
        val colour = if (rank < current) colours.done else colours.open
        val (top, bottom) = dot(rank) to dot(rank + 1)
        // The road replaces the line where it runs.
        if (from > top) drawLine(colour, Offset(x, top), Offset(x, minOf(bottom, from)), RankSizes.line.toPx())
        if (to < bottom) drawLine(colour, Offset(x, maxOf(top, to)), Offset(x, bottom), RankSizes.line.toPx())
    }
    drawBand(x, from, to, frame.run, goal = RankDrive.closeness(position, LAST), colours)
    for (rank in 0..LAST) {
        // The vehicle stands for the stop it is at.
        val alpha = 1 - RankDrive.closeness(position, rank)
        if (alpha > 0f) drawCircle(if (rank <= current) colours.done else colours.open, radius(rank), Offset(x, dot(rank)), alpha = alpha)
    }
    val y = tops[before] + RankSizes.vehicleAt.toPx() + share * frame.rows.resting[before]
    val parts = morph(iconParts(vehicleOf(before), frame.time), iconParts(vehicleOf(after), frame.time), RankDrive.change(position))
    withTransform({ translate(x, y); rotate(90f + 180f * frame.heading, Offset.Zero) }) { drawParts(parts) }
}

/** The road with its stripes, faded at both ends; the nearer the vehicle is to the [goal] (1), the more it ends at a chequered square. */
private fun DrawScope.drawBand(x: Float, from: Float, to: Float, run: Float, goal: Float, colours: RoadColours) {
    val edge = (RankSizes.fade.toPx() / (to - from)).coerceAtMost(0.5f)
    fun fading(colour: Color) = Brush.verticalGradient(
        0f to colour.copy(alpha = 0f), edge to colour, 1f - edge to colour, 1f to colour.copy(alpha = colour.alpha * goal), startY = from, endY = to,
    )
    drawLine(fading(colours.band), Offset(x, from), Offset(x, to), RankSizes.band.toPx())
    val period = RankSizes.stripes.toPx()
    // Counted from the top of the page, so that the stripes stay where they are when the ends of the road move.
    val phase = (from + run * period) % period
    drawLine(
        fading(colours.done), Offset(x, from), Offset(x, to), RankSizes.stripe.toPx(),
        pathEffect = PathEffect.dashPathEffect(floatArrayOf(period / 2, period / 2), phase),
    )
    if (goal <= 0f) return
    val cell = RankSizes.finishCell.toPx()
    for (row in 0..5) for (column in 0..7) drawRect(
        if ((row + column) % 2 == 0) Color.Black else Color.White, Offset(x + (column - 4) * cell, to + row * cell), Size(cell, cell), alpha = 0.85f * goal,
    )
}
