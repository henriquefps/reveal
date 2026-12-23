package dev.hfps.reveal.feature.library.viewer

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import dev.hfps.reveal.data.edit.CopySource
import dev.hfps.reveal.data.edit.VersionInfo
import dev.hfps.reveal.data.edit.VersionRepository
import dev.hfps.reveal.designsystem.components.HfpsBottomSheet
import dev.hfps.reveal.designsystem.components.HfpsConfirmSheet
import dev.hfps.reveal.designsystem.components.HfpsGroup
import dev.hfps.reveal.designsystem.components.HfpsListRow
import dev.hfps.reveal.designsystem.components.HfpsMenu
import dev.hfps.reveal.designsystem.components.HfpsMenuItem
import dev.hfps.reveal.designsystem.components.HfpsNameSheet
import dev.hfps.reveal.designsystem.components.RevealIconButton
import dev.hfps.reveal.designsystem.icons.PhosphorFill
import dev.hfps.reveal.designsystem.icons.PhosphorRegular
import dev.hfps.reveal.designsystem.theme.RevealTheme
import dev.hfps.reveal.feature.library.R

/** Test tags of the versions sheet (locale-independent instrumented tests). */
object VersionsTags {
    const val SHEET = "versions_sheet"
    const val COPY_CURRENT = "versions_copy_current"
    const val COPY_ORIGINAL = "versions_copy_original"

    fun row(versionId: Long) = "versions_row_$versionId"

    /** A copy's ⋯, with the two that follow. */
    fun menu(versionId: Long) = "versions_menu_$versionId"

    fun rename(versionId: Long) = "versions_rename_$versionId"

    fun delete(versionId: Long) = "versions_delete_$versionId"

    const val NAME = "versions_name"
    const val DELETE_CONFIRM = "versions_delete_confirm"
}

/**
 * Asks before deleting [count] virtual copies ([name] when there is one): their edit, history and snapshots go too and
 * cannot be undone.
 */
@Composable
fun DeleteCopiesSheet(
    count: Int,
    name: String?,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    HfpsConfirmSheet(
        title = if (name != null && count == 1) {
            stringResource(R.string.versions_delete_question_named, name)
        } else {
            pluralStringResource(R.plurals.versions_delete_question, count, count)
        },
        body = stringResource(R.string.versions_delete_body),
        confirmLabel = pluralStringResource(R.plurals.library_action_delete_copies, count, count),
        cancelLabel = stringResource(R.string.library_cancel),
        onConfirm = onConfirm,
        onDismiss = onDismiss,
        confirmModifier = Modifier.testTag(VersionsTags.DELETE_CONFIRM),
        destructive = true,
        modifier = modifier,
    )
}

/** What the versions sheet shows: the photo's versions, which one is on screen, and the photo's name. */
@Immutable
data class VersionsUi(val photoName: String, val versions: List<VersionInfo>, val currentVersionId: Long)

/** Everything the versions sheet can ask for. */
class VersionsActions(
    val onShow: (VersionInfo) -> Unit = {},
    val onCreate: (CopySource) -> Unit = {},
    val onRename: (VersionInfo, String) -> Unit = { _, _ -> },
    val onDelete: (VersionInfo) -> Unit = {},
    val onDismiss: () -> Unit = {},
)

/** The name a version shows: a copy's own name, "Main version" for the photo's first one. */
@Composable
fun VersionInfo.label(): String = when {
    conflict -> stringResource(R.string.conflict_copy)

    else ->
        name
            ?: if (position ==
                0
            ) {
                stringResource(R.string.versions_main)
            } else {
                stringResource(R.string.library_badge_copy)
            }
}

