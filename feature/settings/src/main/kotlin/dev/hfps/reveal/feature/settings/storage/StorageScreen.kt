package dev.hfps.reveal.feature.settings.storage

import android.content.Context
import android.text.format.Formatter
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.hfps.reveal.data.storage.AppStorage
import dev.hfps.reveal.data.storage.CacheBudget
import dev.hfps.reveal.data.storage.LibraryThumbsPreferences
import dev.hfps.reveal.data.storage.StorageKind
import dev.hfps.reveal.data.storage.StorageUsage
import dev.hfps.reveal.designsystem.components.DestructiveButton
import dev.hfps.reveal.designsystem.components.HfpsBottomSheet
import dev.hfps.reveal.designsystem.components.HfpsChoiceRow
import dev.hfps.reveal.designsystem.components.HfpsFootnote
import dev.hfps.reveal.designsystem.components.HfpsGroup
import dev.hfps.reveal.designsystem.components.HfpsListRow
import dev.hfps.reveal.designsystem.components.HfpsSheetActions
import dev.hfps.reveal.designsystem.components.HfpsSwitchRow
import dev.hfps.reveal.designsystem.components.RowTone
import dev.hfps.reveal.designsystem.components.SecondaryButton
import dev.hfps.reveal.designsystem.icons.PhosphorRegular
import dev.hfps.reveal.feature.settings.R
import dev.hfps.reveal.feature.settings.SettingsPage
import dev.hfps.reveal.sync.files.ServerFiles
import dev.hfps.reveal.sync.thumbs.LibraryThumbs
import dev.hfps.reveal.sync.work.SyncScheduler
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** What the Storage screen shows: the usage (null while measuring), the cache cap and the last clear. */
@Immutable
data class StorageUiState(
    val usage: StorageUsage? = null,
    val maxBytes: Long = CacheBudget.DEFAULT_MAX_BYTES,
    val clearing: Boolean = false,
    /** Bytes the last "Clear cache" freed; null before any. */
    val freed: Long? = null,
    /** "Keep thumbnails of the whole library" (ADR 0018 "W3/C"). */
    val keepLibraryThumbs: Boolean = true,
    /** Library thumbnails stored, and how many photos the server holds that could have one (null while measuring). */
    val libraryThumbs: Int? = null,
    val libraryPhotos: Int? = null,
)

/** Test tags of the Storage screen. */
object StorageTags {
    const val SCREEN = "storage_screen"
    const val CLEAR = "storage_clear"
    const val CLEAR_SHEET = "storage_clear_sheet"
    const val CLEAR_CONFIRM = "storage_clear_confirm"
    const val FREED = "storage_freed"
    const val KEEP_LIBRARY_THUMBS = "storage_keep_library_thumbs"
    const val CLEAR_LIBRARY_THUMBS = "storage_clear_library_thumbs"

    fun kind(kind: StorageKind) = "storage_kind_${kind.name.lowercase()}"

    fun max(bytes: Long) = "storage_max_$bytes"
}

/** Settings -> Storage (ADR 0018 amendment FIX/W): what Reveal stores, "Clear cache" and the maximum cache size. */
@HiltViewModel
class StorageViewModel @Inject constructor(
    private val storage: AppStorage,
    private val budget: CacheBudget,
    // Made here so their caches are registered with the budget before they are measured or trimmed.
    @Suppress("unused") private val serverFiles: ServerFiles,
    private val libraryThumbs: LibraryThumbs,
    private val thumbsPreferences: LibraryThumbsPreferences,
    @ApplicationContext private val context: Context,
) : ViewModel() {
    private val _state = MutableStateFlow(
        StorageUiState(maxBytes = budget.maxBytes.value, keepLibraryThumbs = thumbsPreferences.keepAll.value),
    )
    val state: StateFlow<StorageUiState> = _state.asStateFlow()

    fun refresh() {
        viewModelScope.launch {
            val usage = storage.usage()
            val stats = libraryThumbs.stats()
            _state.update { it.copy(usage = usage, libraryThumbs = stats.stored, libraryPhotos = stats.photos) }
        }
    }

    /** The switch: on starts the background prefetch (its own constraints), off cancels it. */
    fun setKeepLibraryThumbs(on: Boolean) {
        thumbsPreferences.setKeepAll(on)
        _state.update { it.copy(keepLibraryThumbs = on) }
        if (on) SyncScheduler.libraryThumbs(context) else SyncScheduler.cancelLibraryThumbs(context)
    }

    fun clearLibraryThumbs() {
        viewModelScope.launch {
            libraryThumbs.clear()
            refresh()
        }
    }

    fun setMaxBytes(bytes: Long) {
        budget.setMaxBytes(bytes)
        _state.update { it.copy(maxBytes = bytes) }
        viewModelScope.launch {
            budget.trim()
            refresh()
        }
    }

    fun clearCache() {
        _state.update { it.copy(clearing = true) }
        viewModelScope.launch {
            val freed = storage.clearCache()
            _state.update { it.copy(clearing = false, freed = freed, usage = storage.usage()) }
        }
    }
}

