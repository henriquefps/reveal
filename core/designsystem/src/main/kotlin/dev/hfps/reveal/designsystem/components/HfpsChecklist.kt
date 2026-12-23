@file:Suppress("MatchingDeclarationName")

package dev.hfps.reveal.designsystem.components

import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.hfps.reveal.designsystem.icons.PhosphorFill
import dev.hfps.reveal.designsystem.icons.PhosphorRegular
import dev.hfps.reveal.designsystem.theme.RevealTheme

/** One row of an [HfpsChecklist]: a stable [key] (test tag suffix), its [label] and an optional muted [detail]. */
data class ChecklistItem<K>(val key: K, val label: String, val detail: String? = null)

/**
 * A chooser of several items (what to include), for an [HfpsBottomSheet]: one [HfpsGroup] under the eyebrow [title]
 * with an "all" row that ticks or clears everything and one [HfpsCheckRow] per item. It goes in the sheet's scrolling
 * content; Cancel and the confirm (disabled while nothing is ticked) stay under it. Stateless: [checked] in,
 * [onCheckedChange] out. Tags: `<tagPrefix>-all`, `<tagPrefix>-<key>`.
 */
@Suppress("LongParameterList")
@Composable
fun <K> HfpsChecklist(
    allLabel: String,
    items: List<ChecklistItem<K>>,
    checked: Set<K>,
    onCheckedChange: (Set<K>) -> Unit,
    modifier: Modifier = Modifier,
    title: String? = null,
    tagPrefix: String = "checklist",
) {
    val all = items.all { it.key in checked }
    HfpsGroup(modifier, title = title) {
        HfpsCheckRow(
            title = allLabel,
            checked = all,
            onCheckedChange = { onCheckedChange(if (all) emptySet() else items.mapTo(LinkedHashSet()) { it.key }) },
            modifier = Modifier.testTag("$tagPrefix-all"),
            emphasised = true,
        )
        for (item in items) {
            HfpsCheckRow(
                title = item.label,
                checked = item.key in checked,
                onCheckedChange = { onCheckedChange(if (it) checked + item.key else checked - item.key) },
                modifier = Modifier.testTag("$tagPrefix-${item.key}"),
                detail = item.detail,
            )
        }
    }
}

/** A row of an [HfpsGroup] with a check box at its end; the whole row toggles. */
@Composable
fun HfpsCheckRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    detail: String? = null,
    emphasised: Boolean = false,
) {
    val colors = RevealTheme.colors
    RowFrame(
        modifier = modifier.toggleable(value = checked, role = Role.Checkbox, onValueChange = onCheckedChange),
        title = title,
        subtitle = detail,
        titleColor = colors.cardForeground,
        titleWeight = if (emphasised) FontWeight.Medium else null,
    ) {
        Icon(
            imageVector = if (checked) PhosphorFill.CheckSquare else PhosphorRegular.Square,
            contentDescription = null,
            tint = if (checked) colors.primary else colors.mutedForeground,
            modifier = Modifier.size(20.dp),
        )
    }
}
