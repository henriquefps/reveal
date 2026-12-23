@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package dev.hfps.reveal.feature.editor.layout

import androidx.annotation.StringRes
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import dev.hfps.reveal.designsystem.components.HfpsChoiceRow
import dev.hfps.reveal.designsystem.components.HfpsGroup
import dev.hfps.reveal.designsystem.components.HfpsListRow
import dev.hfps.reveal.designsystem.components.HfpsSwitchRow
import dev.hfps.reveal.designsystem.components.RowMark
import dev.hfps.reveal.designsystem.icons.PhosphorRegular
import dev.hfps.reveal.feature.editor.EditorActions
import dev.hfps.reveal.feature.editor.EditorTags
import dev.hfps.reveal.feature.editor.EditorUiState
import dev.hfps.reveal.feature.editor.R
import dev.hfps.reveal.feature.editor.canvas.CompareOptions
import dev.hfps.reveal.feature.editor.canvas.label
import dev.hfps.reveal.feature.editor.canvas.sameKind
import dev.hfps.reveal.feature.editor.panels.SaveSnapshotSheet
import dev.hfps.reveal.feature.editor.sheets.EditorSheet
import dev.hfps.reveal.feature.editor.tools.EditorTool
import dev.hfps.reveal.feature.editor.tools.EditorTools
import dev.hfps.reveal.pipeline.gl.CompareMode

/** What ⋯ shows: its groups, or what one of its rows opens. */
private enum class MorePage { MENU, COMPARE, SNAPSHOT }

/**
 * The editor's ⋯ as one sheet (a centred dialog on tablets): history, versions, edits and view. An action with nothing
 * to act on is not listed. The view's switches apply at once and leave the sheet open.
 */
@Suppress("LongParameterList")
@Composable
internal fun MoreSheet(
    state: EditorUiState,
    actions: EditorActions,
    onHistory: () -> Unit,
    filmstrip: Boolean?,
    onTool: (EditorTool) -> Unit,
    onDismiss: () -> Unit,
) {
    var page by remember { mutableStateOf(MorePage.MENU) }
    when (page) {
        MorePage.MENU -> EditorSheet(
            onDismissRequest = onDismiss,
            title = listOfNotNull(state.fileName, state.versions.copyName).joinToString(" · "),
        ) {
            fun then(action: () -> Unit): () -> Unit = {
                onDismiss()
                action()
            }
            HfpsGroup {
                MenuRow(
                    R.string.editor_menu_history,
                    PhosphorRegular.ClockCounterClockwise,
                    EditorTags.MENU_HISTORY,
                    then(onHistory),
                )
            }
            if (state.ready && state.versions.library) {
                HfpsGroup(title = stringResource(R.string.editor_menu_versions)) {
                    MenuRow(R.string.editor_menu_save_snapshot, PhosphorRegular.Camera, EditorTags.MENU_SAVE_SNAPSHOT) {
                        page = MorePage.SNAPSHOT
                    }
                    MenuRow(
                        R.string.editor_menu_create_copy,
                        PhosphorRegular.CopySimple,
                        EditorTags.MENU_CREATE_COPY,
                        then(actions.onCreateCopy),
                    )
                }
            }
            if (state.ready) Edits(state, actions, ::then)
            HfpsGroup(title = stringResource(R.string.editor_menu_view)) {
                View(state, actions, filmstrip) { page = MorePage.COMPARE }
            }
            EditorTools.maskLab?.takeIf { state.ready }?.let { lab ->
                HfpsGroup { MenuRow(lab.label, lab.icon, EditorTags.MENU_MASK_LAB, then { onTool(lab) }) }
            }
        }

        MorePage.COMPARE -> EditorSheet(onDismiss, title = stringResource(R.string.editor_compare_short)) {
            HfpsGroup(cardModifier = Modifier.selectableGroup()) {
                CompareOptions.forEachIndexed { index, (mode, label) ->
                    HfpsChoiceRow(
                        label = stringResource(label),
                        selected = state.view.compare.sameKind(mode),
                        onSelect = {
                            onDismiss()
                            actions.onCompare(mode)
                        },
                        modifier = Modifier.testTag(EditorTags.compareOption(index)),
                    )
                }
            }
        }

        MorePage.SNAPSHOT -> SaveSnapshotSheet(state.versions.snapshots.size, actions.onSaveSnapshot, onDismiss)
    }
}

@Composable
private fun Edits(state: EditorUiState, actions: EditorActions, then: (() -> Unit) -> () -> Unit) {
    val edit = state.edit
    HfpsGroup(title = stringResource(R.string.editor_menu_edits)) {
        MenuRow(R.string.editor_menu_copy, PhosphorRegular.Copy, EditorTags.MENU_COPY, then(actions.onCopy))
        if (edit.canPaste) {
            MenuRow(
                R.string.editor_menu_paste,
                PhosphorRegular.ClipboardText,
                EditorTags.MENU_PASTE,
                then(actions.onPaste),
            )
        }
        if (edit.hasPrevious) {
            MenuRow(
                R.string.editor_menu_previous,
                PhosphorRegular.ArrowBendUpLeft,
                EditorTags.MENU_PREVIOUS,
                then(actions.onPrevious),
            )
        }
        if (!edit.committed.isDefault()) {
            MenuRow(
                R.string.editor_menu_reset_all,
                PhosphorRegular.ArrowCounterClockwise,
                EditorTags.MENU_RESET_ALL,
                then(actions.onResetAll),
            )
        }
        MenuRow(
            R.string.editor_menu_reset_as_opened,
            PhosphorRegular.ArrowCounterClockwise,
            EditorTags.MENU_RESET_AS_OPENED,
            then(actions.onResetAsOpened),
        )
    }
}

/** The view's rows, inside its group. Comparing has no views while cropping (the crop's plane is shown). */
@Composable
private fun View(state: EditorUiState, actions: EditorActions, filmstrip: Boolean?, onCompare: () -> Unit) {
    val view = state.view
    if (state.ready && !view.cropping) {
        HfpsListRow(
            title = stringResource(R.string.editor_compare_short),
            subtitle = stringResource(view.compare.label).takeIf { view.compare != CompareMode.Off },
            mark = RowMark.Screen,
            onClick = onCompare,
            modifier = Modifier.testTag(EditorTags.MENU_COMPARE),
        )
    }
    MenuSwitch(R.string.editor_menu_histogram, view.histogram, EditorTags.MENU_HISTOGRAM, actions.onHistogram)
    MenuSwitch(R.string.editor_menu_shadow_clipping, view.clipping.shadows, EditorTags.MENU_SHADOWS) {
        actions.onClipping(view.clipping.copy(shadows = it))
    }
    MenuSwitch(R.string.editor_menu_highlight_clipping, view.clipping.highlights, EditorTags.MENU_HIGHLIGHTS) {
        actions.onClipping(view.clipping.copy(highlights = it))
    }
    if (filmstrip != null) {
        MenuSwitch(R.string.editor_menu_filmstrip, filmstrip, EditorTags.FILMSTRIP_TOGGLE, actions.onFilmstrip)
    }
}

@Composable
private fun MenuRow(@StringRes title: Int, icon: ImageVector, tag: String, onClick: () -> Unit) =
    HfpsListRow(stringResource(title), Modifier.testTag(tag), icon = icon, onClick = onClick)

@Composable
private fun MenuSwitch(@StringRes title: Int, checked: Boolean, tag: String, onChange: (Boolean) -> Unit) =
    HfpsSwitchRow(stringResource(title), checked, onChange, Modifier.testTag(tag))