@Composable
fun StorageScreen(onBack: () -> Unit, modifier: Modifier = Modifier, viewModel: StorageViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.refresh() }
    StorageContent(
        state = state,
        onBack = onBack,
        onMaxBytes = viewModel::setMaxBytes,
        onClear = viewModel::clearCache,
        onKeepLibraryThumbs = viewModel::setKeepLibraryThumbs,
        onClearLibraryThumbs = viewModel::clearLibraryThumbs,
        modifier = modifier,
    )
}

/** Stateless Storage screen (screenshots, tests). [confirmClear] opens with the Clear cache sheet shown. */
@Suppress("LongMethod")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StorageContent(
    state: StorageUiState,
    onBack: () -> Unit,
    onMaxBytes: (Long) -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier,
    onKeepLibraryThumbs: (Boolean) -> Unit = {},
    onClearLibraryThumbs: () -> Unit = {},
    confirmClear: Boolean = false,
) {
    val context = LocalContext.current
    var confirm by rememberSaveable { mutableStateOf(confirmClear) }
    SettingsPage(
        title = stringResource(R.string.storage_title),
        intro = stringResource(R.string.storage_intro),
        onBack = onBack,
        tag = StorageTags.SCREEN,
        modifier = modifier,
    ) {
        val usage = state.usage
        HfpsGroup(
            title = stringResource(R.string.storage_section_used),
            footnote = stringResource(R.string.storage_photos_note),
        ) {
            HfpsListRow(
                title = stringResource(R.string.storage_in_total),
                value = usage?.let { size(context, it.total) } ?: stringResource(R.string.storage_measuring),
            )
            for (kind in KINDS) {
                HfpsListRow(
                    title = stringResource(kind.title()),
                    subtitle = subtitle(kind, usage, context),
                    value = usage?.let { size(context, it[kind]) },
                    modifier = Modifier.testTag(StorageTags.kind(kind)),
                )
            }
        }

        HfpsGroup(title = stringResource(R.string.storage_section_library_thumbs)) {
            HfpsSwitchRow(
                title = stringResource(R.string.storage_keep_library_thumbs),
                subtitle = libraryThumbsNote(state, usage, context),
                checked = state.keepLibraryThumbs,
                onCheckedChange = onKeepLibraryThumbs,
                modifier = Modifier.testTag(StorageTags.KEEP_LIBRARY_THUMBS),
            )
            HfpsListRow(
                title = stringResource(R.string.storage_clear_library_thumbs),
                subtitle = stringResource(R.string.storage_clear_library_thumbs_subtitle),
                icon = PhosphorRegular.Trash,
                tone = RowTone.Action,
                onClick = onClearLibraryThumbs,
                modifier = Modifier.testTag(StorageTags.CLEAR_LIBRARY_THUMBS),
            )
        }

        HfpsGroup(
            title = stringResource(R.string.storage_section_max),
            footnote = stringResource(R.string.storage_max_note),
            cardModifier = Modifier.selectableGroup(),
        ) {
            for (choice in CacheBudget.CHOICES) {
                HfpsChoiceRow(
                    label = size(context, choice),
                    selected = choice == state.maxBytes,
                    onSelect = { onMaxBytes(choice) },
                    modifier = Modifier.testTag(StorageTags.max(choice)),
                )
            }
        }

        HfpsGroup(
            title = stringResource(R.string.storage_section_clear),
            footnote = stringResource(R.string.storage_clear_note),
        ) {
            HfpsListRow(
                title = stringResource(R.string.storage_clear),
                subtitle = stringResource(R.string.storage_clear_subtitle),
                icon = PhosphorRegular.Trash,
                tone = RowTone.Danger,
                onClick = { confirm = true },
                enabled = !state.clearing,
                modifier = Modifier.testTag(StorageTags.CLEAR),
            )
        }
        state.freed?.let { freed ->
            HfpsFootnote(
                stringResource(R.string.storage_freed, size(context, freed)),
                Modifier.testTag(StorageTags.FREED),
            )
        }
        if (confirm) {
            HfpsBottomSheet(
                onDismissRequest = { confirm = false },
                title = stringResource(R.string.storage_clear_title),
                subtitle = stringResource(R.string.storage_clear_body),
                modifier = Modifier.testTag(StorageTags.CLEAR_SHEET),
            ) {
                HfpsSheetActions {
                    SecondaryButton(stringResource(R.string.storage_cancel), { confirm = false })
                    DestructiveButton(
                        text = stringResource(R.string.storage_clear),
                        onClick = {
                            confirm = false
                            onClear()
                        },
                        icon = PhosphorRegular.Trash,
                        modifier = Modifier.testTag(StorageTags.CLEAR_CONFIRM),
                    )
                }
            }
        }
    }
}

