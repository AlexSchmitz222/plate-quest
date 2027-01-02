// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.platequest

import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.InputModeManager
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.Hyphens
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import io.github.alexschmitz222.platequest.core.Atlas
import io.github.alexschmitz222.platequest.core.Country
import io.github.alexschmitz222.platequest.core.GuideExample
import io.github.alexschmitz222.platequest.core.Region
import io.github.alexschmitz222.platequest.core.StateGroup
import io.github.alexschmitz222.platequest.core.byState
import kotlinx.coroutines.delay

/** One moment of the small app in the picture. */
internal data class Scene(
    val typed: String = "", val heard: Boolean = false, val saved: Boolean = false, val details: Boolean = false,
    val country: String = "DE", val tab: Tab = Tab.CAPTURE,
)

/** One thing to do per step; the finger taps between the first of the [scenes] and the second. */
internal enum class HowToStep(@StringRes val title: Int, vararg val scenes: Scene) {
    TYPE(R.string.howto_type_title, Scene(), Scene(typed = GuideExample.CODE)),
    SAVE(R.string.howto_save_title, Scene(typed = GuideExample.CODE), Scene(saved = true)),
    SPEAK(R.string.howto_speak_title, Scene(), Scene(heard = true), Scene(saved = true)),
    FIND(R.string.howto_find_title, Scene(saved = true), Scene(saved = true, details = true)),
    COUNTRY(R.string.howto_country_title, Scene(), Scene(country = "AT")),
    COLLECTION(R.string.howto_collection_title, Scene(saved = true), Scene(saved = true, tab = Tab.COLLECTION)),
    ;

    /** The one scene to see without animations: what the tap brought, unless that covers what was tapped. */
    val still: Int get() = if (this == FIND) 0 else scenes.lastIndex
}

/** What the pictures show: real countries and a real code, whatever the user collects. */
internal class HowToSample(val countries: List<Country>, val names: Boolean, val canSpeak: Boolean) {
    private val germany = countries.first { it.code == GuideExample.COUNTRY }
    val austria = countries.first { it.code == "AT" }
    val find: Region = germany.regions.first { it.code == GuideExample.CODE }

    /** The state with the find, and one before and after it. */
    val states: List<StateGroup> = Atlas.of(emptyList()).mark(germany, find, 1).byState(germany).let { all -> all.drop(all.indexOfFirst { it.progress.found > 0 } - 1).take(3) }
}

@Composable
internal fun rememberHowToSample(vm: AtlasViewModel): HowToSample {
    val context = LocalContext.current
    return remember(vm.countries, vm.countryNames) {
        val shown = listOf("DE", "AT", "CH").mapNotNull { code -> vm.switchableCountries.firstOrNull { it.code == code } }
        HowToSample(shown, vm.countryNames, context.canSpeak())
    }
}

/**
 * The guide "How to use the app": the few things everybody needs, one on each page, in plain words, with a picture in which a finger
 * does it. It comes once after the first introduction and is a page of the settings. What this phone does not offer (speaking) or
 * the user switched off (other countries) is left out. [done] is the button on the last page.
 */
@Composable
internal fun HowTo(vm: AtlasViewModel, @StringRes done: Int, closesOnBack: Boolean, onEnd: () -> Unit) {
    val sample = rememberHowToSample(vm)
    val steps = remember {
        HowToStep.entries.filter {
            when (it) {
                HowToStep.SPEAK -> sample.canSpeak
                HowToStep.COUNTRY -> vm.mainCountries.size > 1
                else -> true
            }
        }
    }
    val pager = rememberPagerState { steps.size }
    LaunchedEffect(pager.currentPage) { CrashLog.mark("guide " + steps[pager.currentPage].name) }
    StepPager(pager, { stringResource(steps[it].title) }, done, closesOnBack, { onEnd() }) { i ->
        HowToPage(sample, steps[i], playing = i == pager.settledPage)
    }
}

