package dev.hfps.reveal.feature.settings

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.hfps.reveal.designsystem.components.HfpsGroupedScaffold
import dev.hfps.reveal.designsystem.components.RevealTopBar
import dev.hfps.reveal.designsystem.theme.RevealTheme

/**
 * A Settings page (ADR 0005 "Grouped structure"): the top bar with [title] and back, the page's one-line [intro], then
 * its `HfpsGroup`s in one scrolling column. The destructive action, if any, is the last group, alone.
 */
@Composable
internal fun SettingsPage(
    title: String,
    intro: String,
    onBack: () -> Unit,
    tag: String,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    HfpsGroupedScaffold(
        modifier = modifier.testTag(tag),
        topBar = {
            RevealTopBar(
                title = title,
                onBack = onBack,
                backContentDescription = stringResource(R.string.settings_back),
            )
        },
        intro = intro,
        content = content,
    )
}

/** A text field inside a group's card (pairing link, author, copyright): no box, the hairline underneath. */
@Composable
internal fun GroupTextField(
    label: String,
    value: String,
    onChange: (String) -> Unit,
    tag: String,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
) {
    val c = RevealTheme.colors
    TextField(
        value = value,
        onValueChange = onChange,
        singleLine = true,
        label = { Text(label, style = RevealTheme.typography.ui) },
        placeholder = placeholder?.let { { Text(it, style = RevealTheme.typography.ui) } },
        textStyle = RevealTheme.typography.body.copy(color = c.foreground),
        colors = TextFieldDefaults.colors(
            focusedContainerColor = Color.Transparent,
            unfocusedContainerColor = Color.Transparent,
            focusedIndicatorColor = c.primary,
            unfocusedIndicatorColor = c.input,
            cursorColor = c.primary,
            focusedLabelColor = c.mutedForeground,
            unfocusedLabelColor = c.mutedForeground,
            focusedPlaceholderColor = c.mutedForeground,
            unfocusedPlaceholderColor = c.mutedForeground,
        ),
        modifier = modifier.fillMaxWidth().padding(horizontal = 4.dp).testTag(tag),
    )
}
