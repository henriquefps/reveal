package dev.hfps.reveal.feature.settings.storage

import android.content.Context
import android.icu.text.MeasureFormat
import android.icu.util.Measure
import android.icu.util.MeasureUnit
import android.text.format.Formatter
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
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
import dev.hfps.reveal.designsystem.components.HfpsConfirmSheet
import dev.hfps.reveal.designsystem.components.HfpsGroup
import dev.hfps.reveal.designsystem.components.HfpsListRow
import dev.hfps.reveal.designsystem.components.HfpsSwitchRow
import dev.hfps.reveal.designsystem.components.RowMark
import dev.hfps.reveal.designsystem.components.RowTone
import dev.hfps.reveal.feature.settings.ChoiceRow
import dev.hfps.reveal.feature.settings.InfoSheet
import dev.hfps.reveal.feature.settings.R
import dev.hfps.reveal.feature.settings.SettingsPage
import dev.hfps.reveal.sync.files.ServerFiles
import dev.hfps.reveal.sync.thumbs.LibraryThumbs
import dev.hfps.reveal.sync.work.SyncScheduler
import java.text.NumberFormat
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
    const val MAX = "storage_max"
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
fun StorageScreen(onBack: (() -> Unit)?, modifier: Modifier = Modifier, viewModel: StorageViewModel = hiltViewModel()) {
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

/** Stateless Storage screen (screenshots, tests). */
@Composable
fun StorageContent(
    state: StorageUiState,
    onBack: (() -> Unit)?,
    onMaxBytes: (Long) -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier,
    onKeepLibraryThumbs: (Boolean) -> Unit = {},
    onClearLibraryThumbs: () -> Unit = {},
) {
    SettingsPage(
        title = stringResource(R.string.storage_title),
        onBack = onBack,
        tag = StorageTags.SCREEN,
        modifier = modifier,
    ) {
        val usage = state.usage
        if (usage != null) {
            HfpsGroup(title = stringResource(R.string.storage_section_used)) {
                for (kind in KINDS) {
                    // The server's thumbnails stay listed when empty: their sheet explains the switch below.
                    if (usage[kind] > 0 || kind == StorageKind.LIBRARY_THUMBNAILS) {
                        StoreRow(kind, usage, state, onClearLibraryThumbs)
                    }
                }
            }
        }
        HfpsGroup(title = stringResource(R.string.storage_section_keep)) {
            ChoiceRow(
                title = stringResource(R.string.storage_section_max),
                options = CacheBudget.CHOICES,
                selected = state.maxBytes,
                label = { stringResource(R.string.storage_up_to, limit(it)) },
                hint = stringResource(R.string.storage_max_note),
                onSelect = onMaxBytes,
                tag = StorageTags.MAX,
                optionTag = StorageTags::max,
            )
            HfpsSwitchRow(
                title = stringResource(R.string.storage_keep_library_thumbs),
                checked = state.keepLibraryThumbs,
                onCheckedChange = onKeepLibraryThumbs,
                modifier = Modifier.testTag(StorageTags.KEEP_LIBRARY_THUMBS),
            )
        }
        ClearCache(state, onClear)
    }
}

/** "Clear cache", confirmed in a sheet that says what goes and what stays; then what it freed. */
@Composable
private fun ClearCache(state: StorageUiState, onClear: () -> Unit) {
    var confirm by rememberSaveable { mutableStateOf(false) }
    HfpsGroup {
        HfpsListRow(
            title = stringResource(R.string.storage_clear),
            value = state.freed?.let { stringResource(R.string.storage_freed, size(LocalContext.current, it)) },
            tone = RowTone.Action,
            onClick = { confirm = true },
            enabled = !state.clearing,
            modifier = Modifier.testTag(StorageTags.CLEAR),
        )
    }
    if (confirm) {
        ClearSheet(
            onConfirm = {
                confirm = false
                onClear()
            },
            onDismiss = { confirm = false },
        )
    }
}

/** What clearing removes and keeps. */
@Composable
private fun ClearSheet(onConfirm: () -> Unit, onDismiss: () -> Unit) {
    HfpsConfirmSheet(
        title = stringResource(R.string.storage_clear_title),
        body = stringResource(R.string.storage_clear_body),
        confirmLabel = stringResource(R.string.storage_clear),
        cancelLabel = stringResource(R.string.storage_cancel),
        onConfirm = onConfirm,
        onDismiss = onDismiss,
        modifier = Modifier.testTag(StorageTags.CLEAR_SHEET),
        confirmModifier = Modifier.testTag(StorageTags.CLEAR_CONFIRM),
    )
}

/** A store and what it takes; its sheet says what it holds (and clears the library's thumbnails). */
@Composable
private fun StoreRow(kind: StorageKind, usage: StorageUsage, state: StorageUiState, onClearLibraryThumbs: () -> Unit) {
    var open by rememberSaveable(kind) { mutableStateOf(false) }
    val title = stringResource(kind.title())
    HfpsListRow(
        title = title,
        value = if (usage[kind] >
            0
        ) {
            size(LocalContext.current, usage[kind])
        } else {
            stringResource(R.string.storage_nothing_yet)
        },
        mark = RowMark.Screen,
        onClick = { open = true },
        modifier = Modifier.testTag(StorageTags.kind(kind)),
    )
    if (!open) return
    val body = what(kind, usage, state)
    if (kind == StorageKind.LIBRARY_THUMBNAILS && usage[kind] > 0) {
        LibraryThumbsSheet(
            title,
            body,
            onConfirm = {
                open = false
                onClearLibraryThumbs()
            },
            onDismiss = { open = false },
        )
    } else {
        InfoSheet(title, body, onDismiss = { open = false })
    }
}

/** What the library's thumbnails are, and Clear. */
@Composable
private fun LibraryThumbsSheet(title: String, body: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    HfpsConfirmSheet(
        title = title,
        body = body,
        confirmLabel = stringResource(R.string.storage_clear_library_thumbs),
        cancelLabel = stringResource(R.string.storage_cancel),
        onConfirm = onConfirm,
        onDismiss = onDismiss,
        confirmModifier = Modifier.testTag(StorageTags.CLEAR_LIBRARY_THUMBS),
    )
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

private fun StorageKind.note(): Int = when (this) {
    StorageKind.THUMBNAILS -> R.string.storage_thumbnails_note
    StorageKind.LIBRARY_THUMBNAILS -> R.string.storage_library_thumbs_note
    StorageKind.ORIGINALS_KEPT -> R.string.storage_originals_kept_note
    StorageKind.SERVER_FILES -> R.string.storage_server_files_note
    StorageKind.MASKS -> R.string.storage_masks_note
    StorageKind.HANDOFF_PREVIEWS -> R.string.storage_handoff_previews_note
    StorageKind.HANDOFF_ORIGINALS -> R.string.storage_handoff_originals_note
    StorageKind.OTHER -> R.string.storage_other_note
    StorageKind.LIBRARY -> R.string.storage_library_note
}

/** What a store holds, and what happens to it. */
@Composable
private fun what(kind: StorageKind, usage: StorageUsage, state: StorageUiState): String {
    val note = stringResource(kind.note())
    val stored = state.libraryThumbs
    val photos = state.libraryPhotos
    val more = when {
        kind == StorageKind.HANDOFF_PREVIEWS && usage.keptPreviews > 0 ->
            stringResource(R.string.storage_handoff_previews_kept, size(LocalContext.current, usage.keptPreviews))

        kind == StorageKind.LIBRARY_THUMBNAILS && stored != null && photos != null -> {
            val total = maxOf(stored, photos)
            val numbers = NumberFormat.getIntegerInstance(LocalConfiguration.current.locales[0])
            pluralStringResource(
                R.plurals.storage_library_thumbs_count,
                total,
                numbers.format(stored),
                numbers.format(total),
            )
        }

        else -> null
    }
    return listOfNotNull(note, more).joinToString(" ")
}

/** A cache limit, a round number of MB or GB: "2 GB". */
@Composable
private fun limit(bytes: Long): String {
    val (number, unit) = if (bytes >= GB) bytes / GB to MeasureUnit.GIGABYTE else bytes / MB to MeasureUnit.MEGABYTE
    return MeasureFormat.getInstance(LocalConfiguration.current.locales[0], MeasureFormat.FormatWidth.SHORT)
        .format(Measure(number, unit))
}

private const val MB = 1_000_000L
private const val GB = 1_000_000_000L

private fun size(context: Context, bytes: Long): String = Formatter.formatShortFileSize(context, bytes)
