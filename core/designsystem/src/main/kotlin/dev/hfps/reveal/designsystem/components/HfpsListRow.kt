package dev.hfps.reveal.designsystem.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import dev.hfps.reveal.designsystem.icons.PhosphorRegular
import dev.hfps.reveal.designsystem.theme.RevealTheme

/** A row's leading icon size, and the gap between a row's parts. */
val RowIconSize = 20.dp
private val RowGap = 12.dp

/** Where a row leads: [Screen] (chevron) or [External] (leaves the app). No mark: an action done in place. */
enum class RowMark { Screen, External }

/** [Action]: an action done in place, in the accent colour. [Danger]: destructive (remove, reset, sign out), red. */
enum class RowTone { Normal, Action, Danger }

/**
 * A row of an [HfpsGroup]: an optional leading [icon] (Phosphor regular, 20dp, muted) or custom [leading] content
 * [leadingWidth] wide, the [title] with an optional muted [subtitle] (one line saying what it does), the current
 * [value] (muted, at the end) and the [mark]. A navigation row: icon, title, value, [RowMark.Screen]. The whole row
 * is the target when [onClick] is set; [trailing] adds controls after the value (icon buttons), [supporting] content
 * under the subtitle (a status line, a bar, a button). The title wraps, never cut: at large font sizes a label must
 * stay readable, and the value goes under it. [enabled] false (an action that is busy, a setting that does not apply)
 * mutes the whole row and announces it disabled. A row without [onClick] is one TalkBack item.
 */
@Composable
fun HfpsListRow(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    icon: ImageVector? = null,
    iconTint: Color? = null,
    value: String? = null,
    mark: RowMark? = null,
    tone: RowTone = RowTone.Normal,
    onClick: (() -> Unit)? = null,
    onClickLabel: String? = null,
    leading: (@Composable () -> Unit)? = null,
    leadingWidth: Dp = RowIconSize,
    enabled: Boolean = true,
    trailing: (@Composable RowScope.() -> Unit)? = null,
    supporting: (@Composable ColumnScope.() -> Unit)? = null,
) {
    val c = RevealTheme.colors
    val lead = leading ?: icon?.let {
        {
            Icon(
                it,
                contentDescription = null,
                tint = iconColor(tone, enabled, iconTint),
                modifier = Modifier.size(RowIconSize),
            )
        }
    }
    val valueColor = if (enabled) c.mutedForeground else c.mutedForeground.copy(alpha = DISABLED_ALPHA)
    val valueUnder = LocalDensity.current.fontScale > LARGE_FONT_SCALE
    RowFrame(
        modifier = modifier.rowTarget(onClick, onClickLabel, enabled),
        title = title,
        subtitle = subtitle,
        titleColor = titleColor(tone, enabled),
        enabled = enabled,
        leading = lead,
        leadingWidth = leadingWidth,
        titleWeight = if (tone == RowTone.Action) FontWeight.Medium else null,
        supporting = if (value != null && valueUnder) {
            {
                Text(value, style = RevealTheme.typography.body, color = valueColor)
                if (supporting != null) supporting()
            }
        } else {
            supporting
        },
    ) {
        if (value != null && !valueUnder) {
            Text(
                value,
                style = RevealTheme.typography.body,
                color = valueColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.widthIn(max = 200.dp),
            )
        }
        trailing?.invoke(this)
        when (mark) {
            RowMark.Screen -> MarkIcon(PhosphorRegular.CaretRight)
            RowMark.External -> MarkIcon(PhosphorRegular.ArrowUpRight)
            null -> Unit
        }
    }
}

/** The whole row as the target of [onClick]; without one, the row is one TalkBack item. */
private fun Modifier.rowTarget(onClick: (() -> Unit)?, onClickLabel: String?, enabled: Boolean): Modifier = when {
    onClick != null -> clickable(enabled = enabled, role = Role.Button, onClickLabel = onClickLabel, onClick = onClick)
    enabled -> semantics(mergeDescendants = true) {}
    else -> semantics(mergeDescendants = true) { disabled() }
}

@Composable
private fun titleColor(tone: RowTone, enabled: Boolean): Color {
    val c = RevealTheme.colors
    return when {
        !enabled -> c.mutedForeground
        tone == RowTone.Action -> c.primary
        tone == RowTone.Danger -> c.destructive
        else -> c.cardForeground
    }
}

