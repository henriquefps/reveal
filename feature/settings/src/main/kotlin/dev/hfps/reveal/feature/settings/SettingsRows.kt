package dev.hfps.reveal.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import dev.hfps.reveal.designsystem.components.HfpsBottomSheet
import dev.hfps.reveal.designsystem.components.HfpsChoiceRow
import dev.hfps.reveal.designsystem.components.HfpsGroup
import dev.hfps.reveal.designsystem.components.HfpsGroupedScaffold
import dev.hfps.reveal.designsystem.components.HfpsIntro
import dev.hfps.reveal.designsystem.components.HfpsListRow
import dev.hfps.reveal.designsystem.components.HfpsSheetActions
import dev.hfps.reveal.designsystem.components.PrimaryButton
import dev.hfps.reveal.designsystem.components.RevealTopBar
import dev.hfps.reveal.designsystem.components.RowMark
import dev.hfps.reveal.designsystem.components.RowPadding
import dev.hfps.reveal.designsystem.components.SecondaryButton
import dev.hfps.reveal.designsystem.icons.PhosphorRegular
import dev.hfps.reveal.designsystem.theme.RevealTheme

/*
 * The page and the rows of Settings (ADR 0028 E): a title with its value at the end. What is worth explaining is in the
 * sheet the row opens, where the user decides.
 */

/** A Settings page: the top bar with [title] and back ([onBack] null: the list is next to it), then its groups. */
@Composable
fun SettingsPage(
    title: String,
    onBack: (() -> Unit)?,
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
        content = content,
    )
}

/**
 * A single choice: its [title] and the chosen option; a tap opens a sheet with the [options], [hint] over them and a
 * [detail] under those whose name is not enough. A tap on one applies it ([onSelect], only when it changes) and closes
 * the sheet.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun <T> ChoiceRow(
    title: String,
    options: List<T>,
    selected: T,
    label: @Composable (T) -> String,
    onSelect: (T) -> Unit,
    tag: String,
    optionTag: (T) -> String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    hint: String? = null,
    detail: @Composable (T) -> String? = { null },
) {
    var open by rememberSaveable { mutableStateOf(false) }
    HfpsListRow(
        title = title,
        value = label(selected),
        mark = RowMark.Screen,
        onClick = { open = true },
        enabled = enabled,
        modifier = modifier.testTag(tag),
    )
    if (open) {
        HfpsBottomSheet(onDismissRequest = { open = false }, title = title, subtitle = hint) {
            Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
                HfpsGroup(cardModifier = Modifier.selectableGroup()) {
                    for (option in options) {
                        HfpsChoiceRow(
                            label = label(option),
                            detail = detail(option),
                            selected = option == selected,
                            onSelect = {
                                open = false
                                if (option != selected) onSelect(option)
                            },
                            modifier = Modifier.testTag(optionTag(option)),
                        )
                    }
                }
            }
        }
    }
}

/** A text ([value], or "Not set"): its row opens a sheet with a field and [hint]; Save applies it. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TextRow(
    title: String,
    value: String,
    hint: String,
    onSave: (String) -> Unit,
    tag: String,
    modifier: Modifier = Modifier,
) {
    // What is typed; null: the sheet is closed. Kept out of the sheet, which is another one on a wide window.
    var draft by rememberSaveable { mutableStateOf<String?>(null) }
    HfpsListRow(
        title = title,
        value = value.ifBlank { stringResource(R.string.settings_not_set) },
        mark = RowMark.Screen,
        onClick = { draft = value },
        modifier = modifier.testTag(tag),
    )
    val text = draft
    if (text != null) {
        val save = {
            draft = null
            onSave(text.trim())
        }
        HfpsBottomSheet(onDismissRequest = { draft = null }, title = title, subtitle = hint) {
            Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
                HfpsGroup {
                    GroupTextField(
                        label = title,
                        value = text,
                        onChange = { draft = it.take(MAX_LENGTH) },
                        tag = SettingsTags.FIELD,
                        onDone = save,
                    )
                }
            }
            HfpsSheetActions {
                SecondaryButton(stringResource(R.string.sync_cancel), { draft = null })
                PrimaryButton(stringResource(R.string.settings_save), save, Modifier.testTag(SettingsTags.SAVE))
            }
        }
    }
}

/** A sheet that only says something: what a row's value means. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun InfoSheet(title: String, body: String, onDismiss: () -> Unit) {
    HfpsBottomSheet(onDismissRequest = onDismiss, title = title) {
        Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(top = 8.dp)) {
            HfpsIntro(body)
        }
    }
}

/** The one sentence a page may keep under a group: what is exposed, or what is broken or needs an action now. */
@Composable
internal fun SettingsWarning(text: String, modifier: Modifier = Modifier) {
    Row(
        modifier.padding(start = RowPadding, end = RowPadding, top = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(
            PhosphorRegular.Warning,
            contentDescription = null,
            tint = RevealTheme.colors.warning,
            modifier = Modifier.padding(top = 1.dp).size(16.dp),
        )
        Text(text, style = RevealTheme.typography.small, color = RevealTheme.colors.foreground)
    }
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
    onDone: (() -> Unit)? = null,
) {
    val c = RevealTheme.colors
    TextField(
        value = value,
        onValueChange = onChange,
        singleLine = true,
        label = { Text(label, style = RevealTheme.typography.ui) },
        placeholder = placeholder?.let { { Text(it, style = RevealTheme.typography.ui) } },
        textStyle = RevealTheme.typography.body.copy(color = c.foreground),
        keyboardOptions = if (onDone != null) KeyboardOptions(imeAction = ImeAction.Done) else KeyboardOptions.Default,
        keyboardActions = KeyboardActions(onDone = onDone?.let { { it() } }),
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

private const val MAX_LENGTH = 120
