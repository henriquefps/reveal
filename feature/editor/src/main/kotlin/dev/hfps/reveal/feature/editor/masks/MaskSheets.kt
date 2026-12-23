@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package dev.hfps.reveal.feature.editor.masks

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.hfps.reveal.designsystem.components.HfpsGroup
import dev.hfps.reveal.designsystem.components.HfpsListRow
import dev.hfps.reveal.designsystem.components.RowTone
import dev.hfps.reveal.designsystem.icons.PhosphorRegular
import dev.hfps.reveal.designsystem.theme.RevealTheme
import dev.hfps.reveal.feature.editor.R
import dev.hfps.reveal.feature.editor.sheets.DeleteSheet
import dev.hfps.reveal.feature.editor.sheets.EditorSheet
import dev.hfps.reveal.feature.editor.sheets.NameSheet
import dev.hfps.reveal.ml.MaskKind
import dev.hfps.reveal.pipeline.recipe.Mask

/**
 * The "+" chooser (docs/plan/ux.md "Masks"): the AI kinds the models offer (Subject, Sky, Background, People and its
 * parts), then the shapes (linear, radial, brush) and the ranges (colour, luminance). [target] says whether the pick
 * makes a new mask or a component of the selected one.
 */
@Composable
internal fun MaskCreateSheet(
    target: CreateTarget,
    aiKinds: List<MaskKind>,
    onPick: (NewComponent) -> Unit,
    onDismiss: () -> Unit,
) {
    val title = when (target) {
        CreateTarget.NewMask -> stringResource(R.string.masks_new)
        is CreateTarget.AddTo -> stringResource(MaskLabels.combine(target.op))
    }
    EditorSheet(onDismissRequest = onDismiss, modifier = Modifier.testTag(MaskTags.CHOOSER), title = title) {
        MaskChoices(aiKinds, onPick)
    }
}

/** Every kind of mask or component, grouped; People opens its parts. Also the empty panel's content. */
@Composable
internal fun MaskChoices(aiKinds: List<MaskKind>, onPick: (NewComponent) -> Unit, modifier: Modifier = Modifier) {
    var people by rememberSaveable { mutableStateOf(false) }
    Column(modifier) {
        val top = AiMasksKinds.top.filter { it in aiKinds }
        val parts = AiMasksKinds.people.filter { it in aiKinds }
        if (top.isNotEmpty() || parts.isNotEmpty()) {
            HfpsGroup(title = stringResource(R.string.masks_group_ai)) {
                for (kind in top) Choice(NewComponent.Ai(kind), onPick)
                if (parts.isNotEmpty()) {
                    HfpsListRow(
                        title = stringResource(R.string.masks_kind_people),
                        icon = PhosphorRegular.Users,
                        onClick = { people = !people },
                        trailing = {
                            Icon(
                                if (people) PhosphorRegular.CaretUp else PhosphorRegular.CaretDown,
                                contentDescription = null,
                                tint = RevealTheme.colors.mutedForeground,
                                modifier = Modifier.size(16.dp),
                            )
                        },
                        modifier = Modifier.testTag(MaskTags.choice("people-group")),
                    )
                    if (people) for (kind in parts) Choice(NewComponent.Ai(kind), onPick)
                }
            }
        }
        HfpsGroup(title = stringResource(R.string.masks_group_shapes)) {
            Choice(NewComponent.Linear, onPick)
            Choice(NewComponent.Radial, onPick)
            Choice(NewComponent.Brush, onPick)
        }
        HfpsGroup(title = stringResource(R.string.masks_group_ranges)) {
            Choice(NewComponent.ColourRange, onPick)
            Choice(NewComponent.LuminanceRange, onPick)
        }
    }
}

@Composable
private fun Choice(kind: NewComponent, onPick: (NewComponent) -> Unit) {
    HfpsListRow(
        title = stringResource(MaskLabels.choice(kind)),
        icon = MaskLabels.icon(kind),
        onClick = { onPick(kind) },
        modifier = Modifier.testTag(MaskTags.choice(kind)),
    )
}

/** What a mask's ⋯ shows: the rows, or what one of them opens. */
private enum class MaskPage { MENU, RENAME, DELETE }

/** A mask's ⋯: rename, duplicate, invert, move earlier / later, delete (confirmed). */
@Suppress("LongMethod")
@Composable
internal fun MaskOptionsSheet(mask: Mask, index: Int, count: Int, actions: MaskActions, onDismiss: () -> Unit) {
    var page by rememberSaveable { mutableStateOf(MaskPage.MENU) }
    when (page) {
        MaskPage.MENU -> EditorSheet(onDismissRequest = onDismiss, title = mask.name) {
            fun close(action: () -> Unit): () -> Unit = {
                action()
                onDismiss()
            }
            HfpsGroup {
                Option("rename", R.string.masks_rename, PhosphorRegular.PencilSimple) { page = MaskPage.RENAME }
                Option(
                    "duplicate",
                    R.string.masks_duplicate,
                    PhosphorRegular.Copy,
                    onClick = close { actions.duplicate(mask.id) },
                )
                Option(
                    "invert",
                    R.string.masks_invert,
                    PhosphorRegular.SelectionInverse,
                    onClick = close { actions.invert(mask.id) },
                )
            }
            if (count > 1) {
                HfpsGroup {
                    if (index > 0) {
                        Option(
                            "earlier",
                            R.string.masks_move_earlier,
                            PhosphorRegular.CaretLeft,
                            onClick = close { actions.move(mask.id, index - 1) },
                        )
                    }
                    if (index in 0 until count - 1) {
                        Option(
                            "later",
                            R.string.masks_move_later,
                            PhosphorRegular.CaretRight,
                            onClick = close { actions.move(mask.id, index + 1) },
                        )
                    }
                }
            }
            HfpsGroup {
                Option("delete", R.string.masks_delete, PhosphorRegular.Trash, RowTone.Danger) {
                    page = MaskPage.DELETE
                }
            }
        }

        MaskPage.RENAME -> NameSheet(
            title = stringResource(R.string.masks_rename),
            initial = mask.name,
            confirm = stringResource(R.string.masks_save),
            tag = MaskTags.RENAME_FIELD,
            maxLength = MaskEdits.MAX_NAME,
            onConfirm = { actions.rename(mask.id, it) },
            onDismiss = onDismiss,
        )

        MaskPage.DELETE -> DeleteSheet(
            title = stringResource(R.string.masks_delete_confirm, mask.name),
            detail = stringResource(R.string.masks_delete_undo),
            confirm = stringResource(R.string.masks_delete),
            tag = MaskTags.option("confirm"),
            onConfirm = { actions.delete(mask.id) },
            onDismiss = onDismiss,
        )
    }
}

@Composable
private fun Option(key: String, label: Int, icon: ImageVector, tone: RowTone = RowTone.Normal, onClick: () -> Unit) {
    HfpsListRow(
        title = stringResource(label),
        icon = icon,
        tone = tone,
        onClick = onClick,
        modifier = Modifier.testTag(MaskTags.option(key)),
    )
}
