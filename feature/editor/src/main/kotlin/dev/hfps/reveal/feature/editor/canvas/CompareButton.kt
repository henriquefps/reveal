package dev.hfps.reveal.feature.editor.canvas

import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.isOutOfBounds
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.hfps.reveal.designsystem.icons.PhosphorFill
import dev.hfps.reveal.designsystem.icons.PhosphorRegular
import dev.hfps.reveal.designsystem.theme.RevealTheme
import dev.hfps.reveal.feature.editor.EditorTags
import dev.hfps.reveal.feature.editor.R
import dev.hfps.reveal.pipeline.gl.CompareMode

/** The compare views and their names, in the order ⋯ › Compare lists them. */
internal val CompareOptions: List<Pair<CompareMode, Int>> = listOf(
    CompareMode.Off to R.string.editor_compare_off,
    CompareMode.Split(leftRight = true) to R.string.editor_compare_split_lr,
    CompareMode.Split(leftRight = false) to R.string.editor_compare_split_tb,
    CompareMode.SideBySide to R.string.editor_compare_side,
)

internal fun CompareMode.sameKind(other: CompareMode): Boolean = when (this) {
    is CompareMode.Split -> other is CompareMode.Split && other.leftRight == leftRight
    else -> this == other
}

/** The name of this view ("Side by side"). */
@get:StringRes
internal val CompareMode.label: Int get() = CompareOptions.first { (mode, _) -> mode.sameKind(this) }.second

/**
 * Compare ◐ on the photo's top corner, opposite the histogram: **hold** shows the original while the finger is down, a
 * **tap** turns the last compare view on and off. The views are chosen in ⋯ › Compare. It takes only its own touches.
 * Without [onCompare] (the Crop mode, whose plane has no views) it is only held. Where its word does not fit the room
 * it is given, it is the icon alone.
 */
@Composable
internal fun CompareButton(
    onShowOriginal: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    compare: CompareMode = CompareMode.Off,
    lastCompare: CompareMode = CompareMode.Off,
    onCompare: ((CompareMode) -> Unit)? = null,
) {
    val active = compare != CompareMode.Off
    val description = stringResource(if (onCompare == null) R.string.editor_compare_hold else R.string.editor_compare)
    val state = stringResource(compare.label)
    val toggle = { onCompare?.invoke(if (active) CompareMode.Off else lastCompare) ?: Unit }
    val labelWidth = compareLabelWidth()
    BoxWithConstraints(modifier) {
        val labelled = labelWidth <= maxWidth
        Box(
            modifier = Modifier
                .testTag(EditorTags.COMPARE)
                .clearAndSetSemantics {
                    contentDescription = description
                    role = Role.Button
                    if (onCompare != null) {
                        stateDescription = state
                        onClick {
                            toggle()
                            true
                        }
                    }
                }
                .holdForOriginal(onShowOriginal, onTap = toggle)
                .heightIn(min = 48.dp),
            contentAlignment = Alignment.Center,
        ) { ComparePill(active, labelled) }
    }
}

@Composable
private fun ComparePill(active: Boolean, labelled: Boolean) {
    val colors = RevealTheme.colors
    val tint = if (active) colors.primary else colors.foreground
    Surface(
        shape = RevealTheme.shapes.chip,
        color = colors.card.copy(alpha = BACKGROUND_ALPHA),
        border = BorderStroke(1.dp, colors.hairline),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = PILL_PADDING, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = if (active) PhosphorFill.CircleHalf else PhosphorRegular.CircleHalf,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(PILL_ICON),
            )
            if (labelled) {
                Text(
                    text = stringResource(R.string.editor_compare_short),
                    style = RevealTheme.typography.ui,
                    color = tint,
                    maxLines = 1,
                    modifier = Modifier.padding(start = PILL_GAP),
                )
            }
        }
    }
}

/** The room the button needs to show its word. */
@Composable
private fun compareLabelWidth(): Dp =
    textWidth(stringResource(R.string.editor_compare_short), RevealTheme.typography.ui) +
        PILL_PADDING * 2 + PILL_ICON + PILL_GAP

/** The width of [text] on one line in [style]. */
@Composable
internal fun textWidth(text: String, style: TextStyle): Dp {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    return remember(measurer, density, text, style) {
        with(density) { measurer.measure(text, style, maxLines = 1, softWrap = false).size.width.toDp() }
    }
}

/**
 * Shows the original while the finger is down; lifting it on the button within [TAP_MS] is a tap instead of a look. A
 * cancelled touch (a back swipe, palm rejection: Compose sends it as a consumed up) is never a tap.
 */
@Composable
private fun Modifier.holdForOriginal(onShowOriginal: (Boolean) -> Unit, onTap: () -> Unit): Modifier {
    val show by rememberUpdatedState(onShowOriginal)
    val tap by rememberUpdatedState(onTap)
    return pointerInput(Unit) {
        awaitEachGesture {
            val down = awaitFirstDown()
            down.consume()
            show(true)
            try {
                val tapped = withTimeoutOrNull(TAP_MS) { awaitUp(down.id) }
                if (tapped == null) {
                    awaitUp(down.id)
                } else if (tapped) {
                    tap()
                }
            } finally {
                show(false)
            }
        }
    }
}

/** Waits until pointer [id] is up; true when it was lifted (not cancelled) on the button. */
private suspend fun AwaitPointerEventScope.awaitUp(id: PointerId): Boolean {
    while (true) {
        val changes = awaitPointerEvent().changes
        val change = changes.firstOrNull { it.id == id } ?: return false
        val lifted = change.changedToUp() && !change.isOutOfBounds(size, extendedTouchPadding)
        changes.forEach { it.consume() }
        if (!change.pressed) return lifted
    }
}

/** Longest press that still counts as a tap (longer = a look at the original). */
private const val TAP_MS = 200L
private const val BACKGROUND_ALPHA = 0.85f
private val PILL_PADDING = 12.dp
private val PILL_ICON = 20.dp
private val PILL_GAP = 6.dp
