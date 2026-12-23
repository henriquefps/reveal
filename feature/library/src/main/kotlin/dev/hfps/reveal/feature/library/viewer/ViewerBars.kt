package dev.hfps.reveal.feature.library.viewer

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.hfps.reveal.data.model.PickFlag
import dev.hfps.reveal.designsystem.components.HfpsMenu
import dev.hfps.reveal.designsystem.components.HfpsMenuItem
import dev.hfps.reveal.designsystem.components.LARGE_FONT_SCALE
import dev.hfps.reveal.designsystem.components.PrimaryButton
import dev.hfps.reveal.designsystem.components.RevealIconButton
import dev.hfps.reveal.designsystem.components.RevealTopBar
import dev.hfps.reveal.designsystem.components.SecondaryButton
import dev.hfps.reveal.designsystem.icons.PhosphorFill
import dev.hfps.reveal.designsystem.icons.PhosphorRegular
import dev.hfps.reveal.designsystem.shell.MessagePill
import dev.hfps.reveal.designsystem.theme.RevealTheme
import dev.hfps.reveal.feature.library.ConflictTags
import dev.hfps.reveal.feature.library.R
import dev.hfps.reveal.feature.library.TwoPaneMinWidth

/** What the viewer's bars say of the page on screen. */
@Immutable
data class ViewerBarsState(
    val name: String = "",
    /** The name of a later version (a virtual copy); null for the photo's first one. */
    val copyName: String? = null,
    val position: Int = 1,
    val total: Int = 1,
    /** Null until the photo is known: there is nothing to rate yet. */
    val rating: Int? = null,
    val flag: PickFlag = PickFlag.NONE,
    /** False in Hoard's trash (ADR 0018 "R1"). */
    val canEdit: Boolean = true,
    val conflict: Boolean = false,
    /** The information is beside the photo (a wide window). */
    val infoOpen: Boolean = false,
)

/** Everything the viewer's bars can ask for. */
@Immutable
data class ViewerBarsActions(
    val onBack: () -> Unit = {},
    val onInfo: () -> Unit = {},
    val onVersions: () -> Unit = {},
    val onResolve: () -> Unit = {},
    val onRate: (Int) -> Unit = {},
    val onFlag: (PickFlag) -> Unit = {},
    val onEdit: () -> Unit = {},
)

/**
 * The viewer's bars over its [photo] (ADR 0028 B), which fills the screen whether they are [visible] or not: at the top
 * back, the file name with "2 of 17" under it, Info and ⋯; at the bottom reject, stars and pick, and Edit under them. A
 * short window (a phone in landscape) and a wide one (a tablet) have it all in one row.
 */
@Composable
fun ViewerBars(
    state: ViewerBarsState,
    actions: ViewerBarsActions,
    modifier: Modifier = Modifier,
    visible: Boolean = true,
    photo: @Composable BoxScope.() -> Unit,
) {
    BoxWithConstraints(modifier.fillMaxSize()) {
        photo()
        Column(Modifier.align(Alignment.TopCenter)) {
            AnimatedVisibility(visible, enter = fadeIn(), exit = fadeOut()) { TopBar(state, actions) }
            // Under the top bar, or under the status bar while the bars are hidden.
            MessagePill(if (visible) Modifier else Modifier.windowInsetsPadding(topInsets()))
        }
        val oneRow = maxHeight < SHORT_HEIGHT || maxWidth >= TwoPaneMinWidth
        AnimatedVisibility(
            visible && state.rating != null,
            Modifier.align(Alignment.BottomCenter),
            enter = fadeIn(),
            exit = fadeOut(),
        ) { BottomBar(state, actions, oneRow) }
    }
}

@Composable
private fun topInsets() = WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)

@Composable
private fun TopBar(state: ViewerBarsState, actions: ViewerBarsActions) {
    val position = stringResource(R.string.viewer_position, state.position, state.total)
    Box(
        Modifier.background(RevealTheme.colors.background.copy(alpha = BAR_ALPHA)).windowInsetsPadding(topInsets()),
    ) {
        RevealTopBar(
            title = state.name,
            titleStyle = RevealTheme.typography.mono,
            titleIsFileName = true,
            subtitle = listOfNotNull(position, state.copyName).joinToString(" · "),
            onBack = actions.onBack,
            backContentDescription = stringResource(R.string.library_back),
        ) {
            RevealIconButton(
                icon = if (state.infoOpen) PhosphorFill.Info else PhosphorRegular.Info,
                contentDescription = stringResource(R.string.info_title),
                onClick = actions.onInfo,
                active = state.infoOpen,
                modifier = Modifier.testTag(ViewerTags.INFO),
            )
            More(state, actions)
        }
    }
}

