package dev.hfps.reveal.feature.settings.folders

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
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
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.hfps.reveal.data.handoff.GalleryAccess
import dev.hfps.reveal.data.handoff.GalleryAccessState
import dev.hfps.reveal.data.library.LibraryRepository
import dev.hfps.reveal.designsystem.components.HfpsConfirmSheet
import dev.hfps.reveal.designsystem.components.HfpsGroup
import dev.hfps.reveal.designsystem.components.HfpsListRow
import dev.hfps.reveal.designsystem.components.RowMark
import dev.hfps.reveal.feature.settings.ChoiceRow
import dev.hfps.reveal.feature.settings.InfoSheet
import dev.hfps.reveal.feature.settings.R
import dev.hfps.reveal.feature.settings.SettingsPage
import dev.hfps.reveal.sync.SyncRepository
import dev.hfps.reveal.sync.work.SyncScheduler
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** A folder and its originals-backup mode. */
@Immutable
data class BackupFolder(
    val id: Long,
    val name: String,
    val backup: Boolean,
    /** Hoard's phone backup covers it (ADR 0018 "R1"): shown read only, "Backed up by Hoard". */
    val coveredByHoard: Boolean = false,
)

/** Everything "Folders and access" shows. */
@Immutable
data class FoldersUiState(
    val paired: Boolean = false,
    /** "Back up originals" (Backup and sync): the folders' modes only matter with it on. */
    val originals: Boolean = true,
    val folders: List<BackupFolder> = emptyList(),
    val gallery: GalleryAccessState = GalleryAccessState.NONE,
)

/** What "Folders and access" can ask for. */
@Immutable
data class FoldersActions(
    val onBack: (() -> Unit)? = {},
    val onFolderBackup: (Long, Boolean) -> Unit = { _, _ -> },
    val onGallery: () -> Unit = {},
    /** Not paired: opens "Photo server". */
    val onServer: () -> Unit = {},
    /** Originals off: opens "Backup and sync". */
    val onBackup: () -> Unit = {},
)

/** Test tags of "Folders and access". */
object FoldersTags {
    const val SCREEN = "folders_screen"
    const val GALLERY = "folders_gallery"
    const val GALLERY_OPEN = "folders_gallery_open"
    const val PAIR = "folders_pair"
    const val BACKUP = "folders_backup"
    const val NONE = "folders_none"

    fun folder(id: Long) = "sync_folder_$id"

    /** An option of a folder's sheet: everything, or only the photos you edit. */
    fun mode(everything: Boolean) = "sync_folder_mode_$everything"
}

@HiltViewModel
class FoldersAccessViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    sync: SyncRepository,
    private val library: LibraryRepository,
    private val gallery: GalleryAccess,
) : ViewModel() {
    val state: StateFlow<FoldersUiState> = combine(
        sync.account,
        sync.options,
        library.sources(),
        gallery.state,
    ) { account, options, sources, access ->
        FoldersUiState(
            paired = account != null,
            originals = options.originals,
            folders = sources.map { BackupFolder(it.id, it.name, it.backup, it.coveredByHoard) },
            gallery = access,
        )
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(STOP_MS),
        FoldersUiState(paired = sync.account.value != null, gallery = gallery.state.value),
    )

    /** The same choice as the library's Manage folders sheet: one source of truth, [LibraryRepository.setBackup]. */
    fun setFolderBackup(id: Long, backup: Boolean) {
        viewModelScope.launch {
            library.setBackup(id, backup)
            SyncScheduler.blobs(context)
        }
    }

    /** After the permission dialog: the offer is answered; which hand-offs read again. */
    fun onGalleryResult() {
        gallery.setAsked()
        gallery.refresh()
        library.scheduleAccessCheck(again = true)
    }

    /** Back from the app settings page (or anywhere): the permission may have changed. */
    fun onResumed() {
        if (gallery.refresh()) library.scheduleAccessCheck(again = true)
    }

    private companion object {
        const val STOP_MS = 5_000L
    }
}

@Composable
fun FoldersAccessScreen(
    onBack: (() -> Unit)?,
    onServer: () -> Unit,
    onBackup: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: FoldersAccessViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        viewModel.onGalleryResult()
        val activity = context as? Activity
        val blocked = result.values.none { it } && activity != null &&
            GalleryAccess.permissions().none { activity.shouldShowRequestPermissionRationale(it) }
        // The system no longer shows the dialog (denied twice): the app's own settings page is where it changes.
        if (blocked) context.startActivity(appSettings(context))
    }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.onResumed() }
    FoldersAccessContent(
        state = state,
        actions = FoldersActions(
            onBack = onBack,
            onFolderBackup = viewModel::setFolderBackup,
            onGallery = {
                // Turning it off (or widening "selected photos") happens in the system's page for the app.
                if (state.gallery == GalleryAccessState.FULL) {
                    context.startActivity(appSettings(context))
                } else {
                    permission.launch(GalleryAccess.permissions())
                }
            },
            onServer = onServer,
            onBackup = onBackup,
        ),
        modifier = modifier,
    )
}

