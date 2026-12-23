package dev.hfps.reveal.feature.settings

import android.text.format.Formatter
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.hfps.reveal.data.storage.AppStorage
import dev.hfps.reveal.designsystem.components.DialogMinWidth
import dev.hfps.reveal.designsystem.components.GroupedMaxWidth
import dev.hfps.reveal.designsystem.components.HfpsGroup
import dev.hfps.reveal.designsystem.components.HfpsListRow
import dev.hfps.reveal.designsystem.components.RowMark
import dev.hfps.reveal.designsystem.icons.PhosphorRegular
import dev.hfps.reveal.designsystem.theme.RevealTheme
import dev.hfps.reveal.designsystem.theme.ThemeMode
import dev.hfps.reveal.feature.settings.appearance.AppearanceScreen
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
import java.text.NumberFormat
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * The pages of Settings. The list shows those without a [parent] in the groups of [HubGroups]; the others open from
 * their parent. A new setting goes into the page it belongs to; a new page is one entry here and one branch in
 * [settingsScreens].
 */
enum class SettingsEntry(
    val tag: String,
    val title: Int,
    val icon: ImageVector? = null,
    val parent: SettingsEntry? = null,
) {
    SERVER("settings_server", R.string.server_title, PhosphorRegular.HardDrives),
    BACKUP("settings_backup", R.string.backup_title, PhosphorRegular.Upload),
    FOLDERS("settings_folders", R.string.folders_title, PhosphorRegular.Folder),
    STORAGE("settings_storage", R.string.storage_title, PhosphorRegular.Database),
    APPEARANCE("settings_appearance", R.string.appearance_title, PhosphorRegular.Palette),
    EDITING("settings_editing", R.string.editing_title, PhosphorRegular.SlidersHorizontal),
    ABOUT("settings_about", R.string.hub_about, PhosphorRegular.ShieldCheck),
    THIS_PHONE("sync_this_device", R.string.device_title, parent = SERVER),
    PRIVACY("about_privacy", R.string.about_privacy, parent = ABOUT),
    LICENCES("about_licences", R.string.about_third_party, parent = ABOUT),
}

/** The values the list's rows show: the server's name (null = not paired), the space used and the theme. */
@Immutable
data class SettingsHubState(
    val server: String? = null,
    val status: SyncStatus = SyncStatus(),
    /** What Reveal stores on this device; null while measuring. */
    val storageBytes: Long? = null,
    val theme: ThemeMode = ThemeMode.System,
    /** "Back up originals" is on. */
    val originals: Boolean = true,
    /** The app's version name (About). */
    val version: String = "",
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    sync: SyncRepository,
    storage: AppStorage,
    themes: ThemeModeStore,
    // Made here so their caches are registered with the budget before they are measured (as Cache and storage does).
    @Suppress("unused") private val serverFiles: ServerFiles,
    @Suppress("unused") private val libraryThumbs: LibraryThumbs,
) : ViewModel() {
    val state: StateFlow<SettingsHubState> = combine(
        sync.account,
        sync.status,
        storage.lastUsage,
        themes.mode,
        sync.options,
    ) { a, status, usage, theme, options ->
        SettingsHubState(a?.let { it.serverName.ifBlank { it.url } }, status, usage?.total, theme, options.originals)
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(STOP_MS),
        SettingsHubState(
            server = sync.account.value?.let { it.serverName.ifBlank { it.url } },
            storageBytes = storage.lastUsage.value?.total,
            theme = themes.mode.value,
        ),
    )

    init {
        // Measured once per visit to Settings (this view model's life); Cache and storage and Clear cache update the
        // same value (AppStorage.lastUsage), so returning from them shows theirs without measuring again.
        viewModelScope.launch { storage.usage() }
    }

    private companion object {
        const val STOP_MS = 5_000L
    }
}

/**
 * Adds Settings: the list and its pages in one destination ([SettingsPanes]). About, Privacy and the licences are the
 * app's ([about]: the page, its back, what opens another page), and so is [version].
 */