@Composable
private fun iconColor(tone: RowTone, enabled: Boolean, tint: Color?): Color {
    val c = RevealTheme.colors
    return when {
        !enabled -> c.mutedForeground.copy(alpha = DISABLED_ALPHA)
        tint != null -> tint
        tone == RowTone.Danger -> c.destructive
        else -> c.mutedForeground
    }
}

/** An on/off setting: [title], one line saying what changes, and a switch; the whole row toggles. */
@Composable
fun HfpsSwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    enabled: Boolean = true,
) {
    RowFrame(
        modifier = modifier.toggleable(
            value = checked,
            enabled = enabled,
            role = Role.Switch,
            onValueChange = onCheckedChange,
        ),
        title = title,
        subtitle = subtitle,
        titleColor = if (enabled) RevealTheme.colors.cardForeground else RevealTheme.colors.mutedForeground,
        enabled = enabled,
    ) { HfpsSwitch(checked, enabled) }
}

/** The switch drawn by [HfpsSwitchRow]: 44x26 track, the accent when on; `muted` tracks when disabled. */
@Composable
private fun HfpsSwitch(on: Boolean, enabled: Boolean) {
    val c = RevealTheme.colors
    val x by animateDpAsState(if (on) 18.dp else 0.dp, label = "thumb")
    val off = lerp(c.card, c.mutedForeground, HANDLE_MIX)
    val track = when {
        !enabled -> c.muted
        on -> c.primary
        else -> off
    }
    val thumb = when {
        !enabled -> c.mutedForeground.copy(alpha = DISABLED_ALPHA)
        on -> c.primaryForeground
        c.isDark -> c.foreground
        else -> c.card
    }
    Box(
        Modifier
            .size(44.dp, 26.dp)
            .background(track, CircleShape)
            .padding(3.dp),
    ) {
        Box(
            Modifier
                .offset { IntOffset(x.roundToPx(), 0) }
                .size(20.dp)
                .shadow(1.dp, CircleShape)
                .background(thumb, CircleShape),
        )
    }
}

@Composable
private fun MarkIcon(icon: ImageVector) {
    Icon(icon, contentDescription = null, tint = RevealTheme.colors.mutedForeground, modifier = Modifier.size(16.dp))
}

/**
 * The frame every group row shares (Orca Agents' `.opt`): at least 48dp, 15dp side padding, 8dp vertical, 12dp
 * between the parts; title 15sp, subtitle 13sp muted. Tells its [HfpsGroup] where the divider above it starts.
 */
@Composable
internal fun RowFrame(
    title: String,
    subtitle: String?,
    titleColor: Color,
    modifier: Modifier = Modifier,
    leading: (@Composable () -> Unit)? = null,
    leadingWidth: Dp = RowIconSize,
    titleWeight: FontWeight? = null,
    enabled: Boolean = true,
    supporting: (@Composable ColumnScope.() -> Unit)? = null,
    end: @Composable RowScope.() -> Unit,
) {
    val subtitleColor = RevealTheme.colors.mutedForeground.let { if (enabled) it else it.copy(alpha = DISABLED_ALPHA) }
    val inset = if (leading != null) RowPadding + leadingWidth + RowGap else RowPadding
    Row(
        modifier = DividerInset(inset)
            .then(modifier)
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp)
            .padding(horizontal = RowPadding, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(RowGap),
    ) {
        if (leading != null) Box(Modifier.width(leadingWidth), contentAlignment = Alignment.Center) { leading() }
        Column(Modifier.weight(1f)) {
            Text(
                title,
                style = RevealTheme.typography.body.copy(fontWeight = titleWeight),
                color = titleColor,
            )
            if (subtitle != null) {
                Text(
                    subtitle,
                    style = RevealTheme.typography.small,
                    color = subtitleColor,
                    modifier = Modifier.padding(top = 1.dp),
                )
            }
            supporting?.invoke(this)
        }
        end()
    }
}

/** Above this font scale a row's value goes under its title, and side-by-side choices go one under the other. */
const val LARGE_FONT_SCALE = 1.3f

/** How much of the muted colour a disabled row's secondary parts keep (Material's disabled content alpha). */
private const val DISABLED_ALPHA = 0.38f
