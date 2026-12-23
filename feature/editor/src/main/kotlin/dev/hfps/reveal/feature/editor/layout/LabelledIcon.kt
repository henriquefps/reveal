package dev.hfps.reveal.feature.editor.layout

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import dev.hfps.reveal.designsystem.theme.RevealTheme

/**
 * An icon over its label ([LabelText]), at least [minHeight] tall: a tool of the strip, an action of the Crop and Heal
 * modes. [mirrored] draws the icon the other way round (Phosphor has "turn left" only).
 */
@Composable
internal fun LabelledIcon(
    icon: ImageVector,
    label: String,
    modifier: Modifier = Modifier,
    tint: Color = RevealTheme.colors.foreground,
    labelColor: Color = RevealTheme.colors.mutedForeground,
    mirrored: Boolean = false,
    minHeight: Dp = ITEM_MIN,
) {
    Column(
        modifier = modifier
            .defaultMinSize(minWidth = ITEM_MIN, minHeight = minHeight)
            .padding(horizontal = 6.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(24.dp).scale(scaleX = if (mirrored) -1f else 1f, scaleY = 1f),
        )
        LabelText(label, labelColor, Modifier.padding(top = 4.dp).clearAndSetSemantics {})
    }
}

/**
 * A 12sp label under an icon or a thumbnail: one line up to [lineMax] wide, else two; as wide as its longest word when
 * that is wider, so a large font never cuts a word.
 */
@Composable
internal fun LabelText(text: String, color: Color, modifier: Modifier = Modifier, lineMax: Dp = LINE_MAX) {
    Text(
        text = text,
        style = RevealTheme.typography.eyebrow.copy(letterSpacing = RevealTheme.typography.ui.letterSpacing),
        color = color,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        textAlign = TextAlign.Center,
        modifier = modifier.layout { measurable, constraints ->
            val line = measurable.maxIntrinsicWidth(Constraints.Infinity)
            val word = measurable.minIntrinsicWidth(Constraints.Infinity)
            val width = maxOf(word, minOf(line, lineMax.roundToPx())).coerceAtMost(constraints.maxWidth)
            val placeable = measurable.measure(Constraints(maxWidth = width))
            layout(width, placeable.height) { placeable.placeRelative((width - placeable.width) / 2, 0) }
        },
    )
}

/**
 * An action as a [LabelledIcon]. TalkBack reads [description] (the whole sentence). [checked] makes it an on/off
 * control, in the accent colour while on.
 */
@Suppress("LongParameterList")
@Composable
internal fun LabelledAction(
    icon: ImageVector,
    label: String,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    checked: Boolean? = null,
    mirrored: Boolean = false,
) {
    val colors = RevealTheme.colors
    val target = if (checked == null) {
        Modifier.clickable(role = Role.Button, onClick = onClick)
    } else {
        Modifier.toggleable(value = checked, role = Role.Switch) { onClick() }
    }
    LabelledIcon(
        icon = icon,
        label = label,
        modifier = modifier.then(target).semantics { contentDescription = description },
        tint = if (checked == true) colors.primary else colors.foreground,
        labelColor = if (checked == true) colors.primary else colors.mutedForeground,
        mirrored = mirrored,
        minHeight = ACTION_MIN,
    )
}

/** A mode's [LabelledAction]s: one [PeekStrip] on a phone in portrait, lines in the side column ([wrap]). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ActionStrip(wrap: Boolean, content: @Composable () -> Unit) {
    if (wrap) {
        FlowRow(Modifier.fillMaxWidth().padding(horizontal = 8.dp)) { content() }
    } else {
        PeekStrip(Modifier.fillMaxWidth(), content = content)
    }
}

/** Chips in one row that shows it scrolls ([PeekStrip]), or in lines ([wrap]). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ChipStrip(wrap: Boolean, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    if (wrap) {
        FlowRow(
            modifier.fillMaxWidth().padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(CHIP_GAP),
        ) { content() }
    } else {
        PeekStrip(modifier.fillMaxWidth().padding(start = 4.dp), chips = true, content = content)
    }
}

/**
 * A row (or, [vertical], a column) of labelled items that scrolls and shows it: when they do not all fit, the items get
 * the little extra room that makes the viewport end inside one ([peekSizes]), whatever the language and the font size.
 * [chips] keep their own size, centred in that room with a gap between them; the other items fill it.
 */
