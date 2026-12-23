package dev.hfps.reveal.feature.editor.layout

import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import dev.hfps.reveal.designsystem.theme.RevealTheme
import dev.hfps.reveal.feature.editor.EditorTags
import dev.hfps.reveal.feature.editor.R
import dev.hfps.reveal.feature.editor.tools.EditorTool
import dev.hfps.reveal.feature.editor.tools.ToolId

/**
 * The tool strip (portrait, horizontal scroll) or rail (landscape/tablet, vertical scroll): icon + label per tool,
 * the active one in the primary colour with its filled icon and scrolled into view; the last visible one is cut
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
    LabelledIcon(
        icon = if (active) tool.activeIcon else tool.icon,
        label = label,
        modifier = Modifier
            .scrolledIntoView(active, vertical)
            .alpha(if (tool.available) 1f else UNAVAILABLE_ALPHA)
            .selectable(selected = active, enabled = tool.available, role = Role.Tab) { onSelect(tool) }
            .semantics { contentDescription = description }
            .testTag(EditorTags.tool(tool.id)),
        tint = if (active) colors.primary else colors.foreground,
        labelColor = if (active) colors.primary else colors.mutedForeground,
    )
}

private const val UNAVAILABLE_ALPHA = 0.4f
