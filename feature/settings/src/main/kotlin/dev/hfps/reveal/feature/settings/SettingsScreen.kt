package dev.hfps.reveal.feature.settings

import android.text.format.Formatter
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.hfps.reveal.data.storage.AppStorage
import dev.hfps.reveal.designsystem.components.HfpsGroup
import dev.hfps.reveal.designsystem.components.HfpsListRow
import dev.hfps.reveal.designsystem.components.RowMark
import dev.hfps.reveal.designsystem.icons.PhosphorRegular
import dev.hfps.reveal.designsystem.theme.RevealTheme
import dev.hfps.reveal.designsystem.theme.ThemeMode
import dev.hfps.reveal.feature.settings.appearance.AppLanguage
import dev.hfps.reveal.feature.settings.appearance.AppearanceScreen
import dev.hfps.reveal.feature.settings.appearance.LanguageChoice
import dev.hfps.reveal.feature.settings.appearance.ThemeModeStore
import dev.hfps.reveal.feature.settings.appearance.label
import dev.hfps.reveal.feature.settings.editing.EditingScreen
import dev.hfps.reveal.feature.settings.folders.FoldersAccessScreen
import dev.hfps.reveal.feature.settings.storage.StorageScreen
import dev.hfps.reveal.feature.settings.sync.BackupSyncScreen
import dev.hfps.reveal.feature.settings.sync.PhotoServerScreen
import dev.hfps.reveal.feature.settings.sync.ThisDeviceScreen
import dev.hfps.reveal.sync.SyncRepository
import dev.hfps.reveal.sync.SyncStatus
import dev.hfps.reveal.sync.files.ServerFiles
import dev.hfps.reveal.sync.thumbs.LibraryThumbs
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * The entries of the Settings hub, top to bottom: each opens its own screen. A new setting goes into the screen of
 * the entry it belongs to; a new entry is one constant here plus its route, strings and destination.
 */
enum class SettingsEntry(val tag: String) {
    SERVER("settings_server"),
    BACKUP("settings_backup"),
    FOLDERS("settings_folders"),
    STORAGE("settings_storage"),
    APPEARANCE("settings_appearance"),
    EDITING("settings_editing"),
    ABOUT("settings_about"),
}

/** The values the hub's rows show: the server's name (null = not paired), the theme and language, the space used. */
@Immutable
data class SettingsHubState(
    val server: String? = null,
    val status: SyncStatus = SyncStatus(),
    val theme: ThemeMode = ThemeMode.System,
    val language: LanguageChoice = LanguageChoice.SYSTEM,
    /** What Reveal stores on this device; null while measuring. */
    val storageBytes: Long? = null,
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    sync: SyncRepository,
    themes: ThemeModeStore,
    private val language: AppLanguage,
    private val storage: AppStorage,
    // Made here so their caches are registered with the budget before they are measured (as Cache and storage does).
    @Suppress("unused") private val serverFiles: ServerFiles,
    @Suppress("unused") private val libraryThumbs: LibraryThumbs,
) : ViewModel() {
    private val storageBytes = MutableStateFlow<Long?>(null)

    val state: StateFlow<SettingsHubState> = combine(
        sync.account,
        sync.status,
        themes.mode,
        language.choice,
        storageBytes,
    ) { account, status, theme, choice, bytes ->
        SettingsHubState(account?.let { it.serverName.ifBlank { it.url } }, status, theme, choice, bytes)
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(STOP_MS),
        SettingsHubState(
            server = sync.account.value?.let { it.serverName.ifBlank { it.url } },
            theme = themes.mode.value,
            language = language.choice.value,
        ),
    )

    /** On every return to the hub: the language may have changed in the system, the cache may have grown. */
    fun refresh() {
        language.refresh()
        viewModelScope.launch { storageBytes.value = storage.usage().total }
    }

    private companion object {
        const val STOP_MS = 5_000L
    }
}

/**
 * Adds Settings: the hub ([SettingsRoute]) and one destination per entry, plus This device under Photo server.
 * About lives in the app ([onAbout]). Back from any screen returns to the one below it.
 */
