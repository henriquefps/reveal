package dev.hfps.reveal.feature.editor.layout

import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import dev.hfps.reveal.designsystem.theme.RevealTheme
import dev.hfps.reveal.feature.editor.EditorTags
import dev.hfps.reveal.feature.editor.R
import dev.hfps.reveal.feature.editor.tools.EditorTool
import dev.hfps.reveal.feature.editor.tools.ToolId

/**
 * The tool strip (portrait, horizontal scroll) or rail (landscape/tablet, vertical scroll): icon + label per tool,
 * the active one in the primary colour with its filled icon and scrolled into view; the last visible one is cut in half
 * while more follow ([PeekStrip]). Tools that are not available yet are dimmed and say so to TalkBack.
 */
@Composable
fun ToolStrip(
    tools: List<EditorTool>,
    active: ToolId?,
    onSelect: (EditorTool) -> Unit,
    vertical: Boolean,
    modifier: Modifier = Modifier,
) {
    val description = stringResource(R.string.editor_tools)
    PeekStrip(
        modifier = modifier
            .testTag(EditorTags.TOOL_STRIP)
            .semantics { contentDescription = description }
            .selectableGroup(),
        vertical = vertical,
    ) {
        tools.forEach { ToolItem(it, it.id == active, vertical, onSelect) }
    }
}

@Composable
private fun ToolItem(tool: EditorTool, active: Boolean, vertical: Boolean, onSelect: (EditorTool) -> Unit) {
    val colors = RevealTheme.colors
    val label = stringResource(tool.label)
    val description = if (tool.available) label else stringResource(R.string.editor_tool_unavailable, label)
    val bring = remember { BringIntoViewRequester() }
    val size = remember { arrayOf(IntSize.Zero) }
    val peek = with(LocalDensity.current) { NEIGHBOUR.toPx() }
    LaunchedEffect(active) {
        if (!active) return@LaunchedEffect
        withFrameNanos {} // after the first layout
        // With part of its neighbours, so that the strip still shows there is more on that side.
        val (w, h) = size[0]
        bring.bringIntoView(
            if (vertical) Rect(0f, -peek, w.toFloat(), h + peek) else Rect(-peek, 0f, w + peek, h.toFloat()),
        )
    }
    LabelledIcon(
        icon = if (active) tool.activeIcon else tool.icon,
        label = label,
        modifier = Modifier
            .bringIntoViewRequester(bring)
            .onSizeChanged { size[0] = it }
            // The rail keeps its width at large fonts: the photo is beside it.
            .then(if (vertical) Modifier.widthIn(max = RAIL_MAX) else Modifier)
            .alpha(if (tool.available) 1f else UNAVAILABLE_ALPHA)
            .selectable(selected = active, enabled = tool.available, role = Role.Tab) { onSelect(tool) }
            .semantics { contentDescription = description }
            .testTag(EditorTags.tool(tool.id)),
        tint = if (active) colors.primary else colors.foreground,
        labelColor = if (active) colors.primary else colors.mutedForeground,
    )
}

private const val UNAVAILABLE_ALPHA = 0.4f
private val RAIL_MAX = 96.dp
private val NEIGHBOUR = 32.dp
