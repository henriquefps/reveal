package dev.hfps.reveal.feature.editor.canvas

import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.stateDescription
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
 */
@Composable
internal fun CompareButton(
    compare: CompareMode,
    lastCompare: CompareMode,
    onCompare: (CompareMode) -> Unit,
    onShowOriginal: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = RevealTheme.colors
    val active = compare != CompareMode.Off
    val description = stringResource(R.string.editor_compare)
    val state = stringResource(compare.label)
    val toggle = { onCompare(if (active) CompareMode.Off else lastCompare) }
    Box(
        modifier = modifier
            .testTag(EditorTags.COMPARE)
            .clearAndSetSemantics {
                contentDescription = description
                stateDescription = state
                role = Role.Button
                onClick {
                    toggle()
                    true
                }
            }
            .holdForOriginal(onShowOriginal, onTap = toggle)
            .heightIn(min = 48.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = RevealTheme.shapes.chip,
            color = colors.card.copy(alpha = BACKGROUND_ALPHA),
            border = BorderStroke(1.dp, colors.hairline),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = if (active) PhosphorFill.CircleHalf else PhosphorRegular.CircleHalf,
                    contentDescription = null,
                    tint = if (active) colors.primary else colors.foreground,
                    modifier = Modifier.size(20.dp),
                )
                Text(
                    text = stringResource(R.string.editor_compare_short),
                    style = RevealTheme.typography.ui,
                    color = if (active) colors.primary else colors.foreground,
                    maxLines = 1,
                    modifier = Modifier.padding(start = 6.dp),
                )
            }
        }
    }
}

/** Shows the original while the finger is down; lifting it within [TAP_MS] is a tap instead of a look. */
@Composable
internal fun Modifier.holdForOriginal(onShowOriginal: (Boolean) -> Unit, onTap: () -> Unit = {}): Modifier {
    val show by rememberUpdatedState(onShowOriginal)
    val tap by rememberUpdatedState(onTap)
    return pointerInput(Unit) {
        awaitEachGesture {
            awaitFirstDown().consume()
            show(true)
            try {
                val tapped = withTimeoutOrNull(TAP_MS) { awaitRelease() }
                if (tapped == null) awaitRelease() else tap()
            } finally {
                show(false)
            }
        }
    }
}

private suspend fun AwaitPointerEventScope.awaitRelease() {
    do {
        val changes = awaitPointerEvent().changes
        changes.forEach { it.consume() }
    } while (changes.any { it.pressed })
}

/** Longest press that still counts as a tap (longer = a look at the original). */
private const val TAP_MS = 200L
private const val BACKGROUND_ALPHA = 0.85f
