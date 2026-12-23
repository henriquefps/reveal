package dev.hfps.reveal.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.hfps.reveal.designsystem.R
import dev.hfps.reveal.designsystem.icons.PhosphorRegular
import dev.hfps.reveal.designsystem.theme.RevealTheme

/**
 * One labelled action of an [HfpsActionBar]; [tag] for tests. One that does not apply for now keeps its place, muted,
 * and TalkBack says why ([disabledHint]); null: it applies.
 */
data class HfpsAction(
    val label: String,
    val icon: ImageVector,
    val tag: String,
    val disabledHint: String? = null,
    val onClick: () -> Unit,
)

/** Test tags of the selection bars. */
object SelectionTags {
    const val BAR = "selection-bar"
    const val CLEAR = "selection-clear"
    const val ALL = "selection-all"
    const val MORE = "selection-more"
}

/**
 * The bottom bar of what is selected: up to four labelled [actions] and "More" ([onMore]: a sheet with the rest). It
 * takes the place of the navigation while something is selected, with an [HfpsSelectionBar] at the top. On wide windows
 * the actions stay together in the middle. Labels are one word: the bar has one height, and an action that does not
 * apply for now is muted in its place, so that the others stay under the finger.
 */
@Composable
fun HfpsActionBar(actions: List<HfpsAction>, onMore: () -> Unit, modifier: Modifier = Modifier) {
    require(actions.size <= MAX_ACTIONS) { "An action bar has at most four actions; the others go into More" }
    val c = RevealTheme.colors
    val more =
        HfpsAction(stringResource(R.string.hfps_more), PhosphorRegular.DotsThree, SelectionTags.MORE, onClick = onMore)
    val items = actions + more
    Column(modifier.fillMaxWidth().background(c.background)) {
        HorizontalDivider(color = c.hairline)
        BottomRow(items.map { it.label }, maxPlace = 144.dp) { labelSize, places ->
            items.forEachIndexed { index, action ->
                val hint = action.disabledHint
                LabelledIcon(
                    icon = action.icon,
                    label = action.label,
                    labelSize = labelSize,
                    tint = if (hint == null) c.foreground else c.mutedForeground.copy(alpha = DISABLED_ALPHA),
                    modifier = Modifier
                        .testTag(action.tag)
                        .width(places[index])
                        .clickable(enabled = hint == null, role = Role.Button, onClick = action.onClick)
                        .then(if (hint != null) Modifier.semantics { stateDescription = hint } else Modifier),
                )
            }
        }
    }
}

private const val MAX_ACTIONS = 4
private const val DISABLED_ALPHA = 0.38f

/** Above this font scale the words "Select all" would leave no room for the count. */
private const val LARGE_FONT = 1.3f

/** The top bar while selecting, as tall as [RevealTopBar]: ✕, the count ([title]), Select all. */
@Composable
fun HfpsSelectionBar(title: String, onClear: () -> Unit, onSelectAll: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth().heightIn(min = TopBarHeight).padding(horizontal = 4.dp).testTag(SelectionTags.BAR),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RevealIconButton(
            PhosphorRegular.X,
            stringResource(R.string.hfps_selection_clear),
            onClear,
            modifier = Modifier.testTag(SelectionTags.CLEAR),
        )
        Text(
            title,
            style = RevealTheme.typography.title,
            color = RevealTheme.colors.foreground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).padding(horizontal = 4.dp).semantics { heading() },
        )
        val all = stringResource(R.string.hfps_select_all)
        if (LocalDensity.current.fontScale > LARGE_FONT) {
            RevealIconButton(
                PhosphorRegular.SelectionAll,
                all,
                onSelectAll,
                modifier = Modifier.testTag(SelectionTags.ALL),
            )
        } else {
            GhostButton(all, onSelectAll, modifier = Modifier.testTag(SelectionTags.ALL))
        }
    }
}
