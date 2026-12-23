package dev.hfps.reveal.feature.library

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.hfps.reveal.data.model.PickFlag
import dev.hfps.reveal.designsystem.components.HfpsAction
import dev.hfps.reveal.designsystem.components.HfpsActionBar
import dev.hfps.reveal.designsystem.components.HfpsBottomSheet
import dev.hfps.reveal.designsystem.components.HfpsGroup
import dev.hfps.reveal.designsystem.components.HfpsListRow
import dev.hfps.reveal.designsystem.components.RevealIconButton
import dev.hfps.reveal.designsystem.components.RowTone
import dev.hfps.reveal.designsystem.icons.PhosphorRegular

/*
 * What can be done with the selected cells (ADR 0028 A): the action bar, its Rate sheet and the sheet of "More". An
 * action with nothing to act on is not listed.
 */

private const val MAX_STARS = 5

/** Whether the bar copies: nothing copied yet (then pasting has the place). */
private val LibraryUiState.barCopies: Boolean get() = clipboard == null

@Composable
internal fun SelectionActionBar(
    state: LibraryUiState,
    actions: LibraryActions,
    onRate: () -> Unit,
    onMore: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val edits = if (state.barCopies) {
        HfpsAction(
            stringResource(R.string.library_action_copy_short),
            PhosphorRegular.Copy,
            LibraryTags.COPY_EDITS,
            // From one photo: with more it is muted in its place.
            disabledHint = stringResource(R.string.library_action_copy_one).takeIf { state.selected.size != 1 },
            onClick = actions.onCopyEdits,
        )
    } else {
        HfpsAction(
            stringResource(R.string.library_action_paste_short),
            PhosphorRegular.ClipboardText,
            LibraryTags.PASTE_EDITS,
            onClick = actions.onPasteEdits,
        )
    }
    HfpsActionBar(
        listOf(
            HfpsAction(
                stringResource(R.string.library_action_export),
                PhosphorRegular.Export,
                LibraryTags.EXPORT,
                onClick = actions.onExport,
            ),
            HfpsAction(
                stringResource(R.string.library_action_preset),
                PhosphorRegular.SquaresFour,
                LibraryTags.APPLY_PRESET,
                onClick = actions.onApplyPreset,
            ),
            HfpsAction(
                stringResource(R.string.library_action_rate),
                PhosphorRegular.Star,
                LibraryTags.RATE,
                onClick = onRate,
            ),
            edits,
        ),
        onMore = onMore,
        modifier = modifier,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun RateSheet(count: Int, actions: LibraryActions, onDismiss: () -> Unit) {
    HfpsBottomSheet(
        onDismiss,
        title = stringResource(R.string.library_action_rate),
        subtitle = pluralStringResource(R.plurals.library_selected, count, count),
    ) {
        RateChoices(actions, onDismiss, Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()))
    }
}

/** Stars, pick and reject, and clearing either; a tap applies and closes, the selection stays. */
@Composable
fun RateChoices(actions: LibraryActions, onDone: () -> Unit, modifier: Modifier = Modifier) {
    fun rate(stars: Int) {
        onDone()
        actions.onRate(stars)
    }

    fun flag(flag: PickFlag) {
        onDone()
        actions.onFlag(flag)
    }
    Column(modifier.testTag(LibraryTags.RATE_SHEET)) {
        HfpsGroup {
            Row(
                Modifier.fillMaxWidth().padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                for (stars in 1..MAX_STARS) {
                    RevealIconButton(
                        PhosphorRegular.Star,
                        pluralStringResource(R.plurals.library_stars, stars, stars),
                        { rate(stars) },
                        Modifier.testTag(LibraryTags.rate(stars)),
                    )
                }
            }
            ActionRow(R.string.library_action_pick, PhosphorRegular.CheckCircle, LibraryTags.PICK) {
                flag(PickFlag.PICK)
            }
            ActionRow(R.string.library_action_reject, PhosphorRegular.XCircle, LibraryTags.REJECT) {
                flag(PickFlag.REJECT)
            }
        }
        HfpsGroup {
            ActionRow(R.string.library_action_clear_stars, PhosphorRegular.Minus, LibraryTags.rate(0)) { rate(0) }
            ActionRow(R.string.library_action_unflag, PhosphorRegular.Minus, LibraryTags.UNFLAG) {
                flag(PickFlag.NONE)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MoreSheet(state: LibraryUiState, actions: LibraryActions, onDismiss: () -> Unit) {
    HfpsBottomSheet(
        onDismiss,
        title = pluralStringResource(R.plurals.library_selected, state.selected.size, state.selected.size),
    ) {
        MoreActions(
            state,
            actions,
            onDismiss,
            Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
        )
    }
}

/** The actions that are not in the bar: edits, files, and what removes, alone at the end. */
@Suppress("LongMethod")
@Composable
fun MoreActions(state: LibraryUiState, actions: LibraryActions, onDone: () -> Unit, modifier: Modifier = Modifier) {
    fun then(action: () -> Unit): () -> Unit = {
        onDone()
        action()
    }
    Column(modifier.testTag(LibraryTags.MORE_SHEET)) {
        HfpsGroup {
            if (state.selected.size == 1 && !state.barCopies) {
                ActionRow(
                    R.string.library_action_copy_edits,
                    PhosphorRegular.Copy,
                    LibraryTags.COPY_EDITS,
                    onClick = then(actions.onCopyEdits),
                )
            }
            ActionRow(
                R.string.library_action_reset_edits,
                PhosphorRegular.ArrowCounterClockwise,
                LibraryTags.RESET_EDITS,
                onClick = then(actions.onResetEdits),
            )
            ActionRow(
                R.string.library_action_create_copy,
                PhosphorRegular.CopySimple,
                LibraryTags.CREATE_COPY,
                onClick = then(actions.onCreateCopies),
            )
        }
        val unavailable = state.selectedUnavailable
        HfpsGroup {
            ActionRow(R.string.library_action_export_xmp, PhosphorRegular.FileCode, LibraryTags.EXPORT_XMP) {
                onDone()
                actions.onExportXmp(XmpExportRequest.Selection)
            }
            if (unavailable.isNotEmpty()) {
                ActionRow(
                    R.string.library_unavailable_try_again,
                    PhosphorRegular.ArrowsClockwise,
                    UnavailableTags.SELECTION_TRY_AGAIN,
                ) {
                    onDone()
                    actions.onTryAgain(unavailable)
                }
            }
        }
        val copies = state.selectedCopies.size
        HfpsGroup {
            if (copies > 0) {
                HfpsListRow(
                    pluralStringResource(R.plurals.library_action_delete_copies, copies, copies),
                    Modifier.testTag(LibraryTags.DELETE_COPIES),
                    icon = PhosphorRegular.Trash,
                    tone = RowTone.Danger,
                    onClick = then(actions.onDeleteCopies),
                )
            }
            if (state.selectedConflictCopies.isNotEmpty()) {
                ActionRow(
                    R.string.library_action_delete_conflicts,
                    PhosphorRegular.GitBranch,
                    LibraryTags.DELETE_CONFLICTS,
                    RowTone.Danger,
                    then(actions.onDeleteConflictCopies),
                )
            }
            if (state.selectedRemote.isNotEmpty()) {
                ActionRow(
                    R.string.library_action_delete_server,
                    PhosphorRegular.CloudSlash,
                    ServerViewTags.DELETE_FROM_SERVER,
                    RowTone.Danger,
                    then(actions.onDeleteFromServer),
                )
            }
            if (unavailable.isNotEmpty()) {
                HfpsListRow(
                    pluralStringResource(
                        R.plurals.library_unavailable_delete,
                        unavailable.size,
                        unavailable.size,
                    ),
                    Modifier.testTag(UnavailableTags.SELECTION_REMOVE),
                    icon = PhosphorRegular.ImageBroken,
                    tone = RowTone.Danger,
                    onClick = {
                        onDone()
                        actions.onForget(unavailable)
                    },
                )
            }
            ActionRow(
                R.string.library_action_remove,
                PhosphorRegular.Trash,
                LibraryTags.REMOVE,
                RowTone.Danger,
                then(actions.onRemovePhotos),
            )
        }
    }
}

@Composable
private fun ActionRow(
    label: Int,
    icon: ImageVector,
    tag: String,
    tone: RowTone = RowTone.Normal,
    onClick: () -> Unit,
) = HfpsListRow(stringResource(label), Modifier.testTag(tag), icon = icon, tone = tone, onClick = onClick)