fun NavGraphBuilder.settingsScreens(navController: NavController, onAbout: () -> Unit) {
    val back: () -> Unit = { navController.popBackStack() }
    composable<SettingsRoute> {
        SettingsScreen(
            onBack = back,
            onEntry = { entry ->
                when (entry) {
                    SettingsEntry.SERVER -> navController.navigate(PhotoServerRoute)
                    SettingsEntry.BACKUP -> navController.navigate(BackupSyncRoute)
                    SettingsEntry.FOLDERS -> navController.navigate(FoldersAccessRoute)
                    SettingsEntry.STORAGE -> navController.navigate(StorageRoute)
                    SettingsEntry.APPEARANCE -> navController.navigate(AppearanceRoute)
                    SettingsEntry.EDITING -> navController.navigate(EditingRoute)
                    SettingsEntry.ABOUT -> onAbout()
                }
            },
        )
    }
    composable<PhotoServerRoute> {
        PhotoServerScreen(onBack = back, onThisDevice = { navController.navigate(ThisDeviceRoute) })
    }
    composable<ThisDeviceRoute> { ThisDeviceScreen(onBack = back) }
    composable<BackupSyncRoute> {
        BackupSyncScreen(
            onBack = back,
            onServer = { navController.navigate(PhotoServerRoute) },
            onFolders = { navController.navigate(FoldersAccessRoute) },
        )
    }
    composable<FoldersAccessRoute> {
        FoldersAccessScreen(
            onBack = back,
            onServer = { navController.navigate(PhotoServerRoute) },
            onBackup = { navController.navigate(BackupSyncRoute) },
        )
    }
    composable<StorageRoute> { StorageScreen(onBack = back) }
    composable<AppearanceRoute> { AppearanceScreen(onBack = back) }
    composable<EditingRoute> { EditingScreen(onBack = back) }
}

/** Opens the Settings screen a door outside Settings names (the library's sync badge, a sheet's Pair...). */
fun NavController.navigateToSettings(link: SettingsLink) = navigate(link.route)

@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onEntry: (SettingsEntry) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.refresh() }
    SettingsContent(state = state, onBack = onBack, onEntry = onEntry, modifier = modifier)
}

/** The hub's groups, top to bottom: each holds entries in [SettingsEntry]'s order. */
private val HubGroups = listOf(
    R.string.hub_section_sync to listOf(SettingsEntry.SERVER, SettingsEntry.BACKUP),
    R.string.hub_section_library to listOf(SettingsEntry.FOLDERS, SettingsEntry.STORAGE),
    R.string.hub_section_app to listOf(SettingsEntry.APPEARANCE, SettingsEntry.EDITING, SettingsEntry.ABOUT),
)

/** Stateless Settings hub (screenshots, tests). */
@Composable
fun SettingsContent(
    state: SettingsHubState,
    onBack: () -> Unit,
    onEntry: (SettingsEntry) -> Unit,
    modifier: Modifier = Modifier,
) {
    SettingsPage(
        title = stringResource(R.string.settings_title),
        intro = stringResource(R.string.hub_intro),
        onBack = onBack,
        tag = SettingsTags.SCREEN,
        modifier = modifier,
    ) {
        for ((title, entries) in HubGroups) {
            HfpsGroup(title = stringResource(title)) {
                for (entry in entries) {
                    val problem = entry == SettingsEntry.SERVER && state.server != null && state.status.problem != null
                    HfpsListRow(
                        title = stringResource(entry.title()),
                        icon = entry.icon(),
                        iconTint = if (problem) RevealTheme.colors.warning else null,
                        value = value(entry, state),
                        mark = RowMark.Screen,
                        onClick = { onEntry(entry) },
                        modifier = Modifier.testTag(entry.tag),
                    )
                }
            }
        }
    }
}

/** Test tags of the Settings hub (each entry's row is tagged [SettingsEntry.tag]). */
object SettingsTags {
    const val SCREEN = "settings_screen"
}

private fun SettingsEntry.title(): Int = when (this) {
    SettingsEntry.SERVER -> R.string.server_title
    SettingsEntry.BACKUP -> R.string.backup_title
    SettingsEntry.FOLDERS -> R.string.folders_title
    SettingsEntry.STORAGE -> R.string.storage_title
    SettingsEntry.APPEARANCE -> R.string.appearance_title
    SettingsEntry.EDITING -> R.string.editing_title
    SettingsEntry.ABOUT -> R.string.hub_about
}

private fun SettingsEntry.icon(): ImageVector = when (this) {
    SettingsEntry.SERVER -> PhosphorRegular.Lock
    SettingsEntry.BACKUP -> PhosphorRegular.Upload
    SettingsEntry.FOLDERS -> PhosphorRegular.Folder
    SettingsEntry.STORAGE -> PhosphorRegular.Database
    SettingsEntry.APPEARANCE -> PhosphorRegular.Palette
    SettingsEntry.EDITING -> PhosphorRegular.SlidersHorizontal
    SettingsEntry.ABOUT -> PhosphorRegular.ShieldCheck
}

/** The current value at a row's end, where one value sums its page up. */
@Composable
private fun value(entry: SettingsEntry, state: SettingsHubState): String? = when (entry) {
    SettingsEntry.SERVER -> state.server ?: stringResource(R.string.hub_server_off)

    SettingsEntry.STORAGE -> state.storageBytes?.let { Formatter.formatShortFileSize(LocalContext.current, it) }

    SettingsEntry.APPEARANCE -> stringResource(
        R.string.hub_appearance_value,
        stringResource(state.theme.label()),
        stringResource(state.language.label()),
    )

    else -> null
}
