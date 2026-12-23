package dev.hfps.reveal.feature.settings.appearance

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.hfps.reveal.designsystem.components.HfpsGroup
import dev.hfps.reveal.designsystem.components.HfpsListRow
import dev.hfps.reveal.designsystem.components.LARGE_FONT_SCALE
import dev.hfps.reveal.designsystem.theme.RevealTheme
import dev.hfps.reveal.designsystem.theme.ThemeMode
import dev.hfps.reveal.feature.settings.ChoiceRow
import dev.hfps.reveal.feature.settings.R
import dev.hfps.reveal.feature.settings.SettingsPage
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

/** What "Appearance and language" shows. */
@Immutable
data class AppearanceUiState(
    val theme: ThemeMode = ThemeMode.System,
    val language: LanguageChoice = LanguageChoice.SYSTEM,
)

/** What "Appearance and language" can ask for. */
@Immutable
data class AppearanceActions(
    val onBack: (() -> Unit)? = {},
    val onTheme: (ThemeMode) -> Unit = {},
    val onLanguage: (LanguageChoice) -> Unit = {},
)

/** Test tags of "Appearance and language". */
object AppearanceTags {
    const val SCREEN = "appearance_screen"

    /** The theme's segmented control (its parts are [theme]). */
    const val THEME = "appearance_theme"

    /** The language's row (its sheet's options are [language]). */
    const val LANGUAGE = "appearance_language"

    fun theme(mode: ThemeMode) = "appearance_theme_${mode.name.lowercase()}"

    fun language(choice: LanguageChoice) = "appearance_language_${choice.name.lowercase()}"
}

@HiltViewModel
class AppearanceViewModel @Inject constructor(private val themes: ThemeModeStore, private val language: AppLanguage) :
    ViewModel() {
    val state: StateFlow<AppearanceUiState> = combine(themes.mode, language.choice, ::AppearanceUiState)
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(STOP_MS),
            AppearanceUiState(themes.mode.value, language.choice.value),
        )

    fun setTheme(mode: ThemeMode) = themes.set(mode)

    /** True when the activity must be recreated by the caller (Android 12 and older). */
    fun setLanguage(choice: LanguageChoice): Boolean = language.set(choice)

    fun refresh() = language.refresh()

    private companion object {
        const val STOP_MS = 5_000L
    }
}

@Composable
fun AppearanceScreen(
    onBack: (() -> Unit)?,
    modifier: Modifier = Modifier,
    viewModel: AppearanceViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.refresh() }
    AppearanceContent(
        state = state,
        actions = AppearanceActions(
            onBack = onBack,
            onTheme = { mode ->
                viewModel.setTheme(mode)
                // Android 10-11: the activity's night mode is overridden from the stored choice before its first
                // frame (MainActivity); a new choice takes a new activity. 12+ recreates it through the system.
                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) (context as? Activity)?.recreate()
            },
            onLanguage = { choice ->
                // Android 13+ recreates the activities itself; older versions read the choice in attachBaseContext.
                if (viewModel.setLanguage(choice)) (context as? Activity)?.recreate()
            },
        ),
        modifier = modifier,
    )
}

/** Stateless "Appearance and language" (screenshots, tests). */
@Composable
fun AppearanceContent(state: AppearanceUiState, actions: AppearanceActions, modifier: Modifier = Modifier) {
    SettingsPage(
        title = stringResource(R.string.appearance_title),
        onBack = actions.onBack,
        tag = AppearanceTags.SCREEN,
        modifier = modifier,
    ) {
        HfpsGroup {
            HfpsListRow(
                title = stringResource(R.string.appearance_theme),
                supporting = { ThemeSegments(state.theme) { if (it != state.theme) actions.onTheme(it) } },
            )
            ChoiceRow(
                title = stringResource(R.string.appearance_language),
                options = LanguageChoice.entries,
                selected = state.language,
                label = { stringResource(it.label()) },
                onSelect = actions.onLanguage,
                tag = AppearanceTags.LANGUAGE,
                optionTag = AppearanceTags::language,
                hint = stringResource(R.string.appearance_language_help),
            )
        }
    }
}

/** The theme as a three-part segmented control; one under the other with large fonts. */
@Composable
private fun ThemeSegments(selected: ThemeMode, onSelect: (ThemeMode) -> Unit) {
    val c = RevealTheme.colors
    val shape = RevealTheme.shapes.control
    val segment: @Composable (ThemeMode, Modifier) -> Unit = { mode, modifier ->
        val on = mode == selected
        Box(
            modifier
                .heightIn(min = 48.dp)
                .clip(shape)
                .background(if (on) c.primary else c.card)
                .selectable(selected = on, role = Role.RadioButton, onClick = { onSelect(mode) })
                .testTag(AppearanceTags.theme(mode)),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                stringResource(mode.label()),
                style = RevealTheme.typography.uiMedium,
                color = if (on) c.primaryForeground else c.cardForeground,
                textAlign = TextAlign.Center,
            )
        }
    }
    val frame = Modifier
        .fillMaxWidth()
        .padding(vertical = 8.dp)
        .border(1.dp, c.hairline, shape)
        .selectableGroup()
        .testTag(AppearanceTags.THEME)
    if (LocalDensity.current.fontScale > LARGE_FONT_SCALE) {
        Column(frame) { for (mode in ThemeMode.entries) segment(mode, Modifier.fillMaxWidth()) }
    } else {
        Row(frame) { for (mode in ThemeMode.entries) segment(mode, Modifier.weight(1f)) }
    }
}

/** A theme's name, as its segment and the list's Appearance value say it. */
internal fun ThemeMode.label(): Int = when (this) {
    ThemeMode.System -> R.string.appearance_theme_system
    ThemeMode.Light -> R.string.appearance_theme_light
    ThemeMode.Dark -> R.string.appearance_theme_dark
}

/** A language's name, as its row and its sheet say it (each in its own language). */
internal fun LanguageChoice.label(): Int = when (this) {
    LanguageChoice.SYSTEM -> R.string.appearance_language_system
    LanguageChoice.ENGLISH -> R.string.appearance_language_en
    LanguageChoice.PORTUGUESE_BRAZIL -> R.string.appearance_language_pt_br
}
