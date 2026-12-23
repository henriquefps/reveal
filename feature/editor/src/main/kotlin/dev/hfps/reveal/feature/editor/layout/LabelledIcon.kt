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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import dev.hfps.reveal.designsystem.theme.RevealTheme

/**
 * An icon over its one-line label (12sp), at least 64dp: a tool of the strip, an action of the Crop and Heal modes.
 * [mirrored] draws the icon the other way round (Phosphor has "turn left" only).
 */
@Composable
internal fun LabelledIcon(
    icon: ImageVector,
    label: String,
    modifier: Modifier = Modifier,
    tint: Color = RevealTheme.colors.foreground,
    labelColor: Color = RevealTheme.colors.mutedForeground,
    mirrored: Boolean = false,
) {
    Column(
        modifier = modifier
            .defaultMinSize(minWidth = ITEM_MIN, minHeight = ITEM_MIN)
            .padding(horizontal = 6.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(24.dp).scale(scaleX = if (mirrored) -1f else 1f, scaleY = 1f),
        )
        Text(
            text = label,
            style = RevealTheme.typography.eyebrow.copy(letterSpacing = RevealTheme.typography.ui.letterSpacing),
            color = labelColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 4.dp).clearAndSetSemantics {},
        )
    }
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

/**
 * A row (or, [vertical], a column) of labelled items that scrolls and shows it: when they do not all fit, the items get
 * the extra room that leaves the last visible one cut in half ([peekSizes]), whatever the language and the font size.
 */
@Composable
internal fun PeekStrip(modifier: Modifier = Modifier, vertical: Boolean = false, content: @Composable () -> Unit) {
    BoxWithConstraints(modifier) {
        val viewport = if (vertical) constraints.maxHeight else constraints.maxWidth
        val scroll = rememberScrollState()
        Layout(
            content = content,
            modifier = if (vertical) Modifier.verticalScroll(scroll) else Modifier.horizontalScroll(scroll),
        ) { measurables, _ ->
            val edge = EDGE.roundToPx()
            val any = Constraints.Infinity
            // The size across the strip is the largest item's; along it, each item's own plus its share of the room.
            val across = measurables.maxOfOrNull {
                if (vertical) it.maxIntrinsicWidth(any) else it.maxIntrinsicHeight(any)
            } ?: 0
            val natural = measurables.map { if (vertical) it.maxIntrinsicHeight(across) else it.maxIntrinsicWidth(any) }
            val sizes = peekSizes(natural, viewport - edge)
            val placeables = measurables.mapIndexed { i, item ->
                item.measure(if (vertical) Constraints.fixed(across, sizes[i]) else Constraints.fixed(sizes[i], across))
            }
            val along = sizes.sum() + 2 * edge
            layout(if (vertical) across else along, if (vertical) along else across) {
                var at = edge
                placeables.forEachIndexed { i, item ->
                    if (vertical) item.placeRelative(0, at) else item.placeRelative(at, 0)
                    at += sizes[i]
                }
            }
        }
    }
}

/**
 * The sizes along a strip [viewport] long of items whose own sizes are [natural]: theirs when all fit, else each a
 * little larger so that the viewport ends in the middle of an item.
 */
private fun peekSizes(natural: List<Int>, viewport: Int): List<Int> {
    var whole = 0
    var used = 0
    while (whole < natural.lastIndex && used + natural[whole] + natural[whole + 1] / 2 <= viewport) {
        used += natural[whole++]
    }
    // All fit, or (a huge font) not even one and a half.
    if (natural.sum() <= viewport || whole == 0) return natural
    val extra = ((viewport - used - natural[whole] / 2f) / (whole + HALF)).toInt()
    return natural.map { it + extra }
}

private const val HALF = 0.5f
private val EDGE = 4.dp
private val ITEM_MIN = 64.dp
