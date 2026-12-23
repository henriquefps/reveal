package dev.hfps.reveal.feature.library

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.hfps.reveal.data.library.SourceItem
import dev.hfps.reveal.data.model.SourceFilter
import dev.hfps.reveal.data.model.SourceState
import dev.hfps.reveal.designsystem.components.GhostButton
import dev.hfps.reveal.designsystem.components.GroupedMaxWidth
import dev.hfps.reveal.designsystem.components.HfpsGroup
import dev.hfps.reveal.designsystem.components.HfpsListRow
import dev.hfps.reveal.designsystem.components.PrimaryButton
import dev.hfps.reveal.designsystem.components.RevealIconButton
import dev.hfps.reveal.designsystem.icons.PhosphorRegular
import dev.hfps.reveal.designsystem.shell.HideNavigationWith
import dev.hfps.reveal.designsystem.theme.RevealTheme
import java.text.NumberFormat

/**
 * Folders (ADR 0028 A): a row per added folder (volume, count, state, indexing), the photos other apps sent and those
 * only the server has while there are any, and "Add folder" at the bottom. A tap shows them in Photos.
 */
@Composable
fun FoldersPage(
    state: LibraryUiState,
    actions: LibraryActions,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(),
) {
    val scroll = rememberScrollState()
    HideNavigationWith(scroll)
    BoxWithConstraints(modifier.fillMaxSize().testTag(LibraryTags.FOLDERS_PAGE), Alignment.TopCenter) {
        // The button is at the bottom of the screen, or after the last row of a long list.
        Column(
            Modifier
                .verticalScroll(scroll)
                .heightIn(min = maxHeight)
                .padding(contentPadding)
                .widthIn(max = GroupedMaxWidth)
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Column {
                Sources(state, actions)
                SpecialSources(state, actions)
            }
            PrimaryButton(
                text = stringResource(R.string.library_add_folder),
                onClick = actions.onAddFolder,
                icon = PhosphorRegular.FolderPlus,
                modifier = Modifier.padding(top = 24.dp).fillMaxWidth().testTag(LibraryTags.ADD_FOLDER),
            )
        }
    }
}

@Composable
private fun Sources(state: LibraryUiState, actions: LibraryActions) {
    if (state.sources.isEmpty()) {
        if (state.sourcesLoaded) {
            Text(
                stringResource(R.string.library_folders_empty),
                style = RevealTheme.typography.body,
                color = RevealTheme.colors.mutedForeground,
                modifier = Modifier.padding(vertical = 16.dp),
            )
        }
        return
    }
    HfpsGroup {
        state.sources.forEach { source ->
            key(source.id) {
                SourceRow(
                    source = source,
                    paired = state.paired,
                    onClick = { actions.onShowSource(SourceFilter.Folder(source.id)) },
                    onRescan = { actions.onRescan(source.id) },
                    onBackup = { everything -> actions.onFolderBackup(source.id, everything) },
                    onExportXmp = { actions.onExportXmp(XmpExportRequest.Folder(source.id)) },
                    onRemove = { actions.onRemoveSource(source.id) },
                )
            }
        }
    }
}

/** "Opened from other apps" and "Only on the server", each while it holds photos. */
@Composable
private fun SpecialSources(state: LibraryUiState, actions: LibraryActions) {
    val fromApps = state.counts?.fromApps ?: 0
    val serverOnly = state.counts?.serverOnly ?: 0
    if (fromApps + serverOnly == 0) return
    HfpsGroup {
        if (fromApps > 0) {
            HfpsListRow(
                stringResource(R.string.library_from_apps),
                Modifier.testTag(LibraryTags.FROM_APPS),
                subtitle = photoCount(fromApps),
                icon = PhosphorRegular.ArrowSquareIn,
                onClick = { actions.onShowSource(SourceFilter.FromApps) },
            )
        }
        if (serverOnly > 0) {
            HfpsListRow(
                stringResource(R.string.library_filter_server_only),
                Modifier.testTag(LibraryTags.SERVER_ONLY),
                subtitle = photoCount(serverOnly),
                icon = PhosphorRegular.Cloud,
                onClick = { actions.onShowSource(SourceFilter.ServerOnly) },
            )
        }
    }
}

@Composable
private fun photoCount(count: Int): String =
    pluralStringResource(R.plurals.library_photo_count, count, NumberFormat.getIntegerInstance().format(count))

@Composable
private fun SourceRow(
    source: SourceItem,
    paired: Boolean,
    onClick: () -> Unit,
    onRescan: () -> Unit,
    onBackup: (everything: Boolean) -> Unit,
    onExportXmp: () -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val photos = photoCount(source.photoCount)
    val subtitle = when (source.state) {
        SourceState.UNPLUGGED -> listOfNotNull(source.volumeName, stringResource(R.string.library_source_unplugged))
            .joinToString(" · ")

        SourceState.PERMISSION_LOST -> stringResource(R.string.library_source_permission_lost)

        SourceState.AVAILABLE -> when {
            source.indexing != null -> stringResource(R.string.library_source_indexing)
            source.volumeName != null -> stringResource(R.string.library_source_subtitle, source.volumeName!!, photos)
            else -> photos
        }
    }
    val icon = when {
        source.state != SourceState.AVAILABLE -> PhosphorRegular.Warning
        source.removableVolume -> PhosphorRegular.SimCard
        else -> PhosphorRegular.Folder
    }
    HfpsListRow(
        title = source.name,
        modifier = modifier.testTag(LibraryTags.source(source.id)),
        subtitle = subtitle,
        icon = icon,
        // The state is in the subtitle too; the warning tint marks the row at a glance.
        iconTint = RevealTheme.colors.warning.takeIf { source.state != SourceState.AVAILABLE },
        onClick = onClick,
        trailing = {
            if (source.indexing != null) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    color = RevealTheme.colors.primary,
                    strokeWidth = 2.dp,
                )
            }
            SourceMenu(source, paired, onRescan, onBackup, onExportXmp, onRemove)
        },
    )
}

