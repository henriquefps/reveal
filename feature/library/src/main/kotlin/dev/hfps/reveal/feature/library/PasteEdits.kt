package dev.hfps.reveal.feature.library

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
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
import dev.hfps.reveal.designsystem.components.HfpsBottomSheet
import dev.hfps.reveal.designsystem.components.HfpsCheckRow
import dev.hfps.reveal.designsystem.components.HfpsGroup
import dev.hfps.reveal.designsystem.components.HfpsListRow
import dev.hfps.reveal.designsystem.components.HfpsSheetActions
import dev.hfps.reveal.designsystem.components.PrimaryButton
import dev.hfps.reveal.designsystem.components.SecondaryButton
import dev.hfps.reveal.designsystem.icons.PhosphorRegular
import dev.hfps.reveal.designsystem.theme.RevealTheme
import dev.hfps.reveal.pipeline.HistoryLabels
import dev.hfps.reveal.pipeline.recipe.Recipe
import dev.hfps.reveal.pipeline.recipe.RecipeDiff
import dev.hfps.reveal.pipeline.recipe.RecipeGroup

/**
 * Which groups of the copied edit to paste onto the [targets] selected photos (one history step per photo), as the
 * editor asks: the groups that hold a change first, each with what it holds; the others under one collapsed row, which
 * says once that pasting resets them and names the ticked ones. Geometry is off by default; the last choice is
 * remembered.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Suppress("LongMethod")
@Composable
fun PasteEditsSheet(
    copied: Recipe,
    groups: Set<RecipeGroup>,
    targets: Int,
    actions: LibraryActions,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val held = remember(copied, context) {
        val changes = RecipeDiff.between(Recipe.DEFAULT, copied).groupBy { it.field.group }
        RecipeGroup.entries.associateWith { group ->
            changes[group].orEmpty().joinToString(" · ") { HistoryLabels.format(context, it) }
        }
    }
    val (changed, unchanged) = RecipeGroup.entries.partition { held.getValue(it).isNotEmpty() }
    var expanded by rememberSaveable { mutableStateOf(false) }

    @Composable
    fun GroupRow(group: RecipeGroup) = HfpsCheckRow(
        title = HistoryLabels.groupName(context, group),
        checked = group in groups,
        onCheckedChange = { actions.onPasteGroups(if (it) groups + group else groups - group) },
        modifier = Modifier.testTag("${LibraryTags.PASTE_CHOOSER}-$group"),
        detail = held.getValue(group).ifEmpty { null },
    )
    HfpsBottomSheet(
        onDismissRequest = actions.onPasteDismiss,
        title = pluralStringResource(R.plurals.library_paste_title_count, targets, targets),
        modifier = modifier,
    ) {
        Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
            HfpsGroup {
                val all = groups.containsAll(RecipeGroup.entries)
                HfpsCheckRow(
                    title = stringResource(R.string.library_paste_all),
                    checked = all,
                    onCheckedChange = {
                        actions.onPasteGroups(if (all) emptySet() else RecipeGroup.entries.toSet())
                    },
                    modifier = Modifier.testTag("${LibraryTags.PASTE_CHOOSER}-all"),
                    emphasised = true,
                )
                for (group in changed) GroupRow(group)
            }
            if (unchanged.isNotEmpty()) {
                val resets = unchanged.filter { it in groups }.map { HistoryLabels.groupName(context, it) }
                HfpsGroup {
                    HfpsListRow(
                        title = pluralStringResource(R.plurals.library_paste_unchanged, unchanged.size, unchanged.size),
                        subtitle = stringResource(R.string.library_paste_resets_none).takeIf { resets.isEmpty() },
                        supporting = if (resets.isEmpty()) {
                            null
                        } else {
                            {
                                Text(
                                    pluralStringResource(
                                        R.plurals.library_paste_loses,
                                        targets,
                                        targets,
                                        resets.joinToString(", "),
                                    ),
                                    style = RevealTheme.typography.small,
                                    color = RevealTheme.colors.warning,
                                )
                            }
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
                        modifier = Modifier.testTag(LibraryTags.PASTE_UNCHANGED),
                    )
                    if (expanded) for (group in unchanged) GroupRow(group)
                }
            }
        }
        HfpsSheetActions {
            SecondaryButton(stringResource(R.string.library_cancel), actions.onPasteDismiss)
            PrimaryButton(
                stringResource(R.string.library_paste_confirm),
                actions.onPasteConfirm,
                Modifier.testTag("${LibraryTags.PASTE_CHOOSER}-confirm"),
                enabled = groups.isNotEmpty(),
            )
        }
    }
}