/**
 * One step: what to do and below it the picture, in a window that is much wider than high beside it. The picture gets smaller where it
 * would not be seen whole: what the finger taps may be at its lower edge. Where that is not enough (large text) the page scrolls.
 */
@Composable
private fun HowToPage(sample: HowToSample, step: HowToStep, playing: Boolean) =
    BoxWithConstraints(Modifier.fillMaxSize().padding(horizontal = Spacing.medium, vertical = Spacing.small)) {
        val height = maxHeight
        val scaleFor = { room: Dp -> (room / HowToSizes.height).coerceAtMost(1f) }
        if (maxWidth > height * 1.5f) Row(horizontalArrangement = Arrangement.spacedBy(Spacing.medium)) {
            Instruction(step, Modifier.weight(1f).verticalScroll(rememberScrollState()))
            HowToPicture(sample, step, playing, scale = scaleFor(height))
        } else Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(Spacing.medium)) {
            var textHeight by remember { mutableStateOf<Int?>(null) }
            Instruction(step, Modifier.onSizeChanged { textHeight = it.height })
            // Only once the text is measured, so that the picture does not change its size before the eyes.
            textHeight?.let { text ->
                val scale = scaleFor(height - with(LocalDensity.current) { text.toDp() } - Spacing.medium)
                HowToPicture(sample, step, playing, Modifier.align(Alignment.CenterHorizontally), if (scale < HowToSizes.SMALLEST) 1f else scale)
            }
        }
    }