private fun appSettings(context: Context) = Intent(
    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
    Uri.fromParts("package", context.packageName, null),
).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

/** Stateless "Folders and access" (screenshots, tests). */
@Composable
fun FoldersAccessContent(state: FoldersUiState, actions: FoldersActions, modifier: Modifier = Modifier) {
    SettingsPage(
        title = stringResource(R.string.folders_title),
        onBack = actions.onBack,
        tag = FoldersTags.SCREEN,
        modifier = modifier,
    ) {
        // Not paired, or originals off: a single row that names itself.
        val modes = state.paired && state.originals
        HfpsGroup(title = if (modes) stringResource(R.string.sync_section_folders) else null) {
            FolderModes(state, actions)
        }
        HfpsGroup { GalleryRow(state.gallery, actions.onGallery) }
    }
}

/** Whether Reveal may read the gallery; its sheet says what for and opens Android's screen. */
@Composable
private fun GalleryRow(access: GalleryAccessState, onOpen: () -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    HfpsListRow(
        title = stringResource(R.string.settings_gallery),
        value = stringResource(
            when (access) {
                GalleryAccessState.FULL -> R.string.settings_gallery_full
                GalleryAccessState.PARTIAL -> R.string.settings_gallery_partial
                GalleryAccessState.NONE -> R.string.settings_gallery_off
            },
        ),
        mark = RowMark.Screen,
        onClick = { open = true },
        modifier = Modifier.testTag(FoldersTags.GALLERY),
    )
    if (open) {
        GallerySheet(
            access,
            onConfirm = {
                open = false
                onOpen()
            },
            onDismiss = { open = false },
        )
    }
}

/** What the access is for, before Android's screen. */
@Composable
private fun GallerySheet(access: GalleryAccessState, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    HfpsConfirmSheet(
        title = stringResource(R.string.settings_gallery),
        body = stringResource(R.string.folders_gallery_hint),
        confirmLabel = stringResource(
            if (access ==
                GalleryAccessState.FULL
            ) {
                R.string.folders_gallery_settings
            } else {
                R.string.folders_gallery_allow
            },
        ),
        cancelLabel = stringResource(R.string.sync_cancel),
        onConfirm = onConfirm,
        onDismiss = onDismiss,
        confirmModifier = Modifier.testTag(FoldersTags.GALLERY_OPEN),
    )
}

/** A row per folder with its mode, or what is off that makes the modes pointless (not paired, originals off). */
@Composable
private fun FolderModes(state: FoldersUiState, actions: FoldersActions) {
    when {
        !state.paired -> HfpsListRow(
            title = stringResource(R.string.server_title),
            value = stringResource(R.string.hub_server_off),
            mark = RowMark.Screen,
            onClick = actions.onServer,
            modifier = Modifier.testTag(FoldersTags.PAIR),
        )

        !state.originals -> HfpsListRow(
            title = stringResource(R.string.sync_originals),
            value = stringResource(R.string.settings_off),
            mark = RowMark.Screen,
            onClick = actions.onBackup,
            modifier = Modifier.testTag(FoldersTags.BACKUP),
        )

        state.folders.isEmpty() -> HfpsListRow(
            title = stringResource(R.string.folders_none),
            modifier = Modifier.testTag(FoldersTags.NONE),
        )

        else -> for (folder in state.folders) FolderBackupRow(folder, actions)
    }
}

/** One folder's backup mode; "By Hoard" (its sheet says what that means) when Hoard's phone backup covers it (R1). */
@Composable
private fun FolderBackupRow(folder: BackupFolder, actions: FoldersActions) {
    if (folder.coveredByHoard) {
        var open by rememberSaveable(folder.id) { mutableStateOf(false) }
        HfpsListRow(
            title = folder.name,
            value = stringResource(R.string.sync_folder_hoard),
            mark = RowMark.Screen,
            onClick = { open = true },
            modifier = Modifier.testTag(FoldersTags.folder(folder.id)),
        )
        if (open) InfoSheet(folder.name, stringResource(R.string.sync_folder_hoard_note), onDismiss = { open = false })
        return
    }
    BackupModeRow(
        title = folder.name,
        everything = folder.backup,
        onChange = { actions.onFolderBackup(folder.id, it) },
        tag = FoldersTags.folder(folder.id),
    )
}

/** Which originals of a folder (or of other apps' photos) are backed up: the edited photos', or every photo's. */
@Composable
internal fun BackupModeRow(
    title: String,
    everything: Boolean,
    onChange: (Boolean) -> Unit,
    tag: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) = ChoiceRow(
    title = title,
    options = listOf(false, true),
    selected = everything,
    label = { stringResource(if (it) R.string.sync_folder_everything else R.string.sync_folder_edited) },
    detail = {
        stringResource(if (it) R.string.sync_folder_everything_detail else R.string.sync_folder_edited_detail)
    },
    hint = stringResource(R.string.sync_folders_hint),
    onSelect = onChange,
    tag = tag,
    optionTag = FoldersTags::mode,
    enabled = enabled,
    modifier = modifier,
)
