package dev.hfps.reveal.designsystem.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import dev.hfps.reveal.designsystem.theme.RevealTheme

/**
 * Asks for a name: the field ([label]) starts at [initial], selected, so typing replaces it; [confirm] is disabled
 * while it is blank. [onConfirm] gets the trimmed name; the caller closes the sheet. Tags: [tag] for the field,
 * `<tag>-confirm`.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Suppress("LongParameterList", "LongMethod")
@Composable
fun HfpsNameSheet(
    title: String,
    label: String,
    initial: String,
    confirm: String,
    cancel: String,
    tag: String,
    maxLength: Int,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var value by rememberSaveable(stateSaver = TextFieldValue.Saver) {
        mutableStateOf(TextFieldValue(initial, TextRange(0, initial.length)))
    }
    val name = value.text.trim()
    val focus = remember { FocusRequester() }
    val c = RevealTheme.colors
    HfpsBottomSheet(onDismissRequest = onDismiss, title = title, modifier = modifier) {
        Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
            OutlinedTextField(
                value = value,
                onValueChange = { value = it.copy(text = it.text.take(maxLength)) },
                label = { Text(label) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Sentences,
                    imeAction = ImeAction.Done,
                ),
                keyboardActions = KeyboardActions(onDone = { if (name.isNotEmpty()) onConfirm(name) }),
                textStyle = RevealTheme.typography.body,
                shape = RevealTheme.shapes.control,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = c.ring,
                    unfocusedBorderColor = c.input,
                    focusedLabelColor = c.primary,
                    unfocusedLabelColor = c.mutedForeground,
                    cursorColor = c.primary,
                    focusedTextColor = c.cardForeground,
                    unfocusedTextColor = c.cardForeground,
                ),
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp).focusRequester(focus).testTag(tag),
            )
        }
        HfpsSheetActions {
            SecondaryButton(cancel, onDismiss)
            PrimaryButton(
                confirm,
                { onConfirm(name) },
                Modifier.testTag("$tag-confirm"),
                enabled = name.isNotEmpty(),
            )
        }
        LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    }
}
