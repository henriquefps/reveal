@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package dev.hfps.reveal.feature.editor.sheets

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import dev.hfps.reveal.designsystem.components.HfpsBottomSheet
import dev.hfps.reveal.designsystem.components.HfpsConfirmSheet
import dev.hfps.reveal.designsystem.components.HfpsSheetActions
import dev.hfps.reveal.designsystem.components.PrimaryButton
import dev.hfps.reveal.designsystem.components.SecondaryButton
import dev.hfps.reveal.designsystem.theme.RevealTheme
import dev.hfps.reveal.feature.editor.R

/**
 * Asks for a name (a preset, a group, a mask, a snapshot): the field starts at [initial], selected, so typing replaces
 * it; [confirm] is disabled while it is blank. [onConfirm] gets the trimmed name and the sheet closes. Tags: [tag] for
 * the field, `<tag>-confirm`.
 */
@Suppress("LongParameterList")
@Composable
internal fun NameSheet(
    title: String,
    initial: String,
    confirm: String,
    tag: String,
    maxLength: Int,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var value by rememberSaveable(stateSaver = TextFieldValue.Saver) {
        mutableStateOf(TextFieldValue(initial, TextRange(0, initial.length)))
    }
    val name = value.text.trim()
    val focus = remember { FocusRequester() }
    fun save() {
        if (name.isEmpty()) return
        onDismiss()
        onConfirm(name)
    }
    EditorSheet(
        onDismissRequest = onDismiss,
        title = title,
        actions = {
            SecondaryButton(stringResource(R.string.editor_cancel), onDismiss)
            PrimaryButton(confirm, ::save, Modifier.testTag("$tag-confirm"), enabled = name.isNotEmpty())
        },
    ) {
        OutlinedTextField(
            value = value,
            onValueChange = { value = it.copy(text = it.text.take(maxLength)) },
            label = { Text(stringResource(R.string.editor_name)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Sentences,
                imeAction = ImeAction.Done,
            ),
            keyboardActions = KeyboardActions(onDone = { save() }),
            textStyle = RevealTheme.typography.body,
            shape = RevealTheme.shapes.control,
            colors = fieldColors(),
            modifier = Modifier.fillMaxWidth().padding(top = 12.dp).focusRequester(focus).testTag(tag),
        )
        LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    }
}

/** Confirms what deletes or forgets: the question, what happens to the photos ([detail]), Cancel, a red [confirm]. */
@Composable
internal fun DeleteSheet(
    title: String,
    detail: String,
    confirm: String,
    tag: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) = HfpsConfirmSheet(
    title = title,
    body = detail,
    confirmLabel = confirm,
    cancelLabel = stringResource(R.string.editor_cancel),
    onConfirm = {
        onDismiss()
        onConfirm()
    },
    onDismiss = onDismiss,
    confirmModifier = Modifier.testTag(tag),
    destructive = true,
)

/**
 * The editor's [HfpsBottomSheet]: its [content] scrolls when it is taller than the window, with the [actions] (Cancel,
 * then the confirm) always on screen under it.
 */
@Composable
internal fun EditorSheet(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    title: String? = null,
    subtitle: String? = null,
    actions: (@Composable RowScope.() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    HfpsBottomSheet(onDismissRequest = onDismissRequest, modifier = modifier, title = title, subtitle = subtitle) {
        Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()), content = content)
        if (actions != null) HfpsSheetActions(content = actions)
    }
}

/** A one-line text field of a sheet's form. */
@Suppress("LongParameterList")
@Composable
internal fun SheetTextField(
    label: String,
    value: String,
    onChange: (String) -> Unit,
    tag: String,
    maxLength: Int,
    modifier: Modifier = Modifier,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
) {
    OutlinedTextField(
        value = value,
        onValueChange = { onChange(it.take(maxLength)) },
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = keyboardOptions,
        textStyle = RevealTheme.typography.body,
        shape = RevealTheme.shapes.control,
        colors = fieldColors(),
        modifier = modifier.fillMaxWidth().padding(top = 12.dp).testTag(tag),
    )
}

@Composable
private fun fieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = RevealTheme.colors.ring,
    unfocusedBorderColor = RevealTheme.colors.input,
    focusedLabelColor = RevealTheme.colors.primary,
    unfocusedLabelColor = RevealTheme.colors.mutedForeground,
    cursorColor = RevealTheme.colors.primary,
    focusedTextColor = RevealTheme.colors.cardForeground,
    unfocusedTextColor = RevealTheme.colors.cardForeground,
)