@Composable
private fun Instruction(step: HowToStep, modifier: Modifier) = Column(modifier, verticalArrangement = Arrangement.spacedBy(Spacing.medium)) {
    Text(stringResource(R.string.howto_title), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
    Text(stringResource(step.title), Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineSmall.copy(hyphens = Hyphens.None))
    Text(instruction(step), style = MaterialTheme.typography.bodyLarge)
}

@Composable
private fun instruction(step: HowToStep): String = when (step) {
    HowToStep.TYPE -> stringResource(R.string.howto_type_text, GuideExample.CODE, GuideExample.PLACE)
    HowToStep.SAVE -> stringResource(R.string.howto_save_text)
    HowToStep.SPEAK -> stringResource(R.string.howto_speak_text)
    HowToStep.FIND -> stringResource(R.string.howto_find_text)
    HowToStep.COUNTRY -> stringResource(R.string.howto_country_text)
    HowToStep.COLLECTION -> stringResource(R.string.howto_collection_text, stringResource(R.string.nav_collection))
}

/** The picture in words, with the names a screen reader gives the real buttons. */
@Composable
private fun description(step: HowToStep, sample: HowToSample): String {
    val place = sample.find.title
    return when (step) {
        HowToStep.TYPE -> stringResource(R.string.howto_type_picture, stringResource(R.string.plate_hint), GuideExample.CODE, place)
        HowToStep.SAVE -> stringResource(R.string.howto_save_picture, stringResource(R.string.add), place, stringResource(R.string.recent))
        HowToStep.SPEAK -> stringResource(R.string.howto_speak_picture, stringResource(R.string.speak), GuideExample.PLACE, place, stringResource(R.string.recent))
        HowToStep.FIND -> stringResource(R.string.howto_find_picture, place, stringResource(R.string.remove_seen))
        HowToStep.COUNTRY -> stringResource(R.string.howto_country_picture, sample.austria.name)
        HowToStep.COLLECTION -> stringResource(R.string.howto_collection_picture, stringResource(R.string.nav_collection))
    }
}

/**
 * A small app made of the real building blocks, so that it changes with them, and a finger that taps in it, over and over while
 * [playing]. Without animations it stands still ([HowToStep.still]) with the finger on its target. A screen reader gets one picture
 * with a description; nothing in it can be tapped or focused. [scale] makes everything in it smaller, like a photo of a phone.
 */
@Composable
internal fun HowToPicture(sample: HowToSample, step: HowToStep, playing: Boolean, modifier: Modifier = Modifier, scale: Float = 1f) =
    CompositionLocalProvider(
        LocalDensity provides Density(LocalDensity.current.density * scale, fontScale = 1f), LocalInputModeManager provides OnlyTouch,
    ) { MovingPicture(sample, step, playing, modifier) }

/** Buttons take the focus of a keyboard only while the screen is not used by touch: in the picture it always is, so that Tab and the arrow keys pass it by. */
private object OnlyTouch : InputModeManager {
    override val inputMode = InputMode.Touch
    override fun requestInputMode(inputMode: InputMode) = false
}

@Composable
private fun MovingPicture(sample: HowToSample, step: HowToStep, playing: Boolean, modifier: Modifier) {
    val motion = rememberMotion()
    val scenes = step.scenes
    var scene by remember(step) { mutableIntStateOf(if (motion) 0 else step.still) }
    // 0: the finger is away, 1: it is on its target; the same for the ring around a tap.
    val reach = remember(step) { Animatable(if (motion) 0f else 1f) }
    val tap = remember(step) { Animatable(if (motion) 0f else 1f) }
    if (motion) LaunchedEffect(step, playing) {
        scene = 0; reach.snapTo(0f); tap.snapTo(0f)
        while (playing) {
            delay(Motion.GUIDE_LOOK)
            reach.animateTo(1f, tween(Motion.GUIDE_REACH))
            tap.animateTo(1f, tween(Motion.GUIDE_TAP))
            scene = 1
            tap.animateTo(0f, tween(Motion.GUIDE_TAP))
            // Out of the way, so that what the tap brought can be seen.
            reach.animateTo(0f, tween(Motion.GUIDE_REACH))
            for (next in 2..scenes.lastIndex) { scene = next; delay(Motion.GUIDE_HOLD) }
            delay(Motion.GUIDE_HOLD)
            scene = 0
        }
    }

    var origin by remember { mutableStateOf(Offset.Zero) }
    var target by remember(step) { mutableStateOf(Rect.Zero) }
    /** Put on what the finger taps in the step [of]; [across] says where, from the left (0) to the right edge (1). */
    fun mark(of: HowToStep, across: Float = 0.5f) = if (of != step) Modifier else Modifier.onGloballyPositioned {
        val corner = it.positionInRoot()
        target = Rect(Offset(corner.x + it.size.width * across, corner.y + it.size.height / 2f), it.size.height / 2f)
    }

    val words = description(step, sample)
    val hand = painterResource(R.drawable.ic_hand_pointing_up)
    val scheme = MaterialTheme.colorScheme
    Box(
        modifier.widthIn(max = HowToSizes.width).fillMaxWidth().height(HowToSizes.height).onGloballyPositioned { origin = it.positionInRoot() }
            .clearAndSetSemantics { contentDescription = words; role = Role.Image },
    ) {
        Surface(
            Modifier.fillMaxSize().focusProperties { canFocus = false },
            shape = MaterialTheme.shapes.extraLarge, border = BorderStroke(HowToSizes.border, scheme.outline),
        ) { SmallApp(sample, scenes[scene], ::mark) }
        // Lies on top and takes the touches, so that nothing in the picture reacts; swiping and scrolling go on.
        Canvas(Modifier.matchParentSize().pointerInput(Unit) {}) {
            val away = Offset(size.width * 0.8f, size.height)
            // The ring goes around what is tapped; the fingertip stays a little below the middle, so that it can still be seen.
            drawCircle(scheme.primary, HowToSizes.ring.toPx() * tap.value, target.center - origin, style = Stroke(HowToSizes.outline.toPx()))
            val tip = lerp(away, target.center + Offset(0f, target.height / 4) - origin, reach.value)
            val visible = (reach.value * 4).coerceAtMost(1f)
            // The same hand a little larger behind it is its outline, so that it stands out from everything.
            for ((grow, colour) in listOf(HowToSizes.outline.toPx() to scheme.surface, 0f to scheme.onSurface)) {
                val side = HowToSizes.hand.toPx()
                translate(tip.x - side * TIP.x - grow, tip.y - side * TIP.y - grow) {
                    with(hand) { draw(Size(side + 2 * grow, side + 2 * grow), visible, ColorFilter.tint(colour)) }
                }
            }
        }
    }
}

/** Where the fingertip is in the symbol of the hand, as a share of its size. */
private val TIP = Offset(13f / 24, 2f / 24)

@Composable
private fun SmallApp(sample: HowToSample, scene: Scene, mark: (HowToStep, Float) -> Modifier) = Box(Modifier.fillMaxSize()) {
    val motion = rememberMotion()
    Column {
        Box(Modifier.weight(1f).clipToBounds()) {
            // As high as it likes: what does not fit is cut off at the bar, as on the real page.
            Column(Modifier.wrapContentHeight(Alignment.Top, unbounded = true).padding(top = Spacing.medium), verticalArrangement = Arrangement.spacedBy(Spacing.medium)) {
                LazyRow(contentPadding = PaddingValues(horizontal = Spacing.medium), horizontalArrangement = Arrangement.spacedBy(Spacing.small), userScrollEnabled = false) {
                    items(sample.countries) { c ->
                        CountryChip(c, sample.names, c.code == scene.country, {}, if (c === sample.austria) mark(HowToStep.COUNTRY, 0.5f) else Modifier)
                    }
                }
                AnimatedContent(scene.tab, transitionSpec = slideTransition(motion) { t: Tab -> t.ordinal }, label = "guide") { tab ->
                    Column(Modifier.padding(horizontal = Spacing.medium)) {
                        if (tab == Tab.CAPTURE) Capture(sample, scene, mark)
                        else sample.states.forEach { g -> StateTile(g.state.orEmpty(), g.progress, g.entries.size) {} }
                    }
                }
            }
        }
        TabBar(scene.tab, {}, windowInsets = WindowInsets(0), mark = { if (it == Tab.COLLECTION) mark(HowToStep.COLLECTION, 0.5f) else Modifier })
    }
    Reveal(scene.details, Modifier.align(Alignment.BottomCenter)) { Details(sample.find) }
}

@Composable
private fun Capture(sample: HowToSample, scene: Scene, mark: (HowToStep, Float) -> Modifier) {
    val place = sample.find
    PlateField(
        scene.typed, {}, {}, onSpeak = if (sample.canSpeak) { {} } else null,
        mark = {
            when (it) {
                // Beside what is typed, so that the finger does not hide it.
                FieldPart.FIELD -> mark(HowToStep.TYPE, 0.7f)
                FieldPart.SPEAK -> mark(HowToStep.SPEAK, 0.5f)
                FieldPart.SAVE -> mark(HowToStep.SAVE, 0.5f)
            }
        },
    )
    Reveal(scene.typed.isNotEmpty()) { FindRow(place.code, place.title, false, {}, Modifier.padding(top = Spacing.small)) }
    Reveal(scene.heard) {
        AppCard(Modifier.padding(top = Spacing.medium)) {
            InfoRow(R.drawable.ic_microphone, stringResource(R.string.howto_heard, GuideExample.PLACE), Modifier.padding(horizontal = Spacing.medium))
        }
    }
    Reveal(scene.saved) {
        Column(Modifier.padding(top = Spacing.medium)) {
            Text(stringResource(R.string.recent), style = MaterialTheme.typography.titleMedium)
            FindRow(place.code, place.title, true, {}, mark(HowToStep.FIND, 0.7f))
        }
    }
}

/** The details of a find in short: what it is, and the button that removes it. */
@Composable
private fun Details(region: Region) = Surface(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.surfaceContainerLow) {
    Column(Modifier.padding(Spacing.medium), verticalArrangement = Arrangement.spacedBy(Spacing.small)) {
        CodeBadge(region.code, true, large = true)
        Text(region.title, style = MaterialTheme.typography.headlineSmall)
        InfoRow(R.drawable.ic_check_circle, pluralStringResource(R.plurals.seen_times, 1, 1))
        PillButton(stringResource(R.string.remove_seen), {}, kind = PillKind.Danger, icon = R.drawable.ic_delete_outline)
    }
}
