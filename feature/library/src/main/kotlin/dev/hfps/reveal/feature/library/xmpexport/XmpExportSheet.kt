@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package dev.hfps.reveal.feature.library.xmpexport

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import dev.hfps.reveal.data.library.XmpExportScope
import dev.hfps.reveal.designsystem.components.HfpsBottomSheet
import dev.hfps.reveal.designsystem.components.HfpsGroup
import dev.hfps.reveal.designsystem.components.HfpsListRow
import dev.hfps.reveal.designsystem.icons.PhosphorRegular
import dev.hfps.reveal.designsystem.theme.RevealTheme
import dev.hfps.reveal.feature.library.LibraryTags
import dev.hfps.reveal.feature.library.R

/**
 * "Export XMP" (ADR 0026 "Export XMP"): where the `.xmp` sidecars of [scope]'s photos go. Next to the photos when
 * every photo is a folder file under a folder Reveal may write to; for the one folder that lacks a write grant the
 * user can pick it for a one-off write; or flat files in a folder the user chooses (the only choice for photos that
 * only the server holds or that other apps handed over). [wrongFolder]: the one just picked does not hold them.
 */
@Composable
fun XmpExportSheet(
    scope: XmpExportScope,
    onNextToPhotos: () -> Unit,
    onPickFolderToWrite: (sourceId: Long) -> Unit,
    onChooseFolder: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    wrongFolder: Boolean = false,
) {
    HfpsBottomSheet(
        onDismiss,
        modifier,
        title = stringResource(R.string.xmp_export_title),
        subtitle = pluralStringResource(R.plurals.xmp_export_for, scope.photos, scope.photos),
    ) {
        Column(
            Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).testTag(LibraryTags.XMP_SHEET),
        ) {
            HfpsGroup(
                footnote = stringResource(
                    if (wrongFolder) R.string.xmp_export_wrong_folder else R.string.xmp_export_what,
                ),
                footnoteColor = if (wrongFolder) RevealTheme.colors.warning else RevealTheme.colors.mutedForeground,
            ) {
                when {
                    scope.nextToPhotos -> HfpsListRow(
                        stringResource(R.string.xmp_export_next),
                        Modifier.testTag(LibraryTags.XMP_NEXT),
                        subtitle = stringResource(R.string.xmp_export_next_note),
                        icon = PhosphorRegular.FolderOpen,
                        onClick = onNextToPhotos,
                    )

                    scope.needsGrant.size == 1 -> {
                        val (sourceId, name) = scope.needsGrant.single()
                        HfpsListRow(
                            stringResource(R.string.xmp_export_next_pick, name),
                            Modifier.testTag(LibraryTags.XMP_NEXT_PICK),
                            subtitle = stringResource(R.string.xmp_export_next_pick_note),
                            icon = PhosphorRegular.FolderOpen,
                            onClick = { onPickFolderToWrite(sourceId) },
                        )
                    }
                }
                HfpsListRow(
                    stringResource(R.string.xmp_export_choose),
                    Modifier.testTag(LibraryTags.XMP_CHOOSE),
                    subtitle = stringResource(
                        if (scope.canOfferNext) {
                            R.string.xmp_export_choose_note
                        } else {
                            R.string.xmp_export_choose_only_note
                        },
                    ),
                    icon = PhosphorRegular.FolderPlus,
                    onClick = onChooseFolder,
                )
            }
        }
    }
}
