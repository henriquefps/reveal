@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package dev.hfps.reveal.feature.editor.panels

import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.hfps.reveal.designsystem.components.HfpsCheckRow
import dev.hfps.reveal.designsystem.components.HfpsGroup
import dev.hfps.reveal.designsystem.components.HfpsListRow
import dev.hfps.reveal.designsystem.components.PrimaryButton
import dev.hfps.reveal.designsystem.components.SecondaryButton
import dev.hfps.reveal.designsystem.icons.PhosphorRegular
import dev.hfps.reveal.designsystem.theme.RevealTheme
import dev.hfps.reveal.feature.editor.EditorTags
import dev.hfps.reveal.feature.editor.R
import dev.hfps.reveal.feature.editor.sheets.EditorSheet
import dev.hfps.reveal.pipeline.HistoryLabels
import dev.hfps.reveal.pipeline.recipe.Recipe
import dev.hfps.reveal.pipeline.recipe.RecipeDiff
import dev.hfps.reveal.pipeline.recipe.RecipeGroup

/**
 * Which groups of the copied edit to paste (docs/plan/product.md, "copy/paste edits with a chooser"): all, or per
 * group. The groups that hold a change come first, each with what it holds; the others are under one collapsed row,
 * which says once that pasting resets them and names the ticked ones. Geometry is off by default, the last choice is
 * remembered.
 */
@Suppress("LongMethod")
@Composable
internal fun PasteChooserSheet(
    copied: Recipe,
    groups: Set<RecipeGroup>,
    onGroupsChange: (Set<RecipeGroup>) -> Unit,
    onPaste: () -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val held = remember(copied, context) {
        val changes = RecipeDiff.between(Recipe.DEFAULT, copied).groupBy { it.field.group }
        RecipeGroup.entries.associateWith { g ->
            changes[g].orEmpty().joinToString(" · ") { HistoryLabels.format(context, it) }
        }
    }
    val (changed, unchanged) = RecipeGroup.entries.partition { held.getValue(it).isNotEmpty() }
    var expanded by rememberSaveable { mutableStateOf(false) }
    EditorSheet(
        onDismissRequest = onDismiss,
        title = stringResource(R.string.editor_paste_title),
        actions = {
            SecondaryButton(stringResource(R.string.editor_cancel), onDismiss)
            PrimaryButton(
                text = stringResource(R.string.editor_paste_confirm),
                onClick = onPaste,
                enabled = groups.isNotEmpty(),
                modifier = Modifier.testTag(EditorTags.PASTE_CONFIRM),
            )
        },
    ) {
        @Composable
        fun GroupRow(group: RecipeGroup) = HfpsCheckRow(
            title = stringResource(HistoryLabels.groupNameRes(group)),
            checked = group in groups,
            onCheckedChange = { onGroupsChange(if (it) groups + group else groups - group) },
            modifier = Modifier.testTag(EditorTags.pasteGroup(group)),
            detail = held.getValue(group).ifEmpty { null },
        )
        HfpsGroup {
            val all = groups.containsAll(RecipeGroup.entries)
            HfpsCheckRow(
                title = stringResource(R.string.editor_paste_all),
                checked = all,
                onCheckedChange = { onGroupsChange(if (all) emptySet() else RecipeGroup.entries.toSet()) },
                modifier = Modifier.testTag("${EditorTags.PASTE_CHOOSER}-all"),
                emphasised = true,
            )
            for (group in changed) GroupRow(group)
        }
        if (unchanged.isNotEmpty()) {
            val resets = unchanged.filter { it in groups }.map { stringResource(HistoryLabels.groupNameRes(it)) }
            HfpsGroup {
                HfpsListRow(
                    title = pluralStringResource(R.plurals.editor_paste_unchanged, unchanged.size, unchanged.size),
                    subtitle = if (resets.isEmpty()) {
                        stringResource(R.string.editor_paste_resets_none)
                    } else {
                        stringResource(R.string.editor_paste_resets, resets.joinToString(", "))
                    },
                    onClick = { expanded = !expanded },
                    trailing = {
                        Icon(
                            if (expanded) PhosphorRegular.CaretUp else PhosphorRegular.CaretDown,
                            contentDescription = null,
                            tint = RevealTheme.colors.mutedForeground,
                            modifier = Modifier.size(16.dp),
                        )
                    },
                    modifier = Modifier.testTag(EditorTags.PASTE_UNCHANGED),
                )
                if (expanded) for (group in unchanged) GroupRow(group)
            }
        }
    }
}