private val KINDS = listOf(
    StorageKind.LIBRARY_THUMBNAILS,
    StorageKind.THUMBNAILS,
    StorageKind.ORIGINALS_KEPT,
    StorageKind.SERVER_FILES,
    StorageKind.MASKS,
    StorageKind.HANDOFF_PREVIEWS,
    StorageKind.HANDOFF_ORIGINALS,
    StorageKind.OTHER,
    StorageKind.LIBRARY,
)

private fun StorageKind.title(): Int = when (this) {
    StorageKind.THUMBNAILS -> R.string.storage_thumbnails
    StorageKind.LIBRARY_THUMBNAILS -> R.string.storage_library_thumbs
    StorageKind.ORIGINALS_KEPT -> R.string.storage_originals_kept
    StorageKind.SERVER_FILES -> R.string.storage_server_files
    StorageKind.MASKS -> R.string.storage_masks
    StorageKind.HANDOFF_PREVIEWS -> R.string.storage_handoff_previews
    StorageKind.HANDOFF_ORIGINALS -> R.string.storage_handoff_originals
    StorageKind.OTHER -> R.string.storage_other
    StorageKind.LIBRARY -> R.string.storage_library
}

@Composable
private fun subtitle(kind: StorageKind, usage: StorageUsage?, context: Context): String = when (kind) {
    StorageKind.THUMBNAILS -> stringResource(R.string.storage_thumbnails_note)

    StorageKind.LIBRARY_THUMBNAILS -> stringResource(R.string.storage_library_thumbs_note)

    StorageKind.ORIGINALS_KEPT -> stringResource(R.string.storage_originals_kept_note)

    StorageKind.SERVER_FILES -> stringResource(R.string.storage_server_files_note)

    StorageKind.MASKS -> stringResource(R.string.storage_masks_note)

    StorageKind.HANDOFF_PREVIEWS -> if (usage != null && usage.keptPreviews > 0) {
        stringResource(R.string.storage_handoff_previews_kept, size(context, usage.keptPreviews))
    } else {
        stringResource(R.string.storage_handoff_previews_note)
    }

    StorageKind.HANDOFF_ORIGINALS -> stringResource(R.string.storage_handoff_originals_note)

    StorageKind.OTHER -> stringResource(R.string.storage_other_note)

    StorageKind.LIBRARY -> stringResource(R.string.storage_library_note)
}

@Composable
private fun libraryThumbsNote(state: StorageUiState, usage: StorageUsage?, context: Context): String {
    val stored = state.libraryThumbs
    val photos = state.libraryPhotos
    return if (stored == null || photos == null || usage == null) {
        stringResource(R.string.storage_keep_library_thumbs_note)
    } else {
        val total = maxOf(stored, photos)
        pluralStringResource(
            R.plurals.storage_keep_library_thumbs_count,
            total,
            stored,
            total,
            size(context, usage[StorageKind.LIBRARY_THUMBNAILS]),
        )
    }
}

private fun size(context: Context, bytes: Long): String = Formatter.formatShortFileSize(context, bytes)