@Suppress("LongParameterList")
@Composable
private fun SourceMenu(
    source: SourceItem,
    paired: Boolean,
    onRescan: () -> Unit,
    onBackup: (everything: Boolean) -> Unit,
    onExportXmp: () -> Unit,
    onRemove: () -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    Box {
        RevealIconButton(
            icon = PhosphorRegular.DotsThree,
            contentDescription = stringResource(R.string.library_source_actions, source.name),
            onClick = { open = true },
            modifier = Modifier.testTag(LibraryTags.folderMenu(source.id)),
        )
        DropdownMenu(
            expanded = open,
            onDismissRequest = { open = false },
            containerColor = RevealTheme.colors.card,
            shape = RevealTheme.shapes.control,
        ) {
            MenuItem(PhosphorRegular.ArrowsClockwise, stringResource(R.string.library_source_rescan)) {
                open = false
                onRescan()
            }
            Box(Modifier.testTag(LibraryTags.FOLDER_EXPORT_XMP)) {
                MenuItem(PhosphorRegular.Export, stringResource(R.string.library_folder_export_xmp)) {
                    open = false
                    onExportXmp()
                }
            }
            if (paired && source.coveredByHoard) {
                // Hoard's phone backup covers the folder (ADR 0018 "R1"): its originals are Hoard's, read only.
                Box(Modifier.testTag(LibraryTags.FOLDER_BACKED_UP_BY_HOARD)) {
                    MenuItem(
                        PhosphorRegular.CloudCheck,
                        stringResource(R.string.library_backed_up_by_hoard),
                        enabled = false,
                    ) {}
                }
            } else if (paired) {
                BackupItems(source.backup) { everything ->
                    open = false
                    onBackup(everything)
                }
            }
            Box(Modifier.testTag(LibraryTags.FOLDER_REMOVE)) {
                MenuItem(PhosphorRegular.Trash, stringResource(R.string.library_source_remove)) {
                    open = false
                    onRemove()
                }
            }
        }
    }
}

/** The folder's backup mode (FIX/V), the current one ticked. */
@Composable
private fun ColumnScope.BackupItems(everything: Boolean, onChoose: (everything: Boolean) -> Unit) {
    MenuItem(PhosphorRegular.CloudArrowUp, stringResource(R.string.library_folder_backup), enabled = false) {}
    Box(Modifier.testTag(LibraryTags.FOLDER_BACKUP_EDITED)) {
        MenuItem(if (!everything) PhosphorRegular.Check else null, stringResource(R.string.library_backup_edited)) {
            onChoose(false)
        }
    }
    Box(Modifier.testTag(LibraryTags.FOLDER_BACKUP_EVERYTHING)) {
        MenuItem(if (everything) PhosphorRegular.Check else null, stringResource(R.string.library_backup_everything)) {
            onChoose(true)
        }
    }
}

@Composable
internal fun MenuItem(
    icon: ImageVector?,
    text: String,
    enabled: Boolean = true,
    value: String? = null,
    onClick: () -> Unit,
) {
    DropdownMenuItem(
        text = {
            Column {
                Text(text, style = RevealTheme.typography.ui)
                if (value != null) {
                    Text(value, style = RevealTheme.typography.small, color = RevealTheme.colors.mutedForeground)
                }
            }
        },
        leadingIcon = icon?.let { { Icon(it, contentDescription = null) } },
        enabled = enabled,
        onClick = onClick,
    )
}

/** First launch: nothing added yet. One clear action, plus opening a single photo. */
@Composable
internal fun EmptyLibrary(actions: LibraryActions, modifier: Modifier = Modifier) {
    EmptyState(
        icon = PhosphorRegular.FolderOpen,
        title = stringResource(R.string.library_empty_title),
        body = stringResource(R.string.library_empty_body),
        modifier = modifier,
    ) {
        PrimaryButton(
            text = stringResource(R.string.library_add_folder),
            onClick = actions.onAddFolder,
            icon = PhosphorRegular.FolderPlus,
            modifier = Modifier.testTag(LibraryTags.ADD_FOLDER),
        )
        GhostButton(
            text = stringResource(R.string.library_empty_open),
            onClick = actions.onOpenPhoto,
            icon = PhosphorRegular.Image,
        )
    }
}

/** A centred empty state: icon, title, body and its actions. Scrolls at large font scales. */
@Composable
internal fun EmptyState(
    icon: ImageVector,
    title: String,
    body: String,
    modifier: Modifier = Modifier,
    actions: @Composable () -> Unit = {},
) {
    Box(
        modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .testTag(LibraryTags.EMPTY),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier.widthIn(max = 420.dp).padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(icon, contentDescription = null, tint = RevealTheme.colors.primary, modifier = Modifier.size(48.dp))
            Text(
                title,
                style = RevealTheme.typography.title,
                color = RevealTheme.colors.foreground,
                textAlign = TextAlign.Center,
            )
            Text(
                body,
                style = RevealTheme.typography.body,
                color = RevealTheme.colors.mutedForeground,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(4.dp))
            actions()
        }
    }
}
