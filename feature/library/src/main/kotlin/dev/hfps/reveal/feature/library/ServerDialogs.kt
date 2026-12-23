@file:Suppress("MatchingDeclarationName")

package dev.hfps.reveal.feature.library

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import dev.hfps.reveal.designsystem.components.HfpsBottomSheet
import dev.hfps.reveal.designsystem.components.HfpsCheckRow
import dev.hfps.reveal.designsystem.components.HfpsChoiceRow
import dev.hfps.reveal.designsystem.components.HfpsConfirmSheet
import dev.hfps.reveal.designsystem.components.HfpsGroup
import dev.hfps.reveal.designsystem.components.HfpsSheetActions
import dev.hfps.reveal.designsystem.components.PrimaryButton
import dev.hfps.reveal.designsystem.components.SecondaryButton

/** Test tags of the server's view sheets (FIX/V): instrumented tests find them in any language. */
object ServerViewTags {
    const val BACKUP_SHEET = "add-folder-backup"
    const val BACKUP_EDITED = "add-folder-backup-edited"
    const val BACKUP_EVERYTHING = "add-folder-backup-everything"
    const val BACKUP_CONFIRM = "add-folder-backup-confirm"
    const val REMOVE_DIALOG = "remove-folder-dialog"
    const val REMOVE_ALSO_SERVER = "remove-folder-also-server"
    const val REMOVE_CONFIRM = "remove-folder-confirm"
    const val DELETE_FROM_SERVER = "library-delete-from-server"
    const val DELETE_DIALOG = "delete-from-server-dialog"
    const val DELETE_CONFIRM = "delete-from-server-confirm"
}

/**
 * Adding a folder while paired with a sync server asks once what it backs up (ADR 0018 "Originals backup", FIX/V):
 * "Only photos you edit" (preselected) or "Everything". The per-folder setting can be changed later in Settings → Sync.
 * Dismissing it adds nothing.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddFolderBackupSheet(
    onChoose: (everything: Boolean) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var everything by rememberSaveable { mutableStateOf(false) }
    HfpsBottomSheet(
        onDismiss,
        title = stringResource(R.string.library_backup_title),
        subtitle = stringResource(R.string.library_backup_body),
        modifier = modifier,
    ) {
        Column(
            Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())
                .testTag(ServerViewTags.BACKUP_SHEET),
        ) {
            HfpsGroup(cardModifier = Modifier.selectableGroup()) {
                HfpsChoiceRow(
                    label = stringResource(R.string.library_backup_edited),
                    detail = stringResource(R.string.library_backup_edited_detail),
                    selected = !everything,
                    onSelect = { everything = false },
                    modifier = Modifier.testTag(ServerViewTags.BACKUP_EDITED),
                )
                HfpsChoiceRow(
                    label = stringResource(R.string.library_backup_everything),
                    detail = stringResource(R.string.library_backup_everything_detail),
                    selected = everything,
                    onSelect = { everything = true },
                    modifier = Modifier.testTag(ServerViewTags.BACKUP_EVERYTHING),
                )
            }
        }
        HfpsSheetActions {
            SecondaryButton(stringResource(R.string.library_cancel), onDismiss)
            PrimaryButton(
                stringResource(R.string.library_add_folder),
                { onChoose(everything) },
                Modifier.testTag(ServerViewTags.BACKUP_CONFIRM),
            )
        }
    }
}

/**
 * Removing a folder. While paired it also asks "Also delete from the server?" (ADR 0018 "Deleting from the server"):
 * unchecked when the folder has edited photos (their edits would go everywhere), checked otherwise.
 */
@Composable
fun RemoveFolderSheet(
    prompt: RemovePrompt,
    onConfirm: (Boolean) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var alsoServer by rememberSaveable { mutableStateOf(prompt.edited == 0) }
    val server = prompt.server && alsoServer
    HfpsConfirmSheet(
        title = stringResource(R.string.library_remove_folder_title, prompt.name),
        body = stringResource(
            // Paired, the row under it says what happens to the edits and the marks.
            if (prompt.server) R.string.library_remove_folder_body_paired else R.string.library_remove_folder_body,
        ),
        confirmLabel = stringResource(
            if (server) R.string.library_remove_folder_confirm_server else R.string.library_source_remove,
        ),
        cancelLabel = stringResource(R.string.library_cancel),
        onConfirm = { onConfirm(server) },
        onDismiss = onDismiss,
        modifier = modifier.testTag(ServerViewTags.REMOVE_DIALOG),
        confirmModifier = Modifier.testTag(ServerViewTags.REMOVE_CONFIRM),
        destructive = true,
    ) {
        if (prompt.server) {
            HfpsGroup {
                HfpsCheckRow(
                    title = stringResource(R.string.library_remove_folder_server),
                    detail = stringResource(
                        if (alsoServer) {
                            R.string.library_remove_folder_server_on
                        } else {
                            R.string.library_remove_folder_server_off
                        },
                    ),
                    checked = alsoServer,
                    onCheckedChange = { alsoServer = it },
                    modifier = Modifier.testTag(ServerViewTags.REMOVE_ALSO_SERVER),
                )
            }
        }
    }
}

/** "Delete from server" for [count] Server photos: says that their edits go too, on every device. */
@Composable
fun DeleteFromServerSheet(count: Int, onConfirm: () -> Unit, onDismiss: () -> Unit, modifier: Modifier = Modifier) =
    HfpsConfirmSheet(
        title = pluralStringResource(R.plurals.library_delete_server_title, count, count),
        body = stringResource(R.string.library_delete_server_body),
        confirmLabel = stringResource(R.string.library_action_delete_server),
        cancelLabel = stringResource(R.string.library_cancel),
        onConfirm = onConfirm,
        onDismiss = onDismiss,
        modifier = modifier.testTag(ServerViewTags.DELETE_DIALOG),
        confirmModifier = Modifier.testTag(ServerViewTags.DELETE_CONFIRM),
        destructive = true,
    )

/** The server's view prompts of the library screen (FIX/V): backup choice, folder removal, delete from server. */
@Composable
internal fun ServerViewSheets(state: LibraryUiState, actions: LibraryActions) {
    state.addFolderPrompt?.let { uri ->
        key(uri) { AddFolderBackupSheet(actions.onAddFolderBackup, actions.onAddFolderDismiss) }
    }
    state.removePrompt?.let { prompt ->
        key(prompt.sourceId) { RemoveFolderSheet(prompt, actions.onRemoveConfirm, actions.onRemoveDismiss) }
    }
    state.deleteServerPrompt?.let { ids ->
        DeleteFromServerSheet(
            ids.size,
            onConfirm = actions.onDeleteFromServerConfirm,
            onDismiss = actions.onDeleteFromServerDismiss,
        )
    }
}
