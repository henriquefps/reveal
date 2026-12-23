package dev.hfps.reveal.feature.settings.editing

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.hfps.reveal.data.export.Authorship
import dev.hfps.reveal.data.export.ExportPreferences
import dev.hfps.reveal.data.xmp.XmpPreferences
import dev.hfps.reveal.designsystem.components.HfpsGroup
import dev.hfps.reveal.feature.settings.ChoiceRow
import dev.hfps.reveal.feature.settings.R
import dev.hfps.reveal.feature.settings.SettingsPage
import dev.hfps.reveal.feature.settings.TextRow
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

    val authorship: StateFlow<Authorship> = preferences.authorship

    fun setAuthorship(value: Authorship) = preferences.setAuthorship(value)
}

/** Test tags of "Editing and XMP". */
object EditingTags {
    const val SCREEN = "editing_screen"
    const val AUTHOR = "settings_author"
    const val COPYRIGHT = "settings_copyright"
    const val XMP_READ = "settings_xmp_read"

    fun xmpRead(on: Boolean) = "settings_xmp_read_$on"
}

@Composable
fun EditingScreen(
    onBack: (() -> Unit)?,
    modifier: Modifier = Modifier,
    viewModel: EditingViewModel = hiltViewModel(),
) {
    val readEdits by viewModel.readEdits.collectAsStateWithLifecycle()
    val authorship by viewModel.authorship.collectAsStateWithLifecycle()
    EditingContent(
        readEdits = readEdits,
        onReadEdits = viewModel::setReadEdits,
        author = authorship.author,
        copyright = authorship.copyright,
        onAuthor = { viewModel.setAuthorship(authorship.copy(author = it)) },
        onCopyright = { viewModel.setAuthorship(authorship.copy(copyright = it)) },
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
    onBack: (() -> Unit)?,
    modifier: Modifier = Modifier,
    onReadEdits: (Boolean) -> Unit = {},
    onAuthor: (String) -> Unit = {},
    onCopyright: (String) -> Unit = {},
) {
    SettingsPage(
        title = stringResource(R.string.editing_title),
        onBack = onBack,
        tag = EditingTags.SCREEN,
        modifier = modifier,
    ) {
        HfpsGroup {
            ChoiceRow(
                title = stringResource(R.string.settings_xmp_read),
                options = listOf(true, false),
                selected = readEdits,
                label = { stringResource(if (it) R.string.settings_on else R.string.settings_off) },
                detail = { if (it) stringResource(R.string.settings_xmp_read_note) else null },
                hint = stringResource(R.string.settings_xmp_note),
                onSelect = onReadEdits,
                tag = EditingTags.XMP_READ,
                optionTag = EditingTags::xmpRead,
            )
            TextRow(
                title = stringResource(R.string.settings_author),
                value = author,
                hint = stringResource(R.string.settings_authorship_note),
                onSave = onAuthor,
                tag = EditingTags.AUTHOR,
            )
            TextRow(
                title = stringResource(R.string.settings_copyright),
                value = copyright,
                hint = stringResource(R.string.settings_authorship_note),
                onSave = onCopyright,
                tag = EditingTags.COPYRIGHT,
            )
        }
    }
}