fun NavGraphBuilder.settingsScreens(
    navController: NavController,
    version: String,
    about: @Composable (SettingsEntry, (() -> Unit)?, (SettingsEntry) -> Unit) -> Unit,
) {
    composable<SettingsRoute> { entry ->
        val viewModel: SettingsViewModel = hiltViewModel()
        val state by viewModel.state.collectAsStateWithLifecycle()
        SettingsPanes(
            state = state.copy(version = version),
            start = entry.toRoute<SettingsRoute>().page?.let(SettingsEntry::valueOf),
            onClose = { navController.popBackStack() },
        ) { page, back, open ->
            when (page) {
                SettingsEntry.SERVER -> PhotoServerScreen(back, onThisDevice = { open(SettingsEntry.THIS_PHONE) })

                SettingsEntry.THIS_PHONE -> ThisDeviceScreen(back)

                SettingsEntry.BACKUP -> BackupSyncScreen(back, onServer = { open(SettingsEntry.SERVER) })

                SettingsEntry.FOLDERS -> FoldersAccessScreen(
                    back,
                    onServer = { open(SettingsEntry.SERVER) },
                    onBackup = { open(SettingsEntry.BACKUP) },
                )

                SettingsEntry.STORAGE -> StorageScreen(back)

                SettingsEntry.APPEARANCE -> AppearanceScreen(back)

                SettingsEntry.EDITING -> EditingScreen(back)

                SettingsEntry.ABOUT, SettingsEntry.PRIVACY, SettingsEntry.LICENCES -> about(page, back, open)
            }
        }
    }
}

/** Opens the Settings page a door outside Settings names (the library's sync badge, a sheet's Pair...). */
fun NavController.navigateToSettings(link: SettingsLink) = navigate(link.route)

/**
 * Settings: on a phone its list or one page; from [DialogMinWidth] the list and, next to it, the open page, the first
 * one when none is. [start] is the page a door opened (null = the list); going back from it leaves through [onClose].
 * [detail] draws a page with its back (null when the list is next to it) and what opens another page over it.
 */
@Suppress("CyclomaticComplexMethod")
@Composable
fun SettingsPanes(
    state: SettingsHubState,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    start: SettingsEntry? = null,
    detail: @Composable (page: SettingsEntry, onBack: (() -> Unit)?, onOpen: (SettingsEntry) -> Unit) -> Unit,
) {
    // The pages opened one over the other, the shown one last; empty: the list.
    var stack by rememberSaveable { mutableStateOf(listOfNotNull(start?.parent, start)) }
    // Whether back from the first page leaves Settings: it was opened by a door, and not from the list since.
    var door by rememberSaveable { mutableStateOf(start != null) }
    val pages = rememberSaveableStateHolder()
    BoxWithConstraints(modifier.fillMaxSize().background(RevealTheme.colors.background)) {
        val wide = maxWidth >= DialogMinWidth
        val page = stack.lastOrNull() ?: SettingsEntry.SERVER.takeIf { wide }
        val inside = stack.size > 1 || (!wide && !door && stack.isNotEmpty())
        val up = { stack = stack.dropLast(1) }
        BackHandler(enabled = inside, onBack = up)
        // The page shown by default is open like any other: narrowing the window keeps it.
        LaunchedEffect(wide) { if (wide && stack.isEmpty()) stack = listOf(SettingsEntry.SERVER) }
        // The list and the page each have one place in the composition, whatever the width: what is typed or scrolled
        // in a page stays when the window changes.
        Row(Modifier.fillMaxSize()) {
            if (wide || page == null) {
                SettingsContent(
                    state = state,
                    onBack = onClose,
                    onEntry = {
                        stack = listOf(it)
                        door = false
                    },
                    selected = page?.let { it.parent ?: it },
                    modifier = if (wide) {
                        Modifier
                            .width(ListPaneWidth)
                            .consumeWindowInsets(WindowInsets.safeDrawing.only(WindowInsetsSides.End))
                    } else {
                        Modifier
                    },
                )
            }
            if (page != null) {
                Box(
                    Modifier
                        .weight(1f)
                        .then(
                            if (wide) {
                                Modifier.consumeWindowInsets(WindowInsets.safeDrawing.only(WindowInsetsSides.Start))
                            } else {
                                Modifier
                            },
                        ),
                ) {
                    // As wide as its groups, so the title starts where they do.
                    Box(if (wide) Modifier.widthIn(max = GroupedMaxWidth) else Modifier) {
                        pages.SaveableStateProvider(page.name) {
                            detail(page, if (inside) up else onClose.takeIf { !wide }) {
                                stack = stack.ifEmpty { listOf(page) } + it
                            }
                        }
                    }
                }
            }
        }
    }
}