@Composable
private fun More(state: ViewerBarsState, actions: ViewerBarsActions) {
    var open by remember { mutableStateOf(false) }
    Box {
        RevealIconButton(
            icon = PhosphorRegular.DotsThree,
            contentDescription = stringResource(R.string.library_menu),
            onClick = { open = true },
            modifier = Modifier.testTag(ViewerTags.MORE),
        )
        HfpsMenu(open, { open = false }) {
            HfpsMenuItem(
                PhosphorRegular.Stack,
                stringResource(R.string.versions_title),
                {
                    open = false
                    actions.onVersions()
                },
                Modifier.testTag(ViewerTags.VERSIONS),
            )
            if (state.conflict) {
                HfpsMenuItem(
                    PhosphorRegular.GitBranch,
                    stringResource(R.string.viewer_resolve_conflict),
                    {
                        open = false
                        actions.onResolve()
                    },
                    Modifier.testTag(ViewerTags.MENU_RESOLVE),
                )
            }
        }
    }
}

@Composable
private fun BottomBar(state: ViewerBarsState, actions: ViewerBarsActions, oneRow: Boolean) {
    Box(
        Modifier
            .fillMaxWidth()
            .background(RevealTheme.colors.background.copy(alpha = BAR_ALPHA))
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal))
            .padding(horizontal = 8.dp, vertical = if (oneRow) 4.dp else 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (oneRow) {
            // One row where it fits (a conflict beside the open information does not).
            FlowRow(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                Culling(state, actions)
                Buttons(state, actions)
            }
        } else {
            Column(Modifier.widthIn(max = BAR_WIDTH), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Culling(state, actions, Modifier.fillMaxWidth(), Arrangement.SpaceBetween)
                Buttons(state, actions, Modifier.fillMaxWidth().padding(horizontal = 8.dp), fill = true)
            }
        }
    }
}

/** Reject, the stars and pick, with the icons and words of the grid's Rate sheet; what is set is filled. */
@Composable
private fun Culling(
    state: ViewerBarsState,
    actions: ViewerBarsActions,
    modifier: Modifier = Modifier,
    // Room between a flag and the stars: a slip must not reject a photo.
    arrangement: Arrangement.Horizontal = Arrangement.spacedBy(20.dp),
) {
    val colors = RevealTheme.colors
    val rating = state.rating ?: 0

    @Composable
    fun Flag(flag: PickFlag, icon: ImageVector, label: Int, tag: String) {
        val on = state.flag == flag
        RevealIconButton(
            icon = icon,
            contentDescription = stringResource(label),
            onClick = { actions.onFlag(if (on) PickFlag.NONE else flag) },
            selected = on,
            tint = when {
                !on -> colors.foreground
                flag == PickFlag.REJECT -> colors.destructive
                else -> colors.primary
            },
            modifier = Modifier.testTag(tag),
        )
    }
    Row(modifier, horizontalArrangement = arrangement, verticalAlignment = Alignment.CenterVertically) {
        Flag(
            PickFlag.REJECT,
            if (state.flag == PickFlag.REJECT) PhosphorFill.XCircle else PhosphorRegular.XCircle,
            R.string.library_action_reject,
            ViewerTags.REJECT,
        )
        Row {
            for (n in 1..MAX_STARS) {
                RevealIconButton(
                    icon = if (rating >= n) PhosphorFill.Star else PhosphorRegular.Star,
                    contentDescription = pluralStringResource(R.plurals.library_stars, n, n),
                    onClick = { actions.onRate(if (rating == n) 0 else n) },
                    selected = rating == n,
                    tint = if (rating >= n) colors.warning else colors.foreground,
                    modifier = Modifier.testTag(ViewerTags.star(n)),
                )
            }
        }
        Flag(
            PickFlag.PICK,
            if (state.flag == PickFlag.PICK) PhosphorFill.CheckCircle else PhosphorRegular.CheckCircle,
            R.string.library_action_pick,
            ViewerTags.PICK,
        )
    }
}

/** A conflict's button and Edit, side by side; [fill]: as wide as the bar, one under the other with large fonts. */
@Composable
private fun Buttons(
    state: ViewerBarsState,
    actions: ViewerBarsActions,
    modifier: Modifier = Modifier,
    fill: Boolean = false,
) {
    val stacked = fill && LocalDensity.current.fontScale > LARGE_FONT_SCALE
    FlowRow(
        modifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        maxItemsInEachRow = if (stacked) 1 else 2,
    ) {
        val each = if (fill) Modifier.weight(1f) else Modifier
        if (state.conflict) {
            SecondaryButton(
                text = stringResource(R.string.viewer_resolve_conflict),
                onClick = actions.onResolve,
                modifier = each.testTag(ConflictTags.VIEWER_RESOLVE),
            )
        }
        if (state.canEdit) {
            PrimaryButton(
                text = stringResource(R.string.viewer_edit),
                onClick = actions.onEdit,
                icon = PhosphorRegular.PencilSimple,
                textAlign = TextAlign.Center,
                modifier = each.testTag(ViewerTags.EDIT),
            )
        }
    }
}

/** "2 of 17" reads over a white sky (4.5:1). */
private const val BAR_ALPHA = 0.88f
private const val MAX_STARS = 5

/** Up to this height the bottom bar is one row (the navigation is a rail up to it too). */
internal val SHORT_HEIGHT = 500.dp

/** Between a phone and a tablet (an unfolded foldable) the marks and Edit stay together, in the middle. */
private val BAR_WIDTH = 480.dp
