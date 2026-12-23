package dev.hfps.reveal.designsystem.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.hfps.reveal.designsystem.theme.RevealTheme

private val ButtonHeight = 44.dp
private val ButtonPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)

/**
 * Filled accent button: the one primary action of a screen or sheet ("Export"). A full-width one whose text can wrap at
 * large font sizes passes [textAlign] centre. [contentPadding] is narrower only in a phone's top bar.
 */
@Composable
fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    textAlign: TextAlign? = null,
    contentPadding: PaddingValues = ButtonPadding,
) {
    val c = RevealTheme.colors
    RevealButton(
        text = text,
        onClick = onClick,
        modifier = modifier,
        icon = icon,
        enabled = enabled,
        colors = ButtonDefaults.buttonColors(
            containerColor = c.primary,
            contentColor = c.primaryForeground,
            disabledContainerColor = c.muted,
            disabledContentColor = c.mutedForeground,
        ),
        border = null,
        textAlign = textAlign,
        contentPadding = contentPadding,
    )
}

/** Neutral filled button with a hairline border. */
@Composable
fun SecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    contentPadding: PaddingValues = ButtonPadding,
) {
    val c = RevealTheme.colors
    RevealButton(
        text = text,
        onClick = onClick,
        modifier = modifier,
        icon = icon,
        enabled = enabled,
        colors = ButtonDefaults.buttonColors(
            containerColor = c.secondary,
            contentColor = c.secondaryForeground,
            disabledContainerColor = c.muted,
            disabledContentColor = c.mutedForeground,
        ),
        border = BorderStroke(1.dp, c.hairline),
        contentPadding = contentPadding,
    )
}

/** Filled red button: the confirm of a destructive action ("Unpair", "Clear cache"). */
@Composable
fun DestructiveButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
) {
    val c = RevealTheme.colors
    RevealButton(
        text = text,
        onClick = onClick,
        modifier = modifier,
        icon = icon,
        enabled = enabled,
        colors = ButtonDefaults.buttonColors(
            containerColor = c.destructive,
            // Material's onError: near-white on the light red, the near-black background on the dark one.
            contentColor = c.primaryForeground,
            disabledContainerColor = c.muted,
            disabledContentColor = c.mutedForeground,
        ),
        border = null,
    )
}

/** Text-only button for tertiary actions ("Cancel", "Reset"). */
@Composable
fun GhostButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
) {
    val c = RevealTheme.colors
    RevealButton(
        text = text,
        onClick = onClick,
        modifier = modifier,
        icon = icon,
        enabled = enabled,
        colors = ButtonDefaults.buttonColors(
            containerColor = Color.Transparent,
            contentColor = c.foreground,
            disabledContainerColor = Color.Transparent,
            disabledContentColor = c.mutedForeground,
        ),
        border = null,
    )
}

@Composable
private fun RevealButton(
    text: String,
    onClick: () -> Unit,
    colors: ButtonColors,
    border: BorderStroke?,
    icon: ImageVector?,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    textAlign: TextAlign? = null,
    contentPadding: PaddingValues = ButtonPadding,
) {
    Button(
        onClick = onClick,
        modifier = modifier.defaultMinSize(minHeight = ButtonHeight),
        enabled = enabled,
        shape = RevealTheme.shapes.control,
        colors = colors,
        border = border,
        elevation = null,
        contentPadding = contentPadding,
    ) {
        ButtonContent(text = text, icon = icon, textAlign = textAlign)
    }
}

@Composable
private fun RowScope.ButtonContent(text: String, icon: ImageVector?, textAlign: TextAlign?) {
    if (icon != null) {
        Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(8.dp))
    }
    Text(text = text, style = RevealTheme.typography.uiMedium, textAlign = textAlign)
}