@Suppress("CyclomaticComplexMethod")
@Composable
internal fun PeekStrip(
    modifier: Modifier = Modifier,
    vertical: Boolean = false,
    chips: Boolean = false,
    content: @Composable () -> Unit,
) {
    BoxWithConstraints(modifier) {
        val viewport = if (vertical) constraints.maxHeight else constraints.maxWidth
        val scroll = rememberScrollState()
        Layout(
            content = content,
            modifier = if (vertical) Modifier.verticalScroll(scroll) else Modifier.horizontalScroll(scroll),
        ) { measurables, _ ->
            val edge = EDGE.roundToPx()
            val gap = if (chips) CHIP_GAP.roundToPx() else 0
            val any = Constraints.Infinity
            // The size across the strip is the largest item's; along it, each item's own plus its share of the room.
            val across = measurables.maxOfOrNull {
                if (vertical) it.maxIntrinsicWidth(any) else it.maxIntrinsicHeight(any)
            } ?: 0
            val natural = measurables.map {
                if (vertical) it.maxIntrinsicHeight(across) else it.maxIntrinsicWidth(any) + gap
            }
            val sizes = peekSizes(natural, viewport - edge)
            val placeables = measurables.mapIndexed { i, item ->
                item.measure(
                    when {
                        chips -> Constraints()
                        vertical -> Constraints.fixed(across, sizes[i])
                        else -> Constraints.fixed(sizes[i], across)
                    },
                )
            }
            val height = if (chips) placeables.maxOfOrNull { it.height } ?: 0 else across
            val along = sizes.sum() + 2 * edge
            layout(if (vertical) across else along, if (vertical) along else height) {
                var at = edge
                placeables.forEachIndexed { i, item ->
                    if (vertical) {
                        item.placeRelative(0, at)
                    } else {
                        item.placeRelative(at + (sizes[i] - item.width) / 2, (height - item.height) / 2)
                    }
                    at += sizes[i]
                }
            }
        }
    }
}

/** Scrolls the [active] item of a [PeekStrip] into view, with part of its neighbours to show there is more there. */
@Composable
internal fun Modifier.scrolledIntoView(active: Boolean, vertical: Boolean = false): Modifier {
    val bring = remember { BringIntoViewRequester() }
    val size = remember { arrayOf(IntSize.Zero) }
    val peek = with(LocalDensity.current) { NEIGHBOUR.toPx() }
    LaunchedEffect(active) {
        if (!active) return@LaunchedEffect
        withFrameNanos {} // after the first layout
        val (w, h) = size[0]
        bring.bringIntoView(
            if (vertical) Rect(0f, -peek, w.toFloat(), h + peek) else Rect(-peek, 0f, w + peek, h.toFloat()),
        )
    }
    return bringIntoViewRequester(bring).onSizeChanged { size[0] = it }
}

/**
 * The sizes along a strip [viewport] long of items whose own sizes are [natural]: theirs when all fit, else each larger
 * by the least that makes the viewport end well inside an item ([CUT]), not at its edge.
 */
private fun peekSizes(natural: List<Int>, viewport: Int): List<Int> {
    if (natural.sum() <= viewport) return natural
    val extra = (0..viewport).firstOrNull { extra ->
        var start = 0
        val last = natural.first { size ->
            start += size + extra
            start > viewport
        } + extra
        (viewport - (start - last)) / last.toFloat() in CUT
    } ?: 0
    return natural.map { it + extra }
}

/** How much of the last visible item shows. */
private val CUT = 0.3f..0.7f
private val EDGE = 4.dp
private val ITEM_MIN = 64.dp
private val ACTION_MIN = 56.dp
private val LINE_MAX = 112.dp
private val CHIP_GAP = 4.dp
private val NEIGHBOUR = 32.dp
