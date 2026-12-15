package dev.hfps.reveal.feature.settings.editing

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.hfps.reveal.data.export.Authorship
import dev.hfps.reveal.data.export.ExportPreferences
import dev.hfps.reveal.data.xmp.XmpPreferences
import dev.hfps.reveal.designsystem.components.HfpsFootnote
import dev.hfps.reveal.designsystem.components.HfpsGroup
import dev.hfps.reveal.designsystem.components.HfpsSwitchRow
import dev.hfps.reveal.feature.settings.GroupTextField
import dev.hfps.reveal.feature.settings.R
import dev.hfps.reveal.feature.settings.SettingsPage
import javax.inject.Inject
import kotlinx.coroutines.flow.StateFlow

/** "Editing and XMP": edits read from XMP sidecars (ADR 0026), the author and copyright exports write (ADR 0009). */
@HiltViewModel
class EditingViewModel @Inject constructor(
    private val preferences: ExportPreferences,
    private val xmp: XmpPreferences,
) : ViewModel() {
    val readEdits: StateFlow<Boolean> = xmp.readEdits

    fun setReadEdits(on: Boolean) = xmp.setReadEdits(on)

    val authorship: Authorship get() = preferences.authorship.value

    fun setAuthorship(value: Authorship) = preferences.setAuthorship(value)
}

/** Test tags of "Editing and XMP". */
object EditingTags {
    const val SCREEN = "editing_screen"
    const val AUTHOR = "settings_author"
    const val COPYRIGHT = "settings_copyright"
    const val XMP_NOTE = "settings_xmp_note"
    const val XMP_READ = "settings_xmp_read"
}

@Composable
fun EditingScreen(onBack: () -> Unit, modifier: Modifier = Modifier, viewModel: EditingViewModel = hiltViewModel()) {
    val readEdits by viewModel.readEdits.collectAsStateWithLifecycle()
    var author by rememberSaveable { mutableStateOf(viewModel.authorship.author) }
    var copyright by rememberSaveable { mutableStateOf(viewModel.authorship.copyright) }
    fun save() = viewModel.setAuthorship(Authorship(author, copyright))
    EditingContent(
        readEdits = readEdits,
        onReadEdits = viewModel::setReadEdits,
        author = author,
        copyright = copyright,
        onAuthor = {
            author = it
            save()
        },
        onCopyright = {
            copyright = it
            save()
        },
        onBack = onBack,
        modifier = modifier,
    )
}

/** Stateless "Editing and XMP" (screenshots, tests). */
@Composable
fun EditingContent(
    readEdits: Boolean,
    author: String,
    copyright: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    onReadEdits: (Boolean) -> Unit = {},
    onAuthor: (String) -> Unit = {},
    onCopyright: (String) -> Unit = {},
) {
    SettingsPage(
        title = stringResource(R.string.editing_title),
        intro = stringResource(R.string.editing_intro),
        onBack = onBack,
        tag = EditingTags.SCREEN,
        modifier = modifier,
    ) {
        HfpsGroup(title = stringResource(R.string.settings_section_xmp)) {
            HfpsSwitchRow(
                title = stringResource(R.string.settings_xmp_read),
                subtitle = stringResource(R.string.settings_xmp_read_note),
                checked = readEdits,
                onCheckedChange = onReadEdits,
                modifier = Modifier.testTag(EditingTags.XMP_READ),
            )
        }
        HfpsFootnote(stringResource(R.string.settings_xmp_note), Modifier.testTag(EditingTags.XMP_NOTE))

        HfpsGroup(
            title = stringResource(R.string.settings_export),
            footnote = stringResource(R.string.settings_authorship_note),
        ) {
            Column(Modifier.padding(bottom = 8.dp)) {
                GroupTextField(
                    label = stringResource(R.string.settings_author),
                    value = author,
                    onChange = { onAuthor(it.take(MAX_LENGTH)) },
                    tag = EditingTags.AUTHOR,
                )
                GroupTextField(
                    label = stringResource(R.string.settings_copyright),
                    value = copyright,
                    onChange = { onCopyright(it.take(MAX_LENGTH)) },
                    tag = EditingTags.COPYRIGHT,
                )
            }
        }
    }
}

private const val MAX_LENGTH = 120
