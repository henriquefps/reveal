package dev.hfps.reveal.designsystem.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import dev.hfps.reveal.designsystem.theme.RevealTheme

/** A menu over its button: `card` with a hairline, so that it stands out over a card too. */
@Composable
fun HfpsMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismissRequest,
        modifier = modifier,
        containerColor = RevealTheme.colors.card,
        shape = RevealTheme.shapes.control,
        border = BorderStroke(1.dp, RevealTheme.colors.hairline),
        content = content,
    )
}

/** An item of an [HfpsMenu]: its [icon] and, under the text, its [value]; [destructive] in red, apart at the end. */
@Composable
fun HfpsMenuItem(
    icon: ImageVector?,
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    value: String? = null,
    destructive: Boolean = false,
) {
    val c = RevealTheme.colors
    DropdownMenuItem(
        text = {
            Column {
                Text(text, style = RevealTheme.typography.ui)
                if (value != null) Text(value, style = RevealTheme.typography.small, color = c.mutedForeground)
            }
        },
        leadingIcon = icon?.let { { Icon(it, contentDescription = null) } },
        enabled = enabled,
        onClick = onClick,
        modifier = modifier,
        colors = if (destructive) {
            MenuDefaults.itemColors(textColor = c.destructive, leadingIconColor = c.destructive)
        } else {
            MenuDefaults.itemColors()
        },
    )
}
