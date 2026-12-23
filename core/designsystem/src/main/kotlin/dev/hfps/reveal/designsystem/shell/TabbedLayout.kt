package dev.hfps.reveal.designsystem.shell

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.hfps.reveal.designsystem.components.HfpsDestination
import dev.hfps.reveal.designsystem.components.HfpsNavigationPill
import dev.hfps.reveal.designsystem.components.HfpsNavigationRail
import dev.hfps.reveal.designsystem.components.LocalBottomCover
import dev.hfps.reveal.designsystem.components.NavigationPillMargin
import dev.hfps.reveal.designsystem.theme.RevealMotion
import dev.hfps.reveal.designsystem.theme.RevealTheme
import kotlin.math.roundToInt

/**
 * Where the main navigation goes: a floating pill on phones in portrait, a rail at the start edge on tablets (600 dp
 * wide or more) and on short screens (500 dp tall or less: a phone in landscape), so the content keeps the height.
 */
fun usesRail(width: Dp, height: Dp): Boolean = width >= 600.dp || height <= 500.dp

/** How far the list scrolls one way before the navigation hides or comes back. */
private val HIDE_SLOP = 16.dp

/**
 * The shell around the main destinations. On a phone in portrait the navigation is a pill floating over [content],
 * which goes behind it to the bottom of the screen and pads its lists with [LocalBottomCover]; it hides while the
 * destination's list scrolls down ([HideNavigationWith]), and is back on another destination. A destination may put its
 * own bar at the bottom ([ScreenBottomBar]): it is docked and takes the pill's place; next to a rail it goes under the
 * content and the rail stays. Messages go above whichever is there ([keepMessagesAbove]).
 */
@Suppress("CyclomaticComplexMethod", "LongMethod")
@Composable
fun TabbedLayout(
    destinations: List<HfpsDestination>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val slot = remember { BottomBarSlot() }
    val density = LocalDensity.current
    val slop = with(density) { HIDE_SLOP.toPx() }
    val hideOnScroll = remember(slot, slop) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                slot.scrolled(available.y, slop)
                return Offset.Zero
            }
        }
    }
    LaunchedEffect(selected, slot.content == null) { slot.showNavigation() }
    // Shown for good at an end: the list may grow there (indexing) and no longer be at it.
    LaunchedEffect(slot) { snapshotFlow { slot.atAnEnd }.collect { if (it) slot.showNavigation() } }
    // Heights in px, with the system inset.
    var pillHeight by remember(density) { mutableIntStateOf(0) }
    var barHeight by remember(density) { mutableIntStateOf(0) }
    BoxWithConstraints(modifier.fillMaxSize().background(RevealTheme.colors.background)) {
        val rail = usesRail(maxWidth, maxHeight)
        // One place in the composition for [content], whatever the navigation shows: switching bar and rail must not
        // recreate the screens.
        Row(Modifier.fillMaxSize()) {
            if (rail) HfpsNavigationRail(destinations, selected, onSelect, Modifier.fillMaxHeight())
            Column(Modifier.weight(1f)) {
                val bar = slot.content
                val pill = !rail && bar == null
                val start = if (rail) Modifier.consumeWindowInsets(sides(WindowInsetsSides.Start)) else Modifier
                // The system's inset is the cover's: consumed here, so that the two change in the same frame as the bar
                // (a list at its end would jump by the inset otherwise).
                val bottom = Modifier.consumeWindowInsets(sides(WindowInsetsSides.Bottom))
                // With the screen's bar in the pill's place a list ends where it did, so at its end nothing jumps.
                val cover = when {
                    pill -> maxOf(pillHeight, barHeight)
                    bar == null -> WindowInsets.safeDrawing.getBottom(density)
                    rail -> 0
                    else -> (pillHeight - barHeight).coerceAtLeast(0)
                }
                Box(Modifier.weight(1f)) {
                    CompositionLocalProvider(
                        LocalBottomBar provides slot,
                        LocalBottomCover provides with(density) { cover.toDp() },
                    ) {
                        Box(
                            Modifier.fillMaxSize().then(start).then(bottom)
                                .then(if (pill) Modifier.nestedScroll(hideOnScroll) else Modifier),
                        ) { content() }
                    }
                    if (pill) {
                        FloatingNavigation(
                            slot,
                            destinations,
                            selected,
                            onSelect,
                            onHeight = { pillHeight = it },
                            Modifier.align(Alignment.BottomCenter),
                        )
                    }
                }
                if (bar != null) Box(start.keepMessagesAbove().onSizeChanged { barHeight = it.height }) { bar() }
            }
        }
    }
}

@Composable
private fun sides(sides: WindowInsetsSides) = WindowInsets.safeDrawing.only(sides)

/** The pill, moved out of the screen by the layout alone: a scroll recomposes nothing. */
@Composable
private fun FloatingNavigation(
    slot: BottomBarSlot,
    destinations: List<HfpsDestination>,
    selected: Int,
    onSelect: (Int) -> Unit,
    onHeight: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val talkBack by touchExploration()
    val shown by remember(slot) { derivedStateOf { slot.navigationShown || talkBack } }
    val hidden = animateFloatAsState(if (shown) 0f else 1f, RevealMotion.standard(), label = "navigation")
    HfpsNavigationPill(
        destinations,
        selected,
        onSelect,
        modifier
            .keepMessagesAbove()
            .slideDown(WindowInsets.safeDrawing) { hidden.value }
            .onSizeChanged { onHeight(it.height) },
    )
}

/**
 * Slides a bar at the bottom of the screen past its edge, [hidden] from 0 (in place) to 1 (gone), and gives its height
 * to what is above it, which stops over the system's bottom [inset].
 */
private fun Modifier.slideDown(inset: WindowInsets, hidden: () -> Float) = layout { measurable, constraints ->
    val bar = measurable.measure(constraints)
    val rest = inset.getBottom(this) + NavigationPillMargin.roundToPx()
    val gone = hidden()
    layout(bar.width, bar.height - ((bar.height - rest) * gone).roundToInt()) {
        bar.place(0, (rest * gone).roundToInt())
    }
}
