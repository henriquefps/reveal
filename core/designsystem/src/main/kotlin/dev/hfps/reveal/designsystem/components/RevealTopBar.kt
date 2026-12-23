package dev.hfps.reveal.designsystem.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.hfps.reveal.designsystem.icons.PhosphorRegular
import dev.hfps.reveal.designsystem.theme.RevealTheme

/** Height of the hfps header (`--header-height`). */
val TopBarHeight: Dp = 56.dp

/**
 * The hfps header: 56dp, transparent so it sits on `background`, no bottom border. Back control (when [onBack] is set)
 * + [title], with a muted [subtitle] under it, + [actions]. [titleIsFileName] shortens the title in the middle, keeping
 * the extension. Insets are applied by `RevealScaffold`.
 */
@Composable
fun RevealTopBar(
    title: String,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    backContentDescription: String = "",
    titleStyle: TextStyle = RevealTheme.typography.title,
    titleIsFileName: Boolean = false,
    subtitle: String? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = TopBarHeight)
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null) {
            RevealIconButton(
                icon = PhosphorRegular.ArrowLeft,
                contentDescription = backContentDescription,
                onClick = onBack,
            )
        } else {
            Spacer(Modifier.width(12.dp))
        }
        Column(
            Modifier
                .weight(1f)
                .padding(horizontal = 4.dp),
        ) {
            if (titleIsFileName) {
                FileNameText(
                    name = title,
                    style = titleStyle,
                    color = RevealTheme.colors.foreground,
                    modifier = Modifier.semantics { heading() },
                )
            } else {
                Text(
                    text = title,
                    style = titleStyle,
                    color = RevealTheme.colors.foreground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.semantics { heading() },
                )
            }
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = RevealTheme.typography.small,
                    color = RevealTheme.colors.mutedForeground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(0.dp),
            verticalAlignment = Alignment.CenterVertically,
            content = actions,
        )
    }
}
