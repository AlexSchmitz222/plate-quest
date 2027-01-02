// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.platequest

import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import kotlinx.coroutines.launch

/**
 * Steps one after the other, each on a page of its own: the frame of the introduction and of the guide [HowTo]. Swiping and the
 * buttons both move between them. "Skip" on every page but the last and the button [done] on the last one end it: [onEnd] is told
 * whether it was gone through (true) or skipped. Back goes one step back and, on the first one, ends it too if [closesOnBack].
 */
@Composable
internal fun StepPager(
    pager: PagerState, title: @Composable (Int) -> String, @StringRes done: Int, closesOnBack: Boolean, onEnd: (Boolean) -> Unit,
    page: @Composable (Int) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val current = pager.currentPage
    val last = current == pager.pageCount - 1
    val skip = @Composable { if (!last) PillButton(stringResource(R.string.onboarding_skip), { onEnd(false) }, Modifier) }
    val dots = @Composable { modifier: Modifier ->
        StepDots(
            { current + pager.currentPageOffsetFraction }, pager.pageCount, stringResource(R.string.onboarding_step, current + 1, pager.pageCount, title(current)), modifier,
        )
    }
    val go = { to: Int -> scope.launch { pager.animateScrollToPage(to) }; Unit }
    BackHandler(current > 0 || closesOnBack) { if (current > 0) go(current - 1) else onEnd(false) }
    val low = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.height.toDp() } < LowWindow
    Surface(Modifier.fillMaxSize()) {
        BoxWithConstraints(Modifier.safeDrawingPadding()) {
            // In a low window Skip and the dots move into the row of the buttons, each only if everything there keeps its full width.
            val room = maxWidth - Spacing.medium * 2
            val buttons = buttonsWidth()
            val skipInRow = low && buttons <= room
            val dotsInRow = low && buttons + dotsWidth(pager.pageCount) + Spacing.small * 2 <= room
            Column {
                if (!skipInRow) Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = Spacing.small), verticalAlignment = Alignment.CenterVertically) {
                    Spacer(Modifier.weight(1f))
                    skip()
                }
                HorizontalPager(pager, Modifier.weight(1f).fillMaxWidth(), verticalAlignment = Alignment.Top) { page(it) }
                if (!dotsInRow) dots(Modifier.align(Alignment.CenterHorizontally).padding(top = if (low) Spacing.small else Spacing.medium))
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = Spacing.medium, vertical = if (low) Spacing.small else Spacing.medium),
                    horizontalArrangement = Arrangement.spacedBy(Spacing.small), verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (current > 0) PillButton(stringResource(R.string.back), { go(current - 1) }, Modifier)
                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { if (dotsInRow) dots(Modifier) }
                    if (skipInRow) skip()
                    PillButton(
                        stringResource(if (last) done else R.string.onboarding_next), { if (last) onEnd(true) else go(current + 1) }, Modifier, PillKind.Primary,
                    )
                }
            }
        }
    }
}

/** How wide Back, Skip and Next are beside each other at the user's text size: the most buttons a step has, so that no step differs from the next. */
@Composable
private fun buttonsWidth(): Dp {
    val measurer = rememberTextMeasurer()
    val style = MaterialTheme.typography.labelLarge
    val labels = listOf(R.string.back, R.string.onboarding_skip, R.string.onboarding_next).map { stringResource(it) }
    val padding = ButtonDefaults.ContentPadding.run { calculateLeftPadding(LayoutDirection.Ltr) + calculateRightPadding(LayoutDirection.Ltr) }
    val texts = with(LocalDensity.current) { labels.sumOf { measurer.measure(it, style).size.width }.toDp() }
    return texts + (padding + Spacing.small) * labels.size
}

private fun dotsWidth(count: Int): Dp = StepDotSizes.now + (StepDotSizes.dot + Spacing.small) * (count - 1)

/** Where in the steps we are: dots for the eye, "Step 2 of 7: ..." for screen readers, read out on each change. */
@Composable
private fun StepDots(position: () -> Float, count: Int, label: String, modifier: Modifier) {
    Row(
        modifier.clearAndSetSemantics { contentDescription = label; liveRegion = LiveRegionMode.Polite },
        horizontalArrangement = Arrangement.spacedBy(Spacing.small),
    ) {
        repeat(count) { i ->
            // The dot grows and shrinks with the swipe itself (position is the page plus how far it is dragged), not on its own timer.
            val near = (1f - kotlin.math.abs(i - position())).coerceIn(0f, 1f)
            Box(
                Modifier.height(StepDotSizes.dot).width(lerp(StepDotSizes.dot, StepDotSizes.now, near))
                    .background(androidx.compose.ui.graphics.lerp(MaterialTheme.colorScheme.outlineVariant, MaterialTheme.colorScheme.primary, near), CircleShape),
            )
        }
    }
}