private val ListPaneWidth = 360.dp

/** The list's groups, top to bottom; the rows name themselves, so the groups have no heading. */
private val HubGroups = listOf(
    listOf(SettingsEntry.SERVER, SettingsEntry.BACKUP, SettingsEntry.FOLDERS, SettingsEntry.STORAGE),
    listOf(SettingsEntry.APPEARANCE, SettingsEntry.EDITING),
    listOf(SettingsEntry.ABOUT),
)

/** The list of Settings' pages with their values. [selected]: the page open next to it (null on a phone). */
@Composable
fun SettingsContent(
    state: SettingsHubState,
    onBack: () -> Unit,
    onEntry: (SettingsEntry) -> Unit,
    modifier: Modifier = Modifier,
    selected: SettingsEntry? = null,
) {
    SettingsPage(
        title = stringResource(R.string.settings_title),
        onBack = onBack,
        tag = SettingsTags.SCREEN,
        modifier = modifier,
    ) {
        for (entries in HubGroups) {
            HfpsGroup {
                for (entry in entries) {
                    val problem = entry == SettingsEntry.SERVER && state.server != null && state.status.problem != null
                    val open = entry == selected
                    HfpsListRow(
                        title = stringResource(entry.title),
                        icon = entry.icon,
                        iconTint = if (problem) RevealTheme.colors.warning else null,
                        value = value(entry, state),
                        mark = if (selected == null) RowMark.Screen else null,
                        onClick = { onEntry(entry) },
                        modifier = Modifier
                            .testTag(entry.tag)
                            .then(if (open) Modifier.background(RevealTheme.colors.muted) else Modifier)
                            .then(if (selected != null) Modifier.semantics { this.selected = open } else Modifier),
                    )
                }
            }
        }
    }
}

/** Test tags of Settings (each entry's row is tagged [SettingsEntry.tag]). */
object SettingsTags {
    const val SCREEN = "settings_screen"

    /** The field and the button of a text's sheet (author, copyright). */
    const val FIELD = "settings_field"
    const val SAVE = "settings_save"
}

/** The current value at a row's end, where one value sums its page up. */
@Composable
private fun value(entry: SettingsEntry, state: SettingsHubState): String? = when (entry) {
    SettingsEntry.SERVER -> state.server ?: stringResource(R.string.hub_server_off)
    SettingsEntry.BACKUP -> backupValue(state)
    SettingsEntry.STORAGE -> state.storageBytes?.let { Formatter.formatShortFileSize(LocalContext.current, it) }
    SettingsEntry.APPEARANCE -> stringResource(state.theme.label())
    SettingsEntry.ABOUT -> state.version.ifEmpty { null }
    else -> null
}

/** The backup in a word or two: what waits, else that originals are left out, else "Up to date" when known. */
@Composable
private fun backupValue(state: SettingsHubState): String? {
    val status = state.status
    val waiting = status.pending + status.uploadsPending
    return when {
        state.server == null -> null

        waiting > 0 -> {
            val numbers = NumberFormat.getIntegerInstance(LocalConfiguration.current.locales[0])
            stringResource(R.string.backup_state_waiting, numbers.format(waiting))
        }

        !state.originals -> stringResource(R.string.backup_state_no_originals)

        status.problem != null || status.lastSyncAt == null -> null

        else -> stringResource(R.string.backup_state_done)
    }
}
