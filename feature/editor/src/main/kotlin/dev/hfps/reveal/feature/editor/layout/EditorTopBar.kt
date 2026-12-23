package dev.hfps.reveal.feature.editor.layout

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import dev.hfps.reveal.designsystem.components.PrimaryButton
import dev.hfps.reveal.designsystem.components.RevealIconButton
import dev.hfps.reveal.designsystem.components.RevealTopBar
import dev.hfps.reveal.designsystem.icons.PhosphorRegular
import dev.hfps.reveal.designsystem.theme.RevealTheme
import dev.hfps.reveal.feature.editor.EditorActions
import dev.hfps.reveal.feature.editor.EditorTags
import dev.hfps.reveal.feature.editor.EditorUiState
import dev.hfps.reveal.feature.editor.R
import dev.hfps.reveal.feature.editor.tools.EditorTool

/**
 * The editor's top bar (56dp): back, the file name (13sp mono) with a virtual copy's name under it, undo, redo, more ⋯
 * and the labelled Export. The controls keep their size; the name gives way: first its extension goes, a long stem is
 * shortened in its middle, and where not even eight characters fit (a large font) the name takes a line of its own
 * under the bar ([nameBelow]) or, in the landscape phone, is only the title of the ⋯ sheet. [filmstrip] (tablet,
 * opened from the library): `true` = it is shown, `null` = there is none. The state changes every frame of a slider
 * drag: [Bar] gets only what it shows, so a drag does not recompose it.
 */
@Composable
fun EditorTopBar(
    state: EditorUiState,
    actions: EditorActions,
    modifier: Modifier = Modifier,
    nameBelow: Boolean = true,
    onHistory: () -> Unit = {},
    filmstrip: Boolean? = null,
    onTool: (EditorTool) -> Unit = {},
) {
    val current by rememberUpdatedState(state)
    val history = state.edit.history
    Bar(
        fileName = state.fileName,
        copyName = state.versions.copyName,
        ready = state.ready,
        canUndo = history.canUndo,
        canRedo = history.canRedo,
        actions = actions,
        nameBelow = nameBelow,
        modifier = modifier,
        more = { onDismiss -> MoreSheet(current, actions, onHistory, filmstrip, onTool, onDismiss) },
    )
}

@Suppress("LongParameterList", "LongMethod")
@Composable
private fun Bar(
    fileName: String,
    copyName: String?,
    ready: Boolean,
    canUndo: Boolean,
    canRedo: Boolean,
    actions: EditorActions,
    nameBelow: Boolean,
    modifier: Modifier = Modifier,
    more: @Composable (onDismiss: () -> Unit) -> Unit,
) {
    val style = RevealTheme.typography.mono
    val export = stringResource(R.string.editor_export)
    val room = nameRoom(export)
    BoxWithConstraints(modifier.testTag(EditorTags.TOP_BAR)) {
        val name = room(fileName, constraints.maxWidth)
        Column {
            RevealTopBar(
                title = name.orEmpty(),
                onBack = actions.onBack,
                backContentDescription = stringResource(R.string.editor_back),
                titleStyle = style,
                titleIsFileName = true,
                subtitle = copyName.takeIf { name != null },
            ) {
                RevealIconButton(
                    icon = PhosphorRegular.ArrowUUpLeft,
                    contentDescription = stringResource(R.string.editor_undo),
                    onClick = actions.onUndo,
                    enabled = ready && canUndo,
                    modifier = Modifier.testTag(EditorTags.UNDO),
                )
                RevealIconButton(
                    icon = PhosphorRegular.ArrowUUpRight,
                    contentDescription = stringResource(R.string.editor_redo),
                    onClick = actions.onRedo,
                    enabled = ready && canRedo,
                    modifier = Modifier.testTag(EditorTags.REDO),
                )
                MoreButton(more)
                PrimaryButton(
                    text = export,
                    onClick = actions.onExport,
                    enabled = ready,
                    contentPadding = PaddingValues(horizontal = EXPORT_PADDING, vertical = 8.dp),
                    modifier = Modifier.testTag(EditorTags.EXPORT),
                )
            }
            if (name == null && nameBelow) {
                Text(
                    text = listOfNotNull(fileName, copyName).joinToString(" · "),
                    style = style,
                    color = RevealTheme.colors.foreground,
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 4.dp).semantics { heading() },
                )
            }
        }
    }
}

/**
 * How much of a file name fits a bar of a given width (px) next to the controls and an Export button reading [export]:
 * all of it, its stem (which the bar shortens in the middle), or nothing worth showing (`null`).
 */
@Composable
private fun nameRoom(export: String): (String, Int) -> String? {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val mono = RevealTheme.typography.mono
    val button = RevealTheme.typography.uiMedium
    return remember(measurer, density, mono, button, export) {
        val controls = with(density) { CONTROLS.roundToPx() } + measurer.measure(export, button).size.width
        fun fits(text: String, width: Int) =
            measurer.measure(text, mono, maxLines = 1, softWrap = false).size.width <= width - controls
        { name, width ->
            val stem = name.substringBeforeLast('.')
            when {
                fits(name, width) -> name
                fits(stem.take(MIN_NAME), width) -> stem
                else -> null
            }
        }
    }
}

/** ⋯: the button and the sheets it opens. */
@Composable
private fun MoreButton(sheet: @Composable (onDismiss: () -> Unit) -> Unit) {
    var open by remember { mutableStateOf(false) }
    RevealIconButton(
        icon = PhosphorRegular.DotsThree,
        contentDescription = stringResource(R.string.editor_more),
        onClick = { open = true },
        modifier = Modifier.testTag(EditorTags.MORE),
    )
    if (open) sheet { open = false }
}

private const val MIN_NAME = 8
private val EXPORT_PADDING = 12.dp

/** The bar's 4dp edges, four 48dp icon buttons, the name's 4dp sides and Export's padding. */
private val CONTROLS = 8.dp + 48.dp * 4 + 8.dp + EXPORT_PADDING * 2
