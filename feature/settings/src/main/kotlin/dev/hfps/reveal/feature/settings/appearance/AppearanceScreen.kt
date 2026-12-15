package dev.hfps.reveal.feature.settings.appearance

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.hfps.reveal.designsystem.components.HfpsChoiceRow
import dev.hfps.reveal.designsystem.components.HfpsGroup
import dev.hfps.reveal.designsystem.theme.ThemeMode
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
    val onBack: () -> Unit = {},
    val onTheme: (ThemeMode) -> Unit = {},
    val onLanguage: (LanguageChoice) -> Unit = {},
)

/**
 * The groups of "Appearance and language", top to bottom. A new appearance setting (the hfps palettes: one more group
 * of choice rows) is one entry here and one branch in [AppearanceSectionContent].
 */
enum class AppearanceSection {
    THEME,
    LANGUAGE,
}

/** Test tags of "Appearance and language". */
object AppearanceTags {
    const val SCREEN = "appearance_screen"

    /** The Theme group's card (its choice rows are [theme]). */
    const val THEME = "appearance_theme"

    /** The Language group's card (its choice rows are [language]). */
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
    onBack: () -> Unit,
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
        intro = stringResource(R.string.appearance_intro),
        onBack = actions.onBack,
        tag = AppearanceTags.SCREEN,
        modifier = modifier,
    ) {
        for (section in AppearanceSection.entries) AppearanceSectionContent(section, state, actions)
    }
}

@Composable
private fun AppearanceSectionContent(section: AppearanceSection, state: AppearanceUiState, actions: AppearanceActions) {
    when (section) {
        AppearanceSection.THEME -> HfpsGroup(
            title = stringResource(R.string.appearance_theme),
            footnote = stringResource(R.string.appearance_theme_help),
            cardModifier = Modifier.selectableGroup().testTag(AppearanceTags.THEME),
        ) {
            for (mode in ThemeMode.entries) {
                HfpsChoiceRow(
                    label = stringResource(mode.label()),
                    detail = if (mode ==
                        ThemeMode.System
                    ) {
                        stringResource(R.string.appearance_theme_system_detail)
                    } else {
                        null
                    },
                    selected = state.theme == mode,
                    onSelect = { if (state.theme != mode) actions.onTheme(mode) },
                    modifier = Modifier.testTag(AppearanceTags.theme(mode)),
                )
            }
        }

        AppearanceSection.LANGUAGE -> HfpsGroup(
            title = stringResource(R.string.appearance_language),
            footnote = stringResource(R.string.appearance_language_help),
            cardModifier = Modifier.selectableGroup().testTag(AppearanceTags.LANGUAGE),
        ) {
            for (choice in LanguageChoice.entries) {
                HfpsChoiceRow(
                    label = stringResource(choice.label()),
                    selected = state.language == choice,
                    onSelect = { if (state.language != choice) actions.onLanguage(choice) },
                    modifier = Modifier.testTag(AppearanceTags.language(choice)),
                )
            }
        }
    }
}

/** A theme's name, as its choice row and the hub's Appearance value say it. */
internal fun ThemeMode.label(): Int = when (this) {
    ThemeMode.System -> R.string.appearance_theme_system
    ThemeMode.Light -> R.string.appearance_theme_light
    ThemeMode.Dark -> R.string.appearance_theme_dark
}

/** A language's name, as its choice row and the hub's Appearance value say it (each in its own language). */
internal fun LanguageChoice.label(): Int = when (this) {
    LanguageChoice.SYSTEM -> R.string.appearance_language_system
    LanguageChoice.ENGLISH -> R.string.appearance_language_en
    LanguageChoice.PORTUGUESE_BRAZIL -> R.string.appearance_language_pt_br
}