/**
 * The photo's versions (docs/adr/0025): the first one, then its virtual copies (rename and delete in their ⋯) and any
 * sync conflict copies; a tap shows that version. "New copy with this edit" makes a virtual copy of the version on
 * screen, "New copy without edits" one of the original. Renaming and deleting ask in the sheet's place.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VersionsSheet(ui: VersionsUi, actions: VersionsActions, modifier: Modifier = Modifier) {
    var renaming by remember { mutableStateOf<VersionInfo?>(null) }
    var deleting by remember { mutableStateOf<VersionInfo?>(null) }
    val asked = renaming
    val gone = deleting
    when {
        asked != null -> key(asked.id) {
            HfpsNameSheet(
                title = stringResource(R.string.versions_rename_title),
                label = stringResource(R.string.versions_name),
                initial = asked.name.orEmpty(),
                confirm = stringResource(R.string.versions_rename),
                cancel = stringResource(R.string.library_cancel),
                tag = VersionsTags.NAME,
                maxLength = VersionRepository.MAX_NAME,
                onConfirm = {
                    renaming = null
                    actions.onRename(asked, it)
                },
                onDismiss = { renaming = null },
            )
        }

        gone != null -> DeleteCopiesSheet(
            count = 1,
            name = gone.name,
            onConfirm = {
                deleting = null
                actions.onDelete(gone)
            },
            onDismiss = { deleting = null },
        )

        else -> HfpsBottomSheet(
            actions.onDismiss,
            modifier,
            title = stringResource(R.string.versions_title),
            subtitle = ui.photoName,
        ) {
            Column(
                Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).testTag(VersionsTags.SHEET),
            ) {
                VersionRows(ui, actions, onRename = { renaming = it }, onDelete = { deleting = it })
            }
        }
    }
}

@Composable
private fun VersionRows(
    ui: VersionsUi,
    actions: VersionsActions,
    onRename: (VersionInfo) -> Unit,
    onDelete: (VersionInfo) -> Unit,
) {
    HfpsGroup {
        for (version in ui.versions) {
            val current = version.id == ui.currentVersionId
            HfpsListRow(
                title = version.label(),
                subtitle = if (current) stringResource(R.string.versions_on_screen) else null,
                icon = if (current) PhosphorFill.CheckCircle else PhosphorRegular.CopySimple,
                iconTint = if (current) RevealTheme.colors.primary else null,
                onClick = { actions.onShow(version) },
                modifier = Modifier.testTag(VersionsTags.row(version.id)),
                trailing = if (version.isCopy) {
                    { CopyMenu(version, { onRename(version) }, { onDelete(version) }) }
                } else {
                    null
                },
            )
        }
    }
    HfpsGroup(footnote = stringResource(R.string.versions_hint)) {
        HfpsListRow(
            stringResource(R.string.versions_copy_current),
            Modifier.testTag(VersionsTags.COPY_CURRENT),
            icon = PhosphorRegular.Plus,
            onClick = { actions.onCreate(CopySource.CURRENT) },
        )
        HfpsListRow(
            stringResource(R.string.versions_copy_original),
            Modifier.testTag(VersionsTags.COPY_ORIGINAL),
            icon = PhosphorRegular.Plus,
            onClick = { actions.onCreate(CopySource.ORIGINAL) },
        )
    }
}

@Composable
private fun CopyMenu(version: VersionInfo, onRename: () -> Unit, onDelete: () -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        RevealIconButton(
            icon = PhosphorRegular.DotsThree,
            contentDescription = stringResource(R.string.library_source_actions, version.label()),
            onClick = { open = true },
            modifier = Modifier.testTag(VersionsTags.menu(version.id)),
        )
        HfpsMenu(open, { open = false }) {
            HfpsMenuItem(
                PhosphorRegular.PencilSimple,
                stringResource(R.string.versions_rename),
                {
                    open = false
                    onRename()
                },
                Modifier.testTag(VersionsTags.rename(version.id)),
            )
            HorizontalDivider(color = RevealTheme.colors.hairline)
            HfpsMenuItem(
                PhosphorRegular.Trash,
                stringResource(R.string.versions_delete),
                {
                    open = false
                    onDelete()
                },
                Modifier.testTag(VersionsTags.delete(version.id)),
                destructive = true,
            )
        }
    }
}
